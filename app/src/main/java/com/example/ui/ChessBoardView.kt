package com.example.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.chess.BoardTheme
import com.example.chess.ChessBoard
import com.example.chess.ChessSquares
import com.example.chess.MoveRecord
import com.example.chess.formatEval
import com.example.chess.parseSquare
import com.example.chess.squareName
import com.example.chess.winProbability
import com.example.ui.theme.CheckGlow
import com.example.ui.theme.EmeraldDarkSquare
import com.example.ui.theme.EmeraldLightSquare
import com.example.ui.theme.EvalBlackFill
import com.example.ui.theme.EvalWhiteFill
import com.example.ui.theme.HighlightBestMove
import com.example.ui.theme.HighlightLastMove
import com.example.ui.theme.HighlightSelected
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LegalMoveDotDark
import com.example.ui.theme.LegalMoveDotLight
import com.example.ui.theme.WalnutDarkSquare
import com.example.ui.theme.WalnutGrainDark
import com.example.ui.theme.WalnutGrainLight
import com.example.ui.theme.WalnutLightSquare
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun EvaluationBar(
    evalWhiteCp: Int,
    flipped: Boolean,
    modifier: Modifier = Modifier
) {
    val whiteRatioTarget = winProbability(evalWhiteCp).toFloat().coerceIn(0.04f, 0.96f)
    val animatedWhiteRatio by animateFloatAsState(
        targetValue = whiteRatioTarget,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 220f),
        label = "eval_bar_fill"
    )
    val evalLabel = formatEval(evalWhiteCp)
    val whiteOnBottom = !flipped
    val whiteWinning = evalWhiteCp >= 0
    val cdText = stringResource(R.string.cd_eval_bar)

    Box(
        modifier = modifier
            .width(24.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(EvalBlackFill)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
            .semantics { contentDescription = cdText }
            .testTag("eval_bar")
    ) {
        if (whiteOnBottom) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(animatedWhiteRatio)
                    .align(Alignment.BottomCenter)
                    .background(EvalWhiteFill)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(animatedWhiteRatio)
                    .align(Alignment.TopCenter)
                    .background(EvalWhiteFill)
            )
        }

        // Pin evaluation label to White's edge when White is ahead, else Black's edge
        val showOnTop = if (whiteOnBottom) !whiteWinning else whiteWinning
        Text(
            text = evalLabel.replace("+", ""),
            fontFamily = JetBrainsMonoFamily,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            color = if (whiteWinning) Color(0xFF1A221E) else Color(0xFFF3F6F4),
            maxLines = 1,
            modifier = Modifier
                .align(if (showOnTop) Alignment.TopCenter else Alignment.BottomCenter)
                .padding(vertical = 4.dp)
        )
    }
}

