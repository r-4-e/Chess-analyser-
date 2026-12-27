package com.example.chess

import kotlin.math.abs

/**
 * Full-rules chess board supporting legal move generation, castling, en passant,
 * promotions, check/checkmate/stalemate detection, SAN generation/parsing, and FEN.
 *
 * Squares are indexed 0 (a8) .. 63 (h1).
 * Pieces are stored as signed ints:
 *   0 = empty
 *  +1..+6 = White P, N, B, R, Q, K
 *  -1..-6 = Black p, n, b, r, q, k
 */
class ChessBoard {
    val squares = IntArray(64)
    var sideToMove: PieceColor = PieceColor.WHITE
    var castlingRights: Int = CASTLE_ALL
    var enPassantSquare: Int = -1
    var halfMoveClock: Int = 0
    var fullMoveNumber: Int = 1

    private var whiteKingSq = 60
    private var blackKingSq = 4

    data class UndoState(
        val move: ChessMove,
        val capturedCode: Int,
        val castlingRights: Int,
        val enPassantSquare: Int,
        val halfMoveClock: Int,
        val fullMoveNumber: Int,
        val whiteKingSq: Int,
        val blackKingSq: Int,
        val capturedEnPassantSq: Int
    )

    constructor() {
        loadFen(ChessSquares.START_FEN)
    }

    constructor(fen: String) {
        if (!loadFen(fen)) {
            loadFen(ChessSquares.START_FEN)
        }
    }

    fun copy(): ChessBoard {
        val b = ChessBoard()
        squares.copyInto(b.squares)
        b.sideToMove = sideToMove
        b.castlingRights = castlingRights
        b.enPassantSquare = enPassantSquare
        b.halfMoveClock = halfMoveClock
        b.fullMoveNumber = fullMoveNumber
        b.whiteKingSq = whiteKingSq
        b.blackKingSq = blackKingSq
        return b
    }

    fun pieceAt(square: Int): Piece? {
        if (square !in 0..63) return null
        return codeToPiece(squares[square])
    }

    fun kingSquare(color: PieceColor): Int =
        if (color == PieceColor.WHITE) whiteKingSq else blackKingSq

    fun loadFen(fen: String): Boolean {
        val parts = fen.trim().split(Regex("\\s+"))
        if (parts.isEmpty()) return false
        val ranks = parts[0].split('/')
        if (ranks.size != 8) return false

        squares.fill(0)
        whiteKingSq = -1
        blackKingSq = -1

        for (r in 0..7) {
            var c = 0
            for (ch in ranks[r]) {
                if (ch in '1'..'8') {
                    c += ch - '0'
                } else {
                    if (c > 7) return false
                    val piece = Piece.fromFenChar(ch) ?: return false
                    val idx = r * 8 + c
                    val code = pieceToCode(piece)
                    squares[idx] = code
                    if (code == WHITE_KING) whiteKingSq = idx
                    if (code == BLACK_KING) blackKingSq = idx
                    c++
                }
            }
            if (c != 8) return false
        }
        if (whiteKingSq == -1 || blackKingSq == -1) return false

        sideToMove = when (parts.getOrNull(1)) {
            "b" -> PieceColor.BLACK
            else -> PieceColor.WHITE
        }

        val castleStr = parts.getOrNull(2) ?: "-"
        castlingRights = 0
        if ('K' in castleStr) castlingRights = castlingRights or CASTLE_WK
        if ('Q' in castleStr) castlingRights = castlingRights or CASTLE_WQ
        if ('k' in castleStr) castlingRights = castlingRights or CASTLE_BK
        if ('q' in castleStr) castlingRights = castlingRights or CASTLE_BQ

        val epStr = parts.getOrNull(3) ?: "-"
        enPassantSquare = if (epStr == "-") -1 else parseSquare(epStr)

        halfMoveClock = parts.getOrNull(4)?.toIntOrNull() ?: 0
        fullMoveNumber = parts.getOrNull(5)?.toIntOrNull()?.coerceAtLeast(1) ?: 1
        return true
    }

