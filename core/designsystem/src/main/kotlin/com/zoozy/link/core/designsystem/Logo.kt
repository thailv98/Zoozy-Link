package com.zoozy.link.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The Zoozy Link wordmark: two animal friends joined by a link path. */
@Composable
fun ZoozyLogo(modifier: Modifier = Modifier, iconSize: Dp = 120.dp, showWordmark: Boolean = true) {
    Column(modifier.semantics(mergeDescendants = true) { contentDescription = "Zoozy Link" }, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(iconSize * 1.6f, iconSize), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(iconSize * 1.6f, iconSize)) {
                val w = size.width
                val h = size.height
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * 0.22f, h * 0.62f)
                    lineTo(w * 0.22f, h * 0.95f)
                    lineTo(w * 0.78f, h * 0.95f)
                    lineTo(w * 0.78f, h * 0.62f)
                }
                drawPath(path, ZoozyColors.Tangerine, style = Stroke(width = h * 0.07f, cap = StrokeCap.Round))
                drawCircle(ZoozyColors.Sunflower, h * 0.06f, Offset(w * 0.5f, h * 0.95f))
            }
            Box(Modifier.align(Alignment.CenterStart)) { AnimalTile("cat", iconSize * 0.72f) }
            Box(Modifier.align(Alignment.CenterEnd)) { AnimalTile("panda", iconSize * 0.72f) }
        }
        if (showWordmark) {
            Text(
                "Zoozy Link",
                style = TextStyle(
                    fontFamily = Fredoka,
                    fontWeight = FontWeight.Bold,
                    fontSize = (iconSize.value * 0.38f).sp,
                    color = ZoozyColors.Tangerine,
                    shadow = Shadow(ZoozyColors.TangerineDark.copy(alpha = 0.6f), Offset(0f, 6f), 0f),
                ),
            )
        }
    }
}

/** An animal drawn on its rounded tile, as it appears on the board. */
@Composable
fun AnimalTile(animalId: String, size: Dp, modifier: Modifier = Modifier, contentDescription: String? = null) {
    val look = AnimalLooks.look(animalId)
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val corner = androidx.compose.ui.geometry.CornerRadius(this.size.minDimension * 0.24f)
            drawRoundRect(darken(look.tile), topLeft = Offset(0f, this.size.height * 0.06f), cornerRadius = corner)
            drawRoundRect(look.tile, size = this.size.copy(height = this.size.height * 0.94f), cornerRadius = corner)
            drawRoundRect(Color.White.copy(alpha = 0.6f), size = this.size.copy(height = this.size.height * 0.94f), cornerRadius = corner, style = Stroke(this.size.minDimension * 0.03f))
        }
        AnimalFace(animalId, contentDescription, Modifier.size(size * 0.86f))
    }
}

internal fun darken(c: Color, f: Float = 0.82f) = Color(c.red * f, c.green * f, c.blue * f, c.alpha)
