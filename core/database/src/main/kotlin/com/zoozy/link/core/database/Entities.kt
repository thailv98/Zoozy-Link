package com.zoozy.link.core.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "level_progress")
data class LevelProgressEntity(
    @PrimaryKey val level: Int,
    val stars: Int,
    val bestScore: Int,
    val bestTimeMs: Long,
    val plays: Int,
    val completedAt: Long,
)

/** One saved in-progress game per mode, stored as a versioned JSON snapshot. */
@Entity(tableName = "game_session")
data class GameSessionEntity(
    @PrimaryKey val mode: String,
    val snapshotJson: String,
    val updatedAt: Long,
)

@Entity(tableName = "wallet")
data class WalletEntity(
    @PrimaryKey val id: Int = SINGLETON_ID,
    val coins: Long,
    val hints: Int,
    val shuffles: Int,
) {
    companion object { const val SINGLETON_ID = 0 }
}

/**
 * Append-only ledger of balance changes. A unique [reference] makes grants idempotent: a purchase
 * token, reward claim id or mission id can only ever be credited once.
 */
@Entity(tableName = "wallet_ledger", indices = [Index(value = ["reference"], unique = true)])
data class LedgerEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val coins: Long,
    val hints: Int,
    val shuffles: Int,
    val reason: String,
    val reference: String?,
    val createdAt: Long,
)

@Entity(tableName = "player_stats")
data class StatEntity(
    @PrimaryKey val key: String,
    val value: Long,
)

@Entity(tableName = "mission_progress", indices = [Index("epochDay")])
data class MissionProgressEntity(
    @PrimaryKey val id: String,
    val epochDay: Long,
    val type: String,
    val target: Int,
    val progress: Int,
    val claimed: Boolean,
)

@Entity(tableName = "achievement_claims")
data class AchievementClaimEntity(
    @PrimaryKey val id: String,
    val claimedAt: Long,
)

/** Cosmetic items unlocked with coins. */
@Entity(tableName = "unlocks")
data class UnlockEntity(
    @PrimaryKey val itemId: String,
    val kind: String,
    val unlockedAt: Long,
)

/** Every Google Play purchase token seen by the app, for duplicate protection and auditing. */
@Entity(tableName = "purchase_records")
data class PurchaseRecordEntity(
    @PrimaryKey val purchaseToken: String,
    val productId: String,
    val orderId: String?,
    val state: String,
    val purchaseTime: Long,
    val quantity: Int,
    val updatedAt: Long,
)

/** Non-consumable ownership derived from verified purchases. */
@Entity(tableName = "entitlements")
data class EntitlementEntity(
    @PrimaryKey val productId: String,
    val active: Boolean,
    val purchaseToken: String?,
    val updatedAt: Long,
)

@Entity(tableName = "daily_challenge")
data class DailyChallengeEntity(
    @PrimaryKey val epochDay: Long,
    val won: Boolean,
    val bestScore: Int,
    val attempts: Int,
    val rewardClaimed: Boolean,
)
