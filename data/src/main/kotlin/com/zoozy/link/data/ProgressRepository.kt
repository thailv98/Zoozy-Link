package com.zoozy.link.data

import androidx.room.withTransaction
import com.zoozy.link.core.common.TimeProvider
import com.zoozy.link.core.database.AchievementClaimEntity
import com.zoozy.link.core.database.DailyChallengeEntity
import com.zoozy.link.core.database.LevelProgressEntity
import com.zoozy.link.core.database.MissionProgressEntity
import com.zoozy.link.core.database.StatEntity
import com.zoozy.link.core.database.ZoozyDatabase
import com.zoozy.link.game.engine.economy.Economy
import com.zoozy.link.game.engine.economy.Reward
import com.zoozy.link.game.engine.level.LevelCatalog
import com.zoozy.link.game.engine.progress.AchievementDefinition
import com.zoozy.link.game.engine.progress.Achievements
import com.zoozy.link.game.engine.progress.DailyMissions
import com.zoozy.link.game.engine.progress.GameResult
import com.zoozy.link.game.engine.progress.MissionDefinition
import com.zoozy.link.game.engine.progress.MissionType
import com.zoozy.link.game.engine.progress.StatKey
import com.zoozy.link.game.engine.progress.StatsRules
import com.zoozy.link.game.engine.session.GameMode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart

data class LevelProgress(val level: Int, val stars: Int, val bestScore: Int, val bestTimeMs: Long, val plays: Int)

data class MissionState(val definition: MissionDefinition, val progress: Int, val claimed: Boolean) {
    val complete: Boolean get() = progress >= definition.target
    val claimable: Boolean get() = complete && !claimed
}

enum class AchievementStatus { LOCKED, CLAIMABLE, CLAIMED }

data class AchievementState(val definition: AchievementDefinition, val progress: Float, val current: Long, val status: AchievementStatus)

data class DailyChallengeState(val epochDay: Long, val won: Boolean, val bestScore: Int, val attempts: Int)

/** Everything the result screen needs to celebrate a finished game. */
data class GameRewardSummary(
    val coins: Int,
    val extraReward: Reward,
    val stars: Int,
    val previousStars: Int,
    val newBest: Boolean,
    val newlyClaimableAchievements: List<AchievementDefinition>,
    val completedMissions: List<MissionDefinition>,
    val unlockedNextLevel: Int?,
)

