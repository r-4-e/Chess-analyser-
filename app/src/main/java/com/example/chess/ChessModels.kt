package com.example.chess

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import com.example.R
import com.example.ui.theme.VerdictBest
import com.example.ui.theme.VerdictBlunder
import com.example.ui.theme.VerdictBook
import com.example.ui.theme.VerdictBrilliant
import com.example.ui.theme.VerdictExcellent
import com.example.ui.theme.VerdictGood
import com.example.ui.theme.VerdictGreat
import com.example.ui.theme.VerdictInaccuracy
import com.example.ui.theme.VerdictMiss
import com.example.ui.theme.VerdictMistake

enum class PieceColor {
    WHITE, BLACK;
    val opposite: PieceColor get() = if (this == WHITE) BLACK else WHITE
    val fenChar: Char get() = if (this == WHITE) 'w' else 'b'
}

enum class PieceType(
    val fenChar: Char,
    val sanChar: String,
    val value: Int,
    val displayName: String
) {
    PAWN('p', "", 1, "Pawn"),
    KNIGHT('n', "N", 3, "Knight"),
    BISHOP('b', "B", 3, "Bishop"),
    ROOK('r', "R", 5, "Rook"),
    QUEEN('q', "Q", 9, "Queen"),
    KING('k', "K", 99, "King");

    companion object {
        fun fromChar(c: Char): PieceType? = when (c.lowercaseChar()) {
            'p' -> PAWN
            'n' -> KNIGHT
            'b' -> BISHOP
            'r' -> ROOK
            'q' -> QUEEN
            'k' -> KING
            else -> null
        }
    }
}

data class Piece(
    val color: PieceColor,
    val type: PieceType
) {
    val fenChar: Char
        get() = if (color == PieceColor.WHITE) type.fenChar.uppercaseChar() else type.fenChar

    @get:DrawableRes
    val drawableRes: Int
        get() = when (color) {
            PieceColor.WHITE -> when (type) {
                PieceType.KING -> R.drawable.ic_piece_wk
                PieceType.QUEEN -> R.drawable.ic_piece_wq
                PieceType.BISHOP -> R.drawable.ic_piece_wb
                PieceType.KNIGHT -> R.drawable.ic_piece_wn
                PieceType.ROOK -> R.drawable.ic_piece_wr
                PieceType.PAWN -> R.drawable.ic_piece_wp
            }
            PieceColor.BLACK -> when (type) {
                PieceType.KING -> R.drawable.ic_piece_bk
                PieceType.QUEEN -> R.drawable.ic_piece_bq
                PieceType.BISHOP -> R.drawable.ic_piece_bb
                PieceType.KNIGHT -> R.drawable.ic_piece_bn
                PieceType.ROOK -> R.drawable.ic_piece_br
                PieceType.PAWN -> R.drawable.ic_piece_bp
            }
        }

    val contentDescriptionName: String
        get() = "${if (color == PieceColor.WHITE) "White" else "Black"} ${type.displayName}"

    companion object {
        fun fromFenChar(c: Char): Piece? {
            val type = PieceType.fromChar(c) ?: return null
            val color = if (c.isUpperCase()) PieceColor.WHITE else PieceColor.BLACK
            return Piece(color, type)
        }
    }
}

data class ChessMove(
    val from: Int,
    val to: Int,
    val piece: Piece,
    val captured: PieceType? = null,
    val promotion: PieceType? = null,
    val isEnPassant: Boolean = false,
    val isCastleKingSide: Boolean = false,
    val isCastleQueenSide: Boolean = false
) {
    val uci: String
        get() = squareName(from) + squareName(to) + (promotion?.fenChar?.toString() ?: "")
}

