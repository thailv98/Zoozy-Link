package com.zoozy.link.feature.gameplay

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zoozy.link.core.audio.Sfx
import com.zoozy.link.core.common.TimeProvider
import com.zoozy.link.core.preferences.SettingsStore
import com.zoozy.link.data.CollectionRepository
import com.zoozy.link.data.EntitlementRepository
import com.zoozy.link.data.GameRewardSummary
import com.zoozy.link.data.ProgressRepository
import com.zoozy.link.data.SessionRepository
import com.zoozy.link.data.WalletRepository
import com.zoozy.link.game.engine.economy.Economy
import com.zoozy.link.game.engine.economy.Wallet
import com.zoozy.link.game.engine.level.LevelCatalog
import com.zoozy.link.game.engine.level.LevelConfig
import com.zoozy.link.game.engine.level.ModeBoards
import com.zoozy.link.game.engine.matching.GravityRules
import com.zoozy.link.game.engine.matching.MoveFinder
import com.zoozy.link.game.engine.model.Board
import com.zoozy.link.game.engine.model.Pos
import com.zoozy.link.game.engine.progress.GameResult
import com.zoozy.link.game.engine.session.GameMode
import com.zoozy.link.game.engine.session.GameStatus
import com.zoozy.link.game.engine.session.PuzzleGame
import com.zoozy.link.game.engine.session.SelectionResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import kotlin.random.Random

/** A tile currently on the board. [id] is stable while the tile slides, so the UI can animate it. */
@Immutable
data class TileUi(val id: Int, val pos: Pos, val type: Int)

/** Short-lived visual effects. Each has a unique [key] so repeated effects restart their animation. */
@Immutable
data class PathEffect(val key: Long, val points: List<Pos>)

@Immutable
data class VanishEffect(val key: Long, val tiles: List<TileUi>)

@Immutable
data class ShakeEffect(val key: Long, val positions: List<Pos>)

@Immutable
data class ComboEffect(val key: Long, val combo: Int, val points: Int)

enum class TutorialStep { SELECT_FIRST, SELECT_SECOND, TOOLS }

enum class BuyItem { HINT, SHUFFLE }

/** Outcome dialog state once a game has ended. */
@Immutable
data class GameOutcome(
    val won: Boolean,
    val score: Int,
    val stars: Int,
    val elapsedMs: Long,
    val stage: Int,
    val pairs: Int,
    val maxCombo: Int,
    val summary: GameRewardSummary?,
    val canContinue: Boolean,
)

@Immutable
data class GameUiState(
    val loading: Boolean = true,
    val mode: GameMode = GameMode.CLASSIC,
    val level: LevelConfig? = null,
    val rows: Int = 0,
    val cols: Int = 0,
    val tiles: List<TileUi> = emptyList(),
    val totalTiles: Int = 0,
    val animals: List<String> = emptyList(),
    val themeId: String = "meadow",
    val selected: Pos? = null,
    val hint: List<Pos> = emptyList(),
    val score: Int = 0,
    val combo: Int = 0,
    val remainingMs: Long? = null,
    val timeLimitMs: Long? = null,
    val elapsedMs: Long = 0,
    val stage: Int = 0,
    val status: GameStatus = GameStatus.PLAYING,
    val wallet: Wallet = Wallet.STARTING,
    val canUndo: Boolean = false,
    val undosRemaining: Int = 0,
    val path: PathEffect? = null,
    val vanish: VanishEffect? = null,
    val shake: ShakeEffect? = null,
    val comboEffect: ComboEffect? = null,
    val shuffledKey: Long = 0,
    val notice: String? = null,
    val tutorial: TutorialStep? = null,
    val buyItem: BuyItem? = null,
    val outcome: GameOutcome? = null,
    val showPathHints: Boolean = true,
    val vibration: Boolean = true,
    val soundEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val premium: Boolean = false,
    val hapticKey: Long = 0,
) {
    val progress: Float get() = if (totalTiles == 0) 0f else 1f - tiles.size.toFloat() / totalTiles
    val freeShuffles: Boolean get() = mode.freeShuffles
}

/** Interface the view model uses to play sounds; keeps it testable without Android audio. */
fun interface GameSounds {
    fun play(sfx: Sfx, rate: Float)
}

