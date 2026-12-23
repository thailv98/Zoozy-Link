package com.zoozy.link.feature.gameplay

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zoozy.link.core.designsystem.BoardStyles
import com.zoozy.link.core.designsystem.ButtonColors
import com.zoozy.link.core.designsystem.CurrencyPill
import com.zoozy.link.core.designsystem.Fredoka
import com.zoozy.link.core.designsystem.LocalZoozyUiPrefs
import com.zoozy.link.core.designsystem.ProgressBar
import com.zoozy.link.core.designsystem.ThemeBackground
import com.zoozy.link.core.designsystem.ZoozyColors
import com.zoozy.link.core.designsystem.ZoozyIconButton
import com.zoozy.link.core.designsystem.ZoozyIcons
import com.zoozy.link.core.designsystem.ZoozyPanel
import com.zoozy.link.game.engine.level.LevelCatalog
import com.zoozy.link.game.engine.level.ModeBoards
import com.zoozy.link.game.engine.session.GameMode
import com.zoozy.link.game.engine.session.GameStatus
import com.zoozy.link.ui.appViewModel
import com.zoozy.link.ui.formatDuration
import com.zoozy.link.ui.formatNumber
import kotlinx.coroutines.delay

@Composable
fun GameRoute(
    mode: GameMode,
    level: Int,
    resume: Boolean,
    relaxSize: String,
    onExit: () -> Unit,
    onPlayLevel: (Int) -> Unit,
    onRestart: (GameMode, Int, String) -> Unit,
    onOpenShop: () -> Unit,
) {
    val size = runCatching { ModeBoards.RelaxSize.valueOf(relaxSize) }.getOrDefault(ModeBoards.RelaxSize.MEDIUM)
    val vm = appViewModel(key = "game-$mode-$level-$resume-$relaxSize") { c ->
        GameViewModel(
            mode, level, resume, size,
            c.sessions, c.progress, c.wallet, c.collection, c.entitlementRepository, c.settings, c.time,
            GameSounds { sfx, rate -> c.audio.play(sfx, rate) },
            c.appScope,
        )
    }
    val state by vm.state.collectAsStateWithLifecycle()

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, vm) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP) vm.onBackground() }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val haptics = LocalHapticFeedback.current
    LaunchedEffect(state.hapticKey) {
        if (state.hapticKey != 0L && state.vibration) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    BackHandler(enabled = state.outcome == null && state.status == GameStatus.PLAYING) { vm.pause() }

    val exit = { vm.onExit(); onExit() }
    val restart = {
        vm.abandon()
        onRestart(mode, state.level?.number ?: level, size.name)
    }

    GameScreen(
        state = state,
        onTap = vm::onTileTapped,
        onPause = vm::pause,
        onHint = vm::useHint,
        onShuffle = vm::useShuffle,
        onUndo = vm::undo,
        onDismissNotice = vm::dismissNotice,
        onFinishTutorial = vm::finishTutorial,
    )

    when {
        state.loading -> Unit
        state.outcome != null -> {
            val outcome = state.outcome!!
            when {
                mode == GameMode.TIMED -> TimedOverDialog(outcome, onPlayAgain = restart, onHome = exit)
                outcome.won -> LevelCompleteDialog(
                    state = state,
                    outcome = outcome,
                    onNext = if (mode == GameMode.CLASSIC && (state.level?.number ?: 0) < LevelCatalog.TOTAL_LEVELS) {
                        { onPlayLevel((state.level?.number ?: level) + 1) }
                    } else null,
                    onReplay = restart,
                    onHome = exit,
                )
                else -> LevelFailedDialog(
                    state = state,
                    outcome = outcome,
                    onContinue = vm::continueWithTime,
                    onRetry = restart,
                    onHome = exit,
                    onShop = onOpenShop,
                )
            }
        }
        state.buyItem != null -> BuyItemDialog(
            item = state.buyItem!!,
            coins = state.wallet.coins,
            onBuy = vm::buyItem,
            onDismiss = vm::dismissBuy,
            onShop = { vm.dismissBuy(); vm.pause(); onOpenShop() },
        )
        state.status == GameStatus.PAUSED -> PauseDialog(
            state = state,
            onResume = vm::resume,
            onRestart = restart,
            onHome = exit,
            onToggleSound = vm::toggleSound,
            onToggleMusic = vm::toggleMusic,
        )
    }
}

internal fun titleFor(state: GameUiState): String = when (state.mode) {
    GameMode.CLASSIC -> "Level ${state.level?.number ?: ""}"
    GameMode.TIMED -> "Stage ${state.stage + 1}"
    GameMode.RELAX -> "Relax"
    GameMode.DAILY -> "Daily Challenge"
}

