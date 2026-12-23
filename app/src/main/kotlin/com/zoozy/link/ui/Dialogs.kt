package com.zoozy.link.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.zoozy.link.core.designsystem.Fredoka
import com.zoozy.link.core.designsystem.LocalZoozyUiPrefs
import com.zoozy.link.core.designsystem.ZoozyColors
import com.zoozy.link.core.designsystem.ZoozyDialogCard
import com.zoozy.link.core.designsystem.ZoozyIcons
import com.zoozy.link.game.engine.economy.Reward

/** Full-screen dialog with a springy card entrance. */
@Composable
fun ZoozyDialog(
    onDismiss: () -> Unit,
    dismissible: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = { if (dismissible) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = dismissible, dismissOnClickOutside = false),
    ) {
        val reducedMotion = LocalZoozyUiPrefs.current.reducedMotion
        val scale = remember { Animatable(if (reducedMotion) 1f else 0.8f) }
        LaunchedEffect(Unit) { scale.animateTo(1f, spring(dampingRatio = 0.55f)) }
        Box(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .widthIn(max = 440.dp)
                    .verticalScroll(rememberScrollState())
                    .graphicsLayer { scaleX = scale.value; scaleY = scale.value },
                contentAlignment = Alignment.Center,
                content = content,
            )
        }
    }
}

/** Convenience: dialog with the standard colored header card. */
@Composable
fun ZoozyCardDialog(
    title: String,
    onDismiss: () -> Unit,
    accent: Color = ZoozyColors.Tangerine,
    dismissible: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    ZoozyDialog(onDismiss, dismissible) {
        ZoozyDialogCard(title = title, accent = accent, content = content)
    }
}

/** Displays the goods contained in a reward as colored chips. */
@Composable
fun RewardRow(reward: Reward, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        if (reward.coins > 0) RewardChip(ZoozyIcons.Coin, "+${reward.coins}", ZoozyColors.Coin, "${reward.coins} coins")
        if (reward.hints > 0) RewardChip(ZoozyIcons.Hint, "+${reward.hints}", ZoozyColors.Lavender, "${reward.hints} hints")
        if (reward.shuffles > 0) RewardChip(ZoozyIcons.Shuffle, "+${reward.shuffles}", ZoozyColors.Mint, "${reward.shuffles} shuffles")
    }
}

@Composable
fun RewardChip(icon: ImageVector, text: String, color: Color, description: String) {
    Row(
        Modifier
            .semantics(mergeDescendants = true) { contentDescription = description }
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.16f))
            .padding(start = 4.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(24.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
        }
        Spacer(Modifier.width(5.dp))
        Text(text, fontFamily = Fredoka, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = ZoozyColors.Ink)
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier = modifier, fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, color = ZoozyColors.Ink)
}

@Composable
fun Labeled(content: @Composable ColumnScope.() -> Unit) = Column(horizontalAlignment = Alignment.CenterHorizontally, content = content)
