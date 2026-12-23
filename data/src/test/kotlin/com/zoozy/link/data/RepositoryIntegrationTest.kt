package com.zoozy.link.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.zoozy.link.core.billing.BillingOperations
import com.zoozy.link.core.billing.BillingProducts
import com.zoozy.link.core.billing.ProcessResult
import com.zoozy.link.core.billing.PurchaseProcessor
import com.zoozy.link.core.billing.PurchaseStatus
import com.zoozy.link.core.billing.PurchaseVerifier
import com.zoozy.link.core.billing.VerifiablePurchase
import com.zoozy.link.core.billing.VerificationResult
import com.zoozy.link.core.common.TimeProvider
import com.zoozy.link.core.database.GameSessionEntity
import com.zoozy.link.core.database.ZoozyDatabase
import com.zoozy.link.core.preferences.SettingsStore
import com.zoozy.link.game.engine.economy.Reward
import com.zoozy.link.game.engine.economy.Wallet
import com.zoozy.link.game.engine.level.LevelCatalog
import com.zoozy.link.game.engine.progress.DailyMissions
import com.zoozy.link.game.engine.progress.GameResult
import com.zoozy.link.game.engine.progress.StatKey
import com.zoozy.link.game.engine.session.GameMode
import com.zoozy.link.game.engine.session.PuzzleGame
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate

private class Clock(var date: LocalDate = LocalDate.of(2026, 5, 4)) : TimeProvider {
    override fun nowMillis(): Long = date.toEpochDay() * 86_400_000L + 43_200_000L
    override fun elapsedRealtimeMillis(): Long = 0
    override fun today(): LocalDate = date
}

private class FakeOps : BillingOperations {
    val consumed = mutableListOf<String>()
    val acknowledged = mutableListOf<String>()
    override suspend fun consume(purchaseToken: String): Boolean = consumed.add(purchaseToken)
    override suspend fun acknowledge(purchaseToken: String): Boolean = acknowledged.add(purchaseToken)
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RepositoryIntegrationTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var db: ZoozyDatabase
    private lateinit var settingsFile: File
    private lateinit var settings: SettingsStore
    private val clock = Clock()
    private lateinit var wallet: WalletRepository
    private lateinit var progress: ProgressRepository
    private lateinit var sessions: SessionRepository
    private lateinit var entitlements: EntitlementRepository
    private lateinit var collection: CollectionRepository
    private lateinit var daily: DailyRewardRepository

    @Before
    fun setUp() {
        db = ZoozyDatabase.inMemory(context)
        settingsFile = File.createTempFile("settings", ".preferences_pb").also { it.delete() }
        settings = SettingsStore.createForFile(settingsFile, scope)
        wallet = WalletRepository(db, clock)
        progress = ProgressRepository(db, wallet, clock)
        sessions = SessionRepository(db, clock)
        entitlements = EntitlementRepository(db, wallet, clock)
        collection = CollectionRepository(db, settings, wallet, progress, entitlements, clock)
        daily = DailyRewardRepository(settings, wallet, progress, clock)
    }

    @After
    fun tearDown() {
        db.close()
        scope.cancel()
        settingsFile.delete()
    }

    private fun classicWin(level: Int, stars: Int, score: Int = 500) = GameResult(
        mode = GameMode.CLASSIC, levelNumber = level, won = true, score = score, stars = stars, pairsMatched = 10,
        maxCombo = 3, hintsUsed = 0, shufflesUsed = 0, elapsedMs = 40_000, stage = 0, firstClear = false, previousStars = 0,
    )

    // ---- Wallet ---------------------------------------------------------------------------

    @Test
    fun walletStartsWithStarterInventoryAndGrantsAreIdempotent() = runBlocking {
        assertThat(wallet.current()).isEqualTo(Wallet.STARTING)
        assertThat(wallet.grant(Reward(coins = 100), "test", "ref-1")).isTrue()
        assertThat(wallet.grant(Reward(coins = 100), "test", "ref-1")).isFalse()
        assertThat(wallet.current().coins).isEqualTo(Wallet.STARTING.coins + 100)
    }

    @Test
    fun spendingNeverGoesNegative() = runBlocking {
        assertThat(wallet.spend(coins = 10_000, reason = "too much")).isFalse()
        assertThat(wallet.spend(hints = 1, reason = "hint")).isTrue()
        assertThat(wallet.current()).isEqualTo(Wallet.STARTING.copy(hints = Wallet.STARTING.hints - 1))
        assertThat(wallet.buyWithCoins(price = 200, hints = 3, reason = "pack")).isTrue()
        assertThat(wallet.current().coins).isEqualTo(Wallet.STARTING.coins - 200)
        assertThat(wallet.current().hints).isEqualTo(Wallet.STARTING.hints + 2)
    }

    // ---- Progress --------------------------------------------------------------------------

