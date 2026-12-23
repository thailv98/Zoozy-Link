package com.zoozy.link.game.engine

import com.google.common.truth.Truth.assertThat
import com.zoozy.link.game.engine.economy.ContentCatalog
import com.zoozy.link.game.engine.economy.DailyRewards
import com.zoozy.link.game.engine.economy.Economy
import com.zoozy.link.game.engine.economy.Reward
import com.zoozy.link.game.engine.economy.UnlockRule
import com.zoozy.link.game.engine.progress.Achievements
import com.zoozy.link.game.engine.progress.DailyMissions
import com.zoozy.link.game.engine.progress.GameResult
import com.zoozy.link.game.engine.progress.MissionType
import com.zoozy.link.game.engine.progress.StatKey
import com.zoozy.link.game.engine.progress.StatsRules
import com.zoozy.link.game.engine.scoring.Scoring
import com.zoozy.link.game.engine.session.GameMode
import org.junit.Test
import java.time.LocalDate

class EconomyAndProgressTest {

    private fun result(mode: GameMode = GameMode.CLASSIC, won: Boolean = true, stars: Int = 3, first: Boolean = true, prev: Int = 0) =
        GameResult(mode, 5, won, 1200, stars, 18, 4, 0, 0, 40_000, 0, first, prev)

    @Test
    fun comboResetsOutsideWindow() {
        assertThat(Scoring.nextCombo(0, null)).isEqualTo(1)
        assertThat(Scoring.nextCombo(3, 1_000)).isEqualTo(4)
        assertThat(Scoring.nextCombo(3, Scoring.COMBO_WINDOW_MS + 1)).isEqualTo(1)
    }

    @Test
    fun matchPointsScaleWithComboAndCap() {
        assertThat(Scoring.matchPoints(1, 0)).isEqualTo(10)
        assertThat(Scoring.matchPoints(3, 2)).isEqualTo(34)
        assertThat(Scoring.matchPoints(50, 0)).isEqualTo(Scoring.BASE_MATCH_POINTS * Scoring.MAX_COMBO_MULTIPLIER)
    }

    @Test
    fun starThresholds() {
        assertThat(Scoring.stars(100_000, 40_000, 0, 0)).isEqualTo(3)
        assertThat(Scoring.stars(100_000, 70_000, 0, 0)).isEqualTo(2)
        assertThat(Scoring.stars(100_000, 95_000, 0, 0)).isEqualTo(1)
        assertThat(Scoring.stars(100_000, 10_000, 5, 0)).isEqualTo(2)
        assertThat(Scoring.stars(null, 0, 0, 0)).isEqualTo(3)
        assertThat(Scoring.stars(null, 0, 2, 2)).isEqualTo(1)
    }

    @Test
    fun completionBonusRewardsTimeAndNoHints() {
        assertThat(Scoring.completionBonus(10, 0)).isEqualTo(150)
        assertThat(Scoring.completionBonus(10, 2)).isEqualTo(50)
        assertThat(Scoring.completionBonus(-5, 2)).isEqualTo(0)
    }

    @Test
    fun levelCoinsFavorFirstClearAndPremium() {
        val first = Economy.levelCoins(1, 3, firstClear = true, improvedStars = 0, premium = false)
        val replay = Economy.levelCoins(1, 3, firstClear = false, improvedStars = 0, premium = false)
        val premium = Economy.levelCoins(1, 3, firstClear = true, improvedStars = 0, premium = true)
        assertThat(first).isGreaterThan(replay)
        assertThat(premium).isGreaterThan(first)
        assertThat(Economy.levelCoins(250, 3, true, 0, false)).isGreaterThan(first)
    }

    @Test
    fun dailyRewardStreakRules() {
        assertThat(DailyRewards.nextStreak(null, 0, 100)).isEqualTo(1)
        assertThat(DailyRewards.nextStreak(99, 3, 100)).isEqualTo(4)
        assertThat(DailyRewards.nextStreak(100, 4, 100)).isNull()
        assertThat(DailyRewards.nextStreak(97, 6, 100)).isEqualTo(1)
        assertThat(DailyRewards.dayIndex(8)).isEqualTo(0)
        assertThat(DailyRewards.rewardFor(7, false).hints).isEqualTo(2)
        assertThat(DailyRewards.rewardFor(1, true).coins).isEqualTo(DailyRewards.cycle[0].coins + DailyRewards.premiumBonus.coins)
        assertThat(DailyRewards.streakMilestoneBonus(7).coins).isGreaterThan(0)
        assertThat(DailyRewards.streakMilestoneBonus(6)).isEqualTo(Reward())
    }

    @Test
    fun dailyChallengeRewardOnlyOncePerDay() {
        assertThat(Economy.dailyChallengeReward(won = true, firstWinToday = true, premium = false).coins).isEqualTo(200)
        assertThat(Economy.dailyChallengeReward(won = true, firstWinToday = false, premium = false).coins).isEqualTo(20)
        assertThat(Economy.dailyChallengeReward(won = false, firstWinToday = true, premium = false).isEmpty).isTrue()
    }