    fun toFen(): String {
        val sb = StringBuilder()
        for (r in 0..7) {
            var empty = 0
            for (c in 0..7) {
                val code = squares[r * 8 + c]
                if (code == 0) {
                    empty++
                } else {
                    if (empty > 0) {
                        sb.append(empty)
                        empty = 0
                    }
                    sb.append(codeToPiece(code)!!.fenChar)
                }
            }
            if (empty > 0) sb.append(empty)
            if (r < 7) sb.append('/')
        }
        sb.append(' ').append(sideToMove.fenChar).append(' ')
        if (castlingRights == 0) {
            sb.append('-')
        } else {
            if ((castlingRights and CASTLE_WK) != 0) sb.append('K')
            if ((castlingRights and CASTLE_WQ) != 0) sb.append('Q')
            if ((castlingRights and CASTLE_BK) != 0) sb.append('k')
            if ((castlingRights and CASTLE_BQ) != 0) sb.append('q')
        }
        sb.append(' ')
        sb.append(if (enPassantSquare == -1) "-" else squareName(enPassantSquare))
        sb.append(' ').append(halfMoveClock).append(' ').append(fullMoveNumber)
        return sb.toString()
    }

    fun isInCheck(color: PieceColor = sideToMove): Boolean =
        isSquareAttacked(kingSquare(color), color.opposite)

    fun isSquareAttacked(sq: Int, byColor: PieceColor): Boolean {
        val r = sq / 8
        val c = sq % 8
        val pawnSign = if (byColor == PieceColor.WHITE) 1 else -1

        // Pawns
        val pawnAttackRow = r + pawnSign // White pawn attacks upward (smaller r), so look at r+1
        if (pawnAttackRow in 0..7) {
            val pawnCode = if (byColor == PieceColor.WHITE) WHITE_PAWN else BLACK_PAWN
            if (c > 0 && squares[pawnAttackRow * 8 + c - 1] == pawnCode) return true
            if (c < 7 && squares[pawnAttackRow * 8 + c + 1] == pawnCode) return true
        }

        // Knights
        val knightCode = if (byColor == PieceColor.WHITE) WHITE_KNIGHT else BLACK_KNIGHT
        for (i in KNIGHT_DR.indices) {
            val nr = r + KNIGHT_DR[i]
            val nc = c + KNIGHT_DC[i]
            if (nr in 0..7 && nc in 0..7 && squares[nr * 8 + nc] == knightCode) return true
        }

        // King
        val kingCode = if (byColor == PieceColor.WHITE) WHITE_KING else BLACK_KING
        for (dr in -1..1) {
            for (dc in -1..1) {
                if (dr == 0 && dc == 0) continue
                val nr = r + dr
                val nc = c + dc
                if (nr in 0..7 && nc in 0..7 && squares[nr * 8 + nc] == kingCode) return true
            }
        }

        // Bishops / Queens (diagonals)
        val bishopCode = if (byColor == PieceColor.WHITE) WHITE_BISHOP else BLACK_BISHOP
        val queenCode = if (byColor == PieceColor.WHITE) WHITE_QUEEN else BLACK_QUEEN
        for (i in DIAG_DR.indices) {
            var nr = r + DIAG_DR[i]
            var nc = c + DIAG_DC[i]
            while (nr in 0..7 && nc in 0..7) {
                val p = squares[nr * 8 + nc]
                if (p != 0) {
                    if (p == bishopCode || p == queenCode) return true
                    break
                }
                nr += DIAG_DR[i]
                nc += DIAG_DC[i]
            }
        }

        // Rooks / Queens (orthogonals)
        val rookCode = if (byColor == PieceColor.WHITE) WHITE_ROOK else BLACK_ROOK
        for (i in ORTH_DR.indices) {
            var nr = r + ORTH_DR[i]
            var nc = c + ORTH_DC[i]
            while (nr in 0..7 && nc in 0..7) {
                val p = squares[nr * 8 + nc]
                if (p != 0) {
                    if (p == rookCode || p == queenCode) return true
                    break
                }
                nr += ORTH_DR[i]
                nc += ORTH_DC[i]
            }
        }

        return false
    }

    fun generateLegalMoves(fromSquare: Int? = null): List<ChessMove> {
        val pseudo = generatePseudoLegalMoves(fromSquare)
        val legal = ArrayList<ChessMove>(pseudo.size)
        val movingColor = sideToMove
        for (move in pseudo) {
            val undo = makeMoveUnchecked(move)
            if (!isInCheck(movingColor)) {
                legal.add(move)
            }
            undoMove(undo)
        }
        return legal
    }

