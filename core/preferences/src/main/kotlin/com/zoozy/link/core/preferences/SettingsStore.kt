package com.zoozy.link.core.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

/** User-facing settings and lightweight progression flags. */
data class UserSettings(
    val soundEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val reducedMotion: Boolean = false,
    val showPathHints: Boolean = true,
    val onboardingCompleted: Boolean = false,
    val tutorialCompleted: Boolean = false,
    val selectedThemeId: String = DEFAULT_THEME,
    val selectedPackId: String = DEFAULT_PACK,
    val lastDailyClaimEpochDay: Long? = null,
    val dailyStreak: Int = 0,
    val soundVolume: Float = 0.8f,
    val musicVolume: Float = 0.5f,
) {
    companion object {
        const val DEFAULT_THEME = "meadow"
        const val DEFAULT_PACK = "farm"
    }
}

class SettingsStore internal constructor(private val dataStore: DataStore<Preferences>) {

    private object Keys {
        val sound = booleanPreferencesKey("sound_enabled")
        val music = booleanPreferencesKey("music_enabled")
        val vibration = booleanPreferencesKey("vibration_enabled")
        val reducedMotion = booleanPreferencesKey("reduced_motion")
        val pathHints = booleanPreferencesKey("show_path_hints")
        val onboarding = booleanPreferencesKey("onboarding_completed")
        val tutorial = booleanPreferencesKey("tutorial_completed")
        val theme = stringPreferencesKey("selected_theme")
        val pack = stringPreferencesKey("selected_pack")
        val lastDaily = longPreferencesKey("last_daily_claim_day")
        val streak = intPreferencesKey("daily_streak")
        val soundVolume = intPreferencesKey("sound_volume_pct")
        val musicVolume = intPreferencesKey("music_volume_pct")
    }

    val settings: Flow<UserSettings> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { p ->
            UserSettings(
                soundEnabled = p[Keys.sound] ?: true,
                musicEnabled = p[Keys.music] ?: true,
                vibrationEnabled = p[Keys.vibration] ?: true,
                reducedMotion = p[Keys.reducedMotion] ?: false,
                showPathHints = p[Keys.pathHints] ?: true,
                onboardingCompleted = p[Keys.onboarding] ?: false,
                tutorialCompleted = p[Keys.tutorial] ?: false,
                selectedThemeId = p[Keys.theme] ?: UserSettings.DEFAULT_THEME,
                selectedPackId = p[Keys.pack] ?: UserSettings.DEFAULT_PACK,
                lastDailyClaimEpochDay = p[Keys.lastDaily],
                dailyStreak = p[Keys.streak] ?: 0,
                soundVolume = (p[Keys.soundVolume] ?: 80) / 100f,
                musicVolume = (p[Keys.musicVolume] ?: 50) / 100f,
            )
        }

    suspend fun current(): UserSettings = settings.first()

    suspend fun setSoundEnabled(value: Boolean) = dataStore.edit { it[Keys.sound] = value }
    suspend fun setMusicEnabled(value: Boolean) = dataStore.edit { it[Keys.music] = value }
    suspend fun setVibrationEnabled(value: Boolean) = dataStore.edit { it[Keys.vibration] = value }
    suspend fun setReducedMotion(value: Boolean) = dataStore.edit { it[Keys.reducedMotion] = value }
    suspend fun setShowPathHints(value: Boolean) = dataStore.edit { it[Keys.pathHints] = value }
    suspend fun setOnboardingCompleted(value: Boolean) = dataStore.edit { it[Keys.onboarding] = value }
    suspend fun setTutorialCompleted(value: Boolean) = dataStore.edit { it[Keys.tutorial] = value }
    suspend fun setSelectedTheme(id: String) = dataStore.edit { it[Keys.theme] = id }
    suspend fun setSelectedPack(id: String) = dataStore.edit { it[Keys.pack] = id }
    suspend fun setSoundVolume(value: Float) = dataStore.edit { it[Keys.soundVolume] = (value * 100).toInt().coerceIn(0, 100) }
    suspend fun setMusicVolume(value: Float) = dataStore.edit { it[Keys.musicVolume] = (value * 100).toInt().coerceIn(0, 100) }

    /** Records a daily reward claim atomically so the streak and date always change together. */
    suspend fun recordDailyClaim(epochDay: Long, streak: Int) = dataStore.edit {
        it[Keys.lastDaily] = epochDay
        it[Keys.streak] = streak
    }

    /** Clears gameplay flags so the tutorial can be replayed. */
    suspend fun resetTutorial() = dataStore.edit { it[Keys.tutorial] = false }

    companion object {
        private const val FILE = "zoozy_settings"

        fun create(context: Context, scope: CoroutineScope): SettingsStore = SettingsStore(
            PreferenceDataStoreFactory.create(
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                scope = scope,
                produceFile = { context.applicationContext.preferencesDataStoreFile(FILE) },
            ),
        )

        /** For tests: a store backed by an explicit file. */
        fun createForFile(file: java.io.File, scope: CoroutineScope): SettingsStore = SettingsStore(
            PreferenceDataStoreFactory.create(scope = scope, produceFile = { file }),
        )
    }
}
