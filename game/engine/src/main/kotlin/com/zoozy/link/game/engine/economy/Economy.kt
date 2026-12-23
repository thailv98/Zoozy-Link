package com.zoozy.link.game.engine.economy

import com.zoozy.link.game.engine.session.GameMode

/** Inventory balances held by the player. */
data class Wallet(val coins: Long, val hints: Int, val shuffles: Int) {
    companion object {
        val STARTING = Wallet(coins = 250, hints = 3, shuffles = 3)
    }
}

/** A bundle of goods granted by rewards, purchases or missions. */
data class Reward(val coins: Int = 0, val hints: Int = 0, val shuffles: Int = 0) {
    operator fun plus(other: Reward) = Reward(coins + other.coins, hints + other.hints, shuffles + other.shuffles)
    val isEmpty: Boolean get() = coins == 0 && hints == 0 && shuffles == 0
}

/** Pure coin economy rules. Nothing here requires a purchase to progress. */
object Economy {
    const val HINT_PRICE_COINS = 120
    const val SHUFFLE_PRICE_COINS = 90
    const val HINT_PACK_SIZE = 3
    const val SHUFFLE_PACK_SIZE = 3
    const val HINT_PACK_PRICE = 300
    const val SHUFFLE_PACK_PRICE = 220

    /** Coins for clearing a classic level. Replays pay a smaller amount to keep the economy fair. */
    fun levelCoins(levelNumber: Int, stars: Int, firstClear: Boolean, improvedStars: Int, premium: Boolean): Int {
        val world = (levelNumber - 1) / 30
        val base = 20 + world * 4
        val starPart = stars.coerceIn(0, 3) * 10
        val raw = if (firstClear) base + starPart else (base / 3) + improvedStars * 15
        return if (premium) (raw * 1.25).toInt() else raw
    }

    fun timedCoins(score: Int, premium: Boolean): Int {
        val raw = (score / 40).coerceIn(5, 400)
        return if (premium) (raw * 1.25).toInt() else raw
    }

    fun relaxCoins(pairs: Int): Int = (pairs / 2).coerceIn(3, 40)

    fun dailyChallengeReward(won: Boolean, firstWinToday: Boolean, premium: Boolean): Reward = when {
        won && firstWinToday -> Reward(coins = if (premium) 250 else 200, hints = 1, shuffles = 1)
        won -> Reward(coins = 20)
        else -> Reward()
    }

    fun coinsFor(mode: GameMode, levelNumber: Int, stars: Int, firstClear: Boolean, improvedStars: Int, score: Int, pairs: Int, premium: Boolean): Int =
        when (mode) {
            GameMode.CLASSIC -> levelCoins(levelNumber, stars, firstClear, improvedStars, premium)
            GameMode.TIMED -> timedCoins(score, premium)
            GameMode.RELAX -> relaxCoins(pairs)
            GameMode.DAILY -> 0 // Granted separately through dailyChallengeReward.
        }
}

/** Seven-day login calendar. Premium players receive additional goods each day. */
object DailyRewards {
    val cycle: List<Reward> = listOf(
        Reward(coins = 50),
        Reward(coins = 75),
        Reward(coins = 100, hints = 1),
        Reward(coins = 125),
        Reward(coins = 150, shuffles = 1),
        Reward(coins = 200),
        Reward(coins = 300, hints = 2, shuffles = 2),
    )

    val premiumBonus = Reward(coins = 100, hints = 1)

    /** Day index (0-6) for the given streak length (1-based). */
    fun dayIndex(streak: Int): Int = ((streak - 1).coerceAtLeast(0)) % cycle.size

    fun rewardFor(streak: Int, premium: Boolean): Reward {
        val base = cycle[dayIndex(streak)]
        return if (premium) base + premiumBonus else base
    }

    /**
     * Streak after claiming on [todayEpochDay]. Consecutive days extend the streak; a missed day resets it.
     * Returns null if today's reward was already claimed.
     */
    fun nextStreak(lastClaimEpochDay: Long?, currentStreak: Int, todayEpochDay: Long): Int? = when {
        lastClaimEpochDay == null -> 1
        lastClaimEpochDay == todayEpochDay -> null
        lastClaimEpochDay == todayEpochDay - 1 -> currentStreak + 1
        else -> 1
    }

    fun canClaim(lastClaimEpochDay: Long?, todayEpochDay: Long): Boolean = lastClaimEpochDay != todayEpochDay

    /** Bonus reward for long streaks, granted on every seventh consecutive day. */
    fun streakMilestoneBonus(streak: Int): Reward = if (streak > 0 && streak % 7 == 0) Reward(coins = 150 + (streak / 7).coerceAtMost(10) * 25) else Reward()
}
