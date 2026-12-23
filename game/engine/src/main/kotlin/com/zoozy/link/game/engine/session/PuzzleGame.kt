package com.zoozy.link.game.engine.session

import com.zoozy.link.game.engine.board.BoardGenerator
import com.zoozy.link.game.engine.board.Shuffler
import com.zoozy.link.game.engine.level.LevelConfig
import com.zoozy.link.game.engine.level.ModeBoards
import com.zoozy.link.game.engine.matching.GravityRules
import com.zoozy.link.game.engine.matching.MoveFinder
import com.zoozy.link.game.engine.matching.PathFinder
import com.zoozy.link.game.engine.model.Board
import com.zoozy.link.game.engine.model.Move
import com.zoozy.link.game.engine.model.Path
import com.zoozy.link.game.engine.model.Pos
import com.zoozy.link.game.engine.scoring.Scoring
import kotlin.random.Random

/** Outcome of tapping a tile. */
sealed interface SelectionResult {
    data class Selected(val pos: Pos) : SelectionResult
    data class Deselected(val pos: Pos) : SelectionResult

    /** The previous selection could not pair with the tapped tile; the tapped tile is now selected. */
    data class Mismatch(val previous: Pos, val selected: Pos, val sameType: Boolean) : SelectionResult

    data class Matched(
        val first: Pos,
        val second: Pos,
        val type: Int,
        val path: Path,
        val points: Int,
        val combo: Int,
        val boardCleared: Boolean,
        val autoShuffled: Boolean,
        val stageAdvanced: Boolean,
        val won: Boolean,
    ) : SelectionResult

    data object Ignored : SelectionResult
}

/**
 * The complete, UI-independent game session. All rules live here: selection, matching, scoring,
 * timing, hints, shuffles, undo, deadlock recovery and win/loss detection.
 */