    fun generateLegalCaptures(): List<ChessMove> {
        val pseudo = generatePseudoLegalMoves(onlyCaptures = true)
        val legal = ArrayList<ChessMove>(pseudo.size)
        val movingColor = sideToMove
        for (move in pseudo) {
            val undo = makeMoveUnchecked(move)
            if (!isInCheck(movingColor)) {
                legal.add(move)
            }
            undoMove(undo)
        }
        return legal
    }

    private fun generatePseudoLegalMoves(
        fromSquare: Int? = null,
        onlyCaptures: Boolean = false
    ): List<ChessMove> {
        val moves = ArrayList<ChessMove>(40)
        val color = sideToMove
        val sign = if (color == PieceColor.WHITE) 1 else -1
        val startIdx = fromSquare ?: 0
        val endIdx = fromSquare ?: 63

        for (sq in startIdx..endIdx) {
            val code = squares[sq]
            if (code == 0 || (code > 0) != (color == PieceColor.WHITE)) continue
            val piece = codeToPiece(code)!!
            val r = sq / 8
            val c = sq % 8

            when (piece.type) {
                PieceType.PAWN -> {
                    val dir = if (color == PieceColor.WHITE) -1 else 1
                    val startRow = if (color == PieceColor.WHITE) 6 else 1
                    val promoRow = if (color == PieceColor.WHITE) 0 else 7
                    val nr = r + dir

                    if (nr in 0..7) {
                        // Captures
                        for (dc in intArrayOf(-1, 1)) {
                            val nc = c + dc
                            if (nc !in 0..7) continue
                            val to = nr * 8 + nc
                            val target = squares[to]
                            if (target != 0 && (target > 0) != (sign > 0)) {
                                addPawnMove(moves, sq, to, piece, absToType(target), nr == promoRow)
                            } else if (to == enPassantSquare) {
                                moves.add(
                                    ChessMove(
                                        from = sq,
                                        to = to,
                                        piece = piece,
                                        captured = PieceType.PAWN,
                                        isEnPassant = true
                                    )
                                )
                            }
                        }

                        // Quiet pushes
                        val oneStep = nr * 8 + c
                        if (squares[oneStep] == 0) {
                            if (!onlyCaptures || nr == promoRow) {
                                addPawnMove(moves, sq, oneStep, piece, null, nr == promoRow)
                            }
                            if (!onlyCaptures && r == startRow) {
                                val twoStep = (r + dir * 2) * 8 + c
                                if (squares[twoStep] == 0) {
                                    moves.add(ChessMove(sq, twoStep, piece))
                                }
                            }
                        }
                    }
                }

                PieceType.KNIGHT -> {
                    for (i in KNIGHT_DR.indices) {
                        val nr = r + KNIGHT_DR[i]
                        val nc = c + KNIGHT_DC[i]
                        if (nr !in 0..7 || nc !in 0..7) continue
                        val to = nr * 8 + nc
                        val target = squares[to]
                        if (target == 0) {
                            if (!onlyCaptures) moves.add(ChessMove(sq, to, piece))
                        } else if ((target > 0) != (sign > 0)) {
                            moves.add(ChessMove(sq, to, piece, captured = absToType(target)))
                        }
                    }
                }

                PieceType.BISHOP -> addSlidingMoves(moves, sq, r, c, piece, sign, DIAG_DR, DIAG_DC, onlyCaptures)
                PieceType.ROOK -> addSlidingMoves(moves, sq, r, c, piece, sign, ORTH_DR, ORTH_DC, onlyCaptures)
                PieceType.QUEEN -> {
                    addSlidingMoves(moves, sq, r, c, piece, sign, DIAG_DR, DIAG_DC, onlyCaptures)
                    addSlidingMoves(moves, sq, r, c, piece, sign, ORTH_DR, ORTH_DC, onlyCaptures)
                }

                PieceType.KING -> {
                    for (dr in -1..1) {
                        for (dc in -1..1) {
                            if (dr == 0 && dc == 0) continue
                            val nr = r + dr
                            val nc = c + dc
                            if (nr !in 0..7 || nc !in 0..7) continue
                            val to = nr * 8 + nc
                            val target = squares[to]
                            if (target == 0) {
                                if (!onlyCaptures) moves.add(ChessMove(sq, to, piece))
                            } else if ((target > 0) != (sign > 0)) {
                                moves.add(ChessMove(sq, to, piece, captured = absToType(target)))
                            }
                        }
                    }

                    // Castling
                    if (!onlyCaptures) {
                        val opp = color.opposite
                        if (color == PieceColor.WHITE && sq == 60 && !isSquareAttacked(60, opp)) {
                            if ((castlingRights and CASTLE_WK) != 0 &&
                                squares[61] == 0 && squares[62] == 0 &&
                                squares[63] == WHITE_ROOK &&
                                !isSquareAttacked(61, opp) && !isSquareAttacked(62, opp)
                            ) {
                                moves.add(ChessMove(60, 62, piece, isCastleKingSide = true))
                            }
                            if ((castlingRights and CASTLE_WQ) != 0 &&
                                squares[59] == 0 && squares[58] == 0 && squares[57] == 0 &&
                                squares[56] == WHITE_ROOK &&
                                !isSquareAttacked(59, opp) && !isSquareAttacked(58, opp)
                            ) {
                                moves.add(ChessMove(60, 58, piece, isCastleQueenSide = true))
                            }
                        } else if (color == PieceColor.BLACK && sq == 4 && !isSquareAttacked(4, opp)) {
                            if ((castlingRights and CASTLE_BK) != 0 &&
                                squares[5] == 0 && squares[6] == 0 &&
                                squares[7] == BLACK_ROOK &&
                                !isSquareAttacked(5, opp) && !isSquareAttacked(6, opp)
                            ) {
                                moves.add(ChessMove(4, 6, piece, isCastleKingSide = true))
                            }
                            if ((castlingRights and CASTLE_BQ) != 0 &&
                                squares[3] == 0 && squares[2] == 0 && squares[1] == 0 &&
                                squares[0] == BLACK_ROOK &&
                                !isSquareAttacked(3, opp) && !isSquareAttacked(2, opp)
                            ) {
                                moves.add(ChessMove(4, 2, piece, isCastleQueenSide = true))
                            }
                        }
                    }
                }
            }
        }
        return moves
    }

