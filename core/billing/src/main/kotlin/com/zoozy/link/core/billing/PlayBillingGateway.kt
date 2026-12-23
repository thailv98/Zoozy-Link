package com.zoozy.link.core.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.resume

/** Thin wrapper over Google Play Billing Library 8 exposing coroutine-friendly operations. */
class PlayBillingGateway(context: Context) : BillingOperations {

    private val _state = MutableStateFlow<BillingConnectionState>(BillingConnectionState.Disconnected)
    val state: StateFlow<BillingConnectionState> = _state.asStateFlow()

    private val _products = MutableStateFlow<Map<String, StoreProduct>>(emptyMap())
    val products: StateFlow<Map<String, StoreProduct>> = _products.asStateFlow()

    private val _events = MutableSharedFlow<PurchaseEvent>(extraBufferCapacity = 16, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val events: SharedFlow<PurchaseEvent> = _events.asSharedFlow()

    private val productDetails = HashMap<String, ProductDetails>()
    private val connectMutex = Mutex()

    private val purchasesListener = PurchasesUpdatedListener { result, purchases ->
        val event = when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> PurchaseEvent.Updated(purchases.orEmpty().map { it.toVerifiable() })
            BillingClient.BillingResponseCode.USER_CANCELED -> PurchaseEvent.Canceled
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> PurchaseEvent.AlreadyOwned
            else -> PurchaseEvent.Failed(describe(result))
        }
        _events.tryEmit(event)
    }

    private val client: BillingClient = BillingClient.newBuilder(context.applicationContext)
        .setListener(purchasesListener)
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .enableAutoServiceReconnection()
        .build()

    /** Connects with exponential backoff. Returns true once the client is ready. */
    suspend fun connect(maxAttempts: Int = 4): Boolean = connectMutex.withLock {
        if (client.isReady) {
            _state.value = BillingConnectionState.Connected
            return true
        }
        var backoff = 1_000L
        repeat(maxAttempts) { attempt ->
            _state.value = BillingConnectionState.Connecting
            val result = startConnection()
            when (result.responseCode) {
                BillingClient.BillingResponseCode.OK -> {
                    _state.value = BillingConnectionState.Connected
                    return true
                }
                BillingClient.BillingResponseCode.BILLING_UNAVAILABLE,
                BillingClient.BillingResponseCode.FEATURE_NOT_SUPPORTED -> {
                    _state.value = BillingConnectionState.Unavailable("Google Play Billing is not available on this device")
                    return false
                }
            }
            if (attempt < maxAttempts - 1) {
                delay(backoff)
                backoff = (backoff * 2).coerceAtMost(16_000L)
            }
        }
        _state.value = BillingConnectionState.Unavailable("Could not reach Google Play. Check your connection and try again.")
        false
    }

    private suspend fun startConnection(): BillingResult = suspendCancellableCoroutine { cont ->
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (cont.isActive) cont.resume(result)
            }

