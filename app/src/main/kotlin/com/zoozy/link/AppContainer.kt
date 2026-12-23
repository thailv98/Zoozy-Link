package com.zoozy.link

import android.content.Context
import com.zoozy.link.core.audio.AudioPlayer
import com.zoozy.link.core.billing.CompositeVerifier
import com.zoozy.link.core.billing.PlayBillingGateway
import com.zoozy.link.core.billing.PurchaseProcessor
import com.zoozy.link.core.billing.PurchaseVerifier
import com.zoozy.link.core.billing.RemoteVerifier
import com.zoozy.link.core.billing.SignatureVerifier
import com.zoozy.link.core.common.SystemTimeProvider
import com.zoozy.link.core.common.TimeProvider
import com.zoozy.link.core.database.ZoozyDatabase
import com.zoozy.link.core.preferences.SettingsStore
import com.zoozy.link.data.CollectionRepository
import com.zoozy.link.data.DailyRewardRepository
import com.zoozy.link.data.EntitlementRepository
import com.zoozy.link.data.ProgressRepository
import com.zoozy.link.data.SessionRepository
import com.zoozy.link.data.StoreRepository
import com.zoozy.link.data.WalletRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Manual dependency container. One instance lives in [ZoozyApplication]. */
class AppContainer(
    context: Context,
    val time: TimeProvider = SystemTimeProvider(),
    database: ZoozyDatabase? = null,
    settingsStore: SettingsStore? = null,
) {
    val appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val database: ZoozyDatabase = database ?: ZoozyDatabase.build(context)
    val settings: SettingsStore = settingsStore ?: SettingsStore.create(context, appScope)

    val wallet = WalletRepository(this.database, time)
    val progress = ProgressRepository(this.database, wallet, time)
    val sessions = SessionRepository(this.database, time)
    val entitlementRepository = EntitlementRepository(this.database, wallet, time)
    val collection = CollectionRepository(this.database, settings, wallet, progress, entitlementRepository, time)
    val dailyRewards = DailyRewardRepository(settings, wallet, progress, time)

    private val signatureVerifier = SignatureVerifier(BuildConfig.PLAY_LICENSE_KEY)

    /**
     * Purchases are verified with the Play signature, and additionally by a backend when one is
     * configured. Without a license key no purchase can be granted, so the store is disabled.
     */
    private val verifier: PurchaseVerifier = CompositeVerifier(
        buildList {
            add(signatureVerifier)
            if (BuildConfig.PURCHASE_VERIFY_URL.isNotBlank()) add(RemoteVerifier(BuildConfig.PURCHASE_VERIFY_URL, context.packageName))
        },
    )

    val billingGateway = PlayBillingGateway(context)
    val store = StoreRepository(
        gateway = billingGateway,
        processor = PurchaseProcessor(billingGateway, verifier, entitlementRepository),
        scope = appScope,
        purchasesEnabled = signatureVerifier.isConfigured,
    )

    val audio = AudioPlayer(context, appScope)
}
