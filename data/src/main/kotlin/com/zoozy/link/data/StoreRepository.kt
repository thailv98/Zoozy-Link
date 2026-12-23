package com.zoozy.link.data

import android.app.Activity
import com.zoozy.link.core.billing.BillingConnectionState
import com.zoozy.link.core.billing.LaunchResult
import com.zoozy.link.core.billing.PlayBillingGateway
import com.zoozy.link.core.billing.ProcessResult
import com.zoozy.link.core.billing.PurchaseEvent
import com.zoozy.link.core.billing.PurchaseProcessor
import com.zoozy.link.core.billing.StoreProduct
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** User-facing outcome of store activity, shown as snackbars or dialogs. */
sealed interface StoreMessage {
    data class Delivered(val productId: String) : StoreMessage
    data class Pending(val productId: String) : StoreMessage
    data object Canceled : StoreMessage
    data object AlreadyOwned : StoreMessage
    data class Error(val message: String) : StoreMessage
    data class Restored(val count: Int) : StoreMessage
}

/**
 * Coordinates the Play gateway with verified processing. Purchase callbacks are never trusted on
 * their own: every purchase goes through [PurchaseProcessor] which verifies before granting.
 */
class StoreRepository(
    private val gateway: PlayBillingGateway,
    private val processor: PurchaseProcessor,
    private val scope: CoroutineScope,
    /** False when no Play license key is configured; purchases are then disabled with an explanation. */
    val purchasesEnabled: Boolean,
) {
    val connection: StateFlow<BillingConnectionState> = gateway.state
    val products: StateFlow<Map<String, StoreProduct>> = gateway.products

    private val _messages = MutableSharedFlow<StoreMessage>(extraBufferCapacity = 8, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val messages: SharedFlow<StoreMessage> = _messages.asSharedFlow()

    private val syncMutex = Mutex()

    init {
        scope.launch {
            gateway.events.collect { event ->
                when (event) {
                    is PurchaseEvent.Updated -> event.purchases.forEach { report(processor.process(it)) }
                    PurchaseEvent.Canceled -> _messages.emit(StoreMessage.Canceled)
                    PurchaseEvent.AlreadyOwned -> {
                        _messages.emit(StoreMessage.AlreadyOwned)
                        sync()
                    }
                    is PurchaseEvent.Failed -> _messages.emit(StoreMessage.Error(event.message))
                }
            }
        }
    }

    /** Connects, loads products and reconciles owned purchases (restore + retry of unfinished ones). */
    suspend fun sync(userInitiated: Boolean = false): Boolean = syncMutex.withLock {
        if (!gateway.connect()) {
            if (userInitiated) _messages.emit(StoreMessage.Error("Google Play is not available right now."))
            return false
        }
        gateway.refreshProducts()
        val owned = gateway.queryOwned()
        if (owned == null) {
            if (userInitiated) _messages.emit(StoreMessage.Error("Could not check your purchases. Please try again."))
            return false
        }
        val results = processor.reconcile(owned)
        results.forEach { if (it is ProcessResult.Granted) report(it) }
        if (userInitiated) {
            _messages.emit(StoreMessage.Restored(results.count { it is ProcessResult.Granted || it is ProcessResult.AlreadyProcessed }))
        }
        true
    }

    fun purchase(activity: Activity, productId: String, accountId: String?) {
        if (!purchasesEnabled) {
            _messages.tryEmit(StoreMessage.Error("Purchases are not configured for this build."))
            return
        }
        scope.launch {
            if (gateway.products.value[productId] == null) sync()
            when (val result = gateway.launchPurchase(activity, productId, accountId)) {
                LaunchResult.Launched -> Unit
                is LaunchResult.Failed -> _messages.emit(StoreMessage.Error(result.message))
            }
        }
    }

    private suspend fun report(result: ProcessResult) {
        when (result) {
            is ProcessResult.Granted -> _messages.emit(StoreMessage.Delivered(result.productId))
            is ProcessResult.Pending -> _messages.emit(StoreMessage.Pending(result.productId))
            is ProcessResult.Rejected -> _messages.emit(StoreMessage.Error("We could not verify this purchase."))
            is ProcessResult.RetryLater -> _messages.emit(StoreMessage.Error("Purchase received. It will be delivered as soon as it can be confirmed."))
            is ProcessResult.AlreadyProcessed, is ProcessResult.UnknownProduct -> Unit
        }
    }
}
