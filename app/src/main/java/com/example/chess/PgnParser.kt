package com.example.chess

data class ParsedGame(
    val startFen: String,
    val moves: List<MoveRecord>,
    val headers: Map<String, String> = emptyMap()
)

object PgnParser {
    private val headerRegex = Regex("""\[(\w+)\s+"([^"]*)"\]""")
    private val sanRegex = Regex("""^([NBRQK])?([a-h])?([1-8])?x?([a-h][1-8])(=([NBRQ]))?$""")
    private val resultTokens = setOf("1-0", "0-1", "1/2-1/2", "*")

    fun parse(rawInput: String): ParsedGame? {
        val text = rawInput.trim()
        if (text.isEmpty()) return null

        val headers = mutableMapOf<String, String>()
        headerRegex.findAll(text).forEach { match ->
            headers[match.groupValues[1]] = match.groupValues[2]
        }

        val startFen = headers["FEN"]?.takeIf { it.isNotBlank() } ?: ChessSquares.START_FEN
        val board = ChessBoard()
        if (!board.loadFen(startFen)) return null

        // Strip headers, comments, variations, NAGs
        var body = text.replace(headerRegex, " ")
        body = stripBracesAndComments(body)
        body = stripVariations(body)
        body = body.replace(Regex("""\$\d+"""), " ")

        val rawTokens = body.split(Regex("\\s+")).filter { it.isNotBlank() }
        val records = mutableListOf<MoveRecord>()

        for (rawTok in rawTokens) {
            // Strip leading move numbers like "1.", "12...", or "1.e4"
            val tok = rawTok.replace(Regex("""^\d+\.+"""), "").trim()
            if (tok.isEmpty()) continue
            if (tok in resultTokens) break

            val move = matchSan(board, tok) ?: return null
            val san = board.toSan(move)
            board.makeMoveUnchecked(move)
            records.add(
                MoveRecord(
                    move = move,
                    san = san,
                    fenAfter = board.toFen()
                )
            )
        }

        if (records.isEmpty()) return null
        return ParsedGame(startFen = startFen, moves = records, headers = headers)
    }

    fun exportPgn(startFen: String, moves: List<MoveRecord>): String {
        val sb = StringBuilder()
        if (startFen != ChessSquares.START_FEN) {
            sb.append("[SetUp \"1\"]\n[FEN \"$startFen\"]\n\n")
        }
        val startsBlack = startFen.split(' ').getOrNull(1) == "b"
        var moveNum = startFen.split(' ').getOrNull(5)?.toIntOrNull() ?: 1

        moves.forEachIndexed { i, rec ->
            val isWhite = if (startsBlack) i % 2 == 1 else i % 2 == 0
            if (isWhite) {
                if (sb.isNotEmpty() && sb.last() != '\n') sb.append(' ')
                sb.append(moveNum).append(". ").append(rec.san)
            } else {
                if (i == 0) {
                    sb.append(moveNum).append("... ").append(rec.san)
                } else {
                    sb.append(' ').append(rec.san)
                }
                moveNum++
            }
        }
        return sb.toString().trim()
    }

    private fun stripBracesAndComments(input: String): String {
        val sb = StringBuilder()
        var inBrace = false
        var inLineComment = false
        for (ch in input) {
            when {
                inLineComment -> if (ch == '\n') {
                    inLineComment = false
                    sb.append(' ')
                }
                inBrace -> if (ch == '}') {
                    inBrace = false
                    sb.append(' ')
                }
                ch == '{' -> inBrace = true
                ch == ';' -> inLineComment = true
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun stripVariations(input: String): String {
        val sb = StringBuilder()
        var depth = 0
        for (ch in input) {
            when (ch) {
                '(' -> depth++
                ')' -> if (depth > 0) depth-- else sb.append(' ')
                else -> if (depth == 0) sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun matchSan(board: ChessBoard, rawToken: String): ChessMove? {
        val clean = rawToken
            .replace("+", "")
            .replace("#", "")
            .replace("!", "")
            .replace("?", "")
            .replace("0-0-0", "O-O-O")
            .replace("0-0", "O-O")

        val legal = board.generateLegalMoves()

        // Castling
        if (clean == "O-O") return legal.firstOrNull { it.isCastleKingSide }
        if (clean == "O-O-O") return legal.firstOrNull { it.isCastleQueenSide }

        // Exact UCI fallback (e.g. e2e4 or e7e8q)
        if (clean.matches(Regex("""^[a-h][1-8][a-h][1-8][nbrq]?$"""))) {
            val from = parseSquare(clean.substring(0, 2))
            val to = parseSquare(clean.substring(2, 4))
            val promo = clean.getOrNull(4)?.let { PieceType.fromChar(it) }
            val uciMatch = legal.firstOrNull {
                it.from == from && it.to == to && (it.promotion == promo || (promo == null && it.promotion == null))
            }
            if (uciMatch != null) return uciMatch
        }

        // Standard SAN regex
        val m = sanRegex.matchEntire(clean) ?: return null
        val pieceLetter = m.groupValues[1]
        val fromFileStr = m.groupValues[2]
        val fromRankStr = m.groupValues[3]
        val toSq = parseSquare(m.groupValues[4])
        val promoStr = m.groupValues[6]

        val pieceType = if (pieceLetter.isEmpty()) PieceType.PAWN else PieceType.fromChar(pieceLetter[0]) ?: return null
        val promoType = if (promoStr.isEmpty()) null else PieceType.fromChar(promoStr[0])
        val fromFile = if (fromFileStr.isEmpty()) -1 else ChessSquares.FILES.indexOf(fromFileStr[0])
        val fromRank = if (fromRankStr.isEmpty()) -1 else 8 - fromRankStr.toInt()

        return legal.firstOrNull { move ->
            move.piece.type == pieceType &&
                move.to == toSq &&
                (fromFile == -1 || move.from % 8 == fromFile) &&
                (fromRank == -1 || move.from / 8 == fromRank) &&
                (move.promotion == promoType || (promoType == null && move.promotion == null))
        }
    }
}
