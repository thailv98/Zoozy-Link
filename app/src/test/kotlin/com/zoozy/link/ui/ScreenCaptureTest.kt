package com.zoozy.link.ui

import android.graphics.Bitmap
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zoozy.link.TestEnvironment
import com.zoozy.link.navigation.ZoozyApp
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders the main screens to PNG files for visual review. Runs only when
 * `-Dzoozy.screenshots=<dir>` is given; it makes no assertions about pixels.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class ScreenCaptureTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun captureMainScreens() {
        val dir = System.getProperty("zoozy.screenshots")
        assumeTrue(dir != null)
        val out = File(dir!!).apply { mkdirs() }
        val env = TestEnvironment()
        runBlocking {
            env.settings.setOnboardingCompleted(true)
            env.settings.setTutorialCompleted(true)
            env.container.dailyRewards.claim(premium = false)
        }
        compose.setContent { ZoozyApp(env.container) }

        fun waitFor(m: androidx.compose.ui.test.SemanticsMatcher) =
            compose.waitUntil(10_000) { compose.onAllNodes(m, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        fun shot(name: String) {
            compose.waitForIdle()
            compose.mainClock.advanceTimeBy(1_500)
            // Draw the activity's view hierarchy directly; dialogs live in their own windows and are not included.
            val view = compose.activity.window.decorView
            val image = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            compose.runOnUiThread { view.draw(android.graphics.Canvas(image)) }
            File(out, "$name.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        fun click(m: androidx.compose.ui.test.SemanticsMatcher) {
            waitFor(m)
            compose.onAllNodes(m).onFirst().performClick()
        }

        waitFor(hasContentDescription("Play level"))
        shot("01_home")
        click(hasText("Level Map"))
        waitFor(hasText("Sunny Meadow"))
        shot("02_level_map")
        click(hasContentDescription("Back"))
        click(hasContentDescription("Play level"))
        waitFor(hasContentDescription(", row ", substring = true))
        shot("03_game")
        click(hasContentDescription("Pause"))
        click(hasText("Save & Home"))
        click(hasContentDescription("Shop"))
        waitFor(hasText("Coins & Helpers"))
        shot("05_shop")
        click(hasContentDescription("Back"))
        click(hasContentDescription("Collection"))
        waitFor(hasText("Farm Friends", substring = true))
        shot("06_collection")
        click(hasContentDescription("Back"))
        click(hasContentDescription("Missions"))
        waitFor(hasText("Claim"))
        shot("07_missions")
        click(hasContentDescription("Back"))
        click(hasContentDescription("Stats"))
        waitFor(hasText("Classic"))
        shot("08_stats")
        env.close()
    }
}
