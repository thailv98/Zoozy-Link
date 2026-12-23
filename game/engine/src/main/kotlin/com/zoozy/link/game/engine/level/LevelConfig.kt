package com.zoozy.link.game.engine.level

import com.zoozy.link.game.engine.board.LayoutShape
import com.zoozy.link.game.engine.model.Gravity
import kotlinx.serialization.Serializable

/** Static description of a playable level. Boards are generated deterministically from [seed]. */
@Serializable
data class LevelConfig(
    val number: Int,
    val world: Int,
    val rows: Int,
    val cols: Int,
    val shape: LayoutShape,
    val typeCount: Int,
    val gravity: Gravity,
    /** Time limit in seconds, or null for untimed play. */
    val timeLimitSeconds: Int?,
    val seed: Long,
) {
    val mask: BooleanArray get() = shape.mask(rows, cols)
    val tileCount: Int get() = mask.count { it }
    val pairCount: Int get() = tileCount / 2
}

/** A themed group of levels shown as one region of the level map. */
data class World(val index: Int, val name: String, val firstLevel: Int, val lastLevel: Int)