    @Test
    fun firstClearUnlocksNextLevelAndBestStarsAreKept() = runBlocking {
        val first = progress.recordGame(classicWin(1, stars = 2), premium = false)
        assertThat(first.unlockedNextLevel).isEqualTo(2)
        assertThat(first.coins).isGreaterThan(0)
        assertThat(progress.highestClearedNow()).isEqualTo(1)
        val coinsAfterFirst = wallet.current().coins

        val replay = progress.recordGame(classicWin(1, stars = 1, score = 100), premium = false)
        assertThat(replay.unlockedNextLevel).isNull()
        assertThat(progress.levelProgressFor(1)!!.stars).isEqualTo(2)
        assertThat(progress.levelProgressFor(1)!!.bestScore).isEqualTo(500)
        assertThat(wallet.current().coins).isAtLeast(coinsAfterFirst)

        val stats = progress.statisticsNow()
        assertThat(stats[StatKey.GAMES_WON]).isEqualTo(2)
        assertThat(stats[StatKey.LEVELS_COMPLETED]).isEqualTo(1)
    }

    @Test
    fun premiumEarnsMoreCoinsForTheSameResult() = runBlocking {
        val normal = progress.recordGame(classicWin(1, stars = 3), premium = false).coins
        val premiumCoins = progress.recordGame(classicWin(2, stars = 3), premium = true).coins
        val baseline = com.zoozy.link.game.engine.economy.Economy.levelCoins(2, 3, true, 3, false)
        assertThat(premiumCoins).isGreaterThan(baseline)
        assertThat(normal).isGreaterThan(0)
    }

    @Test
    fun dailyChallengeFirstWinPaysOncePerDay() = runBlocking {
        val win = classicWin(0, 0).copy(mode = GameMode.DAILY)
        val first = progress.recordGame(win, premium = false)
        val second = progress.recordGame(win, premium = false)
        assertThat(first.extraReward.coins).isGreaterThan(second.extraReward.coins)
        val state = progress.todayDailyChallenge.first { it != null }!!
        assertThat(state.won).isTrue()
        assertThat(state.attempts).isEqualTo(2)
    }

    @Test
    fun missionsAdvanceFromGamesAndClaimOnlyOnce() = runBlocking {
        val missions = progress.todayMissions.first()
        assertThat(missions).hasSize(3)
        assertThat(missions.map { it.definition }).isEqualTo(DailyMissions.forDate(clock.date))
        // Play a lot so every mission type is satisfied.
        for (level in 1..12) progress.recordGame(classicWin(level, stars = 3).copy(maxCombo = 10, pairsMatched = 60), premium = false)
        repeat(4) { progress.recordGame(classicWin(0, 0).copy(mode = GameMode.TIMED, score = 5_000, stage = 5), premium = false) }
        repeat(2) { progress.recordGame(classicWin(0, 0).copy(mode = GameMode.DAILY), premium = false) }
        repeat(3) { progress.recordGame(classicWin(0, 0).copy(mode = GameMode.RELAX), premium = false) }
        val after = progress.todayMissions.first()
        val claimable = after.filter { it.claimable }
        assertThat(claimable).isNotEmpty()
        val id = claimable.first().definition.id
        assertThat(progress.claimMission(id)).isNotNull()
        assertThat(progress.claimMission(id)).isNull()
    }

    @Test
    fun achievementsBecomeClaimableAndPayOnce() = runBlocking {
        progress.recordGame(classicWin(1, stars = 3), premium = false)
        val claimable = progress.achievementStates.first().filter { it.status == AchievementStatus.CLAIMABLE }
        assertThat(claimable).isNotEmpty()
        val id = claimable.first().definition.id
        assertThat(progress.claimAchievement(id)).isNotNull()
        assertThat(progress.claimAchievement(id)).isNull()
        assertThat(progress.achievementStates.first().first { it.definition.id == id }.status).isEqualTo(AchievementStatus.CLAIMED)
    }

    // ---- Daily rewards ---------------------------------------------------------------------

    @Test
    fun dailyRewardIsOncePerDayAndStreakResetsAfterAGap() = runBlocking {
        val premium = kotlinx.coroutines.flow.flowOf(false)
        assertThat(daily.claim(premium = false)).isNotNull()
        assertThat(daily.claim(premium = false)).isNull()
        assertThat(daily.state(premium).first().streak).isEqualTo(1)

        clock.date = clock.date.plusDays(1)
        assertThat(daily.claim(premium = false)).isNotNull()
        assertThat(settings.current().dailyStreak).isEqualTo(2)

        clock.date = clock.date.plusDays(3)
        assertThat(daily.claim(premium = false)).isNotNull()
        assertThat(settings.current().dailyStreak).isEqualTo(1)
    }

    // ---- Sessions --------------------------------------------------------------------------

