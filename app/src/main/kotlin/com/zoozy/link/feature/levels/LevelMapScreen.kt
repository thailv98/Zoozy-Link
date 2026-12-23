package com.zoozy.link.feature.levels

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.zoozy.link.core.designsystem.ButtonColors
import com.zoozy.link.core.designsystem.Chip
import com.zoozy.link.core.designsystem.Fredoka
import com.zoozy.link.core.designsystem.MenuBackground
import com.zoozy.link.core.designsystem.StarRow
import com.zoozy.link.core.designsystem.ZoozyButton
import com.zoozy.link.core.designsystem.ZoozyColors
import com.zoozy.link.core.designsystem.ZoozyIcons
import com.zoozy.link.core.designsystem.ZoozyPanel
import com.zoozy.link.core.designsystem.ZoozyTopBar
import com.zoozy.link.data.LevelProgress
import com.zoozy.link.data.ProgressRepository
import com.zoozy.link.data.SessionRepository
import com.zoozy.link.game.engine.level.LevelCatalog
import com.zoozy.link.game.engine.level.World
import com.zoozy.link.game.engine.model.Gravity
import com.zoozy.link.game.engine.session.GameMode
import com.zoozy.link.ui.ZoozyCardDialog
import com.zoozy.link.ui.appViewModel
import com.zoozy.link.ui.formatDuration
import com.zoozy.link.ui.formatNumber
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class LevelMapState(
    val loading: Boolean = true,
    val progress: Map<Int, LevelProgress> = emptyMap(),
    val highestCleared: Int = 0,
    val savedLevel: Int? = null,
) {
    val nextLevel: Int get() = (highestCleared + 1).coerceAtMost(LevelCatalog.TOTAL_LEVELS)
    fun unlocked(level: Int) = level <= highestCleared + 1
    fun starsIn(world: World) = (world.firstLevel..world.lastLevel).sumOf { progress[it]?.stars ?: 0 }
}

class LevelMapViewModel(progress: ProgressRepository, sessions: SessionRepository) : ViewModel() {
    val state: StateFlow<LevelMapState> = combine(progress.levelProgress, progress.highestCleared, sessions.savedGames) { p, h, saved ->
        LevelMapState(false, p, h, saved.firstOrNull { it.mode == GameMode.CLASSIC }?.levelNumber)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LevelMapState())
}

private val worldColors = listOf(
    ZoozyColors.Mint, ZoozyColors.Success, ZoozyColors.Sky, ZoozyColors.Sunflower, ZoozyColors.Tangerine,
    Color(0xFF7FD3F7), Color(0xFFF2A65A), Color(0xFF6CC47B), ZoozyColors.Lavender, ZoozyColors.Bubblegum,
)

@Composable
fun LevelMapScreen(onBack: () -> Unit, onLevel: (level: Int, resume: Boolean) -> Unit) {
    val vm = appViewModel { c -> LevelMapViewModel(c.progress, c.sessions) }
    val state by vm.state.collectAsStateWithLifecycle()
    var chosen by rememberSaveable { mutableStateOf<Int?>(null) }
    val listState = rememberLazyListState()

    LaunchedEffect(state.loading) {
        if (!state.loading) listState.scrollToItem(((state.nextLevel - 1) / LevelCatalog.LEVELS_PER_WORLD).coerceAtLeast(0))
    }

    MenuBackground(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            ZoozyTopBar("Level Map", onBack) {
                val total = state.progress.values.sumOf { it.stars }
                Chip("★ $total / ${LevelCatalog.TOTAL_LEVELS * 3}", ZoozyColors.SunflowerDark)
            }
            LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp)) {
                items(LevelCatalog.worlds, key = { it.index }) { world ->
                    WorldSection(world, state, worldColors[world.index % worldColors.size]) { chosen = it }
                }
            }
        }
    }

    chosen?.let { level ->
        LevelInfoDialog(
            level = level,
            progress = state.progress[level],
            canResume = state.savedLevel == level,
            onPlay = { resume -> chosen = null; onLevel(level, resume) },
            onDismiss = { chosen = null },
        )
    }
}

