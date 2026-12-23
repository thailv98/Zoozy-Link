package com.zoozy.link.feature.gameplay

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.zoozy.link.core.designsystem.AnimalBitmapCache
import com.zoozy.link.core.designsystem.AnimalLooks
import com.zoozy.link.core.designsystem.BoardStyle
import com.zoozy.link.core.designsystem.LocalZoozyUiPrefs
import com.zoozy.link.game.engine.economy.ContentCatalog
import com.zoozy.link.game.engine.model.Pos
import kotlin.math.roundToInt

private val animalNames: Map<String, String> by lazy {
    ContentCatalog.packs.flatMap { it.animals }.associate { it.id to it.name }
}

/** Maps a tile type to the animal drawn for it. */
internal fun animalFor(type: Int, animals: List<String>): String =
    if (animals.isEmpty()) "cat" else animals[type.mod(animals.size)]

internal fun animalName(id: String): String = animalNames[id] ?: id.replaceFirstChar { it.uppercase() }

/**
 * Draws the board: sliding tiles, selection, hints, the connecting path and vanishing tiles.
 * Cells are laid out with half a cell of free margin on every side, where paths may travel.
 */
@Composable
fun BoardView(
    state: GameUiState,
    style: BoardStyle,
    onTap: (Pos) -> Unit,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = LocalZoozyUiPrefs.current.reducedMotion
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        if (state.rows == 0 || state.cols == 0) return@BoxWithConstraints
        val cell: Dp = minOf(maxWidth / (state.cols + 1), maxHeight / (state.rows + 1), 72.dp)
        val boardWidth = cell * (state.cols + 1)
        val boardHeight = cell * (state.rows + 1)
        val density = LocalDensity.current
        val cellPx = with(density) { cell.toPx() }
        val tilePx = (cellPx * 0.94f).roundToInt().coerceAtLeast(8)
        val tileSize = with(density) { tilePx.toDp() }

        fun topLeft(p: Pos) = IntOffset(
            ((p.col + 1) * cellPx - tilePx / 2f).roundToInt(),
            ((p.row + 1) * cellPx - tilePx / 2f).roundToInt(),
        )

        Box(Modifier.size(boardWidth, boardHeight)) {
            // Soft panel behind the tiles.
            Canvas(Modifier.size(boardWidth, boardHeight)) {
                drawRoundRect(style.panel, topLeft = Offset(cellPx * 0.25f, cellPx * 0.25f), size = Size(size.width - cellPx * 0.5f, size.height - cellPx * 0.5f), cornerRadius = CornerRadius(cellPx * 0.4f))
            }

            val hintPulse = if (state.hint.isNotEmpty() && !reducedMotion) {
                val transition = rememberInfiniteTransition(label = "hint")
                transition.animateFloat(0f, 1f, infiniteRepeatable(tween(650, easing = LinearEasing), RepeatMode.Reverse), label = "hintPulse").value
            } else 1f

            for (tile in state.tiles) {
                key(tile.id) {
                    val target = topLeft(tile.pos)
                    val offset by animateIntOffsetAsState(
                        target,
                        if (reducedMotion) snap() else spring(dampingRatio = 0.75f, stiffness = 500f),
                        label = "slide",
                    )
                    val appear = remember { Animatable(if (reducedMotion) 1f else 0.4f) }
                    LaunchedEffect(Unit) { appear.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 420f)) }
                    val isSelected = state.selected == tile.pos
                    val isHint = tile.pos in state.hint
                    val selectScale by animateFloatAsState(if (isSelected) 1.1f else 1f, spring(dampingRatio = 0.4f, stiffness = 600f), label = "sel")
                    val shake = remember { Animatable(0f) }
                    val shakeKey = state.shake?.takeIf { tile.pos in it.positions }?.key
                    LaunchedEffect(shakeKey) {
                        if (shakeKey != null && !reducedMotion) {
                            shake.animateTo(0f, keyframes { durationMillis = 360; -1f at 60; 1f at 140; -0.7f at 220; 0.4f at 300 })
                        }
                    }
                    val animalId = animalFor(tile.type, state.animals)
                    val name = animalName(animalId)
                    Box(
                        Modifier
                            .offset { IntOffset(offset.x + (shake.value * cellPx * 0.12f).roundToInt(), offset.y) }
                            .size(tileSize)
                            .graphicsLayer {
                                val s = appear.value * selectScale
                                scaleX = s
                                scaleY = s
                            }
                            .semantics {
                                contentDescription = "$name, row ${tile.pos.row + 1}, column ${tile.pos.col + 1}" + if (isHint) ", hint" else ""
                                selected = isSelected
                            }
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = Role.Button,
                            ) { onTap(tile.pos) },
                    ) {
                        TileCanvas(animalId, tilePx, tileSize, isSelected, if (isHint) hintPulse else -1f, style)
                    }
                }
            }

            state.vanish?.let { effect -> key(effect.key) { VanishingTiles(effect, state.animals, ::topLeft, tilePx, tileSize, style, reducedMotion) } }

            state.path?.let { effect ->
                if (state.showPathHints) key(effect.key) { PathOverlay(effect, cellPx, style, reducedMotion, Modifier.size(boardWidth, boardHeight)) }
            }
        }
    }
}

