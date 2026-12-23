package com.zoozy.link.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration

@Database(
    entities = [
        LevelProgressEntity::class,
        GameSessionEntity::class,
        WalletEntity::class,
        LedgerEntryEntity::class,
        StatEntity::class,
        MissionProgressEntity::class,
        AchievementClaimEntity::class,
        UnlockEntity::class,
        PurchaseRecordEntity::class,
        EntitlementEntity::class,
        DailyChallengeEntity::class,
    ],
    version = ZoozyDatabase.VERSION,
    exportSchema = true,
)
abstract class ZoozyDatabase : RoomDatabase() {
    abstract fun levelProgressDao(): LevelProgressDao
    abstract fun gameSessionDao(): GameSessionDao
    abstract fun walletDao(): WalletDao
    abstract fun statsDao(): StatsDao
    abstract fun missionDao(): MissionDao
    abstract fun achievementDao(): AchievementDao
    abstract fun unlockDao(): UnlockDao
    abstract fun purchaseDao(): PurchaseDao
    abstract fun dailyChallengeDao(): DailyChallengeDao

    companion object {
        const val VERSION = 1
        const val NAME = "zoozy_link.db"

        /**
         * Explicit migrations only. Destructive fallback is intentionally not enabled so that a
         * schema change can never silently wipe a player's progress or purchase records.
         */
        val MIGRATIONS: Array<Migration> = emptyArray()

        fun build(context: Context): ZoozyDatabase =
            Room.databaseBuilder(context.applicationContext, ZoozyDatabase::class.java, NAME)
                .addMigrations(*MIGRATIONS)
                .build()

        fun inMemory(context: Context): ZoozyDatabase =
            Room.inMemoryDatabaseBuilder(context.applicationContext, ZoozyDatabase::class.java)
                .allowMainThreadQueries()
                .build()
    }
}