@Composable
fun GameScreen(
    state: GameUiState,
    onTap: (com.zoozy.link.game.engine.model.Pos) -> Unit,
    onPause: () -> Unit,
    onHint: () -> Unit,
    onShuffle: () -> Unit,
    onUndo: () -> Unit,
    onDismissNotice: () -> Unit,
    onFinishTutorial: () -> Unit,
) {
    val style = BoardStyles.style(state.themeId)
    ThemeBackground(state.themeId, Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Hud(state, onPause)
            Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
                if (state.loading) {
                    CircularProgressIndicator(color = ZoozyColors.Tangerine)
                } else {
                    BoardView(state, style, onTap, Modifier.fillMaxSize())
                }
                ComboPopup(state.comboEffect, Modifier.align(Alignment.TopCenter))
                NoticeBanner(state.notice, onDismissNotice, Modifier.align(Alignment.BottomCenter))
            }
            ToolBar(state, onHint, onShuffle, onUndo)
        }
        if (state.tutorial != null && state.outcome == null) {
            TutorialCard(state.tutorial, onFinishTutorial, Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing).padding(bottom = 104.dp, start = 16.dp, end = 16.dp))
        }
    }
}

@Composable
private fun Hud(state: GameUiState, onPause: () -> Unit) {
    val style = BoardStyles.style(state.themeId)
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ZoozyIconButton(ZoozyIcons.Pause, contentDescription = "Pause", onClick = onPause, size = 44.dp, enabled = !state.loading)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    titleFor(state),
                    fontFamily = Fredoka, fontWeight = FontWeight.Bold, fontSize = 20.sp,
                    color = style.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                val world = state.level?.let { if (state.mode == GameMode.CLASSIC) LevelCatalog.worldOf(it.number).name else null }
                Text(
                    world ?: modeSubtitle(state.mode),
                    fontFamily = Fredoka, fontSize = 13.sp, color = style.onBackground.copy(alpha = 0.75f), maxLines = 1,
                )
            }
            ScoreBadge(state.score)
            Spacer(Modifier.width(8.dp))
            CurrencyPill(ZoozyIcons.Coin, formatNumber(state.wallet.coins.toLong()), ZoozyColors.Coin, contentDescription = "${state.wallet.coins} coins")
        }
        Spacer(Modifier.height(8.dp))
        val limit = state.timeLimitMs
        val remaining = state.remainingMs
        if (limit != null && remaining != null) {
            val low = remaining < 10_000
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(ZoozyIcons.Timer, contentDescription = null, tint = if (low) ZoozyColors.Danger else style.onBackground, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                ProgressBar(
                    progress = remaining.toFloat() / limit.coerceAtLeast(1),
                    modifier = Modifier.weight(1f),
                    color = if (low) ZoozyColors.Danger else ZoozyColors.Mint,
                    track = Color.White.copy(alpha = 0.55f),
                    height = 14.dp,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    formatDuration(remaining + 999),
                    modifier = Modifier.widthIn(min = 44.dp).semantics { contentDescription = "${(remaining + 999) / 1000} seconds left" },
                    fontFamily = Fredoka, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                    color = if (low) ZoozyColors.Danger else style.onBackground,
                    textAlign = TextAlign.End,
                )
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(ZoozyIcons.Leaf, contentDescription = null, tint = style.onBackground, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                ProgressBar(state.progress, Modifier.weight(1f), color = ZoozyColors.Bubblegum, track = Color.White.copy(alpha = 0.55f), height = 14.dp)
                Spacer(Modifier.width(8.dp))
                Text(
                    "${(state.progress * 100).toInt()}%",
                    modifier = Modifier.widthIn(min = 44.dp),
                    fontFamily = Fredoka, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = style.onBackground, textAlign = TextAlign.End,
                )
            }
        }
    }
}

private fun modeSubtitle(mode: GameMode) = when (mode) {
    GameMode.CLASSIC -> "Classic"
    GameMode.TIMED -> "Timed Challenge"
    GameMode.RELAX -> "No timer, no pressure"
    GameMode.DAILY -> "A new puzzle every day"
}

@Composable
private fun ScoreBadge(score: Int) {
    Column(
        Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.92f))
            .padding(horizontal = 12.dp, vertical = 3.dp)
            .semantics(mergeDescendants = true) { contentDescription = "Score $score" },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("SCORE", fontFamily = Fredoka, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ZoozyColors.InkSoft)
        Text(formatNumber(score.toLong()), fontFamily = Fredoka, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = ZoozyColors.Ink)
    }
}

