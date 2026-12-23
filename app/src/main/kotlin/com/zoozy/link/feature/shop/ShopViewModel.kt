package com.zoozy.link.feature.shop

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zoozy.link.core.audio.Sfx
import com.zoozy.link.core.audio.SoundEffects
import com.zoozy.link.core.billing.BillingConnectionState
import com.zoozy.link.core.billing.StoreProduct
import com.zoozy.link.data.Entitlements
import com.zoozy.link.data.EntitlementRepository
import com.zoozy.link.data.StoreRepository
import com.zoozy.link.data.WalletRepository
import com.zoozy.link.game.engine.economy.Economy
import com.zoozy.link.game.engine.economy.Wallet
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ShopUiState(
    val wallet: Wallet = Wallet.STARTING,
    val products: Map<String, StoreProduct> = emptyMap(),
    val connection: BillingConnectionState = BillingConnectionState.Disconnected,
    val entitlements: Entitlements = Entitlements(premium = false, themeBundle = false),
    val pending: Set<String> = emptySet(),
    val purchasesEnabled: Boolean = false,
) {
    fun owned(productId: String) = when (productId) {
        com.zoozy.link.core.billing.BillingProducts.PREMIUM_UNLOCK -> entitlements.premium
        com.zoozy.link.core.billing.BillingProducts.THEME_BUNDLE -> entitlements.themeBundle
        else -> false
    }
}

class ShopViewModel(
    private val store: StoreRepository,
    private val wallet: WalletRepository,
    entitlements: EntitlementRepository,
    private val sound: SoundEffects,
) : ViewModel() {

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    val state: StateFlow<ShopUiState> = combine(
        wallet.wallet, store.products, store.connection, entitlements.entitlements, entitlements.pendingProducts,
    ) { w, products, connection, ent, pending ->
        ShopUiState(w, products, connection, ent, pending, store.purchasesEnabled)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ShopUiState(purchasesEnabled = store.purchasesEnabled))

    init {
        refresh()
    }

    fun refresh() {
        if (!store.purchasesEnabled) return
        viewModelScope.launch { store.sync() }
    }

    fun buy(activity: Activity?, productId: String) {
        if (activity == null) return
        sound.play(Sfx.TAP)
        store.purchase(activity, productId, accountId = null)
    }

    fun restore() {
        viewModelScope.launch { store.sync(userInitiated = true) }
    }

    fun buyHintsWithCoins() = coinPurchase { wallet.buyWithCoins(Economy.HINT_PACK_PRICE, hints = Economy.HINT_PACK_SIZE, reason = "shop_hints") }

    fun buyShufflesWithCoins() = coinPurchase { wallet.buyWithCoins(Economy.SHUFFLE_PACK_PRICE, shuffles = Economy.SHUFFLE_PACK_SIZE, reason = "shop_shuffles") }

    private fun coinPurchase(block: suspend () -> Boolean) {
        viewModelScope.launch {
            if (block()) {
                sound.play(Sfx.COIN)
                _message.value = "Added to your inventory!"
            } else {
                _message.value = "Not enough coins yet."
            }
        }
    }

    fun clearMessage() {
        _message.value = null
    }
}
