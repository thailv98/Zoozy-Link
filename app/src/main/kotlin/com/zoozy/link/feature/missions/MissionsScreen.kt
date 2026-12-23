package com.zoozy.link.feature.missions

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.zoozy.link.core.audio.Sfx
import com.zoozy.link.core.audio.SoundEffects
import com.zoozy.link.core.common.TimeProvider
import com.zoozy.link.core.designsystem.ButtonColors
import com.zoozy.link.core.designsystem.Chip
import com.zoozy.link.core.designsystem.Fredoka
import com.zoozy.link.core.designsystem.MenuBackground
import com.zoozy.link.core.designsystem.ProgressBar
import com.zoozy.link.core.designsystem.ZoozyButton
import com.zoozy.link.core.designsystem.ZoozyColors
import com.zoozy.link.core.designsystem.ZoozyIcons
import com.zoozy.link.core.designsystem.ZoozyPanel
import com.zoozy.link.core.designsystem.ZoozyTopBar
import com.zoozy.link.data.DailyChallengeState
import com.zoozy.link.data.DailyRewardRepository
import com.zoozy.link.data.DailyRewardState
import com.zoozy.link.data.EntitlementRepository
import com.zoozy.link.data.MissionState
import com.zoozy.link.data.ProgressRepository
import com.zoozy.link.feature.home.DailyRewardDialog
import com.zoozy.link.game.engine.economy.Reward
import com.zoozy.link.ui.RewardRow
import com.zoozy.link.ui.SectionTitle
import com.zoozy.link.ui.appViewModel
import com.zoozy.link.ui.formatDuration
import com.zoozy.link.ui.formatNumber
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

data class MissionsUiState(
    val loading: Boolean = true,
    val missions: List<MissionState> = emptyList(),
    val daily: DailyChallengeState? = null,
    val reward: DailyRewardState? = null,
    val premium: Boolean = false,
    val millisUntilReset: Long = 0,
)

class MissionsViewModel(
    private val progress: ProgressRepository,
    private val dailyRewards: DailyRewardRepository,
    entitlements: EntitlementRepository,
    private val time: TimeProvider,
    private val sound: SoundEffects,
) : ViewModel() {
    private val premium = entitlements.entitlements.map { it.premium }
    private val refresh = MutableStateFlow(0)

    private val _claimed = MutableStateFlow<Reward?>(null)
    val claimed: StateFlow<Reward?> = _claimed.asStateFlow()

    val state: StateFlow<MissionsUiState> = combine(
        progress.todayMissions, progress.todayDailyChallenge, dailyRewards.state(premium), premium, refresh,
    ) { missions, daily, reward, isPremium, _ ->
        MissionsUiState(false, missions, daily, reward, isPremium, millisUntilMidnight())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MissionsUiState())

    private fun millisUntilMidnight(): Long {
        val zone = java.time.ZoneId.systemDefault()
        val next = time.today().plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return (next - time.nowMillis()).coerceAtLeast(0)
    }

    fun claimMission(id: String) = viewModelScope.launch {
        val reward = progress.claimMission(id)
        if (reward != null) {
            sound.play(Sfx.COIN)
            _claimed.value = reward
        }
    }

    fun claimDaily() = viewModelScope.launch {
        val reward = dailyRewards.claim(state.value.premium)
        if (reward != null) {
            sound.play(Sfx.COIN)
            _claimed.value = reward
        }
    }

    fun dismissClaimed() {
        _claimed.value = null
    }
}

