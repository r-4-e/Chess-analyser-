package com.example.chess

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class PanelTab {
    MOVES, SUMMARY, PGN
}

data class PendingPromotion(
    val from: Int,
    val to: Int,
    val color: PieceColor
)

data class AnalyzerUiState(
    val startFen: String = ChessSquares.START_FEN,
    val history: List<MoveRecord> = emptyList(),
    val currentPly: Int = 0,
    val selectedSquare: Int? = null,
    val legalTargets: Set<Int> = emptySet(),
    val flipped: Boolean = false,
    val isDarkTheme: Boolean = true,
    val boardTheme: BoardTheme = BoardTheme.WALNUT,
    val activeTab: PanelTab = PanelTab.SUMMARY,
    val pgnText: String = "",
    val pgnError: String? = null,
    val isAnalyzing: Boolean = false,
    val analyzedCount: Int = 0,
    val isAutoPlaying: Boolean = false,
    val showLegendSheet: Boolean = false,
    val pendingPromotion: PendingPromotion? = null,
    val gameTitle: String? = null
) {
    val currentFen: String
        get() = if (currentPly == 0) startFen else history.getOrNull(currentPly - 1)?.fenAfter ?: startFen

    val currentMoveRecord: MoveRecord?
        get() = if (currentPly > 0) history.getOrNull(currentPly - 1) else null

    val currentEvalWhiteCp: Int
        get() = currentMoveRecord?.evalWhiteCp ?: 0

    val whiteMovesAnalyzed: List<MoveRecord>
        get() {
            val startsBlack = startFen.split(' ').getOrNull(1) == "b"
            return history.filterIndexed { i, m ->
                val isWhite = if (startsBlack) i % 2 == 1 else i % 2 == 0
                isWhite && m.verdict != null
            }
        }

    val blackMovesAnalyzed: List<MoveRecord>
        get() {
            val startsBlack = startFen.split(' ').getOrNull(1) == "b"
            return history.filterIndexed { i, m ->
                val isBlack = if (startsBlack) i % 2 == 0 else i % 2 == 1
                isBlack && m.verdict != null
            }
        }

    val whiteAccuracy: Double
        get() = ChessEngine.estimateAccuracy(whiteMovesAnalyzed)

    val blackAccuracy: Double
        get() = ChessEngine.estimateAccuracy(blackMovesAnalyzed)

    fun verdictCount(verdict: Verdict, isWhite: Boolean): Int {
        val list = if (isWhite) whiteMovesAnalyzed else blackMovesAnalyzed
        return list.count { it.verdict == verdict }
    }
}

class MoveVerdictViewModel : ViewModel() {
    private val engine = ChessEngine(searchDepth = 2)
    private var analysisJob: Job? = null
    private var autoPlayJob: Job? = null

    private val _uiState = MutableStateFlow(AnalyzerUiState())
    val uiState: StateFlow<AnalyzerUiState> = _uiState.asStateFlow()

    init {
        // Load the Opera Game on first launch so users immediately see all verdict icons,
        // the eval bar, best-move highlight, and accuracy summary working live.
        val opera = ChessSquares.SAMPLE_GAMES.first()
        loadPgn(opera.pgn, title = "Opera Game (1858)", jumpToPly = 10, switchToTab = PanelTab.MOVES)
    }

