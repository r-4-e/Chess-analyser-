package com.example.chess

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max

data class EngineEval(
    /** Score in centipawns from the side-to-move's perspective. */
    val score: Int,
    /** Best move in UCI notation (empty if game over). */
    val bestUci: String,
    /** Second-best move score from side-to-move's perspective (null if <= 1 legal move). */
    val secondScore: Int?
)

class ChessEngine(
    private val searchDepth: Int = 2
) {
    private val evalCache = object : LinkedHashMap<String, EngineEval>(512, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, EngineEval>?): Boolean {
            return size > 2048
        }
    }

    fun clearCache() {
        evalCache.clear()
    }

    fun evaluate(fen: String): EngineEval {
        evalCache[fen]?.let { return it }

        val board = ChessBoard(fen)
        val moves = orderedMoves(board, board.generateLegalMoves())
        if (moves.isEmpty()) {
            val res = if (board.isInCheck()) EngineEval(-MATE_SCORE, "", null)
            else EngineEval(0, "", null)
            evalCache[fen] = res
            return res
        }

        var bestMove = moves[0]
        var bestScore = -INF
        var secondScore: Int? = null

        for (move in moves) {
            val undo = board.makeMoveUnchecked(move)
            val score = -negamax(board, searchDepth - 1, -INF, INF, 1)
            board.undoMove(undo)

            if (score > bestScore) {
                if (bestScore > -INF) {
                    secondScore = bestScore
                }
                bestScore = score
                bestMove = move
            } else if (secondScore == null || score > secondScore) {
                secondScore = score
            }
        }

        val result = EngineEval(
            score = bestScore,
            bestUci = bestMove.uci,
            secondScore = secondScore
        )
        evalCache[fen] = result
        return result
    }

    fun classifyMove(
        startFen: String,
        historyBefore: List<MoveRecord>,
        record: MoveRecord,
        before: EngineEval,
        after: EngineEval,
        index: Int
    ): MoveRecord {
        val topWin = winProbability(before.score)
        val myWinAfter = 1.0 - winProbability(after.score)
        val loss = max(0.0, topWin - myWinAfter)
        val isBest = record.move.uci == before.bestUci

        val cleanLine = (historyBefore.map { it.san } + record.san)
            .joinToString(" ") { it.replace(Regex("[+#!?]"), "") } + " "

        val isBook = startFen == ChessSquares.START_FEN &&
            loss < 0.10 &&
            OPENING_BOOK.any { bookLine -> "$bookLine ".startsWith(cleanLine) }

        val isBrilliant = (isBest || loss < 0.025) &&
            myWinAfter > 0.45 &&
            before.score < 700 &&
            isSacrifice(record.move, record.fenAfter)

        val isGreat = isBest &&
            before.secondScore != null &&
            (topWin - winProbability(before.secondScore)) > 0.14 &&
            record.move.captured == null

        val prevVerdict = if (index > 0) historyBefore.lastOrNull()?.verdict else null

        val verdict = when {
            isBook -> Verdict.BOOK
            isBrilliant -> Verdict.BRILLIANT
            isGreat -> Verdict.GREAT
            isBest -> Verdict.BEST
            loss < 0.02 -> Verdict.EXCELLENT
            loss < 0.05 -> Verdict.GOOD
            loss >= 0.10 && (prevVerdict == Verdict.MISTAKE || prevVerdict == Verdict.BLUNDER) -> Verdict.MISS
            loss < 0.10 -> Verdict.INACCURACY
            loss < 0.20 -> Verdict.MISTAKE
            else -> Verdict.BLUNDER
        }

        // Convert side-to-move score after the move to White's perspective
        val startsBlack = startFen.split(' ').getOrNull(1) == "b"
        val isWhiteTurnAfter = if (startsBlack) index % 2 == 0 else index % 2 == 1
        val evalWhiteCp = if (isWhiteTurnAfter) after.score else -after.score

        val fenBefore = if (index == 0) startFen else historyBefore.last().fenAfter
        val bestSan = ChessBoard(fenBefore).sanForUci(before.bestUci)

        return record.copy(
            verdict = verdict,
            evalWhiteCp = evalWhiteCp,
            loss = loss,
            bestUci = before.bestUci,
            bestSan = bestSan
        )
    }

    private fun isSacrifice(move: ChessMove, fenAfter: String): Boolean {
        if (move.piece.type == PieceType.KING) return false
        val pieceGain = move.piece.type.value - (move.captured?.value ?: 0)
        if (pieceGain < 2) return false

        val afterBoard = ChessBoard(fenAfter)
        val capturesOnTarget = afterBoard.generateLegalCaptures().filter { it.to == move.to }
        if (capturesOnTarget.isEmpty()) return false

        return capturesOnTarget.any { cap ->
            val undo = afterBoard.makeMoveUnchecked(cap)
            val recapturable = afterBoard.generateLegalCaptures().any { it.to == move.to }
            afterBoard.undoMove(undo)
            !recapturable || cap.piece.type.value < move.piece.type.value
        }
    }

    private fun negamax(
        board: ChessBoard,
        depth: Int,
        alphaIn: Int,
        beta: Int,
        ply: Int
    ): Int {
        var alpha = alphaIn
        val moves = board.generateLegalMoves()
        if (moves.isEmpty()) {
            return if (board.isInCheck()) -(MATE_SCORE - ply) else 0
        }
        if (board.halfMoveClock >= 100 || board.isInsufficientMaterial()) {
            return 0
        }
        if (depth <= 0) {
            return quiescence(board, alpha, beta, 0, ply)
        }

        val ordered = orderedMoves(board, moves)
        for (move in ordered) {
            val undo = board.makeMoveUnchecked(move)
            val score = -negamax(board, depth - 1, -beta, -alpha, ply + 1)
            board.undoMove(undo)

            if (score >= beta) return beta
            if (score > alpha) alpha = score
        }
        return alpha
    }

    private fun quiescence(
        board: ChessBoard,
        alphaIn: Int,
        beta: Int,
        qDepth: Int,
        ply: Int
    ): Int {
        var alpha = alphaIn
        val standPat = evaluateStatic(board)
        if (standPat >= beta) return beta
        if (qDepth >= MAX_QUIESCENCE_DEPTH) return standPat
        if (standPat > alpha) alpha = standPat

        val captures = orderedMoves(board, board.generateLegalCaptures())
        for (move in captures) {
            // Simple delta pruning for hopeless captures
            val capVal = move.captured?.let { PIECE_VALUES[it.ordinal] } ?: 0
            if (move.promotion == null && standPat + capVal + 200 < alpha) continue

            val undo = board.makeMoveUnchecked(move)
            val score = -quiescence(board, -beta, -alpha, qDepth + 1, ply + 1)
            board.undoMove(undo)

            if (score >= beta) return beta
            if (score > alpha) alpha = score
        }
        return alpha
    }

    private fun orderedMoves(board: ChessBoard, moves: List<ChessMove>): List<ChessMove> {
        if (moves.size <= 1) return moves
        return moves.sortedByDescending { move ->
            var score = 0
            if (move.captured != null) {
                score += 1000 + PIECE_VALUES[move.captured.ordinal] * 10 - PIECE_VALUES[move.piece.type.ordinal]
            }
            if (move.promotion != null) {
                score += 800 + PIECE_VALUES[move.promotion.ordinal]
            }
            if (move.isCastleKingSide || move.isCastleQueenSide) {
                score += 120
            }
            // Small bonus for moving toward center
            val r = move.to / 8
            val c = move.to % 8
            score += (3 - abs(r - 3.5).toInt()) + (3 - abs(c - 3.5).toInt())
            score
        }
    }

    private fun evaluateStatic(board: ChessBoard): Int {
        var scoreWhite = 0
        var whiteBishops = 0
        var blackBishops = 0
        var phaseMaterial = 0

        for (sq in 0..63) {
            val code = board.squares[sq]
            if (code == 0) continue
            val isWhite = code > 0
            val absCode = abs(code)
            val typeIdx = absCode - 1 // 0=P, 1=N, 2=B, 3=R, 4=Q, 5=K
            val tableSq = if (isWhite) sq else (7 - sq / 8) * 8 + (sq % 8)

            var value = PIECE_VALUES[typeIdx]
            if (absCode == 3) {
                if (isWhite) whiteBishops++ else blackBishops++
            }
            if (absCode in 2..5) {
                phaseMaterial += PIECE_VALUES[typeIdx]
            }

            value += when (absCode) {
                1 -> PST_PAWN[tableSq]
                2 -> PST_KNIGHT[tableSq]
                3 -> PST_BISHOP[tableSq]
                4 -> PST_ROOK[tableSq]
                5 -> PST_QUEEN[tableSq]
                else -> if (phaseMaterial > 2400) PST_KING_MID[tableSq] else PST_KING_END[tableSq]
            }

            if (isWhite) scoreWhite += value else scoreWhite -= value
        }

        // Bishop pair bonus
        if (whiteBishops >= 2) scoreWhite += 30
        if (blackBishops >= 2) scoreWhite -= 30

        return if (board.sideToMove == PieceColor.WHITE) scoreWhite else -scoreWhite
    }

    companion object {
        const val MATE_SCORE = 10000
        private const val INF = 100000
        private const val MAX_QUIESCENCE_DEPTH = 3

        private val PIECE_VALUES = intArrayOf(100, 320, 330, 500, 900, 0)

        fun estimateAccuracy(moves: List<MoveRecord>): Double {
            val analyzed = moves.filter { it.verdict != null }
            if (analyzed.isEmpty()) return 0.0
            val total = analyzed.sumOf { m ->
                max(0.0, 103.17 * exp(-4.354 * m.loss) - 3.17)
            }
            return (total / analyzed.size).coerceIn(0.0, 100.0)
        }

        // Exact opening lines from the user's HTML prototype + classic openings
        val OPENING_BOOK = listOf(
            "e4 e5 Nf3 Nc6 Bb5 a6 Ba4 Nf6 O-O Be7",
            "e4 e5 Nf3 Nc6 Bc4 Bc5 c3 Nf6",
            "e4 e5 Nf3 d6 d4",
            "e4 e5 Nf3 Nf6",
            "e4 c5 Nf3 d6 d4 cxd4 Nxd4 Nf6 Nc3 a6",
            "e4 c5 Nf3 Nc6 d4 cxd4",
            "e4 e6 d4 d5 Nc3 Nf6",
            "e4 c6 d4 d5 Nc3 dxe4",
            "d4 d5 c4 e6 Nc3 Nf6",
            "d4 d5 c4 c6 Nf3 Nf6",
            "d4 Nf6 c4 g6 Nc3 Bg7 e4 d6",
            "d4 Nf6 c4 e6 Nc3 Bb4",
            "c4 e5 Nc3",
            "Nf3 d5 g3",
            "e4 e5 f4 exf4 Bc4 Qh4+ Kf1"
        )

        private val PST_PAWN = intArrayOf(
            0,  0,  0,  0,  0,  0,  0,  0,
            50, 50, 50, 50, 50, 50, 50, 50,
            10, 10, 20, 30, 30, 20, 10, 10,
            5,  5, 10, 25, 25, 10,  5,  5,
            0,  0,  0, 20, 20,  0,  0,  0,
            5, -5,-10,  0,  0,-10, -5,  5,
            5, 10, 10,-20,-20, 10, 10,  5,
            0,  0,  0,  0,  0,  0,  0,  0
        )

        private val PST_KNIGHT = intArrayOf(
            -50,-40,-30,-30,-30,-30,-40,-50,
            -40,-20,  0,  0,  0,  0,-20,-40,
            -30,  0, 10, 15, 15, 10,  0,-30,
            -30,  5, 15, 20, 20, 15,  5,-30,
            -30,  0, 15, 20, 20, 15,  0,-30,
            -30,  5, 10, 15, 15, 10,  5,-30,
            -40,-20,  0,  5,  5,  0,-20,-40,
            -50,-40,-30,-30,-30,-30,-40,-50
        )

        private val PST_BISHOP = intArrayOf(
            -20,-10,-10,-10,-10,-10,-10,-20,
            -10,  0,  0,  0,  0,  0,  0,-10,
            -10,  0,  5, 10, 10,  5,  0,-10,
            -10,  5,  5, 10, 10,  5,  5,-10,
            -10,  0, 10, 10, 10, 10,  0,-10,
            -10, 10, 10, 10, 10, 10, 10,-10,
            -10,  5,  0,  0,  0,  0,  5,-10,
            -20,-10,-10,-10,-10,-10,-10,-20
        )

        private val PST_ROOK = intArrayOf(
            0,  0,  0,  0,  0,  0,  0,  0,
            5, 10, 10, 10, 10, 10, 10,  5,
            -5,  0,  0,  0,  0,  0,  0, -5,
            -5,  0,  0,  0,  0,  0,  0, -5,
            -5,  0,  0,  0,  0,  0,  0, -5,
            -5,  0,  0,  0,  0,  0,  0, -5,
            -5,  0,  0,  0,  0,  0,  0, -5,
            0,  0,  0,  5,  5,  0,  0,  0
        )

        private val PST_QUEEN = intArrayOf(
            -20,-10,-10, -5, -5,-10,-10,-20,
            -10,  0,  0,  0,  0,  0,  0,-10,
            -10,  0,  5,  5,  5,  5,  0,-10,
            -5,  0,  5,  5,  5,  5,  0, -5,
            0,  0,  5,  5,  5,  5,  0, -5,
            -10,  5,  5,  5,  5,  5,  0,-10,
            -10,  0,  5,  0,  0,  0,  0,-10,
            -20,-10,-10, -5, -5,-10,-10,-20
        )

        private val PST_KING_MID = intArrayOf(
            -30,-40,-40,-50,-50,-40,-40,-30,
            -30,-40,-40,-50,-50,-40,-40,-30,
            -30,-40,-40,-50,-50,-40,-40,-30,
            -30,-40,-40,-50,-50,-40,-40,-30,
            -20,-30,-30,-40,-40,-30,-30,-20,
            -10,-20,-20,-20,-20,-20,-20,-10,
            20, 20,  0,  0,  0,  0, 20, 20,
            20, 30, 10,  0,  0, 10, 30, 20
        )

        private val PST_KING_END = intArrayOf(
            -50,-40,-30,-20,-20,-30,-40,-50,
            -30,-20,-10,  0,  0,-10,-20,-30,
            -30,-10, 20, 30, 30, 20,-10,-30,
            -30,-10, 30, 40, 40, 30,-10,-30,
            -30,-10, 30, 40, 40, 30,-10,-30,
            -30,-10, 20, 30, 30, 20,-10,-30,
            -30,-30,  0,  0,  0,  0,-30,-30,
            -50,-30,-30,-30,-30,-30,-30,-50
        )
    }
}
