package com.zoozy.link.game.engine.progress

import com.zoozy.link.game.engine.economy.Reward

data class AchievementDefinition(
    val id: String,
    val title: String,
    val description: String,
    val stat: StatKey,
    val threshold: Long,
    val reward: Reward,
)

object Achievements {
    val all: List<AchievementDefinition> = listOf(
        AchievementDefinition("first_steps", "First Steps", "Complete your first level", StatKey.LEVELS_COMPLETED, 1, Reward(coins = 50)),
        AchievementDefinition("explorer", "Meadow Explorer", "Complete 30 levels", StatKey.LEVELS_COMPLETED, 30, Reward(coins = 200, hints = 2)),
        AchievementDefinition("adventurer", "Adventurer", "Complete 100 levels", StatKey.LEVELS_COMPLETED, 100, Reward(coins = 500, hints = 3)),
        AchievementDefinition("legend", "Zoozy Legend", "Complete all 300 levels", StatKey.LEVELS_COMPLETED, 300, Reward(coins = 2000, hints = 10, shuffles = 10)),
        AchievementDefinition("pair_100", "Matchmaker", "Match 100 pairs", StatKey.PAIRS_MATCHED, 100, Reward(coins = 80)),
        AchievementDefinition("pair_1000", "Link Master", "Match 1,000 pairs", StatKey.PAIRS_MATCHED, 1_000, Reward(coins = 300, shuffles = 2)),
        AchievementDefinition("pair_5000", "Link Virtuoso", "Match 5,000 pairs", StatKey.PAIRS_MATCHED, 5_000, Reward(coins = 800, hints = 5)),
        AchievementDefinition("stars_30", "Star Collector", "Earn 30 stars", StatKey.TOTAL_STARS, 30, Reward(coins = 150)),
        AchievementDefinition("stars_300", "Constellation", "Earn 300 stars", StatKey.TOTAL_STARS, 300, Reward(coins = 600, hints = 3)),
        AchievementDefinition("three_star_10", "Shining Bright", "Get 3 stars on 10 levels", StatKey.THREE_STAR_LEVELS, 10, Reward(coins = 150)),
        AchievementDefinition("three_star_100", "Superstar", "Get 3 stars on 100 levels", StatKey.THREE_STAR_LEVELS, 100, Reward(coins = 700, hints = 4)),
        AchievementDefinition("combo_5", "On a Roll", "Reach a x5 combo", StatKey.BEST_COMBO, 5, Reward(coins = 80)),
        AchievementDefinition("combo_10", "Combo King", "Reach a x10 combo", StatKey.BEST_COMBO, 10, Reward(coins = 250, hints = 1)),
        AchievementDefinition("perfect_10", "No Help Needed", "Clear 10 levels without hints or shuffles", StatKey.PERFECT_CLEARS, 10, Reward(coins = 200)),
        AchievementDefinition("timed_score", "Speed Demon", "Score 3,000 in Timed Challenge", StatKey.TIMED_BEST_SCORE, 3_000, Reward(coins = 250)),
        AchievementDefinition("timed_stage", "Marathon", "Reach stage 5 in Timed Challenge", StatKey.TIMED_BEST_STAGE, 5, Reward(coins = 300, shuffles = 2)),
        AchievementDefinition("relax_10", "Zen Garden", "Finish 10 Relax boards", StatKey.RELAX_GAMES, 10, Reward(coins = 150)),
        AchievementDefinition("daily_7", "Daily Devotee", "Win 7 Daily Challenges", StatKey.DAILY_WINS, 7, Reward(coins = 300, hints = 2)),
        AchievementDefinition("streak_7", "Loyal Friend", "Reach a 7-day login streak", StatKey.LONGEST_STREAK, 7, Reward(coins = 200)),
        AchievementDefinition("coins_10000", "Treasure Hoarder", "Earn 10,000 coins", StatKey.COINS_EARNED, 10_000, Reward(coins = 500)),
    )

    fun isUnlocked(def: AchievementDefinition, stats: Map<StatKey, Long>): Boolean = (stats[def.stat] ?: 0) >= def.threshold

    fun progressFraction(def: AchievementDefinition, stats: Map<StatKey, Long>): Float =
        ((stats[def.stat] ?: 0).toFloat() / def.threshold).coerceIn(0f, 1f)
}