    private fun addPawnMove(
        moves: MutableList<ChessMove>,
        from: Int,
        to: Int,
        piece: Piece,
        captured: PieceType?,
        isPromo: Boolean
    ) {
        if (isPromo) {
            moves.add(ChessMove(from, to, piece, captured, PieceType.QUEEN))
            moves.add(ChessMove(from, to, piece, captured, PieceType.ROOK))
            moves.add(ChessMove(from, to, piece, captured, PieceType.BISHOP))
            moves.add(ChessMove(from, to, piece, captured, PieceType.KNIGHT))
        } else {
            moves.add(ChessMove(from, to, piece, captured))
        }
    }

    private fun addSlidingMoves(
        moves: MutableList<ChessMove>,
        sq: Int,
        r: Int,
        c: Int,
        piece: Piece,
        sign: Int,
        drs: IntArray,
        dcs: IntArray,
        onlyCaptures: Boolean
    ) {
        for (i in drs.indices) {
            var nr = r + drs[i]
            var nc = c + dcs[i]
            while (nr in 0..7 && nc in 0..7) {
                val to = nr * 8 + nc
                val target = squares[to]
                if (target == 0) {
                    if (!onlyCaptures) moves.add(ChessMove(sq, to, piece))
                } else {
                    if ((target > 0) != (sign > 0)) {
                        moves.add(ChessMove(sq, to, piece, captured = absToType(target)))
                    }
                    break
                }
                nr += drs[i]
                nc += dcs[i]
            }
        }
    }