@Composable
private fun WorldSection(world: World, state: LevelMapState, color: Color, onSelect: (Int) -> Unit) {
    val locked = !state.unlocked(world.firstLevel)
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .shadow(6.dp, RoundedCornerShape(22.dp))
                .clip(RoundedCornerShape(22.dp))
                .background(Brush.horizontalGradient(listOf(color, color.copy(alpha = 0.75f))))
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("World ${world.index + 1}", fontFamily = Fredoka, fontSize = 13.sp, color = Color.White.copy(alpha = 0.9f))
                Text(world.name, fontFamily = Fredoka, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = Color.White)
                val feature = worldFeature(world)
                if (feature != null) Text(feature, fontFamily = Fredoka, fontSize = 13.sp, color = Color.White.copy(alpha = 0.92f))
            }
            if (locked) {
                Icon(ZoozyIcons.Lock, contentDescription = "Locked", tint = Color.White, modifier = Modifier.size(28.dp))
            } else {
                Column(horizontalAlignment = Alignment.End) {
                    Icon(ZoozyIcons.Star, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                    Text("${state.starsIn(world)}/${LevelCatalog.LEVELS_PER_WORLD * 3}", fontFamily = Fredoka, fontWeight = FontWeight.Bold, color = Color.White, fontSize = 15.sp)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        WindingPath(world, state, color, onSelect)
    }
}

private fun worldFeature(world: World): String? {
    val gravities = (world.firstLevel..world.lastLevel).map { LevelCatalog.level(it).gravity }.toSet() - Gravity.NONE
    return if (gravities.isEmpty()) null else "Tiles slide after matches!"
}

private const val NODES_PER_ROW = 5

/** Level nodes laid out in a snake pattern joined by a dotted trail. */
@Composable
private fun WindingPath(world: World, state: LevelMapState, color: Color, onSelect: (Int) -> Unit) {
    val levels = (world.firstLevel..world.lastLevel).toList()
    val rows = levels.chunked(NODES_PER_ROW)
    val rowHeight = 84.dp
    BoxWithConstraints(Modifier.fillMaxWidth().height(rowHeight * rows.size)) {
        val node = 58.dp
        val slot = maxWidth / NODES_PER_ROW
        fun centerX(index: Int, row: Int): androidx.compose.ui.unit.Dp {
            val col = if (row % 2 == 0) index else NODES_PER_ROW - 1 - index
            return slot * col + slot / 2
        }
        Canvas(Modifier.fillMaxSize()) {
            val pts = rows.flatMapIndexed { r, row ->
                row.indices.map { i -> Offset(centerX(i, r).toPx(), (rowHeight * r + rowHeight / 2).toPx()) }
            }
            for ((a, b) in pts.zipWithNext()) {
                drawLine(
                    Color.White.copy(alpha = 0.85f), a, b, strokeWidth = 7.dp.toPx(), cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(2f, 16.dp.toPx())),
                )
            }
        }
        rows.forEachIndexed { r, row ->
            row.forEachIndexed { i, level ->
                LevelNode(
                    level = level,
                    stars = state.progress[level]?.stars ?: 0,
                    unlocked = state.unlocked(level),
                    current = level == state.nextLevel && level > state.highestCleared,
                    saved = state.savedLevel == level,
                    color = color,
                    modifier = Modifier.offset(x = centerX(i, r) - node / 2, y = rowHeight * r + (rowHeight - node) / 2).size(node),
                    onClick = { onSelect(level) },
                )
            }
        }
    }
}

