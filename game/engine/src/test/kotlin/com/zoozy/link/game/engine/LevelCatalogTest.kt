package com.zoozy.link.game.engine

import com.google.common.truth.Truth.assertThat
import com.zoozy.link.game.engine.board.BoardGenerator
import com.zoozy.link.game.engine.level.LevelCatalog
import com.zoozy.link.game.engine.level.ModeBoards
import com.zoozy.link.game.engine.matching.MoveFinder
import com.zoozy.link.game.engine.matching.Solver
import org.junit.Test
import java.time.LocalDate

class LevelCatalogTest {

    @Test
    fun catalogHasThreeHundredLevels() {
        assertThat(LevelCatalog.TOTAL_LEVELS).isAtLeast(300)
        assertThat(LevelCatalog.all()).hasSize(LevelCatalog.TOTAL_LEVELS)
        assertThat(LevelCatalog.worlds).hasSize(LevelCatalog.WORLD_COUNT)
    }

    @Test
    fun levelsFitPortraitScreensAndAreTimed() {
        LevelCatalog.all().forEach { level ->
            assertThat(level.cols).isAtMost(8)
            assertThat(level.rows).isAtMost(12)
            assertThat(level.tileCount % 2).isEqualTo(0)
            assertThat(level.typeCount).isAtLeast(2)
            assertThat(level.typeCount).isAtMost(level.pairCount)
            assertThat(level.timeLimitSeconds).isNotNull()
            assertThat(level.timeLimitSeconds!!).isAtLeast(45)
        }
    }

    @Test
    fun difficultyTrendsUpward() {
        val worlds = LevelCatalog.all().groupBy { it.world }
        val avgTiles = worlds.mapValues { (_, l) -> l.map { it.tileCount }.average() }
        val avgTypes = worlds.mapValues { (_, l) -> l.map { it.typeCount }.average() }
        for (w in 1 until LevelCatalog.WORLD_COUNT) {
            assertThat(avgTypes[w]!!).isAtLeast(avgTypes[w - 1]!!)
        }
        assertThat(avgTiles[9]!!).isGreaterThan(avgTiles[0]!! * 3)
        // Gravity appears only after the opening worlds.
        assertThat(LevelCatalog.all().filter { it.world < 3 }.all { it.gravity.name == "NONE" }).isTrue()
        assertThat(LevelCatalog.all().any { it.gravity.name != "NONE" }).isTrue()
    }

    @Test
    fun everyLevelGeneratesASolvableBoard() {
        LevelCatalog.all().forEach { level ->
            val board = BoardGenerator.generate(level.rows, level.cols, level.mask, level.typeCount, level.gravity, level.seed)
            assertThat(board.tileCount).isEqualTo(level.tileCount)
            assertThat(MoveFinder.hasAnyMove(board)).isTrue()
            assertThat(Solver.isSolvable(board, level.gravity)).isTrue()
        }
    }

    @Test
    fun levelsAreDeterministic() {
        assertThat(LevelCatalog.level(123)).isEqualTo(LevelCatalog.level(123))
        assertThat(LevelCatalog.worldOf(31).index).isEqualTo(1)
    }

    @Test
    fun dailyBoardIsStablePerDateAndVariesAcrossDates() {
        val day = LocalDate.of(2026, 12, 24)
        assertThat(ModeBoards.daily(day)).isEqualTo(ModeBoards.daily(day))
        assertThat(ModeBoards.daily(day).seed).isNotEqualTo(ModeBoards.daily(day.plusDays(1)).seed)
        for (offset in 0L until 7L) {
            val config = ModeBoards.daily(day.plusDays(offset))
            val board = BoardGenerator.generate(config.rows, config.cols, config.mask, config.typeCount, config.gravity, config.seed)
            assertThat(Solver.isSolvable(board, config.gravity)).isTrue()
        }
    }

    @Test
    fun timedAndRelaxBoardsAreSolvable() {
        for (stage in 0..8) {
            val config = ModeBoards.timedStage(stage, 1234)
            val board = BoardGenerator.generate(config.rows, config.cols, config.mask, config.typeCount, config.gravity, config.seed)
            assertThat(Solver.isSolvable(board, config.gravity)).isTrue()
        }
        for (size in ModeBoards.RelaxSize.entries) {
            val config = ModeBoards.relax(size, 77)
            val board = BoardGenerator.generate(config.rows, config.cols, config.mask, config.typeCount, config.gravity, config.seed)
            assertThat(Solver.isSolvable(board, config.gravity)).isTrue()
        }
    }
}
