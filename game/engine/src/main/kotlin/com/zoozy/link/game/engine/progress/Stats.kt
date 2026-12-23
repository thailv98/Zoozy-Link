package com.zoozy.link.game.engine.progress

import com.zoozy.link.game.engine.session.GameMode

/** Lifetime counters persisted for statistics and achievements. */
enum class StatKey {
    GAMES_PLAYED,
    GAMES_WON,
    GAMES_LOST,
    PAIRS_MATCHED,
    LEVELS_COMPLETED,
    THREE_STAR_LEVELS,
    TOTAL_STARS,
    BEST_COMBO,
    HINTS_USED,
    SHUFFLES_USED,
    PLAY_TIME_MS,
    COINS_EARNED,
    COINS_SPENT,
    TIMED_GAMES,
    TIMED_BEST_SCORE,
    TIMED_BEST_STAGE,
    RELAX_GAMES,
    DAILY_WINS,
    FASTEST_CLEAR_MS,
    LONGEST_STREAK,
    PERFECT_CLEARS,
}

/** How a statistic merges a new value: summed, or keeping the maximum/minimum. */
enum class StatMerge { SUM, MAX, MIN }

val StatKey.merge: StatMerge
    get() = when (this) {
        StatKey.BEST_COMBO, StatKey.TIMED_BEST_SCORE, StatKey.TIMED_BEST_STAGE, StatKey.LONGEST_STREAK -> StatMerge.MAX
        StatKey.FASTEST_CLEAR_MS -> StatMerge.MIN
        else -> StatMerge.SUM
    }

/** Summary of a finished game, produced by the gameplay layer and consumed by progress systems. */
data class GameResult(
    val mode: GameMode,
    val levelNumber: Int,
    val won: Boolean,
    val score: Int,
    val stars: Int,
    val pairsMatched: Int,
    val maxCombo: Int,
    val hintsUsed: Int,
    val shufflesUsed: Int,
    val elapsedMs: Long,
    val stage: Int,
    val firstClear: Boolean,
    val previousStars: Int,
)

object StatsRules {
    /** Statistic updates implied by a finished game. */
    fun updatesFor(result: GameResult, coinsEarned: Int): Map<StatKey, Long> = buildMap {
        put(StatKey.GAMES_PLAYED, 1)
        put(if (result.won || result.mode == GameMode.TIMED) StatKey.GAMES_WON else StatKey.GAMES_LOST, 1)
        put(StatKey.PAIRS_MATCHED, result.pairsMatched.toLong())
        put(StatKey.BEST_COMBO, result.maxCombo.toLong())
        put(StatKey.HINTS_USED, result.hintsUsed.toLong())
        put(StatKey.SHUFFLES_USED, result.shufflesUsed.toLong())
        put(StatKey.PLAY_TIME_MS, result.elapsedMs)
        if (coinsEarned > 0) put(StatKey.COINS_EARNED, coinsEarned.toLong())
        when (result.mode) {
            GameMode.CLASSIC -> if (result.won) {
                if (result.firstClear) put(StatKey.LEVELS_COMPLETED, 1)
                val newStars = (result.stars - result.previousStars).coerceAtLeast(0)
                if (newStars > 0) put(StatKey.TOTAL_STARS, newStars.toLong())
                if (result.stars == 3 && result.previousStars < 3) put(StatKey.THREE_STAR_LEVELS, 1)
                put(StatKey.FASTEST_CLEAR_MS, result.elapsedMs)
                if (result.hintsUsed == 0 && result.shufflesUsed == 0) put(StatKey.PERFECT_CLEARS, 1)
            }
            GameMode.TIMED -> {
                put(StatKey.TIMED_GAMES, 1)
                put(StatKey.TIMED_BEST_SCORE, result.score.toLong())
                put(StatKey.TIMED_BEST_STAGE, (result.stage + 1).toLong())
            }
            GameMode.RELAX -> put(StatKey.RELAX_GAMES, 1)
            GameMode.DAILY -> if (result.won) put(StatKey.DAILY_WINS, 1)
        }
    }

    fun merge(key: StatKey, current: Long?, update: Long): Long = when (key.merge) {
        StatMerge.SUM -> (current ?: 0) + update
        StatMerge.MAX -> maxOf(current ?: Long.MIN_VALUE, update)
        StatMerge.MIN -> if (current == null || current <= 0) update else minOf(current, update)
    }
}
