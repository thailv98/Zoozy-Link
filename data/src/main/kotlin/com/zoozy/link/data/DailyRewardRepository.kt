package com.zoozy.link.data

import com.zoozy.link.core.common.TimeProvider
import com.zoozy.link.core.preferences.SettingsStore
import com.zoozy.link.game.engine.economy.DailyRewards
import com.zoozy.link.game.engine.economy.Reward
import com.zoozy.link.game.engine.progress.StatKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class DailyRewardState(
    val canClaim: Boolean,
    /** Streak value that applies to the next claim (or the current one if already claimed). */
    val streak: Int,
    val todayIndex: Int,
    val todayReward: Reward,
    val calendar: List<Reward>,
)

class DailyRewardRepository(
    private val settings: SettingsStore,
    private val wallet: WalletRepository,
    private val progress: ProgressRepository,
    private val time: TimeProvider,
) {
    private val mutex = Mutex()

    fun state(premium: Flow<Boolean>): Flow<DailyRewardState> = combine(settings.settings, premium) { s, isPremium ->
        val today = time.today().toEpochDay()
        val next = DailyRewards.nextStreak(s.lastDailyClaimEpochDay, s.dailyStreak, today)
        val streak = next ?: s.dailyStreak
        DailyRewardState(
            canClaim = next != null,
            streak = streak,
            todayIndex = DailyRewards.dayIndex(streak),
            todayReward = DailyRewards.rewardFor(streak, isPremium) + DailyRewards.streakMilestoneBonus(streak),
            calendar = DailyRewards.cycle.map { if (isPremium) it + DailyRewards.premiumBonus else it },
        )
    }

    /** Claims today's reward. The ledger reference makes double taps and clock tricks harmless. */
    suspend fun claim(premium: Boolean): Reward? = mutex.withLock {
        val s = settings.current()
        val today = time.today().toEpochDay()
        val streak = DailyRewards.nextStreak(s.lastDailyClaimEpochDay, s.dailyStreak, today) ?: return null
        val reward = DailyRewards.rewardFor(streak, premium) + DailyRewards.streakMilestoneBonus(streak)
        val granted = wallet.grant(reward, "daily_reward", "daily:$today")
        settings.recordDailyClaim(today, streak)
        progress.applyStats(mapOf(StatKey.LONGEST_STREAK to streak.toLong()))
        if (granted) reward else null
    }
}
