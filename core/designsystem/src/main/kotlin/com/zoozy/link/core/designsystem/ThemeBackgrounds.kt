package com.zoozy.link.core.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/** Colors used by gameplay UI on top of a given board theme. */
@Immutable
data class BoardStyle(
    val id: String,
    val skyTop: Color,
    val skyBottom: Color,
    val panel: Color,
    val pathColor: Color,
    val selection: Color,
    val dark: Boolean,
) {
    val onBackground: Color get() = if (dark) Color.White else ZoozyColors.Ink
}

object BoardStyles {
    private val styles = listOf(
        BoardStyle("meadow", Color(0xFF9FE0FF), Color(0xFFD9F7C9), Color(0x66FFFFFF), Color(0xFFFF7A59), Color(0xFFFFB020), false),
        BoardStyle("ocean", Color(0xFF6FC8FF), Color(0xFF2E7FD8), Color(0x55FFFFFF), Color(0xFFFFE066), Color(0xFFFFD23F), true),
        BoardStyle("sunset", Color(0xFFFFC48A), Color(0xFFC89BFF), Color(0x55FFFFFF), Color(0xFF6A3FE0), Color(0xFFFF5E8A), false),
        BoardStyle("candy", Color(0xFFFFD1E8), Color(0xFFD9C8FF), Color(0x66FFFFFF), Color(0xFFFF4F9A), Color(0xFF8E7CFF), false),
        BoardStyle("autumn", Color(0xFFFFE2B3), Color(0xFFFFB37A), Color(0x55FFFFFF), Color(0xFFB8452A), Color(0xFFE5643A), false),
        BoardStyle("snow", Color(0xFF2B3A6B), Color(0xFF6C7FC7), Color(0x33FFFFFF), Color(0xFF9EF0FF), Color(0xFF7FE3FF), true),
        BoardStyle("lagoon", Color(0xFF59E0C5), Color(0xFF2D8FB5), Color(0x44FFFFFF), Color(0xFFFFF27A), Color(0xFFFFE04D), true),
        BoardStyle("galaxy", Color(0xFF1C1440), Color(0xFF51307A), Color(0x33FFFFFF), Color(0xFFFFD86B), Color(0xFFFF9EE5), true),
        BoardStyle("aurora", Color(0xFF0F2E3A), Color(0xFF1D4E5F), Color(0x33FFFFFF), Color(0xFF8CFFB8), Color(0xFF7DF9FF), true),
    )

    fun style(id: String): BoardStyle = styles.firstOrNull { it.id == id } ?: styles.first()
}

/** Full-bleed illustrated background for a board theme. Drawing is cached until the size changes. */
@Composable
fun ThemeBackground(themeId: String, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit = {}) {
    val style = BoardStyles.style(themeId)
    Box(
        modifier.drawWithCache {
            val gradient = Brush.verticalGradient(listOf(style.skyTop, style.skyBottom))
            onDrawBehind {
                drawRect(gradient)
                drawDecorations(themeId)
            }
        },
        content = content,
    )
}

/** Soft menu background used by non-gameplay screens. */
@Composable
fun MenuBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit = {}) {
    Box(
        modifier.drawWithCache {
            val gradient = Brush.verticalGradient(listOf(Color(0xFFFFE9D6), ZoozyColors.Cream, Color(0xFFFFF0F6)))
            onDrawBehind {
                drawRect(gradient)
                val random = Random(7)
                val palette = listOf(ZoozyColors.Tangerine, ZoozyColors.Mint, ZoozyColors.Lavender, ZoozyColors.Bubblegum, ZoozyColors.Sky)
                repeat(14) { i ->
                    val c = palette[i % palette.size].copy(alpha = 0.09f)
                    drawCircle(c, size.minDimension * random.nextDouble(0.04, 0.12).toFloat(), Offset(random.nextFloat() * size.width, random.nextFloat() * size.height))
                }
                pawTrail(Offset(size.width * 0.08f, size.height * 0.92f), Offset(size.width * 0.9f, size.height * 0.6f), ZoozyColors.Ink.copy(alpha = 0.04f))
            }
        },
        content = content,
    )
}

private fun DrawScope.pawTrail(from: Offset, to: Offset, color: Color) {
    val steps = 7
    for (i in 0 until steps) {
        val t = i / (steps - 1f)
        val x = from.x + (to.x - from.x) * t
        val y = from.y + (to.y - from.y) * t + if (i % 2 == 0) 14f else -14f
        val r = size.minDimension * 0.018f
        drawCircle(color, r * 1.3f, Offset(x, y))
        drawCircle(color, r * 0.55f, Offset(x - r * 1.2f, y - r * 1.4f))
        drawCircle(color, r * 0.55f, Offset(x, y - r * 1.9f))
        drawCircle(color, r * 0.55f, Offset(x + r * 1.2f, y - r * 1.4f))
    }
}

