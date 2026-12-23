package com.zoozy.link.data

import androidx.room.withTransaction
import com.zoozy.link.core.common.TimeProvider
import com.zoozy.link.core.database.UnlockEntity
import com.zoozy.link.core.database.ZoozyDatabase
import com.zoozy.link.core.preferences.SettingsStore
import com.zoozy.link.game.engine.economy.Animal
import com.zoozy.link.game.engine.economy.AnimalPack
import com.zoozy.link.game.engine.economy.BoardTheme
import com.zoozy.link.game.engine.economy.ContentCatalog
import com.zoozy.link.game.engine.economy.UnlockRule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

data class PackState(val pack: AnimalPack, val unlocked: Boolean, val selected: Boolean)
data class ThemeState(val theme: BoardTheme, val unlocked: Boolean, val selected: Boolean)

data class CollectionState(
    val packs: List<PackState>,
    val themes: List<ThemeState>,
    val selectedThemeId: String,
    val tileAnimals: List<Animal>,
)

sealed interface UnlockResult {
    data object Unlocked : UnlockResult
    data object AlreadyOwned : UnlockResult
    data object NotEnoughCoins : UnlockResult
    data object NotPurchasable : UnlockResult
}

class CollectionRepository(
    private val db: ZoozyDatabase,
    private val settings: SettingsStore,
    private val wallet: WalletRepository,
    progress: ProgressRepository,
    entitlements: EntitlementRepository,
    private val time: TimeProvider,
) {
    private val unlockDao = db.unlockDao()

    val state: Flow<CollectionState> = combine(
        settings.settings,
        unlockDao.observeAll(),
        progress.highestCleared,
        entitlements.entitlements,
    ) { s, unlocks, highest, ent ->
        val owned = unlocks.map { it.itemId }.toSet()
        fun unlocked(id: String, rule: UnlockRule) =
            ContentCatalog.isUnlockedBy(rule, highest, ent.premium, ent.themeBundle, id in owned)

        val packs = ContentCatalog.packs.map { PackState(it, unlocked(it.id, it.unlock), false) }
        val unlockedPackIds = packs.filter { it.unlocked }.map { it.pack.id }.toSet()
        val selectedPack = s.selectedPackId.takeIf { it in unlockedPackIds } ?: ContentCatalog.packs.first().id
        val themes = ContentCatalog.themes.map { ThemeState(it, unlocked(it.id, it.unlock), false) }
        val unlockedThemes = themes.filter { it.unlocked }.map { it.theme.id }.toSet()
        // If an entitlement lapses (refund), fall back to a free theme rather than keeping locked content.
        val selectedTheme = s.selectedThemeId.takeIf { it in unlockedThemes } ?: ContentCatalog.themes.first().id
        CollectionState(
            packs = packs.map { it.copy(selected = it.pack.id == selectedPack) },
            themes = themes.map { it.copy(selected = it.theme.id == selectedTheme) },
            selectedThemeId = selectedTheme,
            tileAnimals = ContentCatalog.tileAnimals(selectedPack, unlockedPackIds),
        )
    }

    suspend fun current(): CollectionState = state.first()

    suspend fun selectPack(id: String): Boolean {
        val pack = current().packs.firstOrNull { it.pack.id == id } ?: return false
        if (!pack.unlocked) return false
        settings.setSelectedPack(id)
        return true
    }

    suspend fun selectTheme(id: String): Boolean {
        val theme = current().themes.firstOrNull { it.theme.id == id } ?: return false
        if (!theme.unlocked) return false
        settings.setSelectedTheme(id)
        return true
    }

    /** Unlocks a coin-priced pack or theme. Spending and unlocking happen in one transaction. */
    suspend fun unlockWithCoins(itemId: String): UnlockResult {
        val rule = ContentCatalog.pack(itemId)?.unlock ?: ContentCatalog.theme(itemId)?.unlock ?: return UnlockResult.NotPurchasable
        if (rule !is UnlockRule.Coins) return UnlockResult.NotPurchasable
        val kind = if (ContentCatalog.pack(itemId) != null) "pack" else "theme"
        return db.withTransaction {
            if (unlockDao.count(itemId) > 0) return@withTransaction UnlockResult.AlreadyOwned
            if (!wallet.spend(coins = rule.price, reason = "unlock_$itemId")) return@withTransaction UnlockResult.NotEnoughCoins
            unlockDao.insert(UnlockEntity(itemId, kind, time.nowMillis()))
            UnlockResult.Unlocked
        }
    }
}
