package com.zoozy.link.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zoozy.link.core.audio.Sfx
import com.zoozy.link.core.audio.SoundEffects
import com.zoozy.link.core.preferences.SettingsStore
import com.zoozy.link.data.AchievementStatus
import com.zoozy.link.data.DailyChallengeState
import com.zoozy.link.data.DailyRewardRepository
import com.zoozy.link.data.DailyRewardState
import com.zoozy.link.data.EntitlementRepository
import com.zoozy.link.data.ProgressRepository
import com.zoozy.link.data.SavedGame
import com.zoozy.link.data.SessionRepository
import com.zoozy.link.data.WalletRepository
import com.zoozy.link.game.engine.economy.Reward
import com.zoozy.link.game.engine.economy.Wallet
import com.zoozy.link.game.engine.level.LevelCatalog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val loading: Boolean = true,
    val wallet: Wallet = Wallet.STARTING,
    val nextLevel: Int = 1,
    val worldName: String = LevelCatalog.worlds.first().name,
    val totalStars: Int = 0,
    val savedGames: List<SavedGame> = emptyList(),
    val dailyReward: DailyRewardState? = null,
    val claimableMissions: Int = 0,
    val claimableAchievements: Int = 0,
    val premium: Boolean = false,
    val dailyChallenge: DailyChallengeState? = null,
    val musicEnabled: Boolean = true,
    val soundEnabled: Boolean = true,
)

class HomeViewModel(
    progress: ProgressRepository,
    wallet: WalletRepository,
    sessions: SessionRepository,
    entitlements: EntitlementRepository,
    private val dailyRewards: DailyRewardRepository,
    private val settings: SettingsStore,
    private val sound: SoundEffects,
) : ViewModel() {

    private val premium = entitlements.entitlements.map { it.premium }

    private val _claimed = MutableStateFlow<Reward?>(null)
    /** Reward just claimed from the daily calendar, shown in a celebration overlay. */
    val claimedReward: StateFlow<Reward?> = _claimed.asStateFlow()

    private val core = combine(wallet.wallet, progress.nextLevel, progress.levelProgress, sessions.savedGames, premium) { w, next, levels, saved, isPremium ->
        HomeUiState(
            loading = false,
            wallet = w,
            nextLevel = next,
            worldName = LevelCatalog.worldOf(next).name,
            totalStars = levels.values.sumOf { it.stars },
            savedGames = saved,
            premium = isPremium,
        )
    }

    private val extras = combine(
        dailyRewards.state(premium),
        progress.todayMissions,
        progress.achievementStates,
        progress.todayDailyChallenge,
        settings.settings,
    ) { daily, missions, achievements, challenge, s ->
        Extras(daily, missions.count { it.claimable }, achievements.count { it.status == AchievementStatus.CLAIMABLE }, challenge, s.musicEnabled, s.soundEnabled)
    }

    private data class Extras(
        val daily: DailyRewardState,
        val missions: Int,
        val achievements: Int,
        val challenge: DailyChallengeState?,
        val music: Boolean,
        val sound: Boolean,
    )

    val state: StateFlow<HomeUiState> = combine(core, extras) { c, e ->
        c.copy(
            dailyReward = e.daily,
            claimableMissions = e.missions,
            claimableAchievements = e.achievements,
            dailyChallenge = e.challenge,
            musicEnabled = e.music,
            soundEnabled = e.sound,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    fun claimDailyReward() {
        viewModelScope.launch {
            val reward = dailyRewards.claim(state.value.premium)
            if (reward != null) {
                sound.play(Sfx.COIN)
                _claimed.value = reward
            }
        }
    }

    fun dismissClaimed() {
        _claimed.value = null
    }

    fun toggleMusic() {
        viewModelScope.launch { settings.setMusicEnabled(!state.value.musicEnabled) }
    }

    fun click() = sound.play(Sfx.TAP)
}