@Composable
private fun LevelNode(level: Int, stars: Int, unlocked: Boolean, current: Boolean, saved: Boolean, color: Color, modifier: Modifier, onClick: () -> Unit) {
    val description = when {
        !unlocked -> "Level $level, locked"
        stars > 0 -> "Level $level, $stars stars"
        else -> "Level $level, not yet cleared"
    }
    Box(
        modifier
            .semantics { contentDescription = description }
            .clickable(enabled = unlocked, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(52.dp)
                .shadow(if (current) 10.dp else 4.dp, CircleShape)
                .clip(CircleShape)
                .background(if (unlocked) (if (stars > 0) color else Color.White) else ZoozyColors.Locked)
                .border(if (current) 4.dp else 3.dp, if (current) ZoozyColors.Tangerine else Color.White, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (unlocked) {
                Text(
                    level.toString(), fontFamily = Fredoka, fontWeight = FontWeight.Bold, fontSize = if (level >= 100) 16.sp else 19.sp,
                    color = if (stars > 0) Color.White else ZoozyColors.Ink,
                )
            } else {
                Icon(ZoozyIcons.Lock, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }
        if (stars > 0) {
            StarRow(stars, Modifier.align(Alignment.BottomCenter).offset(y = 8.dp), size = 14.dp, spacing = 0.dp, emptyColor = Color.White.copy(alpha = 0.8f))
        }
        if (saved) {
            Box(Modifier.align(Alignment.TopEnd).size(18.dp).clip(CircleShape).background(ZoozyColors.Tangerine).border(2.dp, Color.White, CircleShape), contentAlignment = Alignment.Center) {
                Icon(ZoozyIcons.Play, contentDescription = null, tint = Color.White, modifier = Modifier.size(10.dp))
            }
        }
    }
}

@Composable
private fun LevelInfoDialog(level: Int, progress: LevelProgress?, canResume: Boolean, onPlay: (Boolean) -> Unit, onDismiss: () -> Unit) {
    val config = remember(level) { LevelCatalog.level(level) }
    ZoozyCardDialog(title = "Level $level", onDismiss = onDismiss, accent = ZoozyColors.Sky) {
        StarRow(progress?.stars ?: 0, size = 36.dp)
        Spacer(Modifier.height(12.dp))
        ZoozyPanel(Modifier.fillMaxWidth(), color = ZoozyColors.Cream, elevation = 0.dp, padding = androidx.compose.foundation.layout.PaddingValues(14.dp)) {
            InfoRow("World", LevelCatalog.worldOf(level).name)
            InfoRow("Pairs", config.pairCount.toString())
            InfoRow("Animals", config.typeCount.toString())
            InfoRow("Time limit", config.timeLimitSeconds?.let { formatDuration(it * 1000L) } ?: "None")
            if (config.gravity != Gravity.NONE) InfoRow("Tiles slide", gravityName(config.gravity))
            if (progress != null && progress.bestScore > 0) InfoRow("Best score", formatNumber(progress.bestScore.toLong()))
        }
        Spacer(Modifier.height(16.dp))
        if (canResume) {
            ZoozyButton("Continue", { onPlay(true) }, Modifier.fillMaxWidth(), colors = ButtonColors.Mint, icon = ZoozyIcons.Play)
            Spacer(Modifier.height(10.dp))
            ZoozyButton("Start Over", { onPlay(false) }, Modifier.fillMaxWidth(), colors = ButtonColors.Light, icon = ZoozyIcons.Refresh, height = 50.dp, textSizeSp = 16)
        } else {
            ZoozyButton(if ((progress?.stars ?: 0) > 0) "Play Again" else "Play", { onPlay(false) }, Modifier.fillMaxWidth(), colors = ButtonColors.Mint, icon = ZoozyIcons.Play)
        }
    }
}

private fun gravityName(g: Gravity) = when (g) {
    Gravity.DOWN -> "Down"
    Gravity.UP -> "Up"
    Gravity.LEFT -> "Left"
    Gravity.RIGHT -> "Right"
    Gravity.NONE -> "No"
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontFamily = Fredoka, fontSize = 15.sp, color = ZoozyColors.InkSoft)
        Text(value, fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = ZoozyColors.Ink)
    }
}