@Composable
fun MissionsScreen(onBack: () -> Unit, onPlayDaily: () -> Unit) {
    val vm = appViewModel { c ->
        MissionsViewModel(c.progress, c.dailyRewards, c.entitlementRepository, c.time, SoundEffects { c.audio.play(it) })
    }
    val state by vm.state.collectAsStateWithLifecycle()
    val claimed by vm.claimed.collectAsStateWithLifecycle()
    var showCalendar by rememberSaveable { mutableStateOf(false) }

    MenuBackground(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            ZoozyTopBar("Daily", onBack)
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(Modifier.widthIn(max = 560.dp)) {
                    DailyChallengeCard(state.daily, onPlayDaily)
                    Spacer(Modifier.height(18.dp))
                    state.reward?.let { reward ->
                        StreakCard(reward, onOpen = { showCalendar = true })
                        Spacer(Modifier.height(18.dp))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SectionTitle("Today's Missions", Modifier.weight(1f).padding(start = 6.dp))
                        Text("New in ${formatDuration(state.millisUntilReset)}", fontFamily = Fredoka, fontSize = 13.sp, color = ZoozyColors.InkSoft)
                    }
                    Spacer(Modifier.height(8.dp))
                    for (mission in state.missions) {
                        MissionCard(mission, onClaim = { vm.claimMission(mission.definition.id) })
                        Spacer(Modifier.height(10.dp))
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }

    if (showCalendar) {
        state.reward?.let { r ->
            DailyRewardDialog(r.todayIndex, r.streak, r.canClaim, state.premium, onClaim = { vm.claimDaily(); showCalendar = false }, onDismiss = { showCalendar = false })
        }
    }
    claimed?.let { reward ->
        com.zoozy.link.ui.ZoozyCardDialog("Reward Collected!", onDismiss = vm::dismissClaimed, accent = ZoozyColors.Success) {
            RewardRow(reward)
            Spacer(Modifier.height(16.dp))
            ZoozyButton("Yay!", vm::dismissClaimed, Modifier.fillMaxWidth(), colors = ButtonColors.Mint)
        }
    }
}

@Composable
private fun DailyChallengeCard(daily: DailyChallengeState?, onPlay: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(Brush.linearGradient(listOf(ZoozyColors.Sky, ZoozyColors.Lavender)))
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(ZoozyIcons.Calendar, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("Daily Challenge", fontFamily = Fredoka, fontWeight = FontWeight.Bold, fontSize = 21.sp, color = Color.White)
                Text("One special board for everyone, every day.", fontFamily = Fredoka, fontSize = 14.sp, color = Color.White.copy(alpha = 0.92f))
            }
            if (daily?.won == true) Chip("Done", ZoozyColors.Success)
        }
        Spacer(Modifier.height(12.dp))
        if (daily != null && daily.attempts > 0) {
            Text(
                "Best score ${formatNumber(daily.bestScore.toLong())} · ${daily.attempts} ${if (daily.attempts == 1) "attempt" else "attempts"}",
                fontFamily = Fredoka, fontSize = 15.sp, color = Color.White,
            )
            Spacer(Modifier.height(10.dp))
        } else {
            Text("First win today: 200 coins, 1 hint and 1 shuffle.", fontFamily = Fredoka, fontSize = 15.sp, color = Color.White)
            Spacer(Modifier.height(10.dp))
        }
        ZoozyButton(
            if (daily?.won == true) "Play Again" else "Play Today's Board", onPlay, Modifier.fillMaxWidth(),
            colors = ButtonColors.Gold, icon = ZoozyIcons.Play, height = 52.dp, textSizeSp = 17,
        )
    }
}

@Composable
private fun StreakCard(reward: DailyRewardState, onOpen: () -> Unit) {
    ZoozyPanel(Modifier.fillMaxWidth(), padding = PaddingValues(16.dp), elevation = 6.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).clip(CircleShape).background(ZoozyColors.Sunflower.copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
                Icon(ZoozyIcons.Gift, contentDescription = null, tint = ZoozyColors.SunflowerDark, modifier = Modifier.size(28.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Login streak: ${reward.streak} ${if (reward.streak == 1) "day" else "days"}", fontFamily = Fredoka, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = ZoozyColors.Ink)
                Text(
                    if (reward.canClaim) "Today's gift is ready!" else "Every 7th day brings a streak bonus.",
                    fontFamily = Fredoka, fontSize = 14.sp, color = ZoozyColors.InkSoft,
                )
            }
            ZoozyButton(
                if (reward.canClaim) "Open" else "View", onOpen,
                colors = if (reward.canClaim) ButtonColors.Gold else ButtonColors.Light, height = 44.dp, textSizeSp = 15,
            )
        }
    }
}

@Composable
private fun MissionCard(mission: MissionState, onClaim: () -> Unit) {
    val def = mission.definition
    ZoozyPanel(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
            contentDescription = "${def.title}, ${mission.progress.coerceAtMost(def.target)} of ${def.target}" + when {
                mission.claimed -> ", claimed"
                mission.claimable -> ", ready to claim"
                else -> ""
            }
        },
        padding = PaddingValues(14.dp),
        elevation = 6.dp,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(ZoozyColors.Sky.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                Icon(ZoozyIcons.Target, contentDescription = null, tint = ZoozyColors.SkyDark, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(def.title, fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = ZoozyColors.Ink)
                Spacer(Modifier.height(6.dp))
                ProgressBar(mission.progress.toFloat() / def.target.coerceAtLeast(1), Modifier.fillMaxWidth(), color = if (mission.complete) ZoozyColors.Success else ZoozyColors.Sky)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("${mission.progress.coerceAtMost(def.target)} / ${def.target}", fontFamily = Fredoka, fontSize = 13.sp, color = ZoozyColors.InkSoft)
                    RewardRow(def.reward)
                }
            }
            Spacer(Modifier.width(10.dp))
            when {
                mission.claimed -> Icon(ZoozyIcons.Check, contentDescription = null, tint = ZoozyColors.Success, modifier = Modifier.size(30.dp))
                else -> ZoozyButton("Claim", onClaim, colors = ButtonColors.Mint, enabled = mission.claimable, height = 42.dp, textSizeSp = 15)
            }
        }
    }
}
