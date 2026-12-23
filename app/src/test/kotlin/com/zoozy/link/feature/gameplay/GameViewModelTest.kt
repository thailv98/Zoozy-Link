package com.zoozy.link.feature.gameplay

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.zoozy.link.TestEnvironment
import com.zoozy.link.game.engine.economy.Wallet
import com.zoozy.link.game.engine.level.ModeBoards
import com.zoozy.link.game.engine.matching.MoveFinder
import com.zoozy.link.game.engine.session.GameMode
import com.zoozy.link.game.engine.session.GameStatus
import com.zoozy.link.toBoard
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.newSingleThreadContext
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class, DelicateCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = android.app.Application::class)
class GameViewModelTest {
    private lateinit var env: TestEnvironment
    private lateinit var main: ExecutorCoroutineDispatcher

    @Before
    fun setUp() {
        main = newSingleThreadContext("test-main")
        Dispatchers.setMain(main)
        env = TestEnvironment()
        runBlocking { env.settings.setTutorialCompleted(true) }
    }

    @After
    fun tearDown() {
        env.close()
        Dispatchers.resetMain()
        main.close()
    }

    private fun viewModel(mode: GameMode = GameMode.CLASSIC, level: Int = 1, resume: Boolean = false): GameViewModel {
        val c = env.container
        return GameViewModel(
            mode, level, resume, ModeBoards.RelaxSize.SMALL,
            c.sessions, c.progress, c.wallet, c.collection, c.entitlementRepository, c.settings, env.time,
            GameSounds { _, _ -> }, env.scope,
        )
    }

    private fun <T> onMain(block: () -> T): T = runBlocking { withContext(main) { block() } }

    private fun GameViewModel.await(predicate: (GameUiState) -> Boolean): GameUiState =
        runBlocking { withTimeout(10_000) { state.first(predicate) } }

    private fun GameViewModel.matchOnce() {
        val before = await { !it.loading }
        val move = MoveFinder.findAnyMove(before.toBoard())!!
        onMain { onTileTapped(move.first) }
        onMain { onTileTapped(move.second) }
        await { it.tiles.size == before.tiles.size - 2 || it.outcome != null || it.stage != before.stage }
    }

    /** Advances the fake clock in small steps until the view model reflects it. */
    private fun GameViewModel.advanceUntil(predicate: (GameUiState) -> Boolean): GameUiState {
        val deadline = System.currentTimeMillis() + 10_000
        while (!predicate(state.value)) {
            check(System.currentTimeMillis() < deadline) { "Timed out; state=${state.value.remainingMs}" }
            env.time.advance(250)
            Thread.sleep(120)
        }
        return state.value
    }

    @Test
    fun matchingAPairRemovesTilesAndScores() {
        val vm = viewModel()
        val start = vm.await { !it.loading }
        assertThat(start.tiles).isNotEmpty()
        assertThat(start.status).isEqualTo(GameStatus.PLAYING)
        vm.matchOnce()
        val after = vm.state.value
        assertThat(after.tiles.size).isEqualTo(start.tiles.size - 2)
        assertThat(after.score).isGreaterThan(0)
        assertThat(after.path).isNotNull()
    }

    @Test
    fun mismatchedTypesShakeAndKeepTiles() {
        val vm = viewModel()
        val s = vm.await { !it.loading }
        val a = s.tiles.first()
        val b = s.tiles.first { it.type != a.type }
        onMain { vm.onTileTapped(a.pos) }
        onMain { vm.onTileTapped(b.pos) }
        val after = vm.await { it.shake != null }
        assertThat(after.tiles.size).isEqualTo(s.tiles.size)
        assertThat(after.selected).isEqualTo(b.pos)
    }

    @Test
    fun timerRunsOnlyWhilePlaying() {
        val vm = viewModel(level = 3)
        val start = vm.await { !it.loading && it.remainingMs != null }
        val ticked = vm.advanceUntil { (it.remainingMs ?: 0) <= start.remainingMs!! - 2_000 }
        onMain { vm.pause() }
        val paused = vm.await { it.status == GameStatus.PAUSED }
        env.time.advance(4_000)
        Thread.sleep(400)
        assertThat(vm.state.value.remainingMs).isEqualTo(paused.remainingMs)
        onMain { vm.resume() }
        vm.await { it.status == GameStatus.PLAYING }
        vm.advanceUntil { (it.remainingMs ?: Long.MAX_VALUE) < paused.remainingMs!! }
        assertThat(ticked.remainingMs).isLessThan(start.remainingMs)
    }