/** One tile: depth layer, colored face, cached animal bitmap, and selection or hint ring. */
@Composable
private fun TileCanvas(animalId: String, tilePx: Int, tileSize: Dp, selected: Boolean, hintPulse: Float, style: BoardStyle) {
    val density = LocalDensity.current
    val look = remember(animalId) { AnimalLooks.look(animalId) }
    val artPx = (tilePx * 0.84f).roundToInt().coerceAtLeast(8)
    val bitmap = remember(animalId, artPx) { AnimalBitmapCache.get(animalId, artPx, density) }
    Canvas(Modifier.size(tileSize)) {
        drawTileBase(look.tile, selected)
        drawImage(bitmap, topLeft = Offset((size.width - artPx) / 2f, (size.height * 0.94f - artPx) / 2f))
        val corner = CornerRadius(size.minDimension * 0.24f)
        if (selected) {
            drawRoundRect(style.selection, cornerRadius = corner, style = Stroke(size.minDimension * 0.09f))
        } else if (hintPulse >= 0f) {
            drawRoundRect(Color.White.copy(alpha = 0.5f + 0.5f * hintPulse), cornerRadius = corner, style = Stroke(size.minDimension * (0.05f + 0.05f * hintPulse)))
        }
    }
}

private fun DrawScope.drawTileBase(face: Color, selected: Boolean) {
    val corner = CornerRadius(size.minDimension * 0.24f)
    val faceHeight = size.height * 0.94f
    drawRoundRect(Color(0x33000000), topLeft = Offset(0f, size.height * 0.08f), size = Size(size.width, size.height * 0.92f), cornerRadius = corner)
    drawRoundRect(darken(face), topLeft = Offset(0f, size.height * 0.06f), size = Size(size.width, faceHeight), cornerRadius = corner)
    drawRoundRect(if (selected) lighten(face) else face, size = Size(size.width, faceHeight), cornerRadius = corner)
    drawRoundRect(Color.White.copy(alpha = 0.55f), size = Size(size.width, faceHeight), cornerRadius = corner, style = Stroke(size.minDimension * 0.03f))
}

private fun darken(c: Color) = Color(c.red * 0.8f, c.green * 0.8f, c.blue * 0.8f, c.alpha)
private fun lighten(c: Color) = Color(c.red + (1 - c.red) * 0.35f, c.green + (1 - c.green) * 0.35f, c.blue + (1 - c.blue) * 0.35f, c.alpha)

/** The two matched tiles shrink and spin away while the path is shown. */
@Composable
private fun VanishingTiles(
    effect: VanishEffect,
    animals: List<String>,
    topLeft: (Pos) -> IntOffset,
    tilePx: Int,
    tileSize: Dp,
    style: BoardStyle,
    reducedMotion: Boolean,
) {
    val progress = remember { Animatable(0f) }
    var done by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(if (reducedMotion) 120 else 380, delayMillis = if (reducedMotion) 0 else 120, easing = FastOutSlowInEasing))
        done = true
    }
    if (done) return
    for (tile in effect.tiles) {
        val at = topLeft(tile.pos)
        Box(
            Modifier
                .offset { at }
                .size(tileSize)
                .graphicsLayer {
                    val p = progress.value
                    val s = if (p < 0.25f) 1f + p * 0.6f else (1.15f - (p - 0.25f) * 1.5f).coerceAtLeast(0f)
                    scaleX = s
                    scaleY = s
                    alpha = 1f - p * p
                    rotationZ = if (reducedMotion) 0f else p * 25f
                },
        ) {
            TileCanvas(animalFor(tile.type, animals), tilePx, tileSize, selected = true, hintPulse = -1f, style = style)
        }
    }
}

/** Draws the connecting line along the path, then fades it out. */
@Composable
private fun PathOverlay(effect: PathEffect, cellPx: Float, style: BoardStyle, reducedMotion: Boolean, modifier: Modifier) {
    val draw = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val fade = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        if (!reducedMotion) draw.animateTo(1f, tween(140, easing = LinearEasing))
        fade.animateTo(0f, tween(360, delayMillis = 140))
    }
    if (fade.value <= 0f) return
    Canvas(modifier) {
        val points = effect.points.map { Offset((it.col + 1) * cellPx, (it.row + 1) * cellPx) }
        if (points.size < 2) return@Canvas
        val path = androidx.compose.ui.graphics.Path()
        val segments = points.zipWithNext()
        val total = segments.sumOf { (a, b) -> (b - a).getDistance().toDouble() }.toFloat()
        var remaining = total * draw.value
        path.moveTo(points.first().x, points.first().y)
        for ((a, b) in segments) {
            val len = (b - a).getDistance()
            if (remaining >= len) {
                path.lineTo(b.x, b.y)
                remaining -= len
            } else {
                val t = if (len == 0f) 0f else remaining / len
                path.lineTo(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)
                break
            }
        }
        val alpha = fade.value
        drawPath(path, Color.White.copy(alpha = alpha), style = Stroke(cellPx * 0.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(path, style.pathColor.copy(alpha = alpha), style = Stroke(cellPx * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        for (p in listOf(points.first(), points.last())) {
            drawCircle(Color.White.copy(alpha = alpha), radius = cellPx * 0.14f, center = p)
            drawCircle(style.pathColor.copy(alpha = alpha), radius = cellPx * 0.09f, center = p)
        }
    }
}
