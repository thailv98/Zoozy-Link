package com.zoozy.link.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface LevelProgressDao {
    @Query("SELECT * FROM level_progress ORDER BY level")
    fun observeAll(): Flow<List<LevelProgressEntity>>

    @Query("SELECT * FROM level_progress WHERE level = :level")
    suspend fun get(level: Int): LevelProgressEntity?

    @Upsert
    suspend fun upsert(entity: LevelProgressEntity)

    @Query("SELECT COALESCE(MAX(level), 0) FROM level_progress WHERE stars > 0")
    fun observeHighestCleared(): Flow<Int>

    @Query("SELECT COALESCE(MAX(level), 0) FROM level_progress WHERE stars > 0")
    suspend fun highestCleared(): Int
}

@Dao
interface GameSessionDao {
    @Query("SELECT * FROM game_session WHERE mode = :mode")
    suspend fun get(mode: String): GameSessionEntity?

    @Query("SELECT * FROM game_session ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<GameSessionEntity>>

    @Upsert
    suspend fun upsert(entity: GameSessionEntity)

    @Query("DELETE FROM game_session WHERE mode = :mode")
    suspend fun delete(mode: String)
}

@Dao
interface WalletDao {
    @Query("SELECT * FROM wallet WHERE id = 0")
    fun observe(): Flow<WalletEntity?>

    @Query("SELECT * FROM wallet WHERE id = 0")
    suspend fun get(): WalletEntity?

    @Upsert
    suspend fun upsert(entity: WalletEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLedger(entry: LedgerEntryEntity): Long

    @Query("SELECT COUNT(*) FROM wallet_ledger WHERE reference = :reference")
    suspend fun countReference(reference: String): Int

    @Query("SELECT * FROM wallet_ledger ORDER BY id DESC LIMIT :limit")
    suspend fun recentLedger(limit: Int): List<LedgerEntryEntity>
}

@Dao
interface StatsDao {
    @Query("SELECT * FROM player_stats")
    fun observeAll(): Flow<List<StatEntity>>

    @Query("SELECT * FROM player_stats")
    suspend fun getAll(): List<StatEntity>

    @Query("SELECT * FROM player_stats WHERE `key` = :key")
    suspend fun get(key: String): StatEntity?

    @Upsert
    suspend fun upsert(entity: StatEntity)
}

@Dao
interface MissionDao {
    @Query("SELECT * FROM mission_progress WHERE epochDay = :epochDay")
    fun observeForDay(epochDay: Long): Flow<List<MissionProgressEntity>>

    @Query("SELECT * FROM mission_progress WHERE epochDay = :epochDay")
    suspend fun getForDay(epochDay: Long): List<MissionProgressEntity>

    @Query("SELECT * FROM mission_progress WHERE id = :id")
    suspend fun get(id: String): MissionProgressEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(entities: List<MissionProgressEntity>)

    @Upsert
    suspend fun upsert(entity: MissionProgressEntity)

    @Query("DELETE FROM mission_progress WHERE epochDay < :epochDay")
    suspend fun deleteBefore(epochDay: Long)
}

@Dao
interface AchievementDao {
    @Query("SELECT * FROM achievement_claims")
    fun observeClaims(): Flow<List<AchievementClaimEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertClaim(entity: AchievementClaimEntity): Long
}

@Dao
interface UnlockDao {
    @Query("SELECT * FROM unlocks")
    fun observeAll(): Flow<List<UnlockEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entity: UnlockEntity): Long

    @Query("SELECT COUNT(*) FROM unlocks WHERE itemId = :itemId")
    suspend fun count(itemId: String): Int
}

@Dao
interface PurchaseDao {
    @Query("SELECT * FROM purchase_records WHERE purchaseToken = :token")
    suspend fun get(token: String): PurchaseRecordEntity?

    @Upsert
    suspend fun upsert(entity: PurchaseRecordEntity)

    @Query("SELECT * FROM purchase_records ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<PurchaseRecordEntity>>

    @Query("SELECT * FROM entitlements")
    fun observeEntitlements(): Flow<List<EntitlementEntity>>

    @Query("SELECT * FROM entitlements")
    suspend fun getEntitlements(): List<EntitlementEntity>

    @Upsert
    suspend fun upsertEntitlement(entity: EntitlementEntity)
}

@Dao
interface DailyChallengeDao {
    @Query("SELECT * FROM daily_challenge WHERE epochDay = :epochDay")
    fun observe(epochDay: Long): Flow<DailyChallengeEntity?>

    @Query("SELECT * FROM daily_challenge WHERE epochDay = :epochDay")
    suspend fun get(epochDay: Long): DailyChallengeEntity?

    @Upsert
    suspend fun upsert(entity: DailyChallengeEntity)

    @Query("SELECT COUNT(*) FROM daily_challenge WHERE won = 1")
    fun observeWins(): Flow<Int>
}
