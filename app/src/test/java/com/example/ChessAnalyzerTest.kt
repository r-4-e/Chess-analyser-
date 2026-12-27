package com.example

import com.example.chess.ChessBoard
import com.example.chess.ChessEngine
import com.example.chess.ChessSquares
import com.example.chess.MoveRecord
import com.example.chess.Piece
import com.example.chess.PieceColor
import com.example.chess.PieceType
import com.example.chess.PgnParser
import com.example.chess.Verdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChessAnalyzerTest {

    @Test
    fun allSampleGamesParseAndEndInCheckmate() {
        for (sample in ChessSquares.SAMPLE_GAMES) {
            val parsed = PgnParser.parse(sample.pgn)
            assertNotNull("Failed to parse sample game: ${sample.pgn}", parsed)
            assertTrue("Expected moves in sample game", parsed!!.moves.isNotEmpty())
            val finalBoard = ChessBoard(parsed.moves.last().fenAfter)
            assertTrue(
                "Expected checkmate at end of ${parsed.headers["Event"] ?: "sample"}, got FEN ${parsed.moves.last().fenAfter}",
                finalBoard.isCheckmate()
            )
        }
    }

    @Test
    fun operaGameEvaluationHasCorrectSignAndBookMoves() {
        val opera = ChessSquares.SAMPLE_GAMES.first()
        val parsed = PgnParser.parse(opera.pgn)!!
        val engine = ChessEngine(searchDepth = 2)

        val analyzed = mutableListOf<MoveRecord>()
        for (i in parsed.moves.indices) {
            val rec = parsed.moves[i]
            val fenBefore = if (i == 0) parsed.startFen else analyzed[i - 1].fenAfter
            val before = engine.evaluate(fenBefore)
            val after = engine.evaluate(rec.fenAfter)
            analyzed.add(
                engine.classifyMove(
                    startFen = parsed.startFen,
                    historyBefore = analyzed.toList(),
                    record = rec,
                    before = before,
                    after = after,
                    index = i
                )
            )
        }

        // First move e4 is a book move
        assertEquals(Verdict.BOOK, analyzed.first().verdict)
        // Final move 17.Rd8# gives White a crushing positive mate evaluation
        val finalEval = analyzed.last().evalWhiteCp
        assertNotNull(finalEval)
        assertTrue("Expected mate score for White, got $finalEval", finalEval!! > 5000)
        // Every move received a verdict and best-move suggestion
        assertTrue(analyzed.all { it.verdict != null && !it.bestUci.isNullOrBlank() })
    }

    @Test
    fun allTenVerdictsAndTwelvePiecesHaveDrawables() {
        assertEquals(10, Verdict.entries.size)
        Verdict.entries.forEach { verdict ->
            assertTrue("Missing icon for $verdict", verdict.iconRes != 0)
        }
        var pieceCount = 0
        PieceColor.entries.forEach { color ->
            PieceType.entries.forEach { type ->
                val piece = Piece(color, type)
                assertTrue("Missing drawable for $piece", piece.drawableRes != 0)
                pieceCount++
            }
        }
        assertEquals(12, pieceCount)
    }

    @Test
    fun roundTripPgnExportMatches() {
        val scholars = ChessSquares.SAMPLE_GAMES.last()
        val parsed = PgnParser.parse(scholars.pgn)!!
        val exported = PgnParser.exportPgn(parsed.startFen, parsed.moves)
        val reparsed = PgnParser.parse(exported)
        assertNotNull(reparsed)
        assertEquals(parsed.moves.size, reparsed!!.moves.size)
        assertEquals(parsed.moves.last().fenAfter, reparsed.moves.last().fenAfter)
    }
}