    fun makeMoveUnchecked(move: ChessMove): UndoState {
        val prevCastling = castlingRights
        val prevEp = enPassantSquare
        val prevHalf = halfMoveClock
        val prevFull = fullMoveNumber
        val prevWK = whiteKingSq
        val prevBK = blackKingSq

        var capturedCode = squares[move.to]
        var capturedEpSq = -1

        val movingCode = squares[move.from]
        squares[move.from] = 0

        if (move.isEnPassant) {
            capturedEpSq = if (move.piece.color == PieceColor.WHITE) move.to + 8 else move.to - 8
            capturedCode = squares[capturedEpSq]
            squares[capturedEpSq] = 0
        }

        val placedCode = if (move.promotion != null) {
            pieceToCode(Piece(move.piece.color, move.promotion))
        } else {
            movingCode
        }
        squares[move.to] = placedCode

        if (move.isCastleKingSide) {
            if (move.piece.color == PieceColor.WHITE) {
                squares[61] = WHITE_ROOK
                squares[63] = 0
            } else {
                squares[5] = BLACK_ROOK
                squares[7] = 0
            }
        } else if (move.isCastleQueenSide) {
            if (move.piece.color == PieceColor.WHITE) {
                squares[59] = WHITE_ROOK
                squares[56] = 0
            } else {
                squares[3] = BLACK_ROOK
                squares[0] = 0
            }
        }

        // Update king square cache
        if (movingCode == WHITE_KING) whiteKingSq = move.to
        else if (movingCode == BLACK_KING) blackKingSq = move.to

        // Update castling rights
        if (move.from == 60 || move.to == 60) castlingRights = castlingRights and (CASTLE_WK or CASTLE_WQ).inv()
        if (move.from == 63 || move.to == 63) castlingRights = castlingRights and CASTLE_WK.inv()
        if (move.from == 56 || move.to == 56) castlingRights = castlingRights and CASTLE_WQ.inv()
        if (move.from == 4 || move.to == 4) castlingRights = castlingRights and (CASTLE_BK or CASTLE_BQ).inv()
        if (move.from == 7 || move.to == 7) castlingRights = castlingRights and CASTLE_BK.inv()
        if (move.from == 0 || move.to == 0) castlingRights = castlingRights and CASTLE_BQ.inv()

        // Update en passant square
        enPassantSquare = if (move.piece.type == PieceType.PAWN && abs(move.to - move.from) == 16) {
            (move.from + move.to) / 2
        } else {
            -1
        }

        // Update clocks
        halfMoveClock = if (move.piece.type == PieceType.PAWN || move.captured != null) 0 else halfMoveClock + 1
        if (sideToMove == PieceColor.BLACK) fullMoveNumber++
        sideToMove = sideToMove.opposite

        return UndoState(
            move = move,
            capturedCode = capturedCode,
            castlingRights = prevCastling,
            enPassantSquare = prevEp,
            halfMoveClock = prevHalf,
            fullMoveNumber = prevFull,
            whiteKingSq = prevWK,
            blackKingSq = prevBK,
            capturedEnPassantSq = capturedEpSq
        )
    }

    fun undoMove(undo: UndoState) {
        val move = undo.move
        sideToMove = sideToMove.opposite
        castlingRights = undo.castlingRights
        enPassantSquare = undo.enPassantSquare
        halfMoveClock = undo.halfMoveClock
        fullMoveNumber = undo.fullMoveNumber
        whiteKingSq = undo.whiteKingSq
        blackKingSq = undo.blackKingSq

        val movingCode = pieceToCode(move.piece)
        squares[move.from] = movingCode
        if (move.isEnPassant) {
            squares[move.to] = 0
            squares[undo.capturedEnPassantSq] = undo.capturedCode
        } else {
            squares[move.to] = undo.capturedCode
        }

        if (move.isCastleKingSide) {
            if (move.piece.color == PieceColor.WHITE) {
                squares[63] = WHITE_ROOK
                squares[61] = 0
            } else {
                squares[7] = BLACK_ROOK
                squares[5] = 0
            }
        } else if (move.isCastleQueenSide) {
            if (move.piece.color == PieceColor.WHITE) {
                squares[56] = WHITE_ROOK
                squares[59] = 0
            } else {
                squares[0] = BLACK_ROOK
                squares[3] = 0
            }
        }
    }

    fun toSan(move: ChessMove): String {
        val base = when {
            move.isCastleKingSide -> "O-O"
            move.isCastleQueenSide -> "O-O-O"
            move.piece.type == PieceType.PAWN -> {
                val sb = StringBuilder()
                if (move.captured != null) {
                    sb.append(ChessSquares.FILES[move.from % 8]).append('x')
                }
                sb.append(squareName(move.to))
                if (move.promotion != null) {
                    sb.append('=').append(move.promotion.sanChar)
                }
                sb.toString()
            }
            else -> {
                val sb = StringBuilder()
                sb.append(move.piece.type.sanChar)
                val others = generateLegalMoves().filter {
                    it.piece == move.piece && it.to == move.to && it.from != move.from
                }
                if (others.isNotEmpty()) {
                    val sameFile = others.any { it.from % 8 == move.from % 8 }
                    val sameRank = others.any { it.from / 8 == move.from / 8 }
                    if (!sameFile) {
                        sb.append(ChessSquares.FILES[move.from % 8])
                    } else if (!sameRank) {
                        sb.append(8 - (move.from / 8))
                    } else {
                        sb.append(squareName(move.from))
                    }
                }
                if (move.captured != null) sb.append('x')
                sb.append(squareName(move.to))
                sb.toString()
            }
        }

        val undo = makeMoveUnchecked(move)
        val oppCheck = isInCheck(sideToMove)
        val suffix = if (oppCheck) {
            if (generateLegalMoves().isEmpty()) "#" else "+"
        } else {
            ""
        }
        undoMove(undo)
        return base + suffix
    }

