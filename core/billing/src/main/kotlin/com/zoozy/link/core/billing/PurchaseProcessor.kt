package com.zoozy.link.core.billing

/** Operations the processor needs from Google Play once a purchase is verified. */
interface BillingOperations {
    suspend fun consume(purchaseToken: String): Boolean
    suspend fun acknowledge(purchaseToken: String): Boolean
}

/** Persistent ledger of purchase tokens and entitlements. Implementations must be transactional. */
interface EntitlementStore {
    suspend fun stateOf(purchaseToken: String): PurchaseRecordState?
    suspend fun recordState(purchase: VerifiablePurchase, productId: String, state: PurchaseRecordState)

    /**
     * Credits [grant] exactly once for [purchase] and marks it GRANTED in the same transaction.
     * Returns false when the token was already credited.
     */
    suspend fun grantConsumable(purchase: VerifiablePurchase, productId: String, grant: ProductGrant): Boolean

    suspend fun setEntitlement(productId: String, active: Boolean, purchaseToken: String?)
    suspend fun activeEntitlements(): Set<String>
}

sealed interface ProcessResult {
    data class Granted(val productId: String) : ProcessResult
    data class Pending(val productId: String) : ProcessResult
    data class AlreadyProcessed(val productId: String) : ProcessResult
    data class Rejected(val productId: String, val reason: String) : ProcessResult

    /** Something transient failed; the purchase stays with Play and is retried on the next sync. */
    data class RetryLater(val productId: String, val reason: String) : ProcessResult
    data class UnknownProduct(val productIds: List<String>) : ProcessResult
}

/**
 * Turns Play purchases into in-game goods, safely:
 *  - nothing is granted before verification succeeds,
 *  - each purchase token is credited at most once (ledger reference + record state),
 *  - consumables are credited before consumption, so a crash can never lose a paid purchase,
 *  - non-consumables become active only after Play confirms acknowledgement,
 *  - pending purchases are recorded and granted later when Play reports them as purchased.
 */
class PurchaseProcessor(
    private val operations: BillingOperations,
    private val verifier: PurchaseVerifier,
    private val store: EntitlementStore,
) {

    suspend fun process(purchase: VerifiablePurchase): ProcessResult {
        val product = purchase.productIds.firstNotNullOfOrNull { BillingProducts.find(it) }
            ?: return ProcessResult.UnknownProduct(purchase.productIds)
        val productId = product.id

        when (purchase.status) {
            PurchaseStatus.PENDING -> {
                if (store.stateOf(purchase.purchaseToken) == null) {
                    store.recordState(purchase, productId, PurchaseRecordState.PENDING)
                }
                return ProcessResult.Pending(productId)
            }
            PurchaseStatus.UNSPECIFIED -> return ProcessResult.RetryLater(productId, "Unspecified purchase state")
            PurchaseStatus.PURCHASED -> Unit
        }

        val existing = store.stateOf(purchase.purchaseToken)
        if (existing == PurchaseRecordState.COMPLETED && (product.kind == ProductKind.CONSUMABLE || purchase.acknowledged)) {
            if (product.kind == ProductKind.NON_CONSUMABLE) store.setEntitlement(productId, true, purchase.purchaseToken)
            return ProcessResult.AlreadyProcessed(productId)
        }
        if (existing == PurchaseRecordState.REVOKED) {
            return ProcessResult.Rejected(productId, "Purchase was revoked")
        }

        when (val verification = verifier.verify(purchase)) {
            VerificationResult.Valid -> Unit
            is VerificationResult.Invalid -> {
                store.recordState(purchase, productId, PurchaseRecordState.REJECTED)
                return ProcessResult.Rejected(productId, verification.reason)
            }
            is VerificationResult.Unavailable -> return ProcessResult.RetryLater(productId, verification.reason)
        }

        return when (product.kind) {
            ProductKind.CONSUMABLE -> {
                val credited = store.grantConsumable(purchase, productId, product.grant.times(purchase.quantity))
                if (!operations.consume(purchase.purchaseToken)) {
                    // Goods are already credited (idempotently); consumption is retried on next sync.
                    return if (credited) ProcessResult.Granted(productId) else ProcessResult.RetryLater(productId, "Consume failed")
                }
                store.recordState(purchase, productId, PurchaseRecordState.COMPLETED)
                if (credited) ProcessResult.Granted(productId) else ProcessResult.AlreadyProcessed(productId)
            }
            ProductKind.NON_CONSUMABLE -> {
                if (!purchase.acknowledged && !operations.acknowledge(purchase.purchaseToken)) {
                    return ProcessResult.RetryLater(productId, "Acknowledgement failed")
                }
                val wasActive = productId in store.activeEntitlements()
                store.setEntitlement(productId, true, purchase.purchaseToken)
                store.recordState(purchase, productId, PurchaseRecordState.COMPLETED)
                if (wasActive) ProcessResult.AlreadyProcessed(productId) else ProcessResult.Granted(productId)
            }
        }
    }

    /**
     * Restores purchases from a successful Play query. Owned items are (re)processed, and
     * non-consumable entitlements that Play no longer reports (refunds, revocations) are disabled.
     */
    suspend fun reconcile(owned: List<VerifiablePurchase>): List<ProcessResult> {
        val results = owned.map { process(it) }
        val ownedNonConsumables = owned
            .filter { it.status == PurchaseStatus.PURCHASED }
            .flatMap { it.productIds }
            .filter { BillingProducts.find(it)?.kind == ProductKind.NON_CONSUMABLE }
            .toSet()
        for (productId in store.activeEntitlements()) {
            if (productId !in ownedNonConsumables) store.setEntitlement(productId, false, null)
        }
        return results
    }

    private fun ProductGrant.times(quantity: Int): ProductGrant {
        val q = quantity.coerceAtLeast(1)
        return ProductGrant(coins * q, hints * q, shuffles * q)
    }
}
