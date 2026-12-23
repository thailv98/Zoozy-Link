package com.zoozy.link.feature.gameplay

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zoozy.link.core.designsystem.ButtonColors
import com.zoozy.link.core.designsystem.Fredoka
import com.zoozy.link.core.designsystem.LocalZoozyUiPrefs
import com.zoozy.link.core.designsystem.ZoozyButton
import com.zoozy.link.core.designsystem.ZoozyColors
import com.zoozy.link.core.designsystem.ZoozyIconButton
import com.zoozy.link.core.designsystem.ZoozyIcons
import com.zoozy.link.data.GameRewardSummary
import com.zoozy.link.game.engine.economy.Economy
import com.zoozy.link.game.engine.economy.Reward
import com.zoozy.link.ui.RewardRow
import com.zoozy.link.ui.ZoozyCardDialog
import com.zoozy.link.ui.formatDuration
import com.zoozy.link.ui.formatNumber

@Composable
fun PauseDialog(
    state: GameUiState,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onHome: () -> Unit,
    onToggleSound: () -> Unit,
    onToggleMusic: () -> Unit,
) {
    ZoozyCardDialog(title = "Paused", onDismiss = onResume, accent = ZoozyColors.Lavender) {
        Text(titleFor(state), fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, color = ZoozyColors.Ink)
        Text(
            "Score ${formatNumber(state.score.toLong())} · ${(state.progress * 100).toInt()}% cleared",
            fontFamily = Fredoka, fontSize = 15.sp, color = ZoozyColors.InkSoft,
        )
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            ZoozyIconButton(
                if (state.soundEnabled) ZoozyIcons.Sound else ZoozyIcons.SoundOff,
                contentDescription = if (state.soundEnabled) "Sound effects on" else "Sound effects off",
                onClick = onToggleSound,
                colors = if (state.soundEnabled) ButtonColors.Sky else ButtonColors.Disabled,
            )
            ZoozyIconButton(
                ZoozyIcons.Music,
                contentDescription = if (state.musicEnabled) "Music on" else "Music off",
                onClick = onToggleMusic,
                colors = if (state.musicEnabled) ButtonColors.Pink else ButtonColors.Disabled,
            )
        }
        Spacer(Modifier.height(16.dp))
        ZoozyButton("Resume", onResume, Modifier.fillMaxWidth(), colors = ButtonColors.Mint, icon = ZoozyIcons.Play)
        Spacer(Modifier.height(10.dp))
        ZoozyButton("Restart", onRestart, Modifier.fillMaxWidth(), colors = ButtonColors.Sky, icon = ZoozyIcons.Refresh)
        Spacer(Modifier.height(10.dp))
        ZoozyButton("Save & Home", onHome, Modifier.fillMaxWidth(), colors = ButtonColors.Light, icon = ZoozyIcons.Home)
        Spacer(Modifier.height(6.dp))
        Text(
            "Your board is saved automatically. Continue any time from Home.",
            fontFamily = Fredoka, fontSize = 13.sp, color = ZoozyColors.InkSoft, textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun LevelCompleteDialog(
    state: GameUiState,
    outcome: GameOutcome,
    onNext: (() -> Unit)?,
    onReplay: () -> Unit,
    onHome: () -> Unit,
) {
    val title = when (state.mode) {
        com.zoozy.link.game.engine.session.GameMode.RELAX -> "Board Cleared!"
        com.zoozy.link.game.engine.session.GameMode.DAILY -> "Daily Complete!"
        else -> "Level Complete!"
    }
    ZoozyCardDialog(title = title, onDismiss = onHome, accent = ZoozyColors.Success, dismissible = false) {
        if (state.mode == com.zoozy.link.game.engine.session.GameMode.CLASSIC) {
            AnimatedStars(outcome.stars)
            Spacer(Modifier.height(10.dp))
        }
        StatLine("Score", formatNumber(outcome.score.toLong()))
        StatLine("Time", formatDuration(outcome.elapsedMs))
        StatLine("Best combo", "x${outcome.maxCombo}")
        Spacer(Modifier.height(12.dp))
        RewardsSection(outcome.summary)
        Spacer(Modifier.height(16.dp))
        if (onNext != null) {
            ZoozyButton("Next Level", onNext, Modifier.fillMaxWidth(), colors = ButtonColors.Mint, icon = ZoozyIcons.Forward, enabled = outcome.summary != null)
            Spacer(Modifier.height(10.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ZoozyButton(if (state.mode == com.zoozy.link.game.engine.session.GameMode.RELAX) "New Board" else "Replay", onReplay, Modifier.weight(1f), colors = ButtonColors.Sky, icon = ZoozyIcons.Refresh, height = 52.dp, textSizeSp = 16)
            ZoozyButton("Home", onHome, Modifier.weight(1f), colors = ButtonColors.Light, icon = ZoozyIcons.Home, height = 52.dp, textSizeSp = 16)
        }
    }
}

@Composable
fun LevelFailedDialog(
    state: GameUiState,
    outcome: GameOutcome,
    onContinue: () -> Unit,
    onRetry: () -> Unit,
    onHome: () -> Unit,
    onShop: () -> Unit,
) {
    ZoozyCardDialog(title = "Time's Up!", onDismiss = onHome, accent = ZoozyColors.Danger, dismissible = false) {
        Icon(ZoozyIcons.Timer, contentDescription = null, tint = ZoozyColors.Danger, modifier = Modifier.size(56.dp))
        Spacer(Modifier.height(8.dp))
        Text(
            "So close! ${(state.progress * 100).toInt()}% of the board cleared.",
            fontFamily = Fredoka, fontSize = 17.sp, color = ZoozyColors.Ink, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        if (outcome.canContinue) {
            val affordable = state.wallet.coins >= GameViewModel.CONTINUE_PRICE
            ZoozyButton(
                "+30s for ${GameViewModel.CONTINUE_PRICE}",
                onContinue,
                Modifier.fillMaxWidth(),
                colors = ButtonColors.Gold,
                icon = ZoozyIcons.Coin,
                enabled = affordable,
            )
            if (!affordable) {
                Spacer(Modifier.height(4.dp))
                Text("You need ${GameViewModel.CONTINUE_PRICE} coins to continue.", fontFamily = Fredoka, fontSize = 13.sp, color = ZoozyColors.InkSoft)
                Spacer(Modifier.height(6.dp))
                ZoozyButton("Get Coins", onShop, Modifier.fillMaxWidth(), colors = ButtonColors.Lavender, icon = ZoozyIcons.Bag, height = 48.dp, textSizeSp = 16)
            }
            Spacer(Modifier.height(10.dp))
        } else {
            RewardsSection(outcome.summary)
            Spacer(Modifier.height(12.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ZoozyButton("Retry", onRetry, Modifier.weight(1f), colors = ButtonColors.Primary, icon = ZoozyIcons.Refresh, height = 52.dp, textSizeSp = 16)
            ZoozyButton("Home", onHome, Modifier.weight(1f), colors = ButtonColors.Light, icon = ZoozyIcons.Home, height = 52.dp, textSizeSp = 16)
        }
    }
}

@Composable
fun TimedOverDialog(outcome: GameOutcome, onPlayAgain: () -> Unit, onHome: () -> Unit) {
    ZoozyCardDialog(title = "Challenge Over", onDismiss = onHome, accent = ZoozyColors.Tangerine, dismissible = false) {
        Icon(ZoozyIcons.Bolt, contentDescription = null, tint = ZoozyColors.Tangerine, modifier = Modifier.size(52.dp))
        Spacer(Modifier.height(6.dp))
        Text(formatNumber(outcome.score.toLong()), fontFamily = Fredoka, fontWeight = FontWeight.Bold, fontSize = 40.sp, color = ZoozyColors.Ink)
        if (outcome.summary?.newBest == true) {
            Text("New best score!", fontFamily = Fredoka, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = ZoozyColors.Bubblegum)
        }
        Spacer(Modifier.height(8.dp))
        StatLine("Stages cleared", outcome.stage.toString())
        StatLine("Pairs matched", outcome.pairs.toString())
        StatLine("Best combo", "x${outcome.maxCombo}")
        Spacer(Modifier.height(12.dp))
        RewardsSection(outcome.summary)
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ZoozyButton("Play Again", onPlayAgain, Modifier.weight(1f), colors = ButtonColors.Mint, icon = ZoozyIcons.Refresh, height = 52.dp, textSizeSp = 16)
            ZoozyButton("Home", onHome, Modifier.weight(1f), colors = ButtonColors.Light, icon = ZoozyIcons.Home, height = 52.dp, textSizeSp = 16)
        }
    }
}

@Composable
fun BuyItemDialog(item: BuyItem, coins: Long, onBuy: (BuyItem) -> Unit, onDismiss: () -> Unit, onShop: () -> Unit) {
    val (title, icon, size, price, color) = when (item) {
        BuyItem.HINT -> BuyInfo("Out of Hints", ZoozyIcons.Hint, Economy.HINT_PACK_SIZE, Economy.HINT_PACK_PRICE, ZoozyColors.Lavender)
        BuyItem.SHUFFLE -> BuyInfo("Out of Shuffles", ZoozyIcons.Shuffle, Economy.SHUFFLE_PACK_SIZE, Economy.SHUFFLE_PACK_PRICE, ZoozyColors.Mint)
    }
    val name = if (item == BuyItem.HINT) "hints" else "shuffles"
    ZoozyCardDialog(title = title, onDismiss = onDismiss, accent = color) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(56.dp))
        Spacer(Modifier.height(8.dp))
        Text("Get $size $name for $price coins?", fontFamily = Fredoka, fontSize = 17.sp, color = ZoozyColors.Ink, textAlign = TextAlign.Center)
        Text("You have ${formatNumber(coins.toLong())} coins.", fontFamily = Fredoka, fontSize = 14.sp, color = ZoozyColors.InkSoft)
        Spacer(Modifier.height(16.dp))
        ZoozyButton("Buy for $price", { onBuy(item) }, Modifier.fillMaxWidth(), colors = ButtonColors.Gold, icon = ZoozyIcons.Coin, enabled = coins >= price)
        Spacer(Modifier.height(10.dp))
        ZoozyButton("Visit Shop", onShop, Modifier.fillMaxWidth(), colors = ButtonColors.Lavender, icon = ZoozyIcons.Bag, height = 48.dp, textSizeSp = 16)
        Spacer(Modifier.height(10.dp))
        ZoozyButton("Not now", onDismiss, Modifier.fillMaxWidth(), colors = ButtonColors.Light, height = 48.dp, textSizeSp = 16)
    }
}

private data class BuyInfo(val title: String, val icon: ImageVector, val size: Int, val price: Int, val color: Color)

@Composable
private fun StatLine(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp).semantics(mergeDescendants = true) { contentDescription = "$label $value" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontFamily = Fredoka, fontSize = 16.sp, color = ZoozyColors.InkSoft, modifier = Modifier.weight(1f))
        Text(value, fontFamily = Fredoka, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = ZoozyColors.Ink)
    }
}

@Composable
private fun RewardsSection(summary: GameRewardSummary?) {
    if (summary == null) {
        CircularProgressIndicator(color = ZoozyColors.Tangerine, modifier = Modifier.size(28.dp))
        return
    }
    val total = Reward(coins = summary.coins) + summary.extraReward
    if (!total.isEmpty) {
        Text("Rewards", fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = ZoozyColors.InkSoft)
        Spacer(Modifier.height(4.dp))
        RewardRow(total)
    }
    for (mission in summary.completedMissions) {
        Spacer(Modifier.height(6.dp))
        Highlight(ZoozyIcons.Target, "Mission complete: ${mission.title}", ZoozyColors.Sky)
    }
    for (achievement in summary.newlyClaimableAchievements) {
        Spacer(Modifier.height(6.dp))
        Highlight(ZoozyIcons.Trophy, "Achievement ready: ${achievement.title}", ZoozyColors.Sunflower)
    }
    summary.unlockedNextLevel?.let {
        Spacer(Modifier.height(6.dp))
        Highlight(ZoozyIcons.Map, "Level $it unlocked", ZoozyColors.Mint)
    }
}

@Composable
private fun Highlight(icon: ImageVector, text: String, color: Color) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(color.copy(alpha = 0.15f)).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, fontFamily = Fredoka, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = ZoozyColors.Ink)
    }
}

@Composable
private fun AnimatedStars(stars: Int) {
    val reducedMotion = LocalZoozyUiPrefs.current.reducedMotion
    Row(
        Modifier.semantics(mergeDescendants = true) { contentDescription = "$stars of 3 stars" },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        for (i in 0 until 3) {
            val scale = remember { Animatable(if (reducedMotion) 1f else 0f) }
            LaunchedEffect(Unit) {
                if (!reducedMotion) {
                    kotlinx.coroutines.delay(250L + i * 220L)
                    scale.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 300f))
                }
            }
            val big = i == 1
            Icon(
                ZoozyIcons.Star,
                contentDescription = null,
                tint = if (i < stars) ZoozyColors.Sunflower else Color(0x22000000),
                modifier = Modifier
                    .padding(bottom = if (big) 12.dp else 0.dp)
                    .size(if (big) 64.dp else 50.dp)
                    .graphicsLayer { scaleX = scale.value; scaleY = scale.value },
            )
        }
    }
}