class PuzzleGame private constructor(
    val mode: GameMode,
    level: LevelConfig,
    board: Board,
    timeLimitMs: Long?,
    private var shuffleSeed: Long,
    val dateEpochDay: Long?,
) {
    var level: LevelConfig = level
        private set
    var board: Board = board
        private set
    var selected: Pos? = null
        private set
    var status: GameStatus = GameStatus.PLAYING
        private set
    var elapsedMs: Long = 0
        private set
    var timeLimitMs: Long? = timeLimitMs
        private set
    var score: Int = 0
        private set
    var combo: Int = 0
        private set
    var maxCombo: Int = 0
        private set
    var pairsMatched: Int = 0
        private set
    var hintsUsed: Int = 0
        private set
    var shufflesUsed: Int = 0
        private set
    var undosUsed: Int = 0
        private set
    var stage: Int = 0
        private set
    private var sinceLastMatchMs: Long? = null

    private data class UndoEntry(
        val board: Board,
        val score: Int,
        val combo: Int,
        val sinceLastMatchMs: Long?,
        val pairsMatched: Int,
    )

    private val undoStack = ArrayDeque<UndoEntry>()

    val remainingMs: Long? get() = timeLimitMs?.let { (it - elapsedMs).coerceAtLeast(0) }

    val isFinished: Boolean get() = status == GameStatus.WON || status == GameStatus.LOST

    val canUndo: Boolean
        get() = mode.allowsUndo && undoStack.isNotEmpty() && undosUsed < mode.undoLimit && status == GameStatus.PLAYING

    val undosRemaining: Int get() = if (mode.undoLimit == Int.MAX_VALUE) Int.MAX_VALUE else (mode.undoLimit - undosUsed).coerceAtLeast(0)

    fun select(pos: Pos): SelectionResult {
        if (status != GameStatus.PLAYING || !board.isOccupied(pos)) return SelectionResult.Ignored
        val previous = selected
        if (previous == null) {
            selected = pos
            return SelectionResult.Selected(pos)
        }
        if (previous == pos) {
            selected = null
            return SelectionResult.Deselected(pos)
        }
        val sameType = board[previous] == board[pos]
        val path = if (sameType) PathFinder.findPath(board, previous, pos) else null
        if (path == null) {
            selected = pos
            return SelectionResult.Mismatch(previous, pos, sameType)
        }
        return applyMatch(previous, pos, path)
    }

    private fun applyMatch(a: Pos, b: Pos, path: Path): SelectionResult.Matched {
        val type = board[a]
        if (mode.allowsUndo) {
            undoStack.addLast(UndoEntry(board, score, combo, sinceLastMatchMs, pairsMatched))
            while (undoStack.size > MAX_UNDO_HISTORY) undoStack.removeFirst()
        }
        combo = Scoring.nextCombo(combo, sinceLastMatchMs)
        maxCombo = maxOf(maxCombo, combo)
        sinceLastMatchMs = 0
        val points = Scoring.matchPoints(combo, path.turns)
        score += points
        pairsMatched++
        selected = null
        board = GravityRules.apply(board.remove(a, b), level.gravity)

        if (mode == GameMode.TIMED) {
            timeLimitMs = timeLimitMs?.plus(ModeBoards.TIMED_PAIR_BONUS_MILLIS)
        }

        var cleared = false
        var stageAdvanced = false
        var won = false
        var autoShuffled = false
        if (board.isCleared) {
            cleared = true
            if (mode == GameMode.TIMED) {
                advanceTimedStage()
                stageAdvanced = true
            } else {
                score += Scoring.completionBonus(((remainingMs ?: 0L) / 1000).toInt(), hintsUsed)
                status = GameStatus.WON
                won = true
                undoStack.clear()
            }
        } else if (!MoveFinder.hasAnyMove(board)) {
            // Deadlock: rearrange for free so the player is never stuck on an unwinnable board.
            reshuffle()
            autoShuffled = true
        }
        return SelectionResult.Matched(a, b, type, path, points, combo, cleared, autoShuffled, stageAdvanced, won)
    }

    private fun advanceTimedStage() {
        stage++
        val config = ModeBoards.timedStage(stage, level.seed)
        level = config
        board = BoardGenerator.generate(config.rows, config.cols, config.mask, config.typeCount, config.gravity, config.seed)
        timeLimitMs = timeLimitMs?.plus(ModeBoards.TIMED_STAGE_BONUS_SECONDS * 1000L)
        undoStack.clear()
    }

    /** Advances the clock. Returns true if this tick ended the game because time ran out. */
    fun tick(deltaMs: Long): Boolean {
        if (status != GameStatus.PLAYING || deltaMs <= 0) return false
        elapsedMs += deltaMs
        sinceLastMatchMs = sinceLastMatchMs?.plus(deltaMs)
        val limit = timeLimitMs
        if (limit != null && elapsedMs >= limit) {
            elapsedMs = limit
            status = GameStatus.LOST
            selected = null
            return true
        }
        return false
    }

    /** Finds a hint and counts it as used. Returns null if no move exists (never in practice). */
    fun hint(): Move? {
        if (status != GameStatus.PLAYING) return null
        val move = MoveFinder.findAnyMove(board) ?: return null
        hintsUsed++
        return move
    }

    /** Player-requested shuffle. */
    fun shuffle(): Boolean {
        if (status != GameStatus.PLAYING || board.tileCount < 2) return false
        shufflesUsed++
        reshuffle()
        return true
    }

    private fun reshuffle() {
        val random = Random(shuffleSeed)
        shuffleSeed = random.nextLong()
        board = Shuffler.shuffle(board, level.gravity, random)
        selected = null
        undoStack.clear()
    }

    fun undo(): Boolean {
        if (!canUndo) return false
        val entry = undoStack.removeLast()
        board = entry.board
        score = entry.score
        combo = entry.combo
        sinceLastMatchMs = entry.sinceLastMatchMs
        pairsMatched = entry.pairsMatched
        selected = null
        undosUsed++
        return true
    }

    /** Lets a player keep going after the clock ran out (classic and daily only). */
    fun continueWithExtraTime(extraMs: Long): Boolean {
        val limit = timeLimitMs
        if (status != GameStatus.LOST || limit == null || mode == GameMode.TIMED || extraMs <= 0) return false
        timeLimitMs = limit + extraMs
        status = GameStatus.PLAYING
        return true
    }

    fun pause() {
        if (status == GameStatus.PLAYING) status = GameStatus.PAUSED
    }

    fun resume() {
        if (status == GameStatus.PAUSED) status = GameStatus.PLAYING
    }

    fun clearSelection() {
        selected = null
    }

    /** Stars earned so far; meaningful once the game is won. */
    fun stars(): Int = if (status == GameStatus.WON) Scoring.stars(timeLimitMs, elapsedMs, hintsUsed, shufflesUsed) else 0

    fun snapshot(): GameSnapshot = GameSnapshot(
        mode = mode,
        level = level,
        rows = board.rows,
        cols = board.cols,
        cells = board.toArray().toList(),
        elapsedMs = elapsedMs,
        timeLimitMs = timeLimitMs,
        score = score,
        combo = combo,
        maxCombo = maxCombo,
        sinceLastMatchMs = sinceLastMatchMs,
        pairsMatched = pairsMatched,
        hintsUsed = hintsUsed,
        shufflesUsed = shufflesUsed,
        undosUsed = undosUsed,
        stage = stage,
        shuffleSeed = shuffleSeed,
        status = status,
        selected = selected,
        dateEpochDay = dateEpochDay,
    )

    companion object {
        private const val MAX_UNDO_HISTORY = 50

        /** Starts a new session for [level]. Timed challenge ignores the level clock and uses its own. */
        fun start(mode: GameMode, level: LevelConfig, dateEpochDay: Long? = null): PuzzleGame {
            val board = BoardGenerator.generate(level.rows, level.cols, level.mask, level.typeCount, level.gravity, level.seed)
            val limit = when (mode) {
                GameMode.RELAX -> null
                GameMode.TIMED -> ModeBoards.TIMED_START_SECONDS * 1000L
                GameMode.CLASSIC, GameMode.DAILY -> level.timeLimitSeconds?.times(1000L)
            }
            return PuzzleGame(mode, level, board, limit, level.seed xor 0x5A5A5A5AL, dateEpochDay)
        }

        /** Restores a saved session. Paused or playing sessions resume paused so the player is ready. */
        fun restore(snapshot: GameSnapshot): PuzzleGame {
            val board = Board(snapshot.rows, snapshot.cols, snapshot.cells.toIntArray())
            return PuzzleGame(snapshot.mode, snapshot.level, board, snapshot.timeLimitMs, snapshot.shuffleSeed, snapshot.dateEpochDay).apply {
                elapsedMs = snapshot.elapsedMs
                score = snapshot.score
                combo = snapshot.combo
                maxCombo = snapshot.maxCombo
                sinceLastMatchMs = snapshot.sinceLastMatchMs
                pairsMatched = snapshot.pairsMatched
                hintsUsed = snapshot.hintsUsed
                shufflesUsed = snapshot.shufflesUsed
                undosUsed = snapshot.undosUsed
                stage = snapshot.stage
                status = when (snapshot.status) {
                    GameStatus.PLAYING, GameStatus.PAUSED -> GameStatus.PAUSED
                    else -> snapshot.status
                }
                selected = snapshot.selected?.takeIf { board.isOccupied(it) }
                // A restored board must always offer a move.
                if (!isFinished && !board.isCleared && !MoveFinder.hasAnyMove(board)) reshuffle()
            }
        }
    }
}