    @Test
    fun backgroundSaveRestoresTheSameBoardPaused() {
        val vm = viewModel(level = 4)
        vm.await { !it.loading }
        vm.matchOnce()
        onMain { vm.onBackground() }
        val saved = vm.await { it.status == GameStatus.PAUSED }
        // Wait for the write to land.
        runBlocking {
            withTimeout(10_000) {
                while (env.container.sessions.load(GameMode.CLASSIC)?.cells?.count { it >= 0 } != saved.tiles.size) kotlinx.coroutines.delay(20)
            }
        }
        val restored = viewModel(level = 4, resume = true).await { !it.loading }
        assertThat(restored.status).isEqualTo(GameStatus.PAUSED)
        assertThat(restored.score).isEqualTo(saved.score)
        assertThat(restored.tiles.map { it.pos to it.type }).containsExactlyElementsIn(saved.tiles.map { it.pos to it.type })
        assertThat(restored.remainingMs).isEqualTo(saved.remainingMs)
    }

    @Test
    fun clearingALevelRecordsStarsAndCoins() {
        val vm = viewModel(level = 1)
        var state = vm.await { !it.loading }
        while (state.outcome == null) {
            vm.matchOnce()
            state = vm.state.value
        }
        val done = vm.await { it.outcome?.summary != null }
        assertThat(done.outcome!!.won).isTrue()
        assertThat(done.outcome!!.stars).isAtLeast(1)
        val progress = runBlocking { env.container.progress.levelProgressFor(1) }
        assertThat(progress!!.stars).isEqualTo(done.outcome!!.stars)
        val wallet = runBlocking { env.container.wallet.current() }
        assertThat(wallet.coins).isGreaterThan(Wallet.STARTING.coins)
        // A finished level is not offered for resuming.
        assertThat(runBlocking { env.container.sessions.load(GameMode.CLASSIC) }).isNull()
    }

    @Test
    fun runningOutOfTimeOffersAPaidContinue() {
        val vm = viewModel(level = 1)
        val start = vm.await { !it.loading }
        val limit = start.timeLimitMs!!
        var advanced = 0L
        while (advanced <= limit) {
            env.time.advance(4_000)
            advanced += 4_000
            Thread.sleep(130)
        }
        val lost = vm.await { it.outcome != null }
        assertThat(lost.outcome!!.won).isFalse()
        assertThat(lost.outcome!!.canContinue).isTrue()
        onMain { vm.continueWithTime() }
        val resumed = vm.await { it.outcome == null && it.status == GameStatus.PLAYING }
        assertThat(resumed.remainingMs).isAtMost(GameViewModel.CONTINUE_EXTRA_MS)
        val coins = runBlocking { env.container.wallet.current().coins }
        assertThat(coins).isEqualTo(Wallet.STARTING.coins - GameViewModel.CONTINUE_PRICE)
    }

    @Test
    fun hintSpendsInventoryAndHighlightsAPair() {
        val vm = viewModel(level = 2)
        vm.await { !it.loading }
        onMain { vm.useHint() }
        val hinted = vm.await { it.hint.size == 2 }
        val board = hinted.toBoard()
        assertThat(board[hinted.hint[0]]).isEqualTo(board[hinted.hint[1]])
        vm.await { it.wallet.hints == Wallet.STARTING.hints - 1 }
    }

    @Test
    fun shuffleKeepsTilesAndRelaxShufflesAreFree() {
        val vm = viewModel(mode = GameMode.RELAX)
        val start = vm.await { !it.loading }
        onMain { vm.useShuffle() }
        val shuffled = vm.await { it.shuffledKey != start.shuffledKey }
        assertThat(shuffled.tiles.map { it.type }.sorted()).isEqualTo(start.tiles.map { it.type }.sorted())
        assertThat(MoveFinder.hasAnyMove(shuffled.toBoard())).isTrue()
        assertThat(runBlocking { env.container.wallet.current().shuffles }).isEqualTo(Wallet.STARTING.shuffles)
    }

    @Test
    fun abandonedGameIsNotResumable() {
        val vm = viewModel(level = 6)
        vm.await { !it.loading }
        runBlocking {
            withTimeout(10_000) { while (env.container.sessions.load(GameMode.CLASSIC) == null) kotlinx.coroutines.delay(20) }
        }
        onMain { vm.abandon() }
        runBlocking {
            withTimeout(10_000) { while (env.container.sessions.load(GameMode.CLASSIC) != null) kotlinx.coroutines.delay(20) }
        }
    }
}
