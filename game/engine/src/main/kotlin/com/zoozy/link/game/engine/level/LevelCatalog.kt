package com.zoozy.link.game.engine.level

import com.zoozy.link.game.engine.board.LayoutShape
import com.zoozy.link.game.engine.model.Gravity

/**
 * The full catalog of classic levels. Every level is derived deterministically from its number so
 * the catalog needs no bundled data and stays identical across installs.
 */
object LevelCatalog {

    const val LEVELS_PER_WORLD = 30
    const val WORLD_COUNT = 10
    const val TOTAL_LEVELS = LEVELS_PER_WORLD * WORLD_COUNT

    val worlds: List<World> = listOf(
        "Sunny Meadow", "Whisper Woods", "Coral Cove", "Honey Hills", "Jungle Drums",
        "Frosty Peaks", "Desert Dunes", "Bamboo Valley", "Starlight Bay", "Rainbow Summit",
    ).mapIndexed { i, name -> World(i, name, i * LEVELS_PER_WORLD + 1, (i + 1) * LEVELS_PER_WORLD) }

    /** Board sizes (rows x cols) unlocked progressively in each world. Columns never exceed 8. */
    private val sizeLadder: List<List<Pair<Int, Int>>> = listOf(
        listOf(4 to 4, 4 to 5, 5 to 4, 4 to 6, 6 to 4, 6 to 5),
        listOf(6 to 5, 6 to 6, 7 to 6, 8 to 5),
        listOf(7 to 6, 8 to 6, 8 to 7, 9 to 6),
        listOf(8 to 6, 8 to 7, 9 to 6, 10 to 6),
        listOf(8 to 7, 9 to 7, 10 to 6, 10 to 7),
        listOf(9 to 7, 10 to 7, 10 to 8, 11 to 7),
        listOf(10 to 7, 10 to 8, 11 to 8, 12 to 7),
        listOf(10 to 8, 11 to 8, 12 to 7, 12 to 8),
        listOf(11 to 8, 12 to 8, 12 to 8, 12 to 8),
        listOf(12 to 8, 12 to 8, 12 to 8, 12 to 8),
    )

    private val shapesByWorld: List<List<LayoutShape>> = listOf(
        listOf(LayoutShape.RECTANGLE),
        listOf(LayoutShape.RECTANGLE, LayoutShape.CUT_CORNERS, LayoutShape.DIAMOND),
        listOf(LayoutShape.RECTANGLE, LayoutShape.FRAME, LayoutShape.CROSS, LayoutShape.CUT_CORNERS),
        listOf(LayoutShape.RECTANGLE, LayoutShape.HOURGLASS, LayoutShape.DIAMOND, LayoutShape.TWIN_TOWERS),
        listOf(LayoutShape.RECTANGLE, LayoutShape.CHECKER_GAPS, LayoutShape.FRAME, LayoutShape.HEART),
        listOf(LayoutShape.RECTANGLE, LayoutShape.STRIPES, LayoutShape.CROSS, LayoutShape.HOURGLASS),
        listOf(LayoutShape.RECTANGLE, LayoutShape.TWIN_TOWERS, LayoutShape.CHECKER_GAPS, LayoutShape.DIAMOND),
        listOf(LayoutShape.RECTANGLE, LayoutShape.HEART, LayoutShape.FRAME, LayoutShape.STRIPES),
        LayoutShape.entries.toList(),
        LayoutShape.entries.toList(),
    )

    /** Gravity directions available per world; gravity is introduced from world 4. */
    private val gravityByWorld: List<List<Gravity>> = listOf(
        listOf(Gravity.NONE),
        listOf(Gravity.NONE),
        listOf(Gravity.NONE),
        listOf(Gravity.NONE, Gravity.NONE, Gravity.DOWN),
        listOf(Gravity.NONE, Gravity.DOWN, Gravity.UP),
        listOf(Gravity.NONE, Gravity.DOWN, Gravity.LEFT),
        listOf(Gravity.NONE, Gravity.DOWN, Gravity.UP, Gravity.RIGHT),
        listOf(Gravity.NONE, Gravity.DOWN, Gravity.LEFT, Gravity.RIGHT),
        listOf(Gravity.DOWN, Gravity.UP, Gravity.LEFT, Gravity.RIGHT, Gravity.NONE),
        listOf(Gravity.DOWN, Gravity.UP, Gravity.LEFT, Gravity.RIGHT),
    )

    /** Maximum distinct animals per world. More variety makes pairs harder to spot. */
    private val maxTypesByWorld = listOf(8, 12, 14, 16, 18, 20, 22, 24, 26, 28)

    /** Seconds granted per pair; the budget tightens as the player advances. */
    private val secondsPerPairByWorld = listOf(9.0, 8.0, 7.2, 6.6, 6.0, 5.6, 5.2, 4.8, 4.5, 4.2)

    private val cache = HashMap<Int, LevelConfig>()

    fun level(number: Int): LevelConfig {
        require(number in 1..TOTAL_LEVELS) { "Level $number out of range" }
        return synchronized(cache) { cache.getOrPut(number) { build(number) } }
    }

    fun all(): List<LevelConfig> = (1..TOTAL_LEVELS).map(::level)

    fun worldOf(number: Int): World = worlds[(number - 1) / LEVELS_PER_WORLD]

    private fun build(number: Int): LevelConfig {
        val world = (number - 1) / LEVELS_PER_WORLD
        val index = (number - 1) % LEVELS_PER_WORLD
        val progress = index / (LEVELS_PER_WORLD - 1.0)

        val sizes = sizeLadder[world]
        val (rows, cols) = sizes[(index * sizes.size / LEVELS_PER_WORLD).coerceAtMost(sizes.size - 1)]

        // Every fifth level of a world is a plain rectangle "breather"; others rotate through shapes.
        val shapes = shapesByWorld[world]
        val shape = if (index % 5 == 4 || index < 2) LayoutShape.RECTANGLE else shapes[(index * 7 + world) % shapes.size]

        val gravities = gravityByWorld[world]
        val gravity = if (index < 3) Gravity.NONE else gravities[(index * 3 + world) % gravities.size]

        val tiles = shape.mask(rows, cols).count { it }
        val pairs = tiles / 2
        val baseTypes = 4 + world * 2 + (progress * 4).toInt()
        val typeCount = baseTypes.coerceAtMost(maxTypesByWorld[world]).coerceAtMost(pairs)

        val gravityBonus = if (gravity == Gravity.NONE) 1.0 else 1.15
        val seconds = (pairs * secondsPerPairByWorld[world] * gravityBonus * (1.0 - progress * 0.12)).toInt()
        val timeLimit = seconds.coerceAtLeast(45).let { ((it + 4) / 5) * 5 }

        return LevelConfig(
            number = number,
            world = world,
            rows = rows,
            cols = cols,
            shape = shape,
            typeCount = typeCount,
            gravity = gravity,
            timeLimitSeconds = timeLimit,
            seed = 0x5EED_0000L + number * 7919L,
        )
    }
}