@OptIn(ExperimentalCoroutinesApi::class)
class ProgressRepository(
    private val db: ZoozyDatabase,
    private val wallet: WalletRepository,
    private val time: TimeProvider,
) {
    private val levels = db.levelProgressDao()
    private val stats = db.statsDao()
    private val missions = db.missionDao()
    private val achievements = db.achievementDao()
    private val daily = db.dailyChallengeDao()

    val levelProgress: Flow<Map<Int, LevelProgress>> = levels.observeAll().map { list ->
        list.associate { it.level to LevelProgress(it.level, it.stars, it.bestScore, it.bestTimeMs, it.plays) }
    }

    val highestCleared: Flow<Int> = levels.observeHighestCleared()

    /** The level the player should play next (first uncleared level). */
    val nextLevel: Flow<Int> = highestCleared.map { (it + 1).coerceAtMost(LevelCatalog.TOTAL_LEVELS) }

    val statistics: Flow<Map<StatKey, Long>> = stats.observeAll().map { list ->
        list.mapNotNull { e -> StatKey.entries.firstOrNull { it.name == e.key }?.let { it to e.value } }.toMap()
    }

    fun isLevelUnlocked(level: Int, highest: Int): Boolean = level <= highest + 1

    val todayMissions: Flow<List<MissionState>> = flow { emit(ensureMissions()) }
        .flatMapLatest { day -> missions.observeForDay(day).map { entities -> toMissionStates(day, entities) } }

    val achievementStates: Flow<List<AchievementState>> = combine(statistics, achievements.observeClaims()) { s, claims ->
        val claimed = claims.map { it.id }.toSet()
        Achievements.all.map { def ->
            val status = when {
                def.id in claimed -> AchievementStatus.CLAIMED
                Achievements.isUnlocked(def, s) -> AchievementStatus.CLAIMABLE
                else -> AchievementStatus.LOCKED
            }
            AchievementState(def, Achievements.progressFraction(def, s), s[def.stat] ?: 0, status)
        }
    }

    val todayDailyChallenge: Flow<DailyChallengeState?> = flow { emit(time.today().toEpochDay()) }
        .flatMapLatest { day -> daily.observe(day).map { it?.let { e -> DailyChallengeState(e.epochDay, e.won, e.bestScore, e.attempts) } } }
        .onStart { emit(null) }

    suspend fun levelProgressFor(level: Int): LevelProgress? =
        levels.get(level)?.let { LevelProgress(it.level, it.stars, it.bestScore, it.bestTimeMs, it.plays) }

    suspend fun highestClearedNow(): Int = levels.highestCleared()

    suspend fun statisticsNow(): Map<StatKey, Long> = stats.getAll()
        .mapNotNull { e -> StatKey.entries.firstOrNull { it.name == e.key }?.let { it to e.value } }.toMap()

    private suspend fun ensureMissions(): Long {
        val today = time.today()
        val day = today.toEpochDay()
        val defs = DailyMissions.forDate(today)
        missions.insertIfAbsent(defs.map { MissionProgressEntity(it.id, day, it.type.name, it.target, 0, false) })
        missions.deleteBefore(day - 7)
        return day
    }

    private fun toMissionStates(day: Long, entities: List<MissionProgressEntity>): List<MissionState> {
        val defs = DailyMissions.forDate(java.time.LocalDate.ofEpochDay(day))
        val byId = entities.associateBy { it.id }
        return defs.map { def ->
            val e = byId[def.id]
            MissionState(def, e?.progress ?: 0, e?.claimed ?: false)
        }
    }

    /** Applies statistics to an arbitrary set of updates (used by streak tracking). */
    suspend fun applyStats(updates: Map<StatKey, Long>) = db.withTransaction { applyStatsInTransaction(updates) }

    private suspend fun applyStatsInTransaction(updates: Map<StatKey, Long>) {
        for ((key, value) in updates) {
            val current = stats.get(key.name)?.value
            stats.upsert(StatEntity(key.name, StatsRules.merge(key, current, value)))
        }
    }

    /**
     * Records a finished game atomically: level progress, statistics, mission progress, coin rewards
     * and daily challenge results either all apply or none do.
     */
    suspend fun recordGame(result: GameResult, premium: Boolean): GameRewardSummary {
        val day = ensureMissions()
        return db.withTransaction {
            val claimableBefore = claimableAchievementIds()

            var previousStars = 0
            var newBest = false
            var unlockedNext: Int? = null
            var coins = 0
            var extra = Reward()

            when (result.mode) {
                GameMode.CLASSIC -> {
                    val existing = levels.get(result.levelNumber)
                    previousStars = existing?.stars ?: 0
                    if (result.won) {
                        val firstClear = previousStars == 0
                        val improved = (result.stars - previousStars).coerceAtLeast(0)
                        newBest = result.score > (existing?.bestScore ?: 0)
                        levels.upsert(
                            LevelProgressEntity(
                                level = result.levelNumber,
                                stars = maxOf(previousStars, result.stars),
                                bestScore = maxOf(existing?.bestScore ?: 0, result.score),
                                bestTimeMs = existing?.bestTimeMs?.takeIf { it > 0 }?.let { minOf(it, result.elapsedMs) } ?: result.elapsedMs,
                                plays = (existing?.plays ?: 0) + 1,
                                completedAt = time.nowMillis(),
                            ),
                        )
                        coins = Economy.levelCoins(result.levelNumber, result.stars, firstClear, improved, premium)
                        if (firstClear && result.levelNumber < LevelCatalog.TOTAL_LEVELS) unlockedNext = result.levelNumber + 1
                    } else if (existing != null) {
                        levels.upsert(existing.copy(plays = existing.plays + 1))
                    }
                }
                GameMode.TIMED -> {
                    val best = stats.get(StatKey.TIMED_BEST_SCORE.name)?.value ?: 0
                    newBest = result.score > best
                    coins = Economy.timedCoins(result.score, premium)
                }
                GameMode.RELAX -> if (result.won) coins = Economy.relaxCoins(result.pairsMatched)
                GameMode.DAILY -> {
                    val existing = daily.get(day)
                    val firstWin = result.won && existing?.won != true
                    newBest = result.score > (existing?.bestScore ?: 0)
                    daily.upsert(
                        DailyChallengeEntity(
                            epochDay = day,
                            won = result.won || existing?.won == true,
                            bestScore = maxOf(result.score, existing?.bestScore ?: 0),
                            attempts = (existing?.attempts ?: 0) + 1,
                            rewardClaimed = existing?.rewardClaimed == true || firstWin,
                        ),
                    )
                    extra = Economy.dailyChallengeReward(result.won, firstWin, premium)
                }
            }

            val effective = result.copy(previousStars = previousStars, firstClear = result.mode == GameMode.CLASSIC && result.won && previousStars == 0)
            applyStatsInTransaction(StatsRules.updatesFor(effective, coinsEarned = 0))

            val completed = mutableListOf<MissionDefinition>()
            val defs = DailyMissions.forDate(java.time.LocalDate.ofEpochDay(day))
            for (def in defs) {
                val entity = missions.get(def.id) ?: continue
                if (entity.progress >= entity.target) continue
                val delta = DailyMissions.progressFor(def.type, effective)
                if (delta == 0) continue
                val updated = DailyMissions.applyProgress(entity.progress, delta, entity.target)
                missions.upsert(entity.copy(progress = updated))
                if (updated >= entity.target) completed += def
            }

            val total = Reward(coins = coins) + extra
            if (!total.isEmpty) wallet.grantInTransaction(total, "game_${result.mode.name.lowercase()}", null)

            val claimableAfter = claimableAchievementIds()
            val newAchievements = Achievements.all.filter { it.id in claimableAfter && it.id !in claimableBefore }

            GameRewardSummary(
                coins = coins,
                extraReward = extra,
                stars = if (result.mode == GameMode.CLASSIC && result.won) result.stars else 0,
                previousStars = previousStars,
                newBest = newBest,
                newlyClaimableAchievements = newAchievements,
                completedMissions = completed,
                unlockedNextLevel = unlockedNext,
            )
        }
    }

    private suspend fun claimableAchievementIds(): Set<String> {
        val s = statisticsNow()
        return Achievements.all.filter { Achievements.isUnlocked(it, s) }.map { it.id }.toSet()
    }

    /** Claims a completed mission's reward once. */
    suspend fun claimMission(id: String): Reward? = db.withTransaction {
        val entity = missions.get(id) ?: return@withTransaction null
        if (entity.claimed || entity.progress < entity.target) return@withTransaction null
        val def = DailyMissions.forDate(java.time.LocalDate.ofEpochDay(entity.epochDay)).firstOrNull { it.id == id }
            ?: return@withTransaction null
        missions.upsert(entity.copy(claimed = true))
        if (wallet.grantInTransaction(def.reward, "mission", "mission:$id")) def.reward else null
    }

    /** Claims an unlocked achievement's reward once. */
    suspend fun claimAchievement(id: String): Reward? = db.withTransaction {
        val def = Achievements.all.firstOrNull { it.id == id } ?: return@withTransaction null
        if (!Achievements.isUnlocked(def, statisticsNow())) return@withTransaction null
        if (achievements.insertClaim(AchievementClaimEntity(id, time.nowMillis())) == -1L) return@withTransaction null
        if (wallet.grantInTransaction(def.reward, "achievement", "achievement:$id")) def.reward else null
    }

    suspend fun missionTypes(): List<MissionType> = DailyMissions.forDate(time.today()).map { it.type }
}