@Composable
private fun ToolBar(state: GameUiState, onHint: () -> Unit, onShuffle: () -> Unit, onUndo: () -> Unit) {
    val playing = state.status == GameStatus.PLAYING && !state.loading
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ToolButton(
            icon = ZoozyIcons.Hint, label = "Hint",
            description = "Hint, ${state.wallet.hints} left",
            badge = if (state.wallet.hints > 0) state.wallet.hints.toString() else "+",
            colors = ButtonColors.Lavender, enabled = playing, onClick = onHint,
        )
        ToolButton(
            icon = ZoozyIcons.Shuffle, label = "Shuffle",
            description = if (state.freeShuffles) "Shuffle, free" else "Shuffle, ${state.wallet.shuffles} left",
            badge = when {
                state.freeShuffles -> "∞"
                state.wallet.shuffles > 0 -> state.wallet.shuffles.toString()
                else -> "+"
            },
            colors = ButtonColors.Mint, enabled = playing, onClick = onShuffle,
        )
        if (state.mode.allowsUndo) {
            ToolButton(
                icon = ZoozyIcons.Undo, label = "Undo",
                description = if (state.undosRemaining == Int.MAX_VALUE) "Undo" else "Undo, ${state.undosRemaining} left",
                badge = if (state.undosRemaining == Int.MAX_VALUE) null else state.undosRemaining.toString(),
                colors = ButtonColors.Sky, enabled = playing && state.canUndo, onClick = onUndo,
            )
        }
    }
}

@Composable
private fun ToolButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    description: String,
    badge: String?,
    colors: ButtonColors,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        ZoozyIconButton(icon, contentDescription = description, onClick = onClick, colors = colors, size = 58.dp, enabled = enabled, badge = badge)
        Text(label, fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = ZoozyColors.Ink)
    }
}

@Composable
private fun ComboPopup(effect: ComboEffect?, modifier: Modifier) {
    if (effect == null) return
    val reducedMotion = LocalZoozyUiPrefs.current.reducedMotion
    val progress = remember(effect.key) { Animatable(0f) }
    LaunchedEffect(effect.key) { progress.animateTo(1f, tween(if (reducedMotion) 600 else 900)) }
    if (progress.value >= 1f) return
    Box(
        modifier
            .padding(top = 8.dp)
            .graphicsLayer {
                val p = progress.value
                translationY = if (reducedMotion) 0f else -p * 60f
                alpha = if (p < 0.7f) 1f else 1f - (p - 0.7f) / 0.3f
                val s = if (reducedMotion) 1f else 0.8f + (p.coerceAtMost(0.2f) * 1.5f)
                scaleX = s
                scaleY = s
            }
            .clip(RoundedCornerShape(50))
            .background(ZoozyColors.Bubblegum)
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Text("Combo x${effect.combo}  +${effect.points}", fontFamily = Fredoka, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Color.White)
    }
}

@Composable
private fun NoticeBanner(notice: String?, onDismiss: () -> Unit, modifier: Modifier) {
    LaunchedEffect(notice) {
        if (notice != null) {
            delay(2_400)
            onDismiss()
        }
    }
    AnimatedVisibility(
        visible = notice != null,
        modifier = modifier.padding(bottom = 8.dp),
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
    ) {
        Text(
            notice.orEmpty(),
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(ZoozyColors.Ink.copy(alpha = 0.88f))
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
            color = Color.White, fontFamily = Fredoka, fontSize = 15.sp, textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun TutorialCard(step: TutorialStep, onDone: () -> Unit, modifier: Modifier) {
    ZoozyPanel(modifier.fillMaxWidth().widthIn(max = 480.dp), padding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
        val (title, body) = when (step) {
            TutorialStep.SELECT_FIRST -> "Find a pair" to "Tap one of the glowing animals to select it."
            TutorialStep.SELECT_SECOND -> "Connect them" to "Now tap its twin. Two animals match when a line with at most 2 turns can join them without crossing other tiles. Lines may run around the outside of the board."
            TutorialStep.TOOLS -> "Great match!" to "Clear every pair to win. Stuck? Use Hint to reveal a pair or Shuffle to mix the board. Faster matches build combos for bonus points."
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(ZoozyIcons.Paw, contentDescription = null, tint = ZoozyColors.Tangerine, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(8.dp))
            Text(title, fontFamily = Fredoka, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = ZoozyColors.Ink)
        }
        Spacer(Modifier.height(4.dp))
        Text(body, fontFamily = Fredoka, fontSize = 15.sp, color = ZoozyColors.InkSoft, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        if (step == TutorialStep.TOOLS) {
            Spacer(Modifier.height(10.dp))
            com.zoozy.link.core.designsystem.ZoozyButton("Got it!", onDone, Modifier.fillMaxWidth(), colors = ButtonColors.Mint, height = 48.dp, textSizeSp = 16)
        }
    }
}
