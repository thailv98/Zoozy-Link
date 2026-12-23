package com.zoozy.link.feature.home

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zoozy.link.core.designsystem.AnimalTile
import com.zoozy.link.core.designsystem.ButtonColors
import com.zoozy.link.core.designsystem.Chip
import com.zoozy.link.core.designsystem.CurrencyPill
import com.zoozy.link.core.designsystem.Fredoka
import com.zoozy.link.core.designsystem.LocalZoozyUiPrefs
import com.zoozy.link.core.designsystem.MenuBackground
import com.zoozy.link.core.designsystem.ZoozyButton
import com.zoozy.link.core.designsystem.ZoozyColors
import com.zoozy.link.core.designsystem.ZoozyIconButton
import com.zoozy.link.core.designsystem.ZoozyIcons
import com.zoozy.link.core.designsystem.ZoozyLogo
import com.zoozy.link.core.designsystem.ZoozyPanel
import com.zoozy.link.core.designsystem.StarRow
import com.zoozy.link.core.audio.SoundEffects
import com.zoozy.link.game.engine.economy.DailyRewards
import com.zoozy.link.game.engine.level.ModeBoards
import com.zoozy.link.game.engine.session.GameMode
import com.zoozy.link.navigation.Routes
import com.zoozy.link.ui.RewardRow
import com.zoozy.link.ui.ZoozyCardDialog
import com.zoozy.link.ui.appViewModel
import com.zoozy.link.ui.formatNumber

