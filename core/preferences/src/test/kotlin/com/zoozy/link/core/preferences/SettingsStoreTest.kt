package com.zoozy.link.core.preferences

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsStoreTest {

    private fun <T> withStore(file: File, block: suspend (SettingsStore) -> T): T {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            return runBlocking { block(SettingsStore.createForFile(file, scope)) }
        } finally {
            scope.cancel()
        }
    }

    private fun tempFile() = File.createTempFile("zoozy", ".preferences_pb").also { it.delete() }

    @Test
    fun defaultsAreSensible() {
        val s = withStore(tempFile()) { it.current() }
        assertThat(s).isEqualTo(UserSettings())
        assertThat(s.soundEnabled).isTrue()
        assertThat(s.onboardingCompleted).isFalse()
        assertThat(s.selectedThemeId).isEqualTo(UserSettings.DEFAULT_THEME)
    }

    @Test
    fun valuesPersistAcrossInstances() {
        val file = tempFile()
        withStore(file) { store ->
            store.setMusicEnabled(false)
            store.setReducedMotion(true)
            store.setSoundVolume(0.33f)
            store.setSelectedTheme("ocean")
            store.recordDailyClaim(epochDay = 20_000, streak = 4)
            store.setTutorialCompleted(true)
        }
        val s = withStore(file) { it.current() }
        assertThat(s.musicEnabled).isFalse()
        assertThat(s.reducedMotion).isTrue()
        assertThat(s.soundVolume).isWithin(0.011f).of(0.33f)
        assertThat(s.selectedThemeId).isEqualTo("ocean")
        assertThat(s.lastDailyClaimEpochDay).isEqualTo(20_000)
        assertThat(s.dailyStreak).isEqualTo(4)
        assertThat(s.tutorialCompleted).isTrue()
        file.delete()
    }

    @Test
    fun resetTutorialOnlyClearsTheTutorialFlag() {
        val s = withStore(tempFile()) { store ->
            store.setOnboardingCompleted(true)
            store.setTutorialCompleted(true)
            store.resetTutorial()
            store.current()
        }
        assertThat(s.tutorialCompleted).isFalse()
        assertThat(s.onboardingCompleted).isTrue()
    }
}
