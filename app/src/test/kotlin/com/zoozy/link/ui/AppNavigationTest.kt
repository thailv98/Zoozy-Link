package com.zoozy.link.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.zoozy.link.TestEnvironment
import com.zoozy.link.game.engine.matching.MoveFinder
import com.zoozy.link.game.engine.model.Board
import com.zoozy.link.game.engine.model.Pos
import com.zoozy.link.game.engine.session.GameMode
import com.zoozy.link.navigation.ZoozyApp
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class AppNavigationTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var env: TestEnvironment

    private fun launch(claimDailyGift: Boolean = true) {
        runBlocking {
            env.settings.setOnboardingCompleted(true)
            env.settings.setTutorialCompleted(true)
            // The daily gift dialog opens by itself on Home; most tests start after today's claim.
            if (claimDailyGift) env.container.dailyRewards.claim(premium = false)
        }
        compose.setContent { ZoozyApp(env.container) }
    }

    @Before
    fun setUp() {
        env = TestEnvironment()
    }

    @After
    fun tearDown() = env.close()

    private fun SemanticsNodeInteractionsProvider.waitFor(matcher: androidx.compose.ui.test.SemanticsMatcher) {
        compose.waitUntil(10_000) { onAllNodes(matcher, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun waitForHome() = compose.waitFor(hasContentDescription("Play level"))

    private fun click(matcher: androidx.compose.ui.test.SemanticsMatcher) {
        compose.waitFor(matcher)
        compose.onAllNodes(matcher).onFirst().performClick()
    }

    private fun savedBoard(): Board? = runBlocking {
        env.container.sessions.load(GameMode.CLASSIC)?.let { Board(it.rows, it.cols, it.cells.toIntArray()) }
    }

    private fun currentBoard(): Board {
        compose.waitUntil(10_000) { savedBoard() != null }
        return savedBoard()!!
    }

    /** Polls a condition that depends on background work while letting the UI thread run. */
    private fun eventually(condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 10_000
        while (!condition()) {
            check(System.currentTimeMillis() < deadline) { "Condition not met in time" }
            compose.waitForIdle()
            Thread.sleep(50)
        }
    }

    private fun tileMatcher(p: Pos) = hasContentDescription(", row ${p.row + 1}, column ${p.col + 1}", substring = true)

    @Test
    fun dailyGiftOpensOnHomeAndCanBeClaimed() {
        launch(claimDailyGift = false)
        click(hasText("Claim gift"))
        compose.waitFor(hasText("Gift collected!"))
        click(hasText("Yay!"))
        eventually { runBlocking { env.container.wallet.current() }.coins == 300L }
    }

    @Test
    fun homeShowsModesAndOpensLevelMap() {
        launch()
        waitForHome()
        compose.onNode(hasText("Timed Challenge")).assertExistsCompat()
        compose.onNode(hasText("Relax")).assertExistsCompat()
        compose.onNode(hasText("Daily Challenge")).assertExistsCompat()
        click(hasText("Level Map"))
        compose.waitFor(hasText("Sunny Meadow"))
        click(hasContentDescription("Back"))
        waitForHome()
    }

    @Test
    fun startLevelMatchPauseAndResume() {
        launch()
        waitForHome()
        click(hasContentDescription("Play level"))
        compose.waitFor(hasText("Level 1"))
        compose.waitFor(hasContentDescription(", row ", substring = true))

        val board = currentBoard()
        val move = MoveFinder.findAnyMove(board)!!
        click(tileMatcher(move.first))
        click(tileMatcher(move.second))
        compose.waitUntil(10_000) { currentBoard().tileCount == board.tileCount - 2 }

        click(hasContentDescription("Pause"))
        compose.waitFor(hasText("Paused"))
        click(hasText("Resume"))
        compose.waitUntil(10_000) { compose.onAllNodes(hasText("Paused")).fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun completingLevelOneShowsResults() {
        launch()
        waitForHome()
        click(hasContentDescription("Play level"))
        compose.waitFor(hasContentDescription(", row ", substring = true))
        var guard = 0
        while (compose.onAllNodes(hasText("Level Complete!")).fetchSemanticsNodes().isEmpty()) {
            check(guard++ < 60) { "Level did not complete" }
            val board = savedBoard() ?: break
            val move = MoveFinder.findAnyMove(board) ?: break
            click(tileMatcher(move.first))
            click(tileMatcher(move.second))
            compose.waitUntil(10_000) { (savedBoard()?.tileCount ?: 0) < board.tileCount }
        }
        compose.waitFor(hasText("Level Complete!"))
        compose.waitFor(hasText("Next Level"))
        val progress = runBlocking {
            var p = env.container.progress.levelProgressFor(1)
            val deadline = System.currentTimeMillis() + 10_000
            while (p == null && System.currentTimeMillis() < deadline) {
                kotlinx.coroutines.delay(50)
                p = env.container.progress.levelProgressFor(1)
            }
            p
        }
        assertThat(progress!!.stars).isAtLeast(1)
    }

    @Test
    fun shopOpensAndShowsDisabledStoreWithoutLicenseKey() {
        launch()
        waitForHome()
        val shop = hasContentDescription("Shop")
        compose.waitFor(shop)
        compose.onAllNodes(shop).onFirst().performScrollTo().performClick()
        compose.waitFor(hasText("Coins & Helpers"))
        // No Play license key is configured in tests, so purchases must be disabled with an explanation.
        compose.waitFor(hasText("In-app purchases are not available in this build.", substring = true))
        click(hasText("Zoozy Premium"))
        compose.waitFor(hasText("Every level can be played and won without it.", substring = true))
    }

    @Test
    fun settingsTogglePersists() {
        launch()
        waitForHome()
        click(hasContentDescription("Settings"))
        compose.waitFor(hasText("Vibration"))
        click(hasText("Vibration"))
        eventually { !runBlocking { env.settings.current() }.vibrationEnabled }
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.assertExistsCompat() {
        assertExists()
    }
}