@Composable
fun HomeScreen(
    onPlay: (level: Int, resume: Boolean) -> Unit,
    onMode: (mode: GameMode, resume: Boolean, size: String) -> Unit,
    onNavigate: (route: String) -> Unit,
) {
    val vm = appViewModel { c ->
        HomeViewModel(c.progress, c.wallet, c.sessions, c.entitlementRepository, c.dailyRewards, c.settings, SoundEffects { c.audio.play(it) })
    }
    val state by vm.state.collectAsStateWithLifecycle()
    val claimed by vm.claimedReward.collectAsStateWithLifecycle()
    var showDaily by rememberSaveable { mutableStateOf(false) }
    var dailyAutoShown by rememberSaveable { mutableStateOf(false) }
    var showRelax by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(state.dailyReward?.canClaim) {
        if (state.dailyReward?.canClaim == true && !dailyAutoShown) {
            dailyAutoShown = true
            showDaily = true
        }
    }

    val savedClassic = state.savedGames.firstOrNull { it.mode == GameMode.CLASSIC }
    val savedTimed = state.savedGames.firstOrNull { it.mode == GameMode.TIMED }
    val savedRelax = state.savedGames.firstOrNull { it.mode == GameMode.RELAX }
    val savedDaily = state.savedGames.firstOrNull { it.mode == GameMode.DAILY }

    MenuBackground(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                CurrencyPill(ZoozyIcons.Coin, formatNumber(state.wallet.coins), ZoozyColors.Coin, contentDescription = "${state.wallet.coins} coins. Open shop", onClick = { onNavigate(Routes.SHOP) })
                Spacer(Modifier.width(8.dp))
                CurrencyPill(ZoozyIcons.Hint, state.wallet.hints.toString(), ZoozyColors.Lavender, contentDescription = "${state.wallet.hints} hints")
                Spacer(Modifier.weight(1f))
                ZoozyIconButton(
                    if (state.musicEnabled) ZoozyIcons.Music else ZoozyIcons.SoundOff,
                    contentDescription = if (state.musicEnabled) "Turn music off" else "Turn music on",
                    onClick = vm::toggleMusic,
                    size = 42.dp,
                )
                Spacer(Modifier.width(6.dp))
                ZoozyIconButton(ZoozyIcons.Settings, contentDescription = "Settings", onClick = { onNavigate(Routes.SETTINGS) }, size = 42.dp)
            }

            Spacer(Modifier.height(10.dp))
            BouncingLogo()
            Spacer(Modifier.height(10.dp))

            if (state.dailyReward?.canClaim == true) {
                DailyGiftBanner(onClick = { showDaily = true })
                Spacer(Modifier.height(12.dp))
            }

            ZoozyPanel(Modifier.fillMaxWidth().widthIn(max = 520.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Chip(state.worldName, ZoozyColors.Mint)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            if (savedClassic != null) "Level ${savedClassic.levelNumber}" else "Level ${state.nextLevel}",
                            style = MaterialTheme.typography.displayMedium,
                            color = ZoozyColors.Ink,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StarRow(3, size = 16.dp)
                            Spacer(Modifier.width(6.dp))
                            Text("${state.totalStars} stars collected", style = MaterialTheme.typography.bodyMedium, color = ZoozyColors.InkSoft)
                        }
                    }
                    AnimalTile("cat", 76.dp)
                }
                Spacer(Modifier.height(14.dp))
                ZoozyButton(
                    text = if (savedClassic != null) "Continue" else "Play",
                    onClick = {
                        if (savedClassic != null) onPlay(savedClassic.levelNumber, true) else onPlay(state.nextLevel, false)
                    },
                    icon = ZoozyIcons.Play,
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Play level" },
                    colors = ButtonColors.Primary,
                    height = 62.dp,
                    textSizeSp = 22,
                )
            }

            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth().widthIn(max = 520.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ModeCard(
                    "Level Map", "${state.nextLevel - 1} / 300 cleared", ZoozyIcons.Map, ZoozyColors.Sky, Modifier.weight(1f),
                ) { onNavigate(Routes.LEVELS) }
                ModeCard(
                    "Timed Challenge", if (savedTimed != null) "Resume stage ${savedTimed.stage + 1}" else "Race the clock", ZoozyIcons.Bolt, ZoozyColors.Bubblegum, Modifier.weight(1f),
                ) { onMode(GameMode.TIMED, savedTimed != null, "MEDIUM") }
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth().widthIn(max = 520.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ModeCard(
                    "Relax", if (savedRelax != null) "Resume your board" else "No timer, just vibes", ZoozyIcons.Leaf, ZoozyColors.Mint, Modifier.weight(1f),
                ) { if (savedRelax != null) onMode(GameMode.RELAX, true, "MEDIUM") else showRelax = true }
                val daily = state.dailyChallenge
                ModeCard(
                    "Daily Challenge",
                    when {
                        savedDaily != null -> "Resume today's board"
                        daily?.won == true -> "Solved today!"
                        else -> "New board today"
                    },
                    ZoozyIcons.Calendar, ZoozyColors.Lavender, Modifier.weight(1f),
                    badge = daily?.won == true,
                ) { onMode(GameMode.DAILY, savedDaily != null, "MEDIUM") }
            }

            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth().widthIn(max = 520.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                NavShortcut(ZoozyIcons.Paw, "Collection", ButtonColors.Primary) { onNavigate(Routes.COLLECTION) }
                NavShortcut(ZoozyIcons.Target, "Missions", ButtonColors.Mint, badge = state.claimableMissions) { onNavigate(Routes.MISSIONS) }
                NavShortcut(ZoozyIcons.Trophy, "Trophies", ButtonColors.Gold, badge = state.claimableAchievements) { onNavigate(Routes.ACHIEVEMENTS) }
                NavShortcut(ZoozyIcons.Chart, "Stats", ButtonColors.Sky) { onNavigate(Routes.STATS) }
                NavShortcut(ZoozyIcons.Bag, "Shop", ButtonColors.Pink) { onNavigate(Routes.SHOP) }
            }
            Spacer(Modifier.height(14.dp))
            PremiumBanner(state.premium) { onNavigate(Routes.PREMIUM) }
            Spacer(Modifier.height(20.dp))
        }
    }

    if (showDaily) {
        state.dailyReward?.let { daily ->
            DailyRewardDialog(
                calendarIndex = daily.todayIndex,
                streak = daily.streak,
                canClaim = daily.canClaim,
                premium = state.premium,
                onClaim = { vm.claimDailyReward(); showDaily = false },
                onDismiss = { showDaily = false },
            )
        }
    }
    claimed?.let { reward ->
        ZoozyCardDialog(title = "Gift collected!", onDismiss = vm::dismissClaimed, accent = ZoozyColors.Mint) {
            AnimalTile("bunny", 84.dp)
            Spacer(Modifier.height(12.dp))
            RewardRow(reward)
            Spacer(Modifier.height(16.dp))
            ZoozyButton("Yay!", onClick = vm::dismissClaimed, colors = ButtonColors.Mint, modifier = Modifier.fillMaxWidth())
        }
    }
    if (showRelax) {
        RelaxSizeDialog(
            onPick = { size -> showRelax = false; onMode(GameMode.RELAX, false, size.name) },
            onDismiss = { showRelax = false },
        )
    }
}

