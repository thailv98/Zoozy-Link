package com.zoozy.link.core.billing

/** In-app products configured in Google Play Console. Ids must match the console exactly. */
enum class ProductKind { CONSUMABLE, NON_CONSUMABLE }

/** What a product grants once a purchase has been verified. */
data class ProductGrant(val coins: Int = 0, val hints: Int = 0, val shuffles: Int = 0)

data class ProductDefinition(val id: String, val kind: ProductKind, val grant: ProductGrant)

object BillingProducts {
    const val COIN_500 = "coin_500"
    const val COIN_1500 = "coin_1500"
    const val COIN_5000 = "coin_5000"
    const val HINT_BUNDLE = "hint_bundle"
    const val THEME_BUNDLE = "theme_bundle"
    const val PREMIUM_UNLOCK = "premium_unlock"

    val all: List<ProductDefinition> = listOf(
        ProductDefinition(COIN_500, ProductKind.CONSUMABLE, ProductGrant(coins = 500)),
        ProductDefinition(COIN_1500, ProductKind.CONSUMABLE, ProductGrant(coins = 1500)),
        ProductDefinition(COIN_5000, ProductKind.CONSUMABLE, ProductGrant(coins = 5000)),
        ProductDefinition(HINT_BUNDLE, ProductKind.CONSUMABLE, ProductGrant(hints = 15, shuffles = 10)),
        ProductDefinition(THEME_BUNDLE, ProductKind.NON_CONSUMABLE, ProductGrant()),
        ProductDefinition(PREMIUM_UNLOCK, ProductKind.NON_CONSUMABLE, ProductGrant()),
    )

    fun find(id: String): ProductDefinition? = all.firstOrNull { it.id == id }
}

/** Store listing data returned by Google Play. The price string is always Play's localized value. */
data class StoreProduct(
    val id: String,
    val title: String,
    val description: String,
    val formattedPrice: String,
    val kind: ProductKind,
)

enum class PurchaseStatus { PURCHASED, PENDING, UNSPECIFIED }

/** A billing-library independent view of a purchase so the processing logic can be unit tested. */
data class VerifiablePurchase(
    val productIds: List<String>,
    val purchaseToken: String,
    val orderId: String?,
    val status: PurchaseStatus,
    val acknowledged: Boolean,
    val originalJson: String,
    val signature: String,
    val quantity: Int,
    val purchaseTime: Long,
)

/** Lifecycle of a purchase token inside the app, persisted for duplicate protection. */
enum class PurchaseRecordState { PENDING, REJECTED, GRANTED, COMPLETED, REVOKED }

sealed interface BillingConnectionState {
    data object Disconnected : BillingConnectionState
    data object Connecting : BillingConnectionState
    data object Connected : BillingConnectionState
    data class Unavailable(val message: String) : BillingConnectionState
}

sealed interface PurchaseEvent {
    data class Updated(val purchases: List<VerifiablePurchase>) : PurchaseEvent
    data object Canceled : PurchaseEvent
    data object AlreadyOwned : PurchaseEvent
    data class Failed(val message: String) : PurchaseEvent
}

sealed interface LaunchResult {
    data object Launched : LaunchResult
    data class Failed(val message: String) : LaunchResult
}
