package com.zoozy.link.feature.stats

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.zoozy.link.core.designsystem.ButtonColors
import com.zoozy.link.core.designsystem.Fredoka
import com.zoozy.link.core.designsystem.MenuBackground
import com.zoozy.link.core.designsystem.ProgressBar
import com.zoozy.link.core.designsystem.ZoozyButton
import com.zoozy.link.core.designsystem.ZoozyColors
import com.zoozy.link.core.designsystem.ZoozyIcons
import com.zoozy.link.core.designsystem.ZoozyPanel
import com.zoozy.link.core.designsystem.ZoozyTopBar
import com.zoozy.link.data.EntitlementRepository
import com.zoozy.link.data.LevelProgress
import com.zoozy.link.data.ProgressRepository
import com.zoozy.link.game.engine.level.LevelCatalog
import com.zoozy.link.game.engine.progress.StatKey
import com.zoozy.link.ui.SectionTitle
import com.zoozy.link.ui.appViewModel
import com.zoozy.link.ui.formatDuration
import com.zoozy.link.ui.formatNumber
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class StatsUiState(
    val loading: Boolean = true,
    val stats: Map<StatKey, Long> = emptyMap(),
    val levels: Map<Int, LevelProgress> = emptyMap(),
    val premium: Boolean = false,
) {
    operator fun get(key: StatKey): Long = stats[key] ?: 0
}

class StatsViewModel(progress: ProgressRepository, entitlements: EntitlementRepository) : ViewModel() {
    val state: StateFlow<StatsUiState> = combine(progress.statistics, progress.levelProgress, entitlements.entitlements) { s, l, e ->
        StatsUiState(false, s, l, e.premium)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsUiState())
}

@Composable
fun StatisticsScreen(onBack: () -> Unit, onPremium: () -> Unit) {
    val vm = appViewModel { c -> StatsViewModel(c.progress, c.entitlementRepository) }
    val state by vm.state.collectAsStateWithLifecycle()

    MenuBackground(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            ZoozyTopBar("Statistics", onBack)
            if (state.loading) return@Column
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(Modifier.widthIn(max = 560.dp)) {
                    val played = state[StatKey.GAMES_PLAYED]
                    val won = state[StatKey.GAMES_WON]
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BigStat("Games", formatNumber(played), ZoozyIcons.Play, ZoozyColors.Sky, Modifier.weight(1f))
                        BigStat("Wins", formatNumber(won), ZoozyIcons.Trophy, ZoozyColors.SunflowerDark, Modifier.weight(1f))
                        BigStat("Stars", formatNumber(state[StatKey.TOTAL_STARS]), ZoozyIcons.Star, ZoozyColors.Tangerine, Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(16.dp))
                    SectionTitle("Classic", Modifier.padding(start = 6.dp, bottom = 6.dp))
                    ZoozyPanel(Modifier.fillMaxWidth(), padding = PaddingValues(16.dp), elevation = 6.dp) {
                        val cleared = state.levels.values.count { it.stars > 0 }
                        StatRow("Levels cleared", "$cleared / ${LevelCatalog.TOTAL_LEVELS}")
                        ProgressBar(cleared.toFloat() / LevelCatalog.TOTAL_LEVELS, Modifier.fillMaxWidth().padding(vertical = 6.dp))
                        StatRow("Three-star levels", formatNumber(state[StatKey.THREE_STAR_LEVELS]))
                        StatRow("Win rate", if (played == 0L) "–" else "${(won * 100 / played)}%")
                        StatRow("Best combo", "x${state[StatKey.BEST_COMBO]}")
                        StatRow("Pairs matched", formatNumber(state[StatKey.PAIRS_MATCHED]))
                    }
                    Spacer(Modifier.height(16.dp))
                    SectionTitle("Modes", Modifier.padding(start = 6.dp, bottom = 6.dp))
                    ZoozyPanel(Modifier.fillMaxWidth(), padding = PaddingValues(16.dp), elevation = 6.dp) {
                        StatRow("Timed best score", formatNumber(state[StatKey.TIMED_BEST_SCORE]))
                        StatRow("Timed best stage", formatNumber(state[StatKey.TIMED_BEST_STAGE]))
                        StatRow("Relax boards played", formatNumber(state[StatKey.RELAX_GAMES]))
                        StatRow("Daily challenges won", formatNumber(state[StatKey.DAILY_WINS]))
                        StatRow("Longest login streak", formatNumber(state[StatKey.LONGEST_STREAK]))
                    }
                    Spacer(Modifier.height(16.dp))
                    SectionTitle("Premium Insights", Modifier.padding(start = 6.dp, bottom = 6.dp))
                    if (state.premium) {
                        ZoozyPanel(Modifier.fillMaxWidth(), padding = PaddingValues(16.dp), elevation = 6.dp) {
                            val fastest = state[StatKey.FASTEST_CLEAR_MS]
                            val playTime = state[StatKey.PLAY_TIME_MS]
                            StatRow("Total play time", formatDuration(playTime))
                            StatRow("Fastest clear", if (fastest > 0) formatDuration(fastest) else "–")
                            StatRow("Average game", if (played > 0) formatDuration(playTime / played) else "–")
                            StatRow("Perfect clears (no help)", formatNumber(state[StatKey.PERFECT_CLEARS]))
                            StatRow("Hints used", formatNumber(state[StatKey.HINTS_USED]))
                            StatRow("Shuffles used", formatNumber(state[StatKey.SHUFFLES_USED]))
                            StatRow("Coins earned", formatNumber(state[StatKey.COINS_EARNED]))
                            StatRow("Coins spent", formatNumber(state[StatKey.COINS_SPENT]))
                            val bestWorld = LevelCatalog.worlds.maxByOrNull { w -> (w.firstLevel..w.lastLevel).sumOf { state.levels[it]?.stars ?: 0 } }
                            val bestWorldStars = bestWorld?.let { w -> (w.firstLevel..w.lastLevel).sumOf { state.levels[it]?.stars ?: 0 } } ?: 0
                            StatRow("Favorite world", if (bestWorldStars > 0) bestWorld!!.name else "–")
                        }
                    } else {
                        ZoozyPanel(Modifier.fillMaxWidth(), padding = PaddingValues(16.dp), elevation = 6.dp) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(ZoozyIcons.Crown, contentDescription = null, tint = ZoozyColors.Lavender, modifier = Modifier.size(32.dp))
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    "Play time, fastest clears, perfect games, coin history and more with Zoozy Premium.",
                                    fontFamily = Fredoka, fontSize = 15.sp, color = ZoozyColors.InkSoft, modifier = Modifier.weight(1f),
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            ZoozyButton("See Premium", onPremium, Modifier.fillMaxWidth(), colors = ButtonColors.Lavender, icon = ZoozyIcons.Crown, height = 48.dp, textSizeSp = 16)
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun BigStat(label: String, value: String, icon: ImageVector, color: Color, modifier: Modifier) {
    ZoozyPanel(
        modifier.semantics(mergeDescendants = true) { contentDescription = "$label $value" },
        padding = PaddingValues(12.dp),
        elevation = 6.dp,
    ) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(color.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(value, fontFamily = Fredoka, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = ZoozyColors.Ink, maxLines = 1)
        Text(label, fontFamily = Fredoka, fontSize = 13.sp, color = ZoozyColors.InkSoft)
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp).semantics(mergeDescendants = true) { contentDescription = "$label $value" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontFamily = Fredoka, fontSize = 15.sp, color = ZoozyColors.InkSoft, modifier = Modifier.weight(1f))
        Text(value, fontFamily = Fredoka, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ZoozyColors.Ink)
    }
}