@Composable
private fun BouncingLogo() {
    val reduced = LocalZoozyUiPrefs.current.reducedMotion
    val transition = rememberInfiniteTransition(label = "logo")
    val bob by transition.animateFloat(0f, if (reduced) 0f else -6f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "bob")
    ZoozyLogo(Modifier.graphicsLayer { translationY = bob * density }, iconSize = 78.dp)
}

@Composable
private fun DailyGiftBanner(onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp)
            .shadow(6.dp, RoundedCornerShape(20.dp))
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.horizontalGradient(listOf(ZoozyColors.Sunflower, ZoozyColors.Tangerine)))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(ZoozyIcons.Gift, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Your daily gift is ready!", color = Color.White, fontFamily = Fredoka, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Text("Log in every day to grow your streak", color = Color.White.copy(alpha = 0.9f), fontFamily = Fredoka, fontSize = 13.sp)
        }
        Icon(ZoozyIcons.Forward, contentDescription = null, tint = Color.White)
    }
}

@Composable
private fun ModeCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    badge: Boolean = false,
    onClick: () -> Unit,
) {
    Column(
        modifier
            .shadow(8.dp, RoundedCornerShape(24.dp), spotColor = color)
            .clip(RoundedCornerShape(24.dp))
            .background(Color.White)
            .border(2.dp, color.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
            .clickable(role = Role.Button, onClickLabel = title, onClick = onClick)
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(color), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.weight(1f))
            if (badge) {
                Box(Modifier.size(24.dp).clip(CircleShape).background(ZoozyColors.Success), contentAlignment = Alignment.Center) {
                    Icon(ZoozyIcons.Check, contentDescription = "Completed", tint = Color.White, modifier = Modifier.size(16.dp))
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = ZoozyColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = ZoozyColors.InkSoft, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun NavShortcut(icon: ImageVector, label: String, colors: ButtonColors, badge: Int = 0, onClick: () -> Unit) {
    // The whole tile (icon and label) is one button for touch and for screen readers.
    Column(
        Modifier
            .clickable(interactionSource = null, indication = null, role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = if (badge > 0) "$label, $badge ready" else label
                role = Role.Button
                onClick { onClick(); true }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ZoozyIconButton(icon, contentDescription = label, onClick = onClick, colors = colors, size = 52.dp, badge = if (badge > 0) badge.toString() else null)
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = ZoozyColors.Ink, maxLines = 1)
    }
}

@Composable
private fun PremiumBanner(premium: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xFF6A58E0), Color(0xFFB36BFF))))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(ZoozyIcons.Crown, contentDescription = null, tint = ZoozyColors.Sunflower, modifier = Modifier.size(32.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(if (premium) "Zoozy Premium is active" else "Go Zoozy Premium", color = Color.White, fontFamily = Fredoka, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Text(
                if (premium) "Thanks for supporting us! See your perks." else "Mythic animals, exclusive themes and bonus gifts",
                color = Color.White.copy(alpha = 0.9f), fontFamily = Fredoka, fontSize = 13.sp,
            )
        }
        Icon(ZoozyIcons.Forward, contentDescription = null, tint = Color.White)
    }
}

@Composable
fun DailyRewardDialog(calendarIndex: Int, streak: Int, canClaim: Boolean, premium: Boolean, onClaim: () -> Unit, onDismiss: () -> Unit) {
    ZoozyCardDialog(title = "Daily Gifts", onDismiss = onDismiss, accent = ZoozyColors.Sunflower) {
        Text(
            if (canClaim) "Day ${calendarIndex + 1} of 7 · Streak $streak" else "Come back tomorrow for day ${(calendarIndex + 1) % 7 + 1}!",
            style = MaterialTheme.typography.titleMedium, color = ZoozyColors.Ink, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(12.dp))
        val rewards = DailyRewards.cycle
        for (row in listOf(0..3, 4..6)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                for (i in row) {
                    val reward = rewards[i]
                    val isToday = i == calendarIndex
                    val done = i < calendarIndex || (i == calendarIndex && !canClaim)
                    Column(
                        Modifier
                            .weight(1f)
                            .aspectRatio(0.78f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (isToday) ZoozyColors.Sunflower.copy(alpha = 0.3f) else Color(0xFFFFF1E2))
                            .border(if (isToday) 3.dp else 0.dp, if (isToday) ZoozyColors.Sunflower else Color.Transparent, RoundedCornerShape(16.dp))
                            .semantics(mergeDescendants = true) { contentDescription = "Day ${i + 1}: ${reward.coins} coins" + if (done) ", collected" else "" }
                            .padding(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text("Day ${i + 1}", fontFamily = Fredoka, fontSize = 12.sp, color = ZoozyColors.InkSoft)
                        Icon(
                            if (done) ZoozyIcons.Check else if (i == 6) ZoozyIcons.Gift else ZoozyIcons.Coin,
                            contentDescription = null,
                            tint = if (done) ZoozyColors.Success else ZoozyColors.CoinDark,
                            modifier = Modifier.size(24.dp),
                        )
                        Text("${reward.coins}", fontFamily = Fredoka, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = ZoozyColors.Ink)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        if (premium) {
            Text("Premium bonus: +${DailyRewards.premiumBonus.coins} coins and +1 hint every day", style = MaterialTheme.typography.bodySmall, color = ZoozyColors.LavenderDark, textAlign = TextAlign.Center)
            Spacer(Modifier.height(6.dp))
        }
        Spacer(Modifier.height(8.dp))
        if (canClaim) {
            ZoozyButton("Claim gift", onClick = onClaim, colors = ButtonColors.Gold, icon = ZoozyIcons.Gift, modifier = Modifier.fillMaxWidth())
        } else {
            ZoozyButton("Close", onClick = onDismiss, colors = ButtonColors.Light, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun RelaxSizeDialog(onPick: (ModeBoards.RelaxSize) -> Unit, onDismiss: () -> Unit) {
    ZoozyCardDialog(title = "Relax Mode", onDismiss = onDismiss, accent = ZoozyColors.Mint) {
        Text("No timer, free shuffles and unlimited undo. Pick a board size:", style = MaterialTheme.typography.bodyLarge, color = ZoozyColors.InkSoft, textAlign = TextAlign.Center)
        Spacer(Modifier.height(14.dp))
        ModeBoards.RelaxSize.entries.forEach { size ->
            val label = when (size) {
                ModeBoards.RelaxSize.SMALL -> "Small · ${size.rows}×${size.cols}"
                ModeBoards.RelaxSize.MEDIUM -> "Medium · ${size.rows}×${size.cols}"
                ModeBoards.RelaxSize.LARGE -> "Large · ${size.rows}×${size.cols}"
            }
            ZoozyButton(label, onClick = { onPick(size) }, colors = ButtonColors.Mint, modifier = Modifier.fillMaxWidth(), height = 52.dp, textSizeSp = 17)
            Spacer(Modifier.height(10.dp))
        }
        ZoozyButton("Cancel", onClick = onDismiss, colors = ButtonColors.Light, modifier = Modifier.fillMaxWidth(), height = 48.dp, textSizeSp = 16)
    }
}
