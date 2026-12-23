package com.zoozy.link.data

import androidx.room.withTransaction
import com.zoozy.link.core.billing.BillingProducts
import com.zoozy.link.core.billing.EntitlementStore
import com.zoozy.link.core.billing.ProductGrant
import com.zoozy.link.core.billing.PurchaseRecordState
import com.zoozy.link.core.billing.VerifiablePurchase
import com.zoozy.link.core.common.TimeProvider
import com.zoozy.link.core.database.EntitlementEntity
import com.zoozy.link.core.database.PurchaseRecordEntity
import com.zoozy.link.core.database.ZoozyDatabase
import com.zoozy.link.game.engine.economy.Reward
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Entitlements the game cares about, derived only from verified, acknowledged purchases. */
data class Entitlements(val premium: Boolean, val themeBundle: Boolean, val pendingProducts: Set<String> = emptySet())

/** Room-backed purchase ledger implementing the billing module's [EntitlementStore]. */
class EntitlementRepository(
    private val db: ZoozyDatabase,
    private val wallet: WalletRepository,
    private val time: TimeProvider,
) : EntitlementStore {

    private val dao = db.purchaseDao()

    val entitlements: Flow<Entitlements> = dao.observeEntitlements().map { list ->
        val active = list.filter { it.active }.map { it.productId }.toSet()
        Entitlements(premium = BillingProducts.PREMIUM_UNLOCK in active, themeBundle = BillingProducts.THEME_BUNDLE in active)
    }.distinctUntilChanged()

    val pendingProducts: Flow<Set<String>> = dao.observeAll().map { records ->
        records.filter { it.state == PurchaseRecordState.PENDING.name }.map { it.productId }.toSet()
    }

    override suspend fun stateOf(purchaseToken: String): PurchaseRecordState? =
        dao.get(purchaseToken)?.state?.let { s -> PurchaseRecordState.entries.firstOrNull { it.name == s } }

    override suspend fun recordState(purchase: VerifiablePurchase, productId: String, state: PurchaseRecordState) {
        dao.upsert(record(purchase, productId, state))
    }

    override suspend fun grantConsumable(purchase: VerifiablePurchase, productId: String, grant: ProductGrant): Boolean =
        db.withTransaction {
            val credited = wallet.grantInTransaction(
                Reward(coins = grant.coins, hints = grant.hints, shuffles = grant.shuffles),
                reason = "purchase_$productId",
                reference = "purchase:${purchase.purchaseToken}",
            )
            val existing = stateOf(purchase.purchaseToken)
            if (existing != PurchaseRecordState.COMPLETED) {
                dao.upsert(record(purchase, productId, PurchaseRecordState.GRANTED))
            }
            credited
        }

    override suspend fun setEntitlement(productId: String, active: Boolean, purchaseToken: String?) {
        dao.upsertEntitlement(EntitlementEntity(productId, active, purchaseToken, time.nowMillis()))
    }

    override suspend fun activeEntitlements(): Set<String> =
        dao.getEntitlements().filter { it.active }.map { it.productId }.toSet()

    private fun record(purchase: VerifiablePurchase, productId: String, state: PurchaseRecordState) = PurchaseRecordEntity(
        purchaseToken = purchase.purchaseToken,
        productId = productId,
        orderId = purchase.orderId,
        state = state.name,
        purchaseTime = purchase.purchaseTime,
        quantity = purchase.quantity,
        updatedAt = time.nowMillis(),
    )
}
