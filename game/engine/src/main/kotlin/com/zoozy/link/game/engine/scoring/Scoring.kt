package com.zoozy.link.game.engine.scoring

/** Pure scoring rules shared by every mode. */
object Scoring {
    const val BASE_MATCH_POINTS = 10
    const val COMBO_WINDOW_MS = 3_500L
    const val MAX_COMBO_MULTIPLIER = 10
    const val TIME_BONUS_PER_SECOND = 5
    const val NO_HINT_BONUS = 100

    /** Combo value after a match that happened [sinceLastMatchMs] after the previous one. */
    fun nextCombo(previousCombo: Int, sinceLastMatchMs: Long?): Int =
        if (sinceLastMatchMs != null && sinceLastMatchMs <= COMBO_WINDOW_MS) previousCombo + 1 else 1

    /** Points awarded for a single match at the given combo level. */
    fun matchPoints(combo: Int, pathTurns: Int): Int {
        val multiplier = combo.coerceIn(1, MAX_COMBO_MULTIPLIER)
        val turnBonus = pathTurns * 2
        return BASE_MATCH_POINTS * multiplier + turnBonus
    }

    /** End-of-board bonus for remaining time and for solving without hints. */
    fun completionBonus(remainingSeconds: Int, hintsUsed: Int): Int =
        remainingSeconds.coerceAtLeast(0) * TIME_BONUS_PER_SECOND + if (hintsUsed == 0) NO_HINT_BONUS else 0

    /**
     * Three-star rating for timed levels based on the fraction of time left.
     * Untimed play awards stars by assistance used instead.
     */
    fun stars(timeLimitMs: Long?, elapsedMs: Long, hintsUsed: Int, shufflesUsed: Int): Int {
        if (timeLimitMs == null || timeLimitMs <= 0) {
            val assists = hintsUsed + shufflesUsed
            return when {
                assists == 0 -> 3
                assists <= 2 -> 2
                else -> 1
            }
        }
        val remainingFraction = (timeLimitMs - elapsedMs).coerceAtLeast(0).toDouble() / timeLimitMs
        val base = when {
            remainingFraction >= 0.45 -> 3
            remainingFraction >= 0.2 -> 2
            else -> 1
        }
        // Heavy hint usage caps the rating at two stars.
        return if (hintsUsed > 3) minOf(base, 2) else base
    }
}
