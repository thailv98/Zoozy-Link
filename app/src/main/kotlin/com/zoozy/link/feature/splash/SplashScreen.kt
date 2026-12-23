package com.zoozy.link.feature.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.zoozy.link.core.designsystem.LocalZoozyUiPrefs
import com.zoozy.link.core.designsystem.MenuBackground
import com.zoozy.link.core.designsystem.ZoozyColors
import com.zoozy.link.core.designsystem.ZoozyLogo
import com.zoozy.link.ui.LocalAppContainer
import kotlinx.coroutines.delay

/** Animated brand splash shown after the system splash while settings load. */
@Composable
fun SplashScreen(onFinished: (onboarded: Boolean) -> Unit) {
    val container = LocalAppContainer.current
    val reducedMotion = LocalZoozyUiPrefs.current.reducedMotion
    val scale = remember { Animatable(0.6f) }
    LaunchedEffect(Unit) {
        if (!reducedMotion) scale.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessLow)) else scale.snapTo(1f)
        val settings = container.settings.current()
        delay(if (reducedMotion) 200 else 650)
        onFinished(settings.onboardingCompleted)
    }
    MenuBackground(Modifier.fillMaxSize()) {
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            ZoozyLogo(Modifier.graphicsLayer { scaleX = scale.value; scaleY = scale.value }, iconSize = 110.dp)
            Spacer(Modifier.height(28.dp))
            LoadingDots()
            Spacer(Modifier.height(10.dp))
            Text("Gathering the animals…", style = MaterialTheme.typography.bodyMedium, color = ZoozyColors.InkSoft)
        }
    }
}

@Composable
fun LoadingDots(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "dots")
    val colors = listOf(ZoozyColors.Tangerine, ZoozyColors.Mint, ZoozyColors.Lavender)
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        colors.forEachIndexed { i, color ->
            val offset by transition.animateFloat(
                0f, -10f,
                infiniteRepeatable(tween(420, delayMillis = i * 120), RepeatMode.Reverse),
                label = "dot$i",
            )
            Box(Modifier.size(12.dp).graphicsLayer { translationY = offset }.clip(CircleShape).background(color))
        }
    }
}
