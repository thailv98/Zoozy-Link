package com.zoozy.link.game.engine.session

import com.zoozy.link.game.engine.level.LevelConfig
import com.zoozy.link.game.engine.model.Pos
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Serializable state of an in-progress game, used to resume after interruptions. */
@Serializable
data class GameSnapshot(
    val version: Int = CURRENT_VERSION,
    val mode: GameMode,
    val level: LevelConfig,
    val rows: Int,
    val cols: Int,
    val cells: List<Int>,
    val elapsedMs: Long,
    val timeLimitMs: Long?,
    val score: Int,
    val combo: Int,
    val maxCombo: Int,
    val sinceLastMatchMs: Long?,
    val pairsMatched: Int,
    val hintsUsed: Int,
    val shufflesUsed: Int,
    val undosUsed: Int,
    val stage: Int,
    val shuffleSeed: Long,
    val status: GameStatus,
    val selected: Pos? = null,
    val dateEpochDay: Long? = null,
) {
    fun encode(): String = json.encodeToString(serializer(), this)

    companion object {
        const val CURRENT_VERSION = 1
        private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

        /** Decodes a snapshot, returning null for corrupt or incompatible data instead of crashing. */
        fun decode(text: String): GameSnapshot? = runCatching { json.decodeFromString(serializer(), text) }
            .getOrNull()
            ?.takeIf { it.version == CURRENT_VERSION && it.cells.size == it.rows * it.cols }
    }
}
