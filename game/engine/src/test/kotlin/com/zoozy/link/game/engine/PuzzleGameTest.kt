package com.zoozy.link.game.engine

import com.google.common.truth.Truth.assertThat
import com.zoozy.link.game.engine.level.LevelCatalog
import com.zoozy.link.game.engine.level.ModeBoards
import com.zoozy.link.game.engine.matching.MoveFinder
import com.zoozy.link.game.engine.model.Pos
import com.zoozy.link.game.engine.session.GameMode
import com.zoozy.link.game.engine.session.GameSnapshot
import com.zoozy.link.game.engine.session.GameStatus
import com.zoozy.link.game.engine.session.PuzzleGame
import com.zoozy.link.game.engine.session.SelectionResult
import org.junit.Test

class PuzzleGameTest {

    private fun classic(level: Int = 1) = PuzzleGame.start(GameMode.CLASSIC, LevelCatalog.level(level))

    private fun playMove(game: PuzzleGame): SelectionResult.Matched {
        val move = MoveFinder.findAnyMove(game.board)!!
        game.select(move.first)
        return game.select(move.second) as SelectionResult.Matched
    }

    @Test
    fun selectingTogglesSelection() {
        val game = classic()
        val pos = game.board.occupiedPositions().first()
        assertThat(game.select(pos)).isEqualTo(SelectionResult.Selected(pos))
        assertThat(game.selected).isEqualTo(pos)
        assertThat(game.select(pos)).isEqualTo(SelectionResult.Deselected(pos))
        assertThat(game.selected).isNull()
    }

    @Test
    fun tappingEmptyCellIsIgnored() {
        val game = classic()
        assertThat(game.select(Pos(-1, -1))).isEqualTo(SelectionResult.Ignored)
    }

    @Test
    fun mismatchMovesSelectionToNewTile() {
        val game = classic()
        val board = game.board
        val a = board.occupiedPositions().first()
        val b = board.occupiedPositions().first { board[it] != board[a] }
        game.select(a)
        val result = game.select(b)
        assertThat(result).isInstanceOf(SelectionResult.Mismatch::class.java)
        assertThat((result as SelectionResult.Mismatch).sameType).isFalse()
        assertThat(game.selected).isEqualTo(b)
    }

    @Test
    fun matchingRemovesTilesAndScores() {
        val game = classic()
        val before = game.board.tileCount
        val result = playMove(game)
        assertThat(game.board.tileCount).isEqualTo(before - 2)
        assertThat(result.points).isGreaterThan(0)
        assertThat(game.score).isEqualTo(result.points)
        assertThat(game.pairsMatched).isEqualTo(1)
    }

    @Test
    fun quickConsecutiveMatchesBuildCombo() {
        val game = classic(5)
        playMove(game)
        game.tick(1_000)
        val second = playMove(game)
        assertThat(second.combo).isEqualTo(2)
        game.tick(10_000)
        val third = playMove(game)
        assertThat(third.combo).isEqualTo(1)
        assertThat(game.maxCombo).isEqualTo(2)
    }

    @Test
    fun clearingBoardWinsWithStars() {
        val game = classic(1)
        var last: SelectionResult.Matched? = null
        while (!game.board.isCleared) last = playMove(game)
        assertThat(last!!.won).isTrue()
        assertThat(game.status).isEqualTo(GameStatus.WON)
        assertThat(game.stars()).isEqualTo(3)
        // Completion bonus includes the no-hint bonus.
        assertThat(game.score).isGreaterThan(game.pairsMatched * 10)
    }

    @Test
    fun timerExpiryLosesAndStopsInput() {
        val game = classic(1)
        val limit = game.timeLimitMs!!
        assertThat(game.tick(limit - 1)).isFalse()
        assertThat(game.tick(5)).isTrue()
        assertThat(game.status).isEqualTo(GameStatus.LOST)
        assertThat(game.remainingMs).isEqualTo(0)
        assertThat(game.select(game.board.occupiedPositions().first())).isEqualTo(SelectionResult.Ignored)
    }

    @Test
    fun continueAfterTimeoutAddsTimeOnlyForLostClassic() {
        val game = classic(1)
        assertThat(game.continueWithExtraTime(30_000)).isFalse()
        game.tick(game.timeLimitMs!!)
        assertThat(game.continueWithExtraTime(30_000)).isTrue()
        assertThat(game.status).isEqualTo(GameStatus.PLAYING)
        assertThat(game.remainingMs).isEqualTo(30_000)
        val timed = PuzzleGame.start(GameMode.TIMED, ModeBoards.timedStage(0, 1))
        timed.tick(timed.timeLimitMs!!)
        assertThat(timed.continueWithExtraTime(30_000)).isFalse()
    }

