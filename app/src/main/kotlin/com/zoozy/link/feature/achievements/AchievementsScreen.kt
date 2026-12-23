package com.zoozy.link.feature.achievements

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.zoozy.link.data.AchievementState
import com.zoozy.link.data.AchievementStatus
import com.zoozy.link.data.ProgressRepository
import com.zoozy.link.ui.RewardRow
import com.zoozy.link.ui.appViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AchievementsViewModel(private val progress: ProgressRepository, private val sound: SoundEffects) : ViewModel() {
    val state: StateFlow<List<AchievementState>?> = progress.achievementStates.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun claim(id: String) = viewModelScope.launch {
        if (progress.claimAchievement(id) != null) sound.play(Sfx.COIN)
    }
}

@Composable
fun AchievementsScreen(onBack: () -> Unit) {
    val vm = appViewModel { c -> AchievementsViewModel(c.progress, SoundEffects { c.audio.play(it) }) }
    val list by vm.state.collectAsStateWithLifecycle()

    MenuBackground(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            ZoozyTopBar("Achievements", onBack) {
                val items = list.orEmpty()
                Chip("${items.count { it.status == AchievementStatus.CLAIMED }}/${items.size}", ZoozyColors.SunflowerDark)
            }
            val items = list ?: return@Column
            // Claimable first, then in-progress, then finished ones.
            val sorted = items.sortedBy { when (it.status) { AchievementStatus.CLAIMABLE -> 0; AchievementStatus.LOCKED -> 1; AchievementStatus.CLAIMED -> 2 } }
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                items(sorted, key = { it.definition.id }) { a ->
                    AchievementCard(a, onClaim = { vm.claim(a.definition.id) }, Modifier.widthIn(max = 560.dp))
                    Spacer(Modifier.height(10.dp))
                }
            }
        }
    }
}

@Composable
private fun AchievementCard(a: AchievementState, onClaim: () -> Unit, modifier: Modifier) {
    val def = a.definition
    val color = when (a.status) {
        AchievementStatus.CLAIMED -> ZoozyColors.Success
        AchievementStatus.CLAIMABLE -> ZoozyColors.Sunflower
        AchievementStatus.LOCKED -> ZoozyColors.Locked
    }
    ZoozyPanel(
        modifier.fillMaxWidth().semantics(mergeDescendants = true) {
            contentDescription = "${def.title}. ${def.description}. " + when (a.status) {
                AchievementStatus.CLAIMED -> "Completed"
                AchievementStatus.CLAIMABLE -> "Reward ready"
                AchievementStatus.LOCKED -> "${(a.progress * 100).toInt()} percent"
            }
        },
        padding = PaddingValues(14.dp),
        elevation = 6.dp,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(50.dp).clip(CircleShape).background(color.copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
                Icon(ZoozyIcons.Trophy, contentDescription = null, tint = if (a.status == AchievementStatus.LOCKED) ZoozyColors.Locked else color, modifier = Modifier.size(28.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(def.title, fontFamily = Fredoka, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = ZoozyColors.Ink)
                Text(def.description, fontFamily = Fredoka, fontSize = 13.sp, color = ZoozyColors.InkSoft)
                if (a.status == AchievementStatus.LOCKED) {
                    Spacer(Modifier.height(6.dp))
                    ProgressBar(a.progress, Modifier.fillMaxWidth(), color = ZoozyColors.Sunflower, height = 10.dp)
                }
                Spacer(Modifier.height(6.dp))
                RewardRow(def.reward)
            }
            Spacer(Modifier.width(10.dp))
            when (a.status) {
                AchievementStatus.CLAIMED -> Icon(ZoozyIcons.Check, contentDescription = null, tint = ZoozyColors.Success, modifier = Modifier.size(30.dp))
                AchievementStatus.CLAIMABLE -> ZoozyButton("Claim", onClaim, colors = ButtonColors.Gold, height = 42.dp, textSizeSp = 15)
                AchievementStatus.LOCKED -> Unit
            }
        }
    }
}