    @Test
    fun savedSessionRestoresExactlyAndCorruptDataIsDiscarded() = runBlocking {
        val game = PuzzleGame.start(GameMode.CLASSIC, LevelCatalog.level(7))
        game.tick(3_000)
        sessions.save(game.snapshot())
        val loaded = sessions.load(GameMode.CLASSIC)!!
        val restored = PuzzleGame.restore(loaded)
        assertThat(restored.board).isEqualTo(game.board)
        assertThat(restored.elapsedMs).isEqualTo(3_000)
        assertThat(sessions.savedGames.first().single().levelNumber).isEqualTo(7)

        db.gameSessionDao().upsert(GameSessionEntity(GameMode.RELAX.name, "{not json", 0))
        assertThat(sessions.load(GameMode.RELAX)).isNull()
        assertThat(db.gameSessionDao().get(GameMode.RELAX.name)).isNull()
    }

    // ---- Collection ------------------------------------------------------------------------

    @Test
    fun coinUnlockSpendsOnceAndPremiumContentStaysLocked() = runBlocking {
        val coinPack = collection.current().packs.first { it.pack.unlock is com.zoozy.link.game.engine.economy.UnlockRule.Coins }
        val price = (coinPack.pack.unlock as com.zoozy.link.game.engine.economy.UnlockRule.Coins).price
        assertThat(collection.unlockWithCoins(coinPack.pack.id)).isEqualTo(UnlockResult.NotEnoughCoins)
        wallet.grant(Reward(coins = price), "test", "grant-for-unlock")
        assertThat(collection.unlockWithCoins(coinPack.pack.id)).isEqualTo(UnlockResult.Unlocked)
        assertThat(collection.unlockWithCoins(coinPack.pack.id)).isEqualTo(UnlockResult.AlreadyOwned)
        assertThat(collection.selectPack(coinPack.pack.id)).isTrue()

        assertThat(collection.unlockWithCoins("mythic")).isEqualTo(UnlockResult.NotPurchasable)
        assertThat(collection.selectPack("mythic")).isFalse()
        assertThat(collection.selectTheme("galaxy")).isFalse()
    }

    // ---- Purchases and entitlements --------------------------------------------------------

    private fun purchase(product: String, token: String, status: PurchaseStatus = PurchaseStatus.PURCHASED) = VerifiablePurchase(
        productIds = listOf(product), purchaseToken = token, orderId = "GPA.$token", status = status, acknowledged = false,
        originalJson = "{}", signature = "sig", quantity = 1, purchaseTime = 0,
    )

    private fun processor(valid: Boolean = true, ops: FakeOps = FakeOps()) = PurchaseProcessor(
        ops,
        PurchaseVerifier { if (valid) VerificationResult.Valid else VerificationResult.Invalid("bad signature") },
        entitlements,
    )

    @Test
    fun verifiedCoinPurchaseIsCreditedExactlyOnceAndConsumed() = runBlocking {
        val ops = FakeOps()
        val p = processor(ops = ops)
        val coins = purchase(BillingProducts.COIN_1500, "tok-1")
        assertThat(p.process(coins)).isInstanceOf(ProcessResult.Granted::class.java)
        assertThat(p.process(coins)).isNotInstanceOf(ProcessResult.Granted::class.java)
        assertThat(wallet.current().coins).isEqualTo(Wallet.STARTING.coins + 1500)
        assertThat(ops.consumed).contains("tok-1")
    }

    @Test
    fun invalidSignatureGrantsNothing() = runBlocking {
        processor(valid = false).process(purchase(BillingProducts.COIN_5000, "forged"))
        assertThat(wallet.current()).isEqualTo(Wallet.STARTING)
        assertThat(entitlements.entitlements.first().premium).isFalse()
    }

    @Test
    fun pendingPurchaseIsNotGrantedUntilItCompletes() = runBlocking {
        val p = processor()
        assertThat(p.process(purchase(BillingProducts.PREMIUM_UNLOCK, "pend", PurchaseStatus.PENDING))).isInstanceOf(ProcessResult.Pending::class.java)
        assertThat(entitlements.entitlements.first().premium).isFalse()
        assertThat(entitlements.pendingProducts.first()).contains(BillingProducts.PREMIUM_UNLOCK)
        p.process(purchase(BillingProducts.PREMIUM_UNLOCK, "pend"))
        assertThat(entitlements.entitlements.first().premium).isTrue()
    }

    @Test
    fun premiumUnlocksExclusiveContentAndRefundRevokesIt() = runBlocking {
        val ops = FakeOps()
        val p = processor(ops = ops)
        p.process(purchase(BillingProducts.PREMIUM_UNLOCK, "prem"))
        assertThat(ops.acknowledged).contains("prem")
        assertThat(entitlements.entitlements.first().premium).isTrue()
        assertThat(collection.selectPack("mythic")).isTrue()
        assertThat(collection.selectTheme("galaxy")).isTrue()

        // Restore after a refund: Play no longer reports the purchase.
        p.reconcile(emptyList())
        assertThat(entitlements.entitlements.first().premium).isFalse()
        val state = collection.current()
        assertThat(state.selectedThemeId).isNotEqualTo("galaxy")
        assertThat(state.packs.first { it.pack.id == "mythic" }.unlocked).isFalse()
    }
}