    @Test
    fun pauseFreezesClockAndInput() {
        val game = classic(1)
        game.tick(1_000)
        game.pause()
        assertThat(game.status).isEqualTo(GameStatus.PAUSED)
        game.tick(60_000)
        assertThat(game.elapsedMs).isEqualTo(1_000)
        assertThat(game.select(game.board.occupiedPositions().first())).isEqualTo(SelectionResult.Ignored)
        game.resume()
        game.tick(500)
        assertThat(game.elapsedMs).isEqualTo(1_500)
    }

    @Test
    fun hintReturnsValidMoveAndCounts() {
        val game = classic(10)
        val hint = game.hint()!!
        assertThat(game.board[hint.first]).isEqualTo(game.board[hint.second])
        assertThat(game.hintsUsed).isEqualTo(1)
    }

    @Test
    fun shufflePreservesTileMultiset() {
        val game = classic(20)
        val before = game.board.occupiedPositions().map { game.board[it] }.sorted()
        assertThat(game.shuffle()).isTrue()
        assertThat(game.board.occupiedPositions().map { game.board[it] }.sorted()).isEqualTo(before)
        assertThat(game.shufflesUsed).isEqualTo(1)
        assertThat(MoveFinder.hasAnyMove(game.board)).isTrue()
    }

    @Test
    fun undoRestoresPreviousBoardWithinLimit() {
        val game = classic(3)
        val start = game.board
        playMove(game)
        assertThat(game.canUndo).isTrue()
        assertThat(game.undo()).isTrue()
        assertThat(game.board).isEqualTo(start)
        assertThat(game.score).isEqualTo(0)
        repeat(3) { playMove(game); game.undo() }
        assertThat(game.undosUsed).isEqualTo(3)
        playMove(game)
        assertThat(game.canUndo).isFalse()
    }

    @Test
    fun relaxModeHasNoTimerAndUnlimitedUndo() {
        val game = PuzzleGame.start(GameMode.RELAX, ModeBoards.relax(ModeBoards.RelaxSize.SMALL, 1))
        assertThat(game.timeLimitMs).isNull()
        assertThat(game.tick(10_000_000)).isFalse()
        repeat(10) { playMove(game); assertThat(game.undo()).isTrue() }
    }

    @Test
    fun timedModeAdvancesStagesAndAddsTime() {
        val game = PuzzleGame.start(GameMode.TIMED, ModeBoards.timedStage(0, 99))
        val startLimit = game.timeLimitMs!!
        var advanced = false
        while (!advanced) advanced = playMove(game).stageAdvanced
        assertThat(game.stage).isEqualTo(1)
        assertThat(game.status).isEqualTo(GameStatus.PLAYING)
        assertThat(game.board.isCleared).isFalse()
        assertThat(game.timeLimitMs!!).isGreaterThan(startLimit + 29_000)
        assertThat(game.canUndo).isFalse()
    }

    @Test
    fun snapshotRoundTripRestoresPaused() {
        val game = classic(42)
        playMove(game)
        game.tick(2_345)
        val pos = game.board.occupiedPositions().first()
        game.select(pos)
        val encoded = game.snapshot().encode()
        val restored = PuzzleGame.restore(GameSnapshot.decode(encoded)!!)
        assertThat(restored.board).isEqualTo(game.board)
        assertThat(restored.score).isEqualTo(game.score)
        assertThat(restored.elapsedMs).isEqualTo(2_345)
        assertThat(restored.status).isEqualTo(GameStatus.PAUSED)
        assertThat(restored.selected).isEqualTo(pos)
        restored.resume()
        assertThat(restored.status).isEqualTo(GameStatus.PLAYING)
    }

    @Test
    fun corruptSnapshotDecodesToNull() {
        assertThat(GameSnapshot.decode("not json")).isNull()
        assertThat(GameSnapshot.decode("{}")).isNull()
    }

    @Test
    fun fullLevelPlaythroughsNeverDeadlockOnGravityLevels() {
        val gravityLevels = LevelCatalog.all().filter { it.gravity.name != "NONE" }.take(25)
        for (level in gravityLevels) {
            val game = PuzzleGame.start(GameMode.CLASSIC, level)
            var guard = 0
            while (game.status == GameStatus.PLAYING && guard++ < 500) playMove(game)
            assertThat(game.status).isEqualTo(GameStatus.WON)
        }
    }
}
