package com.zoozy.link.game.engine.level

import com.zoozy.link.game.engine.board.LayoutShape
import com.zoozy.link.game.engine.model.Gravity
import java.time.LocalDate

/** Board configurations for the non-classic game modes. */
object ModeBoards {

    enum class RelaxSize(val rows: Int, val cols: Int, val types: Int) {
        SMALL(6, 6, 9), MEDIUM(8, 6, 12), LARGE(10, 8, 18)
    }

    fun relax(size: RelaxSize, seed: Long): LevelConfig = LevelConfig(
        number = 0,
        world = 0,
        rows = size.rows,
        cols = size.cols,
        shape = LayoutShape.RECTANGLE,
        typeCount = size.types,
        gravity = Gravity.NONE,
        timeLimitSeconds = null,
        seed = seed,
    )

    /** Timed challenge escalates through stages; each stage is a fresh board. */
    fun timedStage(stage: Int, runSeed: Long): LevelConfig {
        val sizes = listOf(6 to 6, 7 to 6, 8 to 6, 8 to 7, 9 to 7, 10 to 7, 10 to 8)
        val (rows, cols) = sizes[stage.coerceIn(0, sizes.size - 1)]
        val shapes = listOf(LayoutShape.RECTANGLE, LayoutShape.CUT_CORNERS, LayoutShape.DIAMOND, LayoutShape.CROSS, LayoutShape.FRAME)
        val gravity = if (stage >= 3) listOf(Gravity.NONE, Gravity.DOWN, Gravity.LEFT)[stage % 3] else Gravity.NONE
        return LevelConfig(
            number = 0,
            world = stage,
            rows = rows,
            cols = cols,
            shape = shapes[stage % shapes.size],
            typeCount = (9 + stage * 2).coerceAtMost(20),
            gravity = gravity,
            timeLimitSeconds = null,
            seed = runSeed + stage * 104_729L,
        )
    }

    const val TIMED_START_SECONDS = 90
    const val TIMED_STAGE_BONUS_SECONDS = 30
    const val TIMED_PAIR_BONUS_MILLIS = 600L

    /** One shared board per calendar day, the same for every player. */
    fun daily(date: LocalDate): LevelConfig {
        val epochDay = date.toEpochDay()
        val shapes = listOf(LayoutShape.HEART, LayoutShape.DIAMOND, LayoutShape.FRAME, LayoutShape.CROSS, LayoutShape.HOURGLASS, LayoutShape.CUT_CORNERS, LayoutShape.CHECKER_GAPS)
        val gravities = listOf(Gravity.NONE, Gravity.DOWN, Gravity.NONE, Gravity.LEFT, Gravity.NONE, Gravity.UP, Gravity.RIGHT)
        val dow = (epochDay % 7).toInt().let { if (it < 0) it + 7 else it }
        val shape = shapes[dow]
        val rows = 10
        val cols = 7
        val pairs = shape.mask(rows, cols).count { it } / 2
        return LevelConfig(
            number = 0,
            world = 4,
            rows = rows,
            cols = cols,
            shape = shape,
            typeCount = 16.coerceAtMost(pairs),
            gravity = gravities[dow],
            timeLimitSeconds = ((pairs * 6.5).toInt() / 5 + 1) * 5,
            seed = 0xDA11L * 31 + epochDay * 2_654_435_761L,
        )
    }
}