    fun selectTab(tab: PanelTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun toggleDarkTheme() {
        _uiState.update { it.copy(isDarkTheme = !it.isDarkTheme) }
    }

    fun toggleBoardTheme() {
        _uiState.update {
            it.copy(
                boardTheme = if (it.boardTheme == BoardTheme.WALNUT) BoardTheme.EMERALD else BoardTheme.WALNUT
            )
        }
    }

    fun flipBoard() {
        _uiState.update { it.copy(flipped = !it.flipped) }
    }

    fun setLegendSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showLegendSheet = visible) }
    }

    fun updatePgnText(text: String) {
        _uiState.update { it.copy(pgnText = text, pgnError = null) }
    }

    fun goToPly(ply: Int) {
        stopAutoPlay()
        _uiState.update { state ->
            val clamped = ply.coerceIn(0, state.history.size)
            state.copy(
                currentPly = clamped,
                selectedSquare = null,
                legalTargets = emptySet(),
                pendingPromotion = null
            )
        }
    }

    fun goFirst() = goToPly(0)
    fun goPrev() = goToPly(_uiState.value.currentPly - 1)
    fun goNext() = goToPly(_uiState.value.currentPly + 1)
    fun goLast() = goToPly(_uiState.value.history.size)

    fun toggleAutoPlay() {
        if (_uiState.value.isAutoPlaying) {
            stopAutoPlay()
            return
        }
        val state = _uiState.value
        if (state.history.isEmpty()) return

        if (state.currentPly >= state.history.size) {
            _uiState.update { it.copy(currentPly = 0, selectedSquare = null, legalTargets = emptySet()) }
        }
        _uiState.update { it.copy(isAutoPlaying = true) }

        autoPlayJob = viewModelScope.launch {
            while (_uiState.value.isAutoPlaying) {
                delay(950L)
                val curr = _uiState.value
                if (curr.currentPly < curr.history.size) {
                    _uiState.update {
                        it.copy(
                            currentPly = it.currentPly + 1,
                            selectedSquare = null,
                            legalTargets = emptySet()
                        )
                    }
                } else {
                    _uiState.update { it.copy(isAutoPlaying = false) }
                    break
                }
            }
        }
    }

    private fun stopAutoPlay() {
        autoPlayJob?.cancel()
        autoPlayJob = null
        _uiState.update { it.copy(isAutoPlaying = false) }
    }

    fun jumpToNextVerdict(verdict: Verdict) {
        val state = _uiState.value
        val indices = state.history.mapIndexedNotNull { idx, rec ->
            if (rec.verdict == verdict) idx + 1 else null
        }
        if (indices.isEmpty()) return
        val next = indices.firstOrNull { it > state.currentPly } ?: indices.first()
        goToPly(next)
    }

    fun onSquareTap(square: Int) {
        stopAutoPlay()
        val state = _uiState.value
        if (state.pendingPromotion != null) return

        val board = ChessBoard(state.currentFen)
        val sel = state.selectedSquare

        if (sel != null) {
            if (sel == square) {
                _uiState.update { it.copy(selectedSquare = null, legalTargets = emptySet()) }
                return
            }
            val candidateMoves = board.generateLegalMoves(sel).filter { it.to == square }
            if (candidateMoves.isNotEmpty()) {
                val promoMoves = candidateMoves.filter { it.promotion != null }
                if (promoMoves.isNotEmpty()) {
                    _uiState.update {
                        it.copy(
                            pendingPromotion = PendingPromotion(
                                from = sel,
                                to = square,
                                color = board.sideToMove
                            )
                        )
                    }
                    return
                }
                applyMove(candidateMoves.first())
                return
            }
        }

        val piece = board.pieceAt(square)
        if (piece != null && piece.color == board.sideToMove) {
            val targets = board.generateLegalMoves(square).map { it.to }.toSet()
            _uiState.update { it.copy(selectedSquare = square, legalTargets = targets) }
        } else {
            _uiState.update { it.copy(selectedSquare = null, legalTargets = emptySet()) }
        }
    }

    fun confirmPromotion(pieceType: PieceType) {
        val promo = _uiState.value.pendingPromotion ?: return
        val board = ChessBoard(_uiState.value.currentFen)
        val move = board.generateLegalMoves(promo.from).firstOrNull {
            it.to == promo.to && it.promotion == pieceType
        }
        _uiState.update { it.copy(pendingPromotion = null) }
        if (move != null) {
            applyMove(move)
        }
    }

    fun cancelPromotion() {
        _uiState.update { it.copy(pendingPromotion = null, selectedSquare = null, legalTargets = emptySet()) }
    }

    private fun applyMove(move: ChessMove) {
        val state = _uiState.value
        val board = ChessBoard(state.currentFen)
        val san = board.toSan(move)
        board.makeMoveUnchecked(move)

        val newRecord = MoveRecord(
            move = move,
            san = san,
            fenAfter = board.toFen()
        )
        val newHistory = state.history.take(state.currentPly) + newRecord
        val newPgn = PgnParser.exportPgn(state.startFen, newHistory)

        _uiState.update {
            it.copy(
                history = newHistory,
                currentPly = newHistory.size,
                selectedSquare = null,
                legalTargets = emptySet(),
                pgnText = newPgn,
                pgnError = null,
                gameTitle = null
            )
        }
        startAnalysis()
    }

    fun loadPgn(
        rawText: String,
        title: String? = null,
        jumpToPly: Int = 0,
        switchToTab: PanelTab? = null
    ) {
        stopAutoPlay()
        val parsed = PgnParser.parse(rawText)
        if (parsed == null) {
            _uiState.update {
                it.copy(pgnError = "invalid_pgn")
            }
            return
        }
        analysisJob?.cancel()
        val derivedTitle = title ?: buildTitleFromHeaders(parsed.headers)

        _uiState.update {
            it.copy(
                startFen = parsed.startFen,
                history = parsed.moves,
                currentPly = jumpToPly.coerceIn(0, parsed.moves.size),
                selectedSquare = null,
                legalTargets = emptySet(),
                pgnText = rawText.trim(),
                pgnError = null,
                isAnalyzing = true,
                analyzedCount = 0,
                activeTab = switchToTab ?: PanelTab.MOVES,
                gameTitle = derivedTitle,
                pendingPromotion = null
            )
        }
        startAnalysis()
    }

    fun loadSample(sample: SampleGame, title: String) {
        loadPgn(sample.pgn, title = title, jumpToPly = 0, switchToTab = PanelTab.MOVES)
    }

    fun resetBoard() {
        stopAutoPlay()
        analysisJob?.cancel()
        _uiState.update {
            it.copy(
                startFen = ChessSquares.START_FEN,
                history = emptyList(),
                currentPly = 0,
                selectedSquare = null,
                legalTargets = emptySet(),
                pgnText = "",
                pgnError = null,
                isAnalyzing = false,
                analyzedCount = 0,
                gameTitle = null,
                pendingPromotion = null
            )
        }
    }

    fun exportCurrentPgn(): String {
        val s = _uiState.value
        return if (s.history.isEmpty()) "" else PgnParser.exportPgn(s.startFen, s.history)
    }

    private fun startAnalysis() {
        analysisJob?.cancel()
        val startFen = _uiState.value.startFen
        val snapshot = _uiState.value.history.toList()
        if (snapshot.isEmpty()) {
            _uiState.update { it.copy(isAnalyzing = false, analyzedCount = 0) }
            return
        }

        _uiState.update { it.copy(isAnalyzing = true, analyzedCount = snapshot.count { r -> r.verdict != null }) }

        analysisJob = viewModelScope.launch {
            val updated = snapshot.toMutableList()
            for (i in updated.indices) {
                val rec = updated[i]
                if (rec.verdict != null) {
                    continue
                }
                val fenBefore = if (i == 0) startFen else updated[i - 1].fenAfter
                val classified = withContext(Dispatchers.Default) {
                    val before = engine.evaluate(fenBefore)
                    val after = engine.evaluate(rec.fenAfter)
                    engine.classifyMove(
                        startFen = startFen,
                        historyBefore = updated.subList(0, i),
                        record = rec,
                        before = before,
                        after = after,
                        index = i
                    )
                }
                updated[i] = classified
                val listCopy = updated.toList()
                _uiState.update { state ->
                    if (state.history.size == listCopy.size && state.startFen == startFen) {
                        state.copy(
                            history = listCopy,
                            analyzedCount = i + 1,
                            isAnalyzing = i + 1 < listCopy.size
                        )
                    } else {
                        state
                    }
                }
            }
            _uiState.update { it.copy(isAnalyzing = false) }
        }
    }

    private fun buildTitleFromHeaders(headers: Map<String, String>): String? {
        val white = headers["White"]?.takeIf { it.isNotBlank() && it != "?" }
        val black = headers["Black"]?.takeIf { it.isNotBlank() && it != "?" }
        return when {
            white != null && black != null -> "$white vs $black"
            else -> headers["Event"]?.takeIf { it.isNotBlank() && it != "?" }
        }
    }
}
