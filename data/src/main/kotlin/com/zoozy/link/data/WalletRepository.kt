package com.zoozy.link.data

import androidx.room.withTransaction
import com.zoozy.link.core.common.TimeProvider
import com.zoozy.link.core.database.LedgerEntryEntity
import com.zoozy.link.core.database.WalletEntity
import com.zoozy.link.core.database.ZoozyDatabase
import com.zoozy.link.game.engine.economy.Reward
import com.zoozy.link.game.engine.economy.Wallet
import com.zoozy.link.game.engine.progress.StatKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Coins, hints and shuffles. Every change is written to an append-only ledger inside the same
 * transaction as the balance update, and grants carrying a reference are applied at most once.
 */
class WalletRepository(
    private val db: ZoozyDatabase,
    private val time: TimeProvider,
) {
    private val dao = db.walletDao()

    val wallet: Flow<Wallet> = dao.observe().map { it?.toWallet() ?: Wallet.STARTING }

    suspend fun current(): Wallet = dao.get()?.toWallet() ?: Wallet.STARTING

    /** Grants [reward]. Returns false (and changes nothing) if [reference] was already credited. */
    suspend fun grant(reward: Reward, reason: String, reference: String? = null): Boolean =
        db.withTransaction { grantInTransaction(reward, reason, reference) }

    /** Must be called inside a transaction. Exposed for repositories that combine writes atomically. */
    internal suspend fun grantInTransaction(reward: Reward, reason: String, reference: String?): Boolean {
        if (reward.isEmpty && reference == null) return true
        if (reference != null && dao.countReference(reference) > 0) return false
        val entry = LedgerEntryEntity(
            coins = reward.coins.toLong(),
            hints = reward.hints,
            shuffles = reward.shuffles,
            reason = reason,
            reference = reference,
            createdAt = time.nowMillis(),
        )
        if (dao.insertLedger(entry) == -1L) return false
        val currentWallet = dao.get()?.toWallet() ?: Wallet.STARTING
        dao.upsert(
            WalletEntity(
                coins = currentWallet.coins + reward.coins,
                hints = currentWallet.hints + reward.hints,
                shuffles = currentWallet.shuffles + reward.shuffles,
            ),
        )
        if (reward.coins > 0) bumpStat(StatKey.COINS_EARNED, reward.coins.toLong())
        return true
    }

    /** Spends goods if the balance allows it. Returns false without changes when insufficient. */
    suspend fun spend(coins: Int = 0, hints: Int = 0, shuffles: Int = 0, reason: String): Boolean = db.withTransaction {
        val currentWallet = dao.get()?.toWallet() ?: Wallet.STARTING
        if (currentWallet.coins < coins || currentWallet.hints < hints || currentWallet.shuffles < shuffles) {
            return@withTransaction false
        }
        dao.insertLedger(
            LedgerEntryEntity(
                coins = -coins.toLong(), hints = -hints, shuffles = -shuffles,
                reason = reason, reference = null, createdAt = time.nowMillis(),
            ),
        )
        dao.upsert(WalletEntity(coins = currentWallet.coins - coins, hints = currentWallet.hints - hints, shuffles = currentWallet.shuffles - shuffles))
        if (coins > 0) bumpStat(StatKey.COINS_SPENT, coins.toLong())
        true
    }

    /** Exchanges coins for consumables in one atomic step. */
    suspend fun buyWithCoins(price: Int, hints: Int = 0, shuffles: Int = 0, reason: String): Boolean = db.withTransaction {
        val currentWallet = dao.get()?.toWallet() ?: Wallet.STARTING
        if (currentWallet.coins < price) return@withTransaction false
        dao.insertLedger(
            LedgerEntryEntity(
                coins = -price.toLong(), hints = hints, shuffles = shuffles,
                reason = reason, reference = null, createdAt = time.nowMillis(),
            ),
        )
        dao.upsert(WalletEntity(coins = currentWallet.coins - price, hints = currentWallet.hints + hints, shuffles = currentWallet.shuffles + shuffles))
        bumpStat(StatKey.COINS_SPENT, price.toLong())
        true
    }

    suspend fun hasReference(reference: String): Boolean = dao.countReference(reference) > 0

    private suspend fun bumpStat(key: StatKey, amount: Long) {
        val stats = db.statsDao()
        val existing = stats.get(key.name)?.value ?: 0
        stats.upsert(com.zoozy.link.core.database.StatEntity(key.name, existing + amount))
    }

    private fun WalletEntity.toWallet() = Wallet(coins, hints, shuffles)
}
