package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.LastPage
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.FirstPage
import androidx.compose.material.icons.rounded.FlipCameraAndroid
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.chess.AnalyzerUiState
import com.example.chess.ChessBoard
import com.example.chess.ChessSquares
import com.example.chess.MoveRecord
import com.example.chess.Piece
import com.example.chess.PieceColor
import com.example.chess.PieceType
import com.example.chess.SampleGame
import com.example.chess.Verdict
import com.example.chess.formatEval
import com.example.ui.theme.FrauncesFamily
import com.example.ui.theme.HighlightBestMove
import com.example.ui.theme.JetBrainsMonoFamily
import java.util.Locale

@Composable
fun BoardControlsRow(
    canGoBack: Boolean,
    canGoForward: Boolean,
    hasMoves: Boolean,
    isAutoPlaying: Boolean,
    onFirst: () -> Unit,
    onPrev: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onLast: () -> Unit,
    onFlip: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilledTonalIconButton(
            onClick = onFirst,
            enabled = canGoBack,
            modifier = Modifier.testTag("btn_first")
        ) {
            Icon(Icons.Rounded.FirstPage, contentDescription = stringResource(R.string.action_first_move))
        }
        FilledTonalIconButton(
            onClick = onPrev,
            enabled = canGoBack,
            modifier = Modifier.testTag("btn_prev")
        ) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = stringResource(R.string.action_prev_move))
        }
        FilledTonalIconButton(
            onClick = onTogglePlay,
            enabled = hasMoves,
            modifier = Modifier.testTag("btn_autoplay")
        ) {
            Icon(
                imageVector = if (isAutoPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = stringResource(if (isAutoPlaying) R.string.action_pause else R.string.action_auto_play)
            )
        }
        FilledTonalIconButton(
            onClick = onNext,
            enabled = canGoForward,
            modifier = Modifier.testTag("btn_next")
        ) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = stringResource(R.string.action_next_move))
        }
        FilledTonalIconButton(
            onClick = onLast,
            enabled = canGoForward,
            modifier = Modifier.testTag("btn_last")
        ) {
            Icon(Icons.AutoMirrored.Rounded.LastPage, contentDescription = stringResource(R.string.action_last_move))
        }
        FilledTonalIconButton(
            onClick = onFlip,
            modifier = Modifier.testTag("btn_flip")
        ) {
            Icon(Icons.Rounded.FlipCameraAndroid, contentDescription = stringResource(R.string.action_flip_board))
        }
    }
}