enum class Verdict(
    @StringRes val labelRes: Int,
    @StringRes val descRes: Int,
    @DrawableRes val iconRes: Int,
    val accentColor: Color,
    val symbol: String
) {
    BRILLIANT(
        labelRes = R.string.verdict_brilliant,
        descRes = R.string.verdict_desc_brilliant,
        iconRes = R.drawable.ic_verdict_brilliant,
        accentColor = VerdictBrilliant,
        symbol = "!!"
    ),
    GREAT(
        labelRes = R.string.verdict_great,
        descRes = R.string.verdict_desc_great,
        iconRes = R.drawable.ic_verdict_great,
        accentColor = VerdictGreat,
        symbol = "!"
    ),
    BEST(
        labelRes = R.string.verdict_best,
        descRes = R.string.verdict_desc_best,
        iconRes = R.drawable.ic_verdict_best,
        accentColor = VerdictBest,
        symbol = "★"
    ),
    EXCELLENT(
        labelRes = R.string.verdict_excellent,
        descRes = R.string.verdict_desc_excellent,
        iconRes = R.drawable.ic_verdict_excellent,
        accentColor = VerdictExcellent,
        symbol = "✓"
    ),
    GOOD(
        labelRes = R.string.verdict_good,
        descRes = R.string.verdict_desc_good,
        iconRes = R.drawable.ic_verdict_good,
        accentColor = VerdictGood,
        symbol = "👍"
    ),
    BOOK(
        labelRes = R.string.verdict_book,
        descRes = R.string.verdict_desc_book,
        iconRes = R.drawable.ic_verdict_book,
        accentColor = VerdictBook,
        symbol = "B"
    ),
    INACCURACY(
        labelRes = R.string.verdict_inaccuracy,
        descRes = R.string.verdict_desc_inaccuracy,
        iconRes = R.drawable.ic_verdict_inaccuracy,
        accentColor = VerdictInaccuracy,
        symbol = "?!"
    ),
    MISTAKE(
        labelRes = R.string.verdict_mistake,
        descRes = R.string.verdict_desc_mistake,
        iconRes = R.drawable.ic_verdict_mistake,
        accentColor = VerdictMistake,
        symbol = "?"
    ),
    MISS(
        labelRes = R.string.verdict_miss,
        descRes = R.string.verdict_desc_miss,
        iconRes = R.drawable.ic_verdict_miss,
        accentColor = VerdictMiss,
        symbol = "×"
    ),
    BLUNDER(
        labelRes = R.string.verdict_blunder,
        descRes = R.string.verdict_desc_blunder,
        iconRes = R.drawable.ic_verdict_blunder,
        accentColor = VerdictBlunder,
        symbol = "??"
    );

    val hidesBestMoveHint: Boolean
        get() = this == BEST || this == BOOK || this == BRILLIANT || this == GREAT
}

data class MoveRecord(
    val move: ChessMove,
    val san: String,
    val fenAfter: String,
    val verdict: Verdict? = null,
    val evalWhiteCp: Int? = null,
    val loss: Double = 0.0,
    val bestUci: String? = null,
    val bestSan: String? = null
)

data class SampleGame(
    val titleRes: Int,
    val subtitle: String,
    val pgn: String
)

enum class BoardTheme {
    WALNUT, EMERALD
}

object ChessSquares {
    const val FILES = "abcdefgh"
    const val START_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

    val SAMPLE_GAMES = listOf(
        SampleGame(
            titleRes = R.string.label_sample_opera,
            subtitle = "Morphy vs Duke Karl · Paris",
            pgn = "1. e4 e5 2. Nf3 d6 3. d4 Bg4 4. dxe5 Bxf3 5. Qxf3 dxe5 6. Bc4 Nf6 7. Qb3 Qe7 8. Nc3 c6 9. Bg5 b5 10. Nxb5 cxb5 11. Bxb5+ Nbd7 12. O-O-O Rd8 13. Rxd7 Rxd7 14. Rd1 Qe6 15. Bxd7+ Nxd7 16. Qb8+ Nxb8 17. Rd8#"
        ),
        SampleGame(
            titleRes = R.string.label_sample_immortal,
            subtitle = "Anderssen vs Kieseritzky · London",
            pgn = "1. e4 e5 2. f4 exf4 3. Bc4 Qh4+ 4. Kf1 b5 5. Bxb5 Nf6 6. Nf3 Qh6 7. d3 Nh5 8. Nh4 Qg5 9. Nf5 c6 10. g4 Nf6 11. Rg1 cxb5 12. h4 Qg6 13. h5 Qg5 14. Qf3 Ng8 15. Bxf4 Qf6 16. Nc3 Bc5 17. Nd5 Qxb2 18. Bd6 Bxg1 19. e5 Qxa1+ 20. Ke2 Na6 21. Nxg7+ Kd8 22. Qf6+ Nxf6 23. Be7#"
        ),
        SampleGame(
            titleRes = R.string.label_sample_scholars,
            subtitle = "Quick 4-move checkmate trap",
            pgn = "1. e4 e5 2. Qh5 Nc6 3. Bc4 Nf6 4. Qxf7#"
        )
    )
}

fun squareName(index: Int): String {
    val file = index % 8
    val rank = 8 - (index / 8)
    return "${ChessSquares.FILES[file]}$rank"
}

fun parseSquare(name: String): Int {
    if (name.length != 2) return -1
    val file = ChessSquares.FILES.indexOf(name[0].lowercaseChar())
    val rank = name[1].digitToIntOrNull() ?: return -1
    if (file !in 0..7 || rank !in 1..8) return -1
    return (8 - rank) * 8 + file
}

fun winProbability(cpFromWhite: Int): Double {
    return 1.0 / (1.0 + kotlin.math.exp(-0.00368 * cpFromWhite.toDouble()))
}

fun formatEval(cpFromWhite: Int): String {
    if (kotlin.math.abs(cpFromWhite) >= 9000) {
        val matePlies = 10000 - kotlin.math.abs(cpFromWhite)
        val mateMoves = ((matePlies + 1) / 2).coerceAtLeast(1)
        return if (cpFromWhite > 0) "M$mateMoves" else "-M$mateMoves"
    }
    val pawns = cpFromWhite / 100.0
    return if (pawns >= 0) String.format(java.util.Locale.US, "+%.1f", pawns)
    else String.format(java.util.Locale.US, "%.1f", pawns)
}
