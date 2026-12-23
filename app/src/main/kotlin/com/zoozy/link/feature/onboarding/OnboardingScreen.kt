package com.zoozy.link.feature.onboarding

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zoozy.link.core.designsystem.AnimalTile
import com.zoozy.link.core.designsystem.ButtonColors
import com.zoozy.link.core.designsystem.MenuBackground
import com.zoozy.link.core.designsystem.ZoozyButton
import com.zoozy.link.core.designsystem.ZoozyColors
import com.zoozy.link.core.designsystem.ZoozyIcons
import com.zoozy.link.core.designsystem.ZoozyLogo
import com.zoozy.link.core.designsystem.ZoozyPanel
import com.zoozy.link.ui.LocalAppContainer
import kotlinx.coroutines.launch

private data class OnboardingPage(val title: String, val body: String, val art: @Composable () -> Unit)

@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val container = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    val pages = listOf(
        OnboardingPage("Welcome to Zoozy Link!", "A cozy puzzle full of cute animal friends. Clear the board by linking matching pairs.") {
            ZoozyLogo(iconSize = 96.dp, showWordmark = false)
        },
        OnboardingPage("Link matching pairs", "Tap two identical animals. They link if a path with at most two turns connects them through empty space, even around the edges.") {
            PathDemo()
        },
        OnboardingPage("Beat the clock, earn stars", "Clear 300 levels across 10 worlds. Faster clears earn more stars and coins. Hints and shuffles help when you're stuck.") {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("lion", "penguin", "frog").forEach { AnimalTile(it, 72.dp) }
            }
        },
    )
    val pager = rememberPagerState { pages.size }

    fun finish() {
        scope.launch {
            container.settings.setOnboardingCompleted(true)
            onDone()
        }
    }

    MenuBackground(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(20.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = ::finish) { Text("Skip", color = ZoozyColors.InkSoft, style = MaterialTheme.typography.titleMedium) }
            }
            HorizontalPager(pager, Modifier.weight(1f)) { index ->
                val page = pages[index]
                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Box(Modifier.height(220.dp), contentAlignment = Alignment.Center) { page.art() }
                    Spacer(Modifier.height(24.dp))
                    ZoozyPanel(Modifier.fillMaxWidth()) {
                        Text(page.title, style = MaterialTheme.typography.headlineMedium, color = ZoozyColors.Ink, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        Text(page.body, style = MaterialTheme.typography.bodyLarge, color = ZoozyColors.InkSoft, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalArrangement = Arrangement.Center) {
                repeat(pages.size) { i ->
                    val selected = pager.currentPage == i
                    val width by animateDpAsState(if (selected) 28.dp else 10.dp, label = "dot")
                    val color by animateColorAsState(if (selected) ZoozyColors.Tangerine else ZoozyColors.Line, label = "dotColor")
                    Box(Modifier.padding(4.dp).height(10.dp).width(width).clip(RoundedCornerShape(50)).background(color))
                }
            }
            val last = pager.currentPage == pages.lastIndex
            ZoozyButton(
                text = if (last) "Start playing" else "Next",
                onClick = { if (last) finish() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
                modifier = Modifier.fillMaxWidth(),
                colors = if (last) ButtonColors.Mint else ButtonColors.Primary,
                icon = if (last) ZoozyIcons.Play else null,
            )
        }
    }
}

@Composable
private fun PathDemo() {
    val tile: Dp = 64.dp
    Box(Modifier.size(tile * 3.4f, tile * 2.6f)) {
        Canvas(Modifier.matchParentSize()) {
            val t = tile.toPx()
            val path = Path().apply {
                moveTo(t * 0.5f + t * 0.2f, t * 0.5f + t * 0.2f)
                lineTo(t * 0.7f, size.height - t * 0.15f)
                lineTo(size.width - t * 0.7f, size.height - t * 0.15f)
                lineTo(size.width - t * 0.7f, t * 0.7f)
            }
            drawPath(path, ZoozyColors.Tangerine, style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round))
            drawCircle(ZoozyColors.Sunflower, 7.dp.toPx(), Offset(t * 0.7f, size.height - t * 0.15f))
            drawCircle(ZoozyColors.Sunflower, 7.dp.toPx(), Offset(size.width - t * 0.7f, size.height - t * 0.15f))
        }
        Box(Modifier.align(Alignment.TopStart).padding(8.dp)) { AnimalTile("bunny", tile) }
        Box(Modifier.align(Alignment.TopCenter).padding(top = 8.dp)) { AnimalTile("pig", tile) }
        Box(Modifier.align(Alignment.TopEnd).padding(8.dp)) { AnimalTile("bunny", tile) }
    }
}