@Composable
fun VerdictBannerCard(
    state: AnalyzerUiState,
    modifier: Modifier = Modifier
) {
    val rec = state.currentMoveRecord
    val statusBadgeRes = remember(state.currentFen) {
        val board = ChessBoard(state.currentFen)
        when {
            board.isCheckmate() -> R.string.status_checkmate
            board.isStalemate() -> R.string.status_stalemate
            board.isInsufficientMaterial() -> R.string.status_draw
            board.isInCheck() -> R.string.status_check
            else -> null
        }
    }
    val statusBadge = statusBadgeRes?.let { stringResource(it) }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("verdict_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (state.isAnalyzing && state.history.isNotEmpty()) {
                LinearProgressIndicator(
                    progress = { state.analyzedCount.toFloat() / state.history.size.toFloat() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = MaterialTheme.colorScheme.tertiary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }

            AnimatedContent(
                targetState = rec,
                transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(100)) },
                label = "verdict_banner_content"
            ) { record ->
                if (record == null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.gameTitle ?: stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.prompt_initial),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    val verdict = record.verdict
                    val evalCp = record.evalWhiteCp ?: 0
                    val showBest = verdict != null && !verdict.hidesBestMoveHint && !record.bestSan.isNullOrBlank()

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (verdict != null) {
                            Image(
                                painter = painterResource(id = verdict.iconRes),
                                contentDescription = stringResource(verdict.labelRes),
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(44.dp)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("…", style = MaterialTheme.typography.titleMedium)
                            }
                        }

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = record.san,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (verdict != null) {
                                    Surface(
                                        shape = RoundedCornerShape(99.dp),
                                        color = verdict.accentColor.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = stringResource(verdict.labelRes),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = verdict.accentColor,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                if (statusBadge != null) {
                                    Surface(
                                        shape = RoundedCornerShape(99.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer
                                    ) {
                                        Text(
                                            text = statusBadge,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = when {
                                    showBest -> "Best was ${record.bestSan} (highlighted in blue)"
                                    verdict != null -> stringResource(verdict.descRes)
                                    else -> stringResource(R.string.status_starting_analysis)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (showBest) HighlightBestMove else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (record.evalWhiteCp != null) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (evalCp >= 0) Color(0xFFEDF2ED) else Color(0xFF202623),
                                modifier = Modifier.border(
                                    1.dp,
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                                    RoundedCornerShape(8.dp)
                                )
                            ) {
                                Text(
                                    text = formatEval(evalCp),
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = if (evalCp >= 0) Color(0xFF17251F) else Color(0xFFF3F6F4),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MovesTabContent(
    history: List<MoveRecord>,
    currentPly: Int,
    startFen: String,
    isAnalyzing: Boolean,
    analyzedCount: Int,
    onMoveClick: (Int) -> Unit,
    onTryOpera: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (history.isEmpty()) {
        EmptyMovesPlaceholder(onTryOpera = onTryOpera, modifier = modifier)
        return
    }

    val startsBlack = startFen.split(' ').getOrNull(1) == "b"
    val startMoveNum = startFen.split(' ').getOrNull(5)?.toIntOrNull() ?: 1
    val pairs = buildMovePairs(history, startsBlack, startMoveNum)
    val listState = rememberLazyListState()

    LaunchedEffect(currentPly) {
        if (currentPly > 0) {
            val rowIndex = pairs.indexOfFirst { it.whitePly == currentPly || it.blackPly == currentPly }
            if (rowIndex >= 0) {
                listState.animateScrollToItem(rowIndex)
            }
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        if (isAnalyzing) {
            Text(
                text = stringResource(R.string.status_analyzed_progress, analyzedCount, history.size),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        } else if (history.any { it.verdict != null }) {
            Text(
                text = stringResource(R.string.status_analysis_complete, history.size),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }

        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 360.dp)
                .testTag("moves_list")
        ) {
            itemsIndexed(pairs) { _, pair ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 1.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${pair.moveNumber}.",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .width(34.dp)
                            .padding(start = 6.dp)
                    )
                    MoveChipCell(
                        record = pair.white,
                        isSelected = currentPly == pair.whitePly,
                        onClick = { pair.whitePly?.let(onMoveClick) },
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    MoveChipCell(
                        record = pair.black,
                        isSelected = currentPly == pair.blackPly,
                        onClick = { pair.blackPly?.let(onMoveClick) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

private data class MovePair(
    val moveNumber: Int,
    val white: MoveRecord?,
    val whitePly: Int?,
    val black: MoveRecord?,
    val blackPly: Int?
)

private fun buildMovePairs(
    history: List<MoveRecord>,
    startsBlack: Boolean,
    startMoveNum: Int
): List<MovePair> {
    val result = mutableListOf<MovePair>()
    var i = 0
    var moveNum = startMoveNum
    if (startsBlack && history.isNotEmpty()) {
        result.add(MovePair(moveNum, null, null, history[0], 1))
        i = 1
        moveNum++
    }
    while (i < history.size) {
        val w = history[i]
        val wPly = i + 1
        val b = history.getOrNull(i + 1)
        val bPly = if (b != null) i + 2 else null
        result.add(MovePair(moveNum, w, wPly, b, bPly))
        i += 2
        moveNum++
    }
    return result
}

@Composable
private fun MoveChipCell(
    record: MoveRecord?,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (record == null) {
        Box(modifier = modifier.heightIn(min = 48.dp))
        return
    }
    val bg = when {
        isSelected -> MaterialTheme.colorScheme.primaryContainer
        else -> Color.Transparent
    }
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("move_${record.san}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (record.verdict != null) {
            Image(
                painter = painterResource(id = record.verdict.iconRes),
                contentDescription = stringResource(record.verdict.labelRes),
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(22.dp)
            )
        } else {
            Spacer(modifier = Modifier.size(22.dp))
        }
        Text(
            text = record.san,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            fontSize = 14.sp,
            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}

@Composable
private fun EmptyMovesPlaceholder(
    onTryOpera: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Image(
            painter = painterResource(id = Verdict.BRILLIANT.iconRes),
            contentDescription = null,
            modifier = Modifier.size(44.dp)
        )
        Text(
            text = stringResource(R.string.label_empty_moves),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = stringResource(R.string.label_empty_moves_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        FilledTonalButton(
            onClick = onTryOpera,
            modifier = Modifier.testTag("btn_empty_try_sample")
        ) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.action_try_sample))
        }
    }
}

@Composable
fun SummaryTabContent(
    state: AnalyzerUiState,
    onJumpToVerdict: (Verdict) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("summary_table"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Accuracy hero gauges
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AccuracyGaugeCard(
                label = stringResource(R.string.label_white),
                accuracy = state.whiteAccuracy,
                isWhite = true,
                modifier = Modifier.weight(1f)
            )
            AccuracyGaugeCard(
                label = stringResource(R.string.label_black),
                accuracy = state.blackAccuracy,
                isWhite = false,
                modifier = Modifier.weight(1f)
            )
        }

        Text(
            text = stringResource(R.string.label_legend_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        // All 10 verdict icons breakdown table
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.label_white),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(44.dp)
                    )
                    Text(
                        text = stringResource(R.string.action_verdict_legend),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 8.dp)
                    )
                    Text(
                        text = stringResource(R.string.label_black),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(44.dp)
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Verdict.entries.forEachIndexed { idx, verdict ->
                    val wCount = state.verdictCount(verdict, isWhite = true)
                    val bCount = state.verdictCount(verdict, isWhite = false)
                    val hasAny = (wCount + bCount) > 0

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable(enabled = hasAny) { onJumpToVerdict(verdict) }
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                            .testTag("summary_row_${verdict.name.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = wCount.toString(),
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = if (wCount > 0) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 14.sp,
                            color = if (wCount > 0) verdict.accentColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(44.dp)
                        )
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Image(
                                painter = painterResource(id = verdict.iconRes),
                                contentDescription = stringResource(verdict.labelRes),
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(26.dp)
                            )
                            Text(
                                text = stringResource(verdict.labelRes),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (hasAny) FontWeight.SemiBold else FontWeight.Normal,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = bCount.toString(),
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = if (bCount > 0) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 14.sp,
                            color = if (bCount > 0) verdict.accentColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(44.dp)
                        )
                    }
                    if (idx < Verdict.entries.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                }
            }
        }
    }
}

@Composable
private fun AccuracyGaugeCard(
    label: String,
    accuracy: Double,
    isWhite: Boolean,
    modifier: Modifier = Modifier
) {
    val animProgress by animateFloatAsState(
        targetValue = (accuracy / 100.0).toFloat().coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 500),
        label = "accuracy_arc"
    )
    val ringColor = if (isWhite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
    val trackColor = MaterialTheme.colorScheme.outlineVariant

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier.size(48.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(48.dp)) {
                    drawArc(
                        color = trackColor,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = ringColor,
                        startAngle = -90f,
                        sweepAngle = 360f * animProgress,
                        useCenter = false,
                        style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                Text(
                    text = String.format(Locale.US, "%.0f", accuracy),
                    fontFamily = FrauncesFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = String.format(Locale.US, "%.1f%%", accuracy),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun PgnTabContent(
    pgnText: String,
    pgnError: String?,
    hasMoves: Boolean,
    onPgnChange: (String) -> Unit,
    onAnalyze: () -> Unit,
    onReset: () -> Unit,
    onPaste: () -> Unit,
    onCopyPgn: () -> Unit,
    onCopyFen: () -> Unit,
    onLoadSample: (SampleGame, String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedTextField(
            value = pgnText,
            onValueChange = onPgnChange,
            placeholder = {
                Text(
                    text = stringResource(R.string.pgn_placeholder),
                    style = MaterialTheme.typography.bodySmall
                )
            },
            isError = pgnError != null,
            supportingText = if (pgnError != null) {
                { Text(stringResource(R.string.pgn_error_invalid)) }
            } else null,
            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
            minLines = 3,
            maxLines = 5,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("pgn_input")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onAnalyze,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("btn_load_pgn")
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.action_analyze_game))
            }
            OutlinedButton(
                onClick = onReset,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_reset_board")
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.action_new_board))
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledTonalButton(
                onClick = onPaste,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("btn_paste_pgn"),
                colors = ButtonDefaults.filledTonalButtonColors()
            ) {
                Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.action_paste), maxLines = 1)
            }
            FilledTonalButton(
                onClick = onCopyPgn,
                enabled = hasMoves,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("btn_copy_pgn")
            ) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.action_copy_pgn), maxLines = 1)
            }
            FilledTonalButton(
                onClick = onCopyFen,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("btn_copy_fen")
            ) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.action_copy_fen), maxLines = 1)
            }
        }

        Text(
            text = stringResource(R.string.label_samples_header),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = 4.dp)
        )

        ChessSquares.SAMPLE_GAMES.forEach { sample ->
            val title = stringResource(sample.titleRes)
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clickable { onLoadSample(sample, title) }
                    .testTag("sample_${sample.titleRes}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Image(
                        painter = painterResource(id = Verdict.BRILLIANT.iconRes),
                        contentDescription = null,
                        modifier = Modifier.size(28.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = sample.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun VerdictLegendDialog(
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.label_legend_title),
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
            ) {
                itemsIndexed(Verdict.entries) { _, verdict ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Image(
                            painter = painterResource(id = verdict.iconRes),
                            contentDescription = stringResource(verdict.labelRes),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(38.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(verdict.labelRes),
                                style = MaterialTheme.typography.titleSmall,
                                color = verdict.accentColor
                            )
                            Text(
                                text = stringResource(verdict.descRes),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        }
    )
}

@Composable
fun PromotionDialog(
    color: PieceColor,
    onSelect: (PieceType) -> Unit,
    onDismiss: () -> Unit
) {
    val options = listOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.label_promotion_title)) },
        text = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                options.forEach { type ->
                    val piece = Piece(color, type)
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .size(56.dp)
                            .clickable { onSelect(type) }
                            .testTag("promo_${type.name.lowercase()}")
                    ) {
                        Image(
                            painter = painterResource(id = piece.drawableRes),
                            contentDescription = piece.contentDescriptionName,
                            modifier = Modifier.padding(6.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        }
    )
}