private fun DrawScope.cloud(center: Offset, w: Float, color: Color) {
    drawCircle(color, w * 0.22f, center + Offset(-w * 0.22f, w * 0.05f))
    drawCircle(color, w * 0.3f, center + Offset(0f, -w * 0.05f))
    drawCircle(color, w * 0.22f, center + Offset(w * 0.24f, w * 0.06f))
    drawRoundRect(color, topLeft = center + Offset(-w * 0.42f, w * 0.02f), size = Size(w * 0.84f, w * 0.24f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.12f))
}

private fun DrawScope.hills(colors: List<Color>, baseY: Float, amplitude: Float) {
    colors.forEachIndexed { i, color ->
        val path = Path().apply {
            val y0 = baseY + i * amplitude * 0.9f
            moveTo(0f, size.height)
            lineTo(0f, y0)
            val segments = 40
            for (s in 0..segments) {
                val x = size.width * s / segments
                val y = y0 - amplitude * (0.5f + 0.5f * sin((s / segments.toFloat()) * 2 * PI * (1.2 + i * 0.4) + i * 1.7).toFloat())
                lineTo(x, y)
            }
            lineTo(size.width, size.height)
            close()
        }
        drawPath(path, color)
    }
}

private fun DrawScope.star(center: Offset, radius: Float, color: Color) {
    val path = Path()
    for (i in 0 until 8) {
        val angle = -PI / 2 + i * PI / 4
        val r = if (i % 2 == 0) radius else radius * 0.35f
        val x = center.x + (r * kotlin.math.cos(angle)).toFloat()
        val y = center.y + (r * kotlin.math.sin(angle)).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, color)
}