@Composable
fun ChessBoardView(
    fen: String,
    lastMove: MoveRecord?,
    selectedSquare: Int?,
    legalTargets: Set<Int>,
    flipped: Boolean,
    boardTheme: BoardTheme,
    onSquareTap: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val board = remember(fen) { ChessBoard(fen) }
    val inCheckSquare = remember(fen) {
        if (board.isInCheck()) board.kingSquare(board.sideToMove) else -1
    }
    val bestFrom = remember(lastMove) {
        if (lastMove?.verdict?.hidesBestMoveHint == false && !lastMove.bestUci.isNullOrBlank() && lastMove.bestUci.length >= 4) {
            parseSquare(lastMove.bestUci.substring(0, 2))
        } else -1
    }
    val bestTo = remember(lastMove) {
        if (lastMove?.verdict?.hidesBestMoveHint == false && !lastMove.bestUci.isNullOrBlank() && lastMove.bestUci.length >= 4) {
            parseSquare(lastMove.bestUci.substring(2, 4))
        } else -1
    }

    val lightColor = if (boardTheme == BoardTheme.WALNUT) WalnutLightSquare else EmeraldLightSquare
    val darkColor = if (boardTheme == BoardTheme.WALNUT) WalnutDarkSquare else EmeraldDarkSquare

    BoxWithConstraints(
        modifier = modifier
            .aspectRatio(1f)
            .shadow(8.dp, RoundedCornerShape(10.dp), ambientColor = Color.Black.copy(alpha = 0.25f))
            .clip(RoundedCornerShape(10.dp))
            .border(1.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
            .testTag("chess_board")
    ) {
        val squareSize = maxWidth / 8f

        Column(modifier = Modifier.fillMaxSize()) {
            for (visualRow in 0..7) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    for (visualCol in 0..7) {
                        val boardIdx = if (flipped) {
                            63 - (visualRow * 8 + visualCol)
                        } else {
                            visualRow * 8 + visualCol
                        }
                        val boardRow = boardIdx / 8
                        val boardCol = boardIdx % 8
                        val isDark = (boardRow + boardCol) % 2 == 1
                        val piece = board.pieceAt(boardIdx)
                        val sqName = squareName(boardIdx)

                        val isLast = lastMove != null && (lastMove.move.from == boardIdx || lastMove.move.to == boardIdx)
                        val isSelected = selectedSquare == boardIdx
                        val isLegalTarget = boardIdx in legalTargets
                        val isBestSquare = boardIdx == bestFrom || boardIdx == bestTo
                        val isCheckKing = boardIdx == inCheckSquare

                        val cd = if (piece != null) {
                            stringResource(R.string.cd_piece, piece.contentDescriptionName, sqName)
                        } else {
                            stringResource(R.string.cd_empty_square, sqName)
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(if (isDark) darkColor else lightColor)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = ripple(bounded = true)
                                ) { onSquareTap(boardIdx) }
                                .semantics { contentDescription = cd }
                                .testTag("square_$sqName")
                        ) {
                            // Subtle procedural wood-grain streaks for Walnut board theme
                            if (boardTheme == BoardTheme.WALNUT) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val w = size.width
                                    val h = size.height
                                    val seed = (boardRow * 13 + boardCol * 7) % 5
                                    for (g in 0..5) {
                                        val x = w * ((g + 0.3f + seed * 0.1f) / 6f)
                                        drawLine(
                                            color = if (g % 2 == 0) WalnutGrainDark else WalnutGrainLight,
                                            start = Offset(x, 0f),
                                            end = Offset(x + (g % 3 - 1) * 3f, h),
                                            strokeWidth = if (g % 2 == 0) 1.6f else 2.2f
                                        )
                                    }
                                }
                            }

                            if (isLast) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(HighlightLastMove)
                                )
                            }

                            if (isCheckKing) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.radialGradient(
                                                colors = listOf(CheckGlow, Color.Transparent)
                                            )
                                        )
                                )
                            }

                            if (isBestSquare) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .border(3.dp, HighlightBestMove)
                                )
                            }

                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .border(3.5.dp, HighlightSelected)
                                )
                            }

                            // Rank & file edge coordinates
                            if (visualCol == 0) {
                                Text(
                                    text = (8 - boardRow).toString(),
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = (if (isDark) lightColor else darkColor).copy(alpha = 0.88f),
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(start = 2.dp, top = 1.dp)
                                )
                            }
                            if (visualRow == 7) {
                                Text(
                                    text = ChessSquares.FILES[boardCol].toString(),
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = (if (isDark) lightColor else darkColor).copy(alpha = 0.88f),
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(end = 2.dp, bottom = 1.dp)
                                )
                            }

                            // Chess piece vector drawable
                            if (piece != null) {
                                Image(
                                    painter = painterResource(id = piece.drawableRes),
                                    contentDescription = null,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize(0.92f)
                                        .align(Alignment.Center)
                                )
                            }

                            // Legal move target indicators
                            if (isLegalTarget) {
                                if (piece != null) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize(0.90f)
                                            .align(Alignment.Center)
                                            .border(
                                                width = 3.5.dp,
                                                color = if (isDark) LegalMoveDotDark else LegalMoveDotLight,
                                                shape = CircleShape
                                            )
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(squareSize * 0.28f)
                                            .align(Alignment.Center)
                                            .clip(CircleShape)
                                            .background(if (isDark) LegalMoveDotDark else LegalMoveDotLight)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Best-move translucent arrow overlay
        if (bestFrom in 0..63 && bestTo in 0..63 && bestFrom != bestTo) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(2f)
            ) {
                val cell = size.width / 8f
                fun centerOf(sq: Int): Offset {
                    val vIdx = if (flipped) 63 - sq else sq
                    val r = vIdx / 8
                    val c = vIdx % 8
                    return Offset((c + 0.5f) * cell, (r + 0.5f) * cell)
                }

                val start = centerOf(bestFrom)
                val end = centerOf(bestTo)
                val angle = atan2(end.y - start.y, end.x - start.x)
                val headLen = cell * 0.32f
                val shaftEnd = Offset(
                    end.x - cos(angle) * headLen * 0.65f,
                    end.y - sin(angle) * headLen * 0.65f
                )
                val arrowColor = HighlightBestMove.copy(alpha = 0.78f)
                drawLine(
                    color = arrowColor,
                    start = start,
                    end = shaftEnd,
                    strokeWidth = cell * 0.14f,
                    cap = StrokeCap.Round
                )
                val headPath = Path().apply {
                    moveTo(end.x, end.y)
                    lineTo(
                        end.x - headLen * cos(angle - 0.52f),
                        end.y - headLen * sin(angle - 0.52f)
                    )
                    lineTo(
                        end.x - headLen * cos(angle + 0.52f),
                        end.y - headLen * sin(angle + 0.52f)
                    )
                    close()
                }
                drawPath(headPath, color = arrowColor)
            }
        }

        // Floating verdict badge icon rendered outside square clipping so it pops nicely
        if (lastMove?.verdict != null) {
            val vIdx = if (flipped) 63 - lastMove.move.to else lastMove.move.to
            val vr = vIdx / 8
            val vc = vIdx % 8
            val badgeSize = (squareSize * 0.44f).coerceIn(18.dp, 28.dp)
            val xOff = (squareSize * (vc + 1)) - badgeSize * 0.85f
            val yOff = (squareSize * vr) - badgeSize * 0.12f

            Image(
                painter = painterResource(id = lastMove.verdict.iconRes),
                contentDescription = stringResource(lastMove.verdict.labelRes),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .zIndex(3f)
                    .offset(
                        x = xOff.coerceIn(2.dp, maxWidth - badgeSize - 1.dp),
                        y = yOff.coerceIn(1.dp, maxHeight - badgeSize - 1.dp)
                    )
                    .size(badgeSize)
                    .shadow(4.dp, CircleShape)
            )
        }
    }
}