            override fun onBillingServiceDisconnected() {
                // Auto service reconnection re-establishes the connection on the next request.
                _state.value = BillingConnectionState.Disconnected
            }
        })
    }

    private suspend fun ensureReady(): Boolean = client.isReady || connect()

    /** Loads localized listing data. Prices are never hardcoded; they always come from Play. */
    suspend fun refreshProducts(): Boolean {
        if (!ensureReady()) return false
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(
                BillingProducts.all.map {
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(it.id)
                        .setProductType(BillingClient.ProductType.INAPP)
                        .build()
                },
            )
            .build()
        return suspendCancellableCoroutine { cont ->
            client.queryProductDetailsAsync(params) { result, queryResult ->
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    val details = queryResult.productDetailsList
                    synchronized(productDetails) {
                        details.forEach { productDetails[it.productId] = it }
                    }
                    _products.value = details.mapNotNull { it.toStoreProduct() }.associateBy { it.id }
                    if (cont.isActive) cont.resume(true)
                } else {
                    if (cont.isActive) cont.resume(false)
                }
            }
        }
    }

    fun launchPurchase(activity: Activity, productId: String, obfuscatedAccountId: String?): LaunchResult {
        if (!client.isReady) return LaunchResult.Failed("Store is not connected yet")
        val details = synchronized(productDetails) { productDetails[productId] }
            ?: return LaunchResult.Failed("This item is not available right now")
        val productParams = BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(details).build()
        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParams))
            .apply { if (obfuscatedAccountId != null) setObfuscatedAccountId(obfuscatedAccountId) }
            .build()
        val result = client.launchBillingFlow(activity, flowParams)
        return if (result.responseCode == BillingClient.BillingResponseCode.OK) LaunchResult.Launched else LaunchResult.Failed(describe(result))
    }

    /** Owned one-time purchases, or null when Play could not be queried (never treat that as "none"). */
    suspend fun queryOwned(): List<VerifiablePurchase>? {
        if (!ensureReady()) return null
        val params = QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build()
        return suspendCancellableCoroutine { cont ->
            client.queryPurchasesAsync(params) { result, purchases ->
                val value = if (result.responseCode == BillingClient.BillingResponseCode.OK) purchases.map { it.toVerifiable() } else null
                if (cont.isActive) cont.resume(value)
            }
        }
    }

    override suspend fun consume(purchaseToken: String): Boolean {
        if (!ensureReady()) return false
        val params = ConsumeParams.newBuilder().setPurchaseToken(purchaseToken).build()
        return suspendCancellableCoroutine { cont ->
            client.consumeAsync(params) { result, _ ->
                if (cont.isActive) cont.resume(result.responseCode == BillingClient.BillingResponseCode.OK)
            }
        }
    }

    override suspend fun acknowledge(purchaseToken: String): Boolean {
        if (!ensureReady()) return false
        val params = AcknowledgePurchaseParams.newBuilder().setPurchaseToken(purchaseToken).build()
        return suspendCancellableCoroutine { cont ->
            client.acknowledgePurchase(params) { result ->
                if (cont.isActive) cont.resume(result.responseCode == BillingClient.BillingResponseCode.OK)
            }
        }
    }

    fun disconnect() {
        if (client.isReady) client.endConnection()
        _state.value = BillingConnectionState.Disconnected
    }

    private fun ProductDetails.toStoreProduct(): StoreProduct? {
        val definition = BillingProducts.find(productId) ?: return null
        val price = oneTimePurchaseOfferDetails?.formattedPrice ?: return null
        return StoreProduct(productId, name, description, price, definition.kind)
    }

    private fun Purchase.toVerifiable() = VerifiablePurchase(
        productIds = products,
        purchaseToken = purchaseToken,
        orderId = orderId,
        status = when (purchaseState) {
            Purchase.PurchaseState.PURCHASED -> PurchaseStatus.PURCHASED
            Purchase.PurchaseState.PENDING -> PurchaseStatus.PENDING
            else -> PurchaseStatus.UNSPECIFIED
        },
        acknowledged = isAcknowledged,
        originalJson = originalJson,
        signature = signature,
        quantity = quantity,
        purchaseTime = purchaseTime,
    )

    private fun describe(result: BillingResult): String = when (result.responseCode) {
        BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE,
        BillingClient.BillingResponseCode.SERVICE_DISCONNECTED,
        BillingClient.BillingResponseCode.NETWORK_ERROR -> "Google Play is unreachable. Please try again."
        BillingClient.BillingResponseCode.BILLING_UNAVAILABLE -> "Purchases are not available for this account or device."
        BillingClient.BillingResponseCode.ITEM_UNAVAILABLE -> "This item is not available right now."
        BillingClient.BillingResponseCode.DEVELOPER_ERROR -> "The store is not configured for this build."
        else -> "Purchase failed. Please try again."
    }
}