    fun moveByUci(uci: String): ChessMove? {
        if (uci.length < 4) return null
        val from = parseSquare(uci.substring(0, 2))
        val to = parseSquare(uci.substring(2, 4))
        val promo = uci.getOrNull(4)?.let { PieceType.fromChar(it) }
        return generateLegalMoves(from).firstOrNull {
            it.to == to && (it.promotion == promo || (it.promotion == PieceType.QUEEN && promo == null))
        }
    }

    fun sanForUci(uci: String?): String {
        if (uci.isNullOrBlank()) return ""
        val m = moveByUci(uci) ?: return ""
        return toSan(m)
    }

    fun isCheckmate(): Boolean = isInCheck() && generateLegalMoves().isEmpty()
    fun isStalemate(): Boolean = !isInCheck() && generateLegalMoves().isEmpty()
    fun isGameOver(): Boolean = generateLegalMoves().isEmpty() || halfMoveClock >= 100 || isInsufficientMaterial()

    fun isInsufficientMaterial(): Boolean {
        var nonKingCount = 0
        var hasMinor = false
        for (code in squares) {
            if (code == 0) continue
            val t = abs(code)
            if (t == 6) continue
            nonKingCount++
            if (t == 2 || t == 3) hasMinor = true
            else return false
        }
        return nonKingCount == 0 || (nonKingCount == 1 && hasMinor)
    }

    companion object {
        const val CASTLE_WK = 1
        const val CASTLE_WQ = 2
        const val CASTLE_BK = 4
        const val CASTLE_BQ = 8
        const val CASTLE_ALL = 15

        const val WHITE_PAWN = 1
        const val WHITE_KNIGHT = 2
        const val WHITE_BISHOP = 3
        const val WHITE_ROOK = 4
        const val WHITE_QUEEN = 5
        const val WHITE_KING = 6

        const val BLACK_PAWN = -1
        const val BLACK_KNIGHT = -2
        const val BLACK_BISHOP = -3
        const val BLACK_ROOK = -4
        const val BLACK_QUEEN = -5
        const val BLACK_KING = -6

        private val KNIGHT_DR = intArrayOf(-2, -2, -1, -1, 1, 1, 2, 2)
        private val KNIGHT_DC = intArrayOf(-1, 1, -2, 2, -2, 2, -1, 1)
        private val DIAG_DR = intArrayOf(-1, -1, 1, 1)
        private val DIAG_DC = intArrayOf(-1, 1, -1, 1)
        private val ORTH_DR = intArrayOf(-1, 1, 0, 0)
        private val ORTH_DC = intArrayOf(0, 0, -1, 1)

        fun pieceToCode(piece: Piece): Int {
            val base = when (piece.type) {
                PieceType.PAWN -> 1
                PieceType.KNIGHT -> 2
                PieceType.BISHOP -> 3
                PieceType.ROOK -> 4
                PieceType.QUEEN -> 5
                PieceType.KING -> 6
            }
            return if (piece.color == PieceColor.WHITE) base else -base
        }

        fun absToType(code: Int): PieceType = when (abs(code)) {
            1 -> PieceType.PAWN
            2 -> PieceType.KNIGHT
            3 -> PieceType.BISHOP
            4 -> PieceType.ROOK
            5 -> PieceType.QUEEN
            else -> PieceType.KING
        }

        fun codeToPiece(code: Int): Piece? {
            if (code == 0) return null
            val color = if (code > 0) PieceColor.WHITE else PieceColor.BLACK
            return Piece(color, absToType(code))
        }
    }
}