    @Test
    fun missionsAreStablePerDay() {
        val date = LocalDate.of(2026, 12, 23)
        val missions = DailyMissions.forDate(date)
        assertThat(missions).hasSize(3)
        assertThat(missions.map { it.type }.toSet()).hasSize(3)
        assertThat(DailyMissions.forDate(date)).isEqualTo(missions)
        missions.forEach { assertThat(it.reward.coins).isGreaterThan(0) }
    }

    @Test
    fun missionProgressAccumulatesAndTracksBestValues() {
        val r = result()
        assertThat(DailyMissions.progressFor(MissionType.MATCH_PAIRS, r)).isEqualTo(18)
        assertThat(DailyMissions.applyProgress(30, 18, 40)).isEqualTo(40)
        val combo = DailyMissions.progressFor(MissionType.REACH_COMBO, r)
        assertThat(DailyMissions.applyProgress(2, combo, 5)).isEqualTo(4)
        assertThat(DailyMissions.applyProgress(5, combo, 6)).isEqualTo(5)
        assertThat(DailyMissions.progressFor(MissionType.PLAY_TIMED, r)).isEqualTo(0)
    }

    @Test
    fun statsUpdatesForClassicWin() {
        val updates = StatsRules.updatesFor(result(), coinsEarned = 50)
        assertThat(updates[StatKey.LEVELS_COMPLETED]).isEqualTo(1)
        assertThat(updates[StatKey.THREE_STAR_LEVELS]).isEqualTo(1)
        assertThat(updates[StatKey.TOTAL_STARS]).isEqualTo(3)
        assertThat(updates[StatKey.PERFECT_CLEARS]).isEqualTo(1)
        val replay = StatsRules.updatesFor(result(first = false, prev = 2), coinsEarned = 10)
        assertThat(replay[StatKey.LEVELS_COMPLETED]).isNull()
        assertThat(replay[StatKey.TOTAL_STARS]).isEqualTo(1)
    }

    @Test
    fun statMergeSemantics() {
        assertThat(StatsRules.merge(StatKey.PAIRS_MATCHED, 10, 5)).isEqualTo(15)
        assertThat(StatsRules.merge(StatKey.BEST_COMBO, 7, 5)).isEqualTo(7)
        assertThat(StatsRules.merge(StatKey.FASTEST_CLEAR_MS, 30_000, 20_000)).isEqualTo(20_000)
        assertThat(StatsRules.merge(StatKey.FASTEST_CLEAR_MS, null, 20_000)).isEqualTo(20_000)
    }

    @Test
    fun achievementsUnlockAtThreshold() {
        val def = Achievements.all.first { it.id == "pair_100" }
        assertThat(Achievements.isUnlocked(def, mapOf(StatKey.PAIRS_MATCHED to 99))).isFalse()
        assertThat(Achievements.isUnlocked(def, mapOf(StatKey.PAIRS_MATCHED to 100))).isTrue()
        assertThat(Achievements.progressFraction(def, mapOf(StatKey.PAIRS_MATCHED to 50))).isWithin(0.001f).of(0.5f)
        assertThat(Achievements.all.map { it.id }.toSet()).hasSize(Achievements.all.size)
    }

    @Test
    fun contentCatalogProvidesEnoughAnimalsForLargestBoard() {
        val animals = ContentCatalog.tileAnimals("farm", setOf("farm", "forest"))
        assertThat(animals.size).isAtLeast(ContentCatalog.MAX_TILE_TYPES)
        assertThat(animals.first().packId).isEqualTo("farm")
        assertThat(ContentCatalog.tileAnimals("forest", setOf("forest")).first().packId).isEqualTo("forest")
        assertThat(ContentCatalog.animals.map { it.id }.toSet()).hasSize(ContentCatalog.animals.size)
    }

    @Test
    fun unlockRules() {
        assertThat(ContentCatalog.isUnlockedBy(UnlockRule.ReachLevel(40), 39, false, false, false)).isFalse()
        assertThat(ContentCatalog.isUnlockedBy(UnlockRule.ReachLevel(40), 40, false, false, false)).isTrue()
        assertThat(ContentCatalog.isUnlockedBy(UnlockRule.Premium, 300, false, true, true)).isFalse()
        assertThat(ContentCatalog.isUnlockedBy(UnlockRule.Premium, 0, true, false, false)).isTrue()
        assertThat(ContentCatalog.isUnlockedBy(UnlockRule.ThemeBundle, 0, false, true, false)).isTrue()
        assertThat(ContentCatalog.isUnlockedBy(UnlockRule.Coins(10), 0, false, false, true)).isTrue()
    }
}
