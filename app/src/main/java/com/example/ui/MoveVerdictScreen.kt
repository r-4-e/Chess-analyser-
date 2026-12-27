package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.chess.AnalyzerUiState
import com.example.chess.BoardTheme
import com.example.chess.ChessSquares
import com.example.chess.MoveVerdictViewModel
import com.example.chess.PanelTab
import com.example.chess.Verdict
import kotlinx.coroutines.launch

@Composable
fun MoveVerdictScreen(
    state: AnalyzerUiState,
    viewModel: MoveVerdictViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val operaTitle = stringResource(R.string.label_sample_opera)
    val copiedPgnMsg = stringResource(R.string.status_copied_pgn)
    val copiedFenMsg = stringResource(R.string.status_copied_fen)

    fun copyToClipboard(label: String, text: String, confirmation: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        scope.launch {
            snackbarHostState.showSnackbar(confirmation)
        }
    }

    fun pasteFromClipboard() {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        val clip = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
        if (!clip.isNullOrBlank()) {
            viewModel.updatePgnText(clip)
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            MoveVerdictTopBar(
                isDarkTheme = state.isDarkTheme,
                boardTheme = state.boardTheme,
                onToggleBoardTheme = viewModel::toggleBoardTheme,
                onToggleDarkTheme = viewModel::toggleDarkTheme,
                onOpenLegend = { viewModel.setLegendSheetVisible(true) }
            )
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
        ) {
            val isExpanded = maxWidth >= 720.dp

            val boardColumn: @Composable (Modifier) -> Unit = { colMod ->
                Column(
                    modifier = colMod,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 520.dp)
                            .height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        EvaluationBar(
                            evalWhiteCp = state.currentEvalWhiteCp,
                            flipped = state.flipped,
                            modifier = Modifier.fillMaxHeight()
                        )
                        ChessBoardView(
                            fen = state.currentFen,
                            lastMove = state.currentMoveRecord,
                            selectedSquare = state.selectedSquare,
                            legalTargets = state.legalTargets,
                            flipped = state.flipped,
                            boardTheme = state.boardTheme,
                            onSquareTap = viewModel::onSquareTap,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    BoardControlsRow(
                        canGoBack = state.currentPly > 0,
                        canGoForward = state.currentPly < state.history.size,
                        hasMoves = state.history.isNotEmpty(),
                        isAutoPlaying = state.isAutoPlaying,
                        onFirst = viewModel::goFirst,
                        onPrev = viewModel::goPrev,
                        onTogglePlay = viewModel::toggleAutoPlay,
                        onNext = viewModel::goNext,
                        onLast = viewModel::goLast,
                        onFlip = viewModel::flipBoard,
                        modifier = Modifier.widthIn(max = 520.dp)
                    )

                    VerdictBannerCard(
                        state = state,
                        modifier = Modifier.widthIn(max = 520.dp)
                    )
                }
            }

            val panelCard: @Composable (Modifier) -> Unit = { cardMod ->
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = cardMod
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        val tabs = PanelTab.entries
                        TabRow(
                            selectedTabIndex = tabs.indexOf(state.activeTab),
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.primary
                        ) {
                            tabs.forEach { tab ->
                                val labelRes = when (tab) {
                                    PanelTab.MOVES -> R.string.tab_moves
                                    PanelTab.SUMMARY -> R.string.tab_summary
                                    PanelTab.PGN -> R.string.tab_pgn
                                }
                                Tab(
                                    selected = state.activeTab == tab,
                                    onClick = { viewModel.selectTab(tab) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("tab_${tab.name.lowercase()}"),
                                    text = {
                                        Text(
                                            text = stringResource(labelRes),
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                    }
                                )
                            }
                        }

                        AnimatedContent(
                            targetState = state.activeTab,
                            transitionSpec = { fadeIn(tween(140)) togetherWith fadeOut(tween(100)) },
                            label = "panel_tab_switch"
                        ) { tab ->
                            when (tab) {
                                PanelTab.MOVES -> MovesTabContent(
                                    history = state.history,
                                    currentPly = state.currentPly,
                                    startFen = state.startFen,
                                    isAnalyzing = state.isAnalyzing,
                                    analyzedCount = state.analyzedCount,
                                    onMoveClick = viewModel::goToPly,
                                    onTryOpera = {
                                        viewModel.loadSample(ChessSquares.SAMPLE_GAMES.first(), operaTitle)
                                    }
                                )

                                PanelTab.SUMMARY -> SummaryTabContent(
                                    state = state,
                                    onJumpToVerdict = { verdict ->
                                        viewModel.jumpToNextVerdict(verdict)
                                    }
                                )

                                PanelTab.PGN -> PgnTabContent(
                                    pgnText = state.pgnText,
                                    pgnError = state.pgnError,
                                    hasMoves = state.history.isNotEmpty(),
                                    onPgnChange = viewModel::updatePgnText,
                                    onAnalyze = { viewModel.loadPgn(state.pgnText) },
                                    onReset = viewModel::resetBoard,
                                    onPaste = ::pasteFromClipboard,
                                    onCopyPgn = {
                                        copyToClipboard("PGN", viewModel.exportCurrentPgn(), copiedPgnMsg)
                                    },
                                    onCopyFen = {
                                        copyToClipboard("FEN", state.currentFen, copiedFenMsg)
                                    },
                                    onLoadSample = { sample, title ->
                                        viewModel.loadSample(sample, title)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            if (isExpanded) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                        .navigationBarsPadding(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    boardColumn(
                        Modifier
                            .weight(1.05f)
                            .verticalScroll(rememberScrollState())
                    )
                    panelCard(
                        Modifier
                            .weight(0.95f)
                            .verticalScroll(rememberScrollState())
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .navigationBarsPadding(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    boardColumn(Modifier.fillMaxWidth())
                    panelCard(
                        Modifier
                            .fillMaxWidth()
                            .widthIn(max = 520.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }

    if (state.showLegendSheet) {
        VerdictLegendDialog(onDismiss = { viewModel.setLegendSheetVisible(false) })
    }

    state.pendingPromotion?.let { promo ->
        PromotionDialog(
            color = promo.color,
            onSelect = viewModel::confirmPromotion,
            onDismiss = viewModel::cancelPromotion
        )
    }
}

@Composable
private fun MoveVerdictTopBar(
    isDarkTheme: Boolean,
    boardTheme: BoardTheme,
    onToggleBoardTheme: () -> Unit,
    onToggleDarkTheme: () -> Unit,
    onOpenLegend: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.background,
        tonalElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(id = Verdict.BRILLIANT.iconRes),
                contentDescription = null,
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            IconButton(
                onClick = onOpenLegend,
                modifier = Modifier.testTag("btn_legend")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = stringResource(R.string.action_verdict_legend),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onToggleBoardTheme,
                modifier = Modifier.testTag("btn_board_theme")
            ) {
                Icon(
                    imageVector = Icons.Rounded.GridOn,
                    contentDescription = stringResource(R.string.action_board_style),
                    tint = if (boardTheme == BoardTheme.WALNUT) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                )
            }
            IconButton(
                onClick = onToggleDarkTheme,
                modifier = Modifier.testTag("btn_dark_mode")
            ) {
                Icon(
                    imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                    contentDescription = stringResource(R.string.action_toggle_theme),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