class GameViewModel(
    private val mode: GameMode,
    private val levelNumber: Int,
    private val resume: Boolean,
    private val relaxSize: ModeBoards.RelaxSize,
    private val sessions: SessionRepository,
    private val progress: ProgressRepository,
    private val wallet: WalletRepository,
    private val collection: CollectionRepository,
    private val entitlements: EntitlementRepository,
    private val settings: SettingsStore,
    private val time: TimeProvider,
    private val sounds: GameSounds,
    /** Outlives the view model so the final save still completes when the screen closes. */
    private val persistScope: CoroutineScope,
) : ViewModel() {

    private val _state = MutableStateFlow(GameUiState(mode = mode))
    val state: StateFlow<GameUiState> = _state.asStateFlow()

    private var game: PuzzleGame? = null
    private var ids: Board? = null
    private var nextId = 0
    private var effectKey = 0L
    private var timerJob: Job? = null
    private var recorded = false
    private var continued = false
    private var abandoned = false
    private val mutex = Mutex()

    /** Writes run one at a time, in order, so a later save can never be overtaken by an earlier one. */
    private val writes = Channel<suspend () -> Unit>(Channel.UNLIMITED)

    private fun persist(block: suspend () -> Unit) {
        writes.trySend(block)
    }

    init {
        persistScope.launch {
            for (write in writes) {
                try {
                    write()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // A failed write leaves the previous save in place; the next save retries.
                }
            }
        }
        viewModelScope.launch { load() }
        viewModelScope.launch { wallet.wallet.collect { w -> _state.update { it.copy(wallet = w) } } }
        viewModelScope.launch { entitlements.entitlements.collect { e -> _state.update { it.copy(premium = e.premium) } } }
        viewModelScope.launch {
            settings.settings.collect { s -> _state.update { it.copy(showPathHints = s.showPathHints, vibration = s.vibrationEnabled, soundEnabled = s.soundEnabled, musicEnabled = s.musicEnabled) } }
        }
    }

    private suspend fun load() {
        val restored = if (resume) sessions.load(mode)?.let { runCatching { PuzzleGame.restore(it) }.getOrNull() } else null
        val created = restored ?: PuzzleGame.start(mode, configFor(), if (mode == GameMode.DAILY) time.today().toEpochDay() else null)
        // A daily board saved yesterday is no longer today's challenge.
        val g = if (restored != null && mode == GameMode.DAILY && restored.dateEpochDay != time.today().toEpochDay()) {
            PuzzleGame.start(mode, configFor(), time.today().toEpochDay())
        } else created
        val collectionState = collection.current()
        val userSettings = settings.current()
        game = g
        resetIds(g.board)
        val tutorial = if (mode == GameMode.CLASSIC && g.level.number == 1 && !userSettings.tutorialCompleted && restored == null) TutorialStep.SELECT_FIRST else null
        _state.update {
            it.copy(
                animals = collectionState.tileAnimals.map { a -> a.id },
                themeId = collectionState.selectedThemeId,
                totalTiles = g.level.tileCount,
                tutorial = tutorial,
                // A restored game waits behind the pause dialog so the player is never surprised by a running clock.
                status = g.status,
            )
        }
        if (tutorial != null) showTutorialHint()
        publish { it.copy(loading = false) }
        if (g.status == GameStatus.PLAYING) startTimer()
        if (restored == null) save()
    }

    private fun configFor(): LevelConfig = when (mode) {
        GameMode.CLASSIC -> LevelCatalog.level(levelNumber.coerceIn(1, LevelCatalog.TOTAL_LEVELS))
        GameMode.TIMED -> ModeBoards.timedStage(0, Random.nextLong())
        GameMode.RELAX -> ModeBoards.relax(relaxSize, Random.nextLong())
        GameMode.DAILY -> ModeBoards.daily(LocalDate.ofEpochDay(time.today().toEpochDay()))
    }

    // ---- Board ids -------------------------------------------------------------------------

    private fun resetIds(board: Board) {
        val cells = IntArray(board.rows * board.cols) { Board.EMPTY }
        for (p in board.occupiedPositions()) cells[p.row * board.cols + p.col] = nextId++
        ids = Board(board.rows, board.cols, cells)
    }

    private fun tilesOf(board: Board): List<TileUi> {
        val idBoard = ids ?: return emptyList()
        return board.occupiedPositions().map { p -> TileUi(idBoard[p], p, board[p]) }
    }

    private fun publish(extra: (GameUiState) -> GameUiState = { it }) {
        val g = game ?: return
        _state.update { s ->
            extra(
                s.copy(
                    level = g.level,
                    rows = g.board.rows,
                    cols = g.board.cols,
                    tiles = tilesOf(g.board),
                    selected = g.selected,
                    score = g.score,
                    combo = g.combo,
                    remainingMs = g.remainingMs,
                    timeLimitMs = g.timeLimitMs,
                    elapsedMs = g.elapsedMs,
                    stage = g.stage,
                    status = g.status,
                    canUndo = g.canUndo,
                    undosRemaining = g.undosRemaining,
                ),
            )
        }
    }

    private fun nextKey() = ++effectKey

    // ---- Input -----------------------------------------------------------------------------

    fun onTileTapped(pos: Pos) {
        val g = game ?: return
        if (_state.value.outcome != null || _state.value.buyItem != null) return
        when (val result = g.select(pos)) {
            is SelectionResult.Selected -> {
                sounds.play(Sfx.SELECT, 1f)
                if (_state.value.tutorial == TutorialStep.SELECT_FIRST) _state.update { it.copy(tutorial = TutorialStep.SELECT_SECOND) }
                publish()
            }
            is SelectionResult.Deselected -> {
                sounds.play(Sfx.TAP, 0.9f)
                publish()
            }
            is SelectionResult.Mismatch -> {
                sounds.play(Sfx.MISMATCH, 1f)
                val message = if (result.sameType) "No path with 2 turns or fewer" else null
                publish { it.copy(shake = ShakeEffect(nextKey(), listOf(result.previous, result.selected)), notice = message ?: it.notice) }
            }
            is SelectionResult.Matched -> onMatched(g, result)
            SelectionResult.Ignored -> Unit
        }
    }

    private fun onMatched(g: PuzzleGame, m: SelectionResult.Matched) {
        val previousIds = ids
        val gone = listOf(
            TileUi(previousIds?.get(m.first) ?: -1, m.first, m.type),
            TileUi(previousIds?.get(m.second) ?: -2, m.second, m.type),
        )
        if (m.stageAdvanced || m.autoShuffled) {
            resetIds(g.board)
        } else if (previousIds != null) {
            ids = GravityRules.apply(previousIds.remove(m.first, m.second), g.level.gravity)
        }
        val rate = 1f + (m.combo - 1).coerceAtMost(6) * 0.06f
        sounds.play(if (m.combo >= 3) Sfx.COMBO else Sfx.MATCH, rate)
        val tutorial = when (_state.value.tutorial) {
            TutorialStep.SELECT_FIRST, TutorialStep.SELECT_SECOND -> TutorialStep.TOOLS
            else -> _state.value.tutorial
        }
        val notice = when {
            m.stageAdvanced -> "Stage ${g.stage + 1}! +${ModeBoards.TIMED_STAGE_BONUS_SECONDS}s"
            m.autoShuffled -> "No moves left, so the board was reshuffled for free"
            else -> null
        }
        publish {
            it.copy(
                path = PathEffect(nextKey(), m.path.points),
                vanish = VanishEffect(nextKey(), gone),
                comboEffect = if (m.combo >= 2) ComboEffect(nextKey(), m.combo, m.points) else it.comboEffect,
                hint = emptyList(),
                tutorial = tutorial,
                notice = notice ?: it.notice,
                shuffledKey = if (m.autoShuffled || m.stageAdvanced) nextKey() else it.shuffledKey,
                totalTiles = if (m.stageAdvanced) g.level.tileCount else it.totalTiles,
                hapticKey = nextKey(),
            )
        }
        if (m.won) finish() else save()
    }

    fun useHint() {
        val g = game ?: return
        if (g.status != GameStatus.PLAYING) return
        viewModelScope.launch {
            mutex.withLock {
                if (wallet.current().hints <= 0) {
                    _state.update { it.copy(buyItem = BuyItem.HINT) }
                    g.pause()
                    publish()
                    return@withLock
                }
                if (!wallet.spend(hints = 1, reason = "hint")) return@withLock
                val move = g.hint() ?: return@withLock
                sounds.play(Sfx.HINT, 1f)
                publish { it.copy(hint = listOf(move.first, move.second)) }
                save()
            }
        }
    }

    fun useShuffle() {
        val g = game ?: return
        if (g.status != GameStatus.PLAYING) return
        viewModelScope.launch {
            mutex.withLock {
                if (!mode.freeShuffles) {
                    if (wallet.current().shuffles <= 0) {
                        _state.update { it.copy(buyItem = BuyItem.SHUFFLE) }
                        g.pause()
                        publish()
                        return@withLock
                    }
                    if (!wallet.spend(shuffles = 1, reason = "shuffle")) return@withLock
                }
                if (g.shuffle()) {
                    resetIds(g.board)
                    sounds.play(Sfx.SHUFFLE, 1f)
                    publish { it.copy(hint = emptyList(), shuffledKey = nextKey()) }
                    save()
                }
            }
        }
    }

    fun undo() {
        val g = game ?: return
        if (g.undo()) {
            resetIds(g.board)
            sounds.play(Sfx.TAP, 0.8f)
            publish { it.copy(hint = emptyList(), shuffledKey = nextKey()) }
            save()
        }
    }

    /** Buys a small pack of the requested item with coins and resumes play. */
    fun buyItem(item: BuyItem) {
        viewModelScope.launch {
            val ok = when (item) {
                BuyItem.HINT -> wallet.buyWithCoins(Economy.HINT_PACK_PRICE, hints = Economy.HINT_PACK_SIZE, reason = "buy_hints")
                BuyItem.SHUFFLE -> wallet.buyWithCoins(Economy.SHUFFLE_PACK_PRICE, shuffles = Economy.SHUFFLE_PACK_SIZE, reason = "buy_shuffles")
            }
            if (ok) {
                sounds.play(Sfx.COIN, 1f)
                dismissBuy()
            } else {
                _state.update { it.copy(notice = "Not enough coins yet. Win levels or visit the shop.") }
            }
        }
    }

    fun dismissBuy() {
        _state.update { it.copy(buyItem = null) }
        resume()
    }

    fun dismissNotice() = _state.update { it.copy(notice = null) }

    // ---- Tutorial --------------------------------------------------------------------------

    private fun showTutorialHint() {
        val g = game ?: return
        val move = MoveFinder.findAnyMove(g.board) ?: return
        _state.update { it.copy(hint = listOf(move.first, move.second)) }
    }

    fun finishTutorial() {
        _state.update { it.copy(tutorial = null) }
        viewModelScope.launch { settings.setTutorialCompleted(true) }
    }

    // ---- Pause / lifecycle ----------------------------------------------------------------

    fun pause() {
        val g = game ?: return
        if (g.status != GameStatus.PLAYING) return
        g.pause()
        timerJob?.cancel()
        publish()
        save()
    }

    fun resume() {
        val g = game ?: return
        if (g.status != GameStatus.PAUSED || _state.value.buyItem != null) return
        g.resume()
        publish()
        startTimer()
    }

    /** Called when the app goes to the background: freeze the clock and persist everything. */
    fun onBackground() {
        val g = game ?: return
        if (g.status == GameStatus.PLAYING) {
            g.pause()
            timerJob?.cancel()
            publish()
        }
        save()
    }

    private fun startTimer() {
        timerJob?.cancel()
        val g = game ?: return
        if (g.timeLimitMs == null) {
            // Untimed boards still track elapsed time for statistics.
            timerJob = viewModelScope.launch { tickLoop(g, publishEvery = 1000) }
            return
        }
        timerJob = viewModelScope.launch { tickLoop(g, publishEvery = 100) }
    }

    private suspend fun tickLoop(g: PuzzleGame, publishEvery: Long) {
        var last = time.elapsedRealtimeMillis()
        while (currentCoroutineContext().isActive && g.status == GameStatus.PLAYING) {
            delay(publishEvery)
            val now = time.elapsedRealtimeMillis()
            // Clamp to avoid a giant jump if the process was frozen between frames.
            val delta = (now - last).coerceIn(0, MAX_TICK_MS)
            last = now
            val timedOut = g.tick(delta)
            publish()
            if (timedOut) {
                sounds.play(Sfx.LOSE, 1f)
                finish()
                return
            }
        }
    }

    // ---- Ending ----------------------------------------------------------------------------

    private fun finish() {
        val g = game ?: return
        timerJob?.cancel()
        val won = g.status == GameStatus.WON
        if (won) sounds.play(Sfx.WIN, 1f)
        val canContinue = !won && !continued && (mode == GameMode.CLASSIC || mode == GameMode.DAILY)
        val outcome = GameOutcome(won, g.score, g.stars(), g.elapsedMs, g.stage, g.pairsMatched, g.maxCombo, null, canContinue)
        publish { it.copy(outcome = outcome, hint = emptyList()) }
        if (won || !canContinue) record() else save()
    }

    /** Spends coins to add time after the clock runs out. Offered once per game. */
    fun continueWithTime() {
        val g = game ?: return
        viewModelScope.launch {
            if (!wallet.spend(coins = CONTINUE_PRICE, reason = "continue")) {
                _state.update { it.copy(notice = "Not enough coins to continue.") }
                return@launch
            }
            if (g.continueWithExtraTime(CONTINUE_EXTRA_MS)) {
                continued = true
                sounds.play(Sfx.COIN, 1f)
                publish { it.copy(outcome = null) }
                startTimer()
                save()
            }
        }
    }

    /** Called when a lost game is accepted without continuing (retry or leave). */
    fun acceptLoss() {
        if (_state.value.outcome?.won == false) record()
    }

    private fun record() {
        val g = game ?: return
        if (recorded) return
        recorded = true
        val result = GameResult(
            mode = mode,
            levelNumber = g.level.number,
            won = g.status == GameStatus.WON,
            score = g.score,
            stars = g.stars(),
            pairsMatched = g.pairsMatched,
            maxCombo = g.maxCombo,
            hintsUsed = g.hintsUsed,
            shufflesUsed = g.shufflesUsed,
            elapsedMs = g.elapsedMs,
            stage = g.stage,
            firstClear = false,
            previousStars = 0,
        )
        persist {
            sessions.clear(mode)
            val summary = progress.recordGame(result, _state.value.premium)
            if (summary.coins > 0 || !summary.extraReward.isEmpty) sounds.play(Sfx.COIN, 1f)
            _state.update { s -> s.copy(outcome = s.outcome?.copy(summary = summary, canContinue = false)) }
        }
    }

    // ---- Persistence ----------------------------------------------------------------------

    private fun save() {
        val g = game ?: return
        if (recorded || abandoned || g.status == GameStatus.WON) return
        val snapshot = g.snapshot()
        persist { sessions.save(snapshot) }
    }

    /** Throws away the current board, e.g. before restarting; it will not be offered for resuming. */
    fun abandon() {
        if (_state.value.outcome?.won == false) acceptLoss()
        abandoned = true
        timerJob?.cancel()
        if (!recorded) persist { sessions.clear(mode) }
    }

    fun toggleSound() {
        viewModelScope.launch { settings.setSoundEnabled(!_state.value.soundEnabled) }
    }

    fun toggleMusic() {
        viewModelScope.launch { settings.setMusicEnabled(!_state.value.musicEnabled) }
    }

    /** Leaving the screen keeps an unfinished game for later. */
    fun onExit() {
        val g = game ?: return
        if (_state.value.outcome?.won == false) acceptLoss()
        if (!g.isFinished) {
            if (g.status == GameStatus.PLAYING) g.pause()
            save()
        }
    }

    override fun onCleared() {
        val g = game
        if (g != null && !g.isFinished && !recorded && !abandoned) {
            if (g.status == GameStatus.PLAYING) g.pause()
            val snapshot = g.snapshot()
            persist { sessions.save(snapshot) }
        }
        writes.close()
        super.onCleared()
    }

    /** Awaits the first loaded state; used by tests. */
    suspend fun awaitLoaded(): GameUiState = state.first { !it.loading }

    companion object {
        const val CONTINUE_PRICE = 150
        const val CONTINUE_EXTRA_MS = 30_000L
        private const val MAX_TICK_MS = 5_000L
    }
}