private fun DrawScope.drawDecorations(themeId: String) {
    val w = size.width
    val h = size.height
    val random = Random(themeId.hashCode())
    when (themeId) {
        "ocean" -> {
            repeat(28) {
                val r = random.nextDouble(4.0, 16.0).toFloat()
                val c = Offset(random.nextFloat() * w, random.nextFloat() * h)
                drawCircle(Color.White.copy(alpha = 0.18f), r, c)
                drawCircle(Color.White.copy(alpha = 0.35f), r, c, style = Stroke(2f))
            }
            for (i in 0 until 6) {
                val y = h * (0.15f + i * 0.16f)
                val path = Path().apply {
                    moveTo(0f, y)
                    for (s in 0..30) lineTo(w * s / 30f, y + 8f * sin(s * 0.7f + i).toFloat())
                }
                drawPath(path, Color.White.copy(alpha = 0.08f), style = Stroke(6f))
            }
            hills(listOf(Color(0xFF2468B8).copy(alpha = 0.5f), Color(0xFF1F5CA3).copy(alpha = 0.6f)), h * 0.9f, h * 0.05f)
        }
        "sunset" -> {
            drawCircle(Color(0xFFFFE6A3).copy(alpha = 0.8f), w * 0.22f, Offset(w * 0.72f, h * 0.2f))
            drawCircle(Color(0xFFFFF4D6).copy(alpha = 0.6f), w * 0.16f, Offset(w * 0.72f, h * 0.2f))
            cloud(Offset(w * 0.25f, h * 0.12f), w * 0.3f, Color.White.copy(alpha = 0.35f))
            hills(listOf(Color(0xFFB37FE0).copy(alpha = 0.55f), Color(0xFF8A5FC9).copy(alpha = 0.6f)), h * 0.82f, h * 0.07f)
        }
        "candy" -> {
            repeat(5) { i -> cloud(Offset(random.nextFloat() * w, h * (0.08f + i * 0.2f)), w * random.nextDouble(0.22, 0.36).toFloat(), Color.White.copy(alpha = 0.45f)) }
            val sprinkleColors = listOf(Color(0xFFFF7EB6), Color(0xFF8E7CFF), Color(0xFF4CC9B0), Color(0xFFFFC93C))
            repeat(40) {
                val c = Offset(random.nextFloat() * w, random.nextFloat() * h)
                rotate(random.nextFloat() * 180f, c) {
                    drawRoundRect(sprinkleColors[it % 4].copy(alpha = 0.5f), topLeft = c, size = Size(18f, 6f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(3f))
                }
            }
        }
        "autumn" -> {
            val leafColors = listOf(Color(0xFFE5643A), Color(0xFFFFB020), Color(0xFFC9452E), Color(0xFFE88A2A))
            repeat(22) {
                val c = Offset(random.nextFloat() * w, random.nextFloat() * h)
                rotate(random.nextFloat() * 360f, c) {
                    drawOval(leafColors[it % 4].copy(alpha = 0.45f), topLeft = c, size = Size(26f, 14f))
                }
            }
            hills(listOf(Color(0xFFE8955A).copy(alpha = 0.5f), Color(0xFFD4703F).copy(alpha = 0.55f)), h * 0.86f, h * 0.05f)
        }
        "snow" -> {
            repeat(60) {
                drawCircle(Color.White.copy(alpha = random.nextDouble(0.2, 0.7).toFloat()), random.nextDouble(1.5, 4.5).toFloat(), Offset(random.nextFloat() * w, random.nextFloat() * h))
            }
            drawCircle(Color(0xFFFFF6D6).copy(alpha = 0.85f), w * 0.08f, Offset(w * 0.8f, h * 0.1f))
            hills(listOf(Color(0xFFE6EEFF), Color(0xFFFFFFFF)), h * 0.88f, h * 0.05f)
        }
        "lagoon" -> {
            repeat(12) {
                val c = Offset(random.nextFloat() * w, random.nextFloat() * h)
                drawCircle(Brush.radialGradient(listOf(Color(0x66FFFFFF), Color(0x00FFFFFF)), c, w * 0.12f), w * 0.12f, c)
            }
            hills(listOf(Color(0xFF1F7A9C).copy(alpha = 0.5f), Color(0xFF17627F).copy(alpha = 0.6f)), h * 0.9f, h * 0.04f)
        }
        "galaxy" -> {
            repeat(80) {
                drawCircle(Color.White.copy(alpha = random.nextDouble(0.3, 0.9).toFloat()), random.nextDouble(0.8, 2.6).toFloat(), Offset(random.nextFloat() * w, random.nextFloat() * h))
            }
            repeat(6) { star(Offset(random.nextFloat() * w, random.nextFloat() * h), random.nextDouble(8.0, 16.0).toFloat(), Color(0xFFFFF0B3).copy(alpha = 0.8f)) }
            val planet = Offset(w * 0.82f, h * 0.14f)
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFA8D8), Color(0xFF9B5FE0)), planet, w * 0.1f), w * 0.09f, planet)
            rotate(-18f, planet) {
                drawOval(Color(0xFFFFE08A).copy(alpha = 0.7f), topLeft = planet - Offset(w * 0.15f, w * 0.025f), size = Size(w * 0.3f, w * 0.05f), style = Stroke(5f))
            }
        }
        "aurora" -> {
            repeat(50) {
                drawCircle(Color.White.copy(alpha = random.nextDouble(0.2, 0.7).toFloat()), random.nextDouble(0.8, 2.2).toFloat(), Offset(random.nextFloat() * w, random.nextFloat() * h * 0.6f))
            }
            listOf(Color(0xFF6BFFB8), Color(0xFF7DF9FF), Color(0xFFB38CFF)).forEachIndexed { i, c ->
                val path = Path().apply {
                    moveTo(0f, h * (0.18f + i * 0.08f))
                    for (s in 0..40) lineTo(w * s / 40f, h * (0.18f + i * 0.08f) + h * 0.05f * sin(s * 0.35f + i * 1.3f).toFloat())
                }
                drawPath(path, Brush.verticalGradient(listOf(c.copy(alpha = 0.0f), c.copy(alpha = 0.35f), c.copy(alpha = 0f))), style = Stroke(h * 0.06f))
            }
            hills(listOf(Color(0xFF0B2530), Color(0xFF071A22)), h * 0.9f, h * 0.05f)
        }
        else -> { // meadow
            cloud(Offset(w * 0.2f, h * 0.1f), w * 0.3f, Color.White.copy(alpha = 0.85f))
            cloud(Offset(w * 0.78f, h * 0.18f), w * 0.24f, Color.White.copy(alpha = 0.7f))
            drawCircle(Color(0xFFFFF2A8), w * 0.07f, Offset(w * 0.86f, h * 0.06f))
            hills(listOf(Color(0xFFA8E59A), Color(0xFF8BD67E)), h * 0.84f, h * 0.05f)
            val flowerColors = listOf(Color(0xFFFF9EC9), Color(0xFFFFE066), Color(0xFFFFFFFF))
            repeat(16) {
                val c = Offset(random.nextFloat() * w, h * (0.9f + random.nextFloat() * 0.09f))
                drawCircle(flowerColors[it % 3], 6f, c)
                drawCircle(Color(0xFFFFB020), 2.5f, c)
            }
        }
    }
}
