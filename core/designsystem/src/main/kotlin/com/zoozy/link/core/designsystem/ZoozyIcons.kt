package com.zoozy.link.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** Original rounded icon set drawn on a 24x24 grid. Tinted by the Icon composable. */
object ZoozyIcons {

    private fun icon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply(block).build()

    private fun ImageVector.Builder.fill(builder: PathBuilder.() -> Unit) =
        path(fill = SolidColor(Color.Black), pathFillType = PathFillType.NonZero, pathBuilder = builder)

    private fun ImageVector.Builder.evenOdd(builder: PathBuilder.() -> Unit) =
        path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd, pathBuilder = builder)

    private fun ImageVector.Builder.stroke(width: Float = 2.4f, builder: PathBuilder.() -> Unit) =
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = builder,
        )

    private fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
        moveTo(cx - r, cy)
        arcTo(r, r, 0f, true, true, cx + r, cy)
        arcTo(r, r, 0f, true, true, cx - r, cy)
        close()
    }

    private fun PathBuilder.roundRect(l: Float, t: Float, r: Float, b: Float, rad: Float) {
        moveTo(l + rad, t)
        lineTo(r - rad, t); arcTo(rad, rad, 0f, false, true, r, t + rad)
        lineTo(r, b - rad); arcTo(rad, rad, 0f, false, true, r - rad, b)
        lineTo(l + rad, b); arcTo(rad, rad, 0f, false, true, l, b - rad)
        lineTo(l, t + rad); arcTo(rad, rad, 0f, false, true, l + rad, t)
        close()
    }

    val Back = icon("Back") { stroke(2.8f) { moveTo(15f, 5f); lineTo(8f, 12f); lineTo(15f, 19f) } }
    val Forward = icon("Forward") { stroke(2.8f) { moveTo(9f, 5f); lineTo(16f, 12f); lineTo(9f, 19f) } }
    val Close = icon("Close") { stroke(2.8f) { moveTo(6f, 6f); lineTo(18f, 18f); moveTo(18f, 6f); lineTo(6f, 18f) } }
    val Check = icon("Check") { stroke(3f) { moveTo(5f, 12.5f); lineTo(10f, 17.5f); lineTo(19f, 7f) } }
    val Plus = icon("Plus") { stroke(3f) { moveTo(12f, 5f); lineTo(12f, 19f); moveTo(5f, 12f); lineTo(19f, 12f) } }

    val Pause = icon("Pause") {
        fill { roundRect(6f, 5f, 10f, 19f, 1.6f) }
        fill { roundRect(14f, 5f, 18f, 19f, 1.6f) }
    }

    val Play = icon("Play") {
        fill { moveTo(8f, 5.2f); curveTo(8f, 4.4f, 8.9f, 3.9f, 9.6f, 4.4f); lineTo(19f, 11.1f); curveTo(19.6f, 11.5f, 19.6f, 12.5f, 19f, 12.9f); lineTo(9.6f, 19.6f); curveTo(8.9f, 20.1f, 8f, 19.6f, 8f, 18.8f); close() }
    }

    val Settings = icon("Settings") {
        evenOdd {
            val teeth = 8
            for (i in 0 until teeth * 2) {
                val angle = Math.toRadians(i * 180.0 / teeth - 90)
                val r = if (i % 2 == 0) 10f else 7.6f
                val x = 12f + (r * kotlin.math.cos(angle)).toFloat()
                val y = 12f + (r * kotlin.math.sin(angle)).toFloat()
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
            circle(12f, 12f, 3.2f)
        }
    }

    val Hint = icon("Hint") {
        fill {
            moveTo(12f, 2.5f)
            curveTo(7.9f, 2.5f, 5f, 5.6f, 5f, 9.4f)
            curveTo(5f, 12f, 6.4f, 13.7f, 7.8f, 15f)
            curveTo(8.6f, 15.7f, 9f, 16.4f, 9f, 17.2f)
            lineTo(15f, 17.2f)
            curveTo(15f, 16.4f, 15.4f, 15.7f, 16.2f, 15f)
            curveTo(17.6f, 13.7f, 19f, 12f, 19f, 9.4f)
            curveTo(19f, 5.6f, 16.1f, 2.5f, 12f, 2.5f)
            close()
        }
        fill { roundRect(9f, 18.4f, 15f, 20.2f, 0.9f) }
        fill { roundRect(10f, 20.8f, 14f, 22.4f, 0.8f) }
    }

    val Shuffle = icon("Shuffle") {
        stroke(2.4f) {
            moveTo(3.5f, 7f); lineTo(7f, 7f); curveTo(11f, 7f, 13f, 17f, 17f, 17f); lineTo(20f, 17f)
            moveTo(3.5f, 17f); lineTo(7f, 17f); curveTo(9f, 17f, 10.2f, 14.6f, 11f, 13f)
            moveTo(13f, 11f); curveTo(13.8f, 9.4f, 15f, 7f, 17f, 7f); lineTo(20f, 7f)
            moveTo(17.5f, 4.5f); lineTo(20.2f, 7f); lineTo(17.5f, 9.5f)
            moveTo(17.5f, 14.5f); lineTo(20.2f, 17f); lineTo(17.5f, 19.5f)
        }
    }

    val Undo = icon("Undo") {
        stroke(2.6f) {
            moveTo(8.5f, 5f); lineTo(4.5f, 9f); lineTo(8.5f, 13f)
            moveTo(5f, 9f); lineTo(14f, 9f); curveTo(17.3f, 9f, 19.5f, 11.4f, 19.5f, 14.3f); curveTo(19.5f, 17.2f, 17.3f, 19.5f, 14f, 19.5f); lineTo(10f, 19.5f)
        }
    }

    val Coin = icon("Coin") {
        evenOdd { circle(12f, 12f, 10f); circle(12f, 12f, 6.8f) }
        fill { roundRect(10.6f, 7.8f, 13.4f, 16.2f, 1.2f) }
    }

    val Star = icon("Star") {
        fill {
            for (i in 0 until 10) {
                val angle = Math.toRadians(-90.0 + i * 36)
                val r = if (i % 2 == 0) 10.5f else 4.8f
                val x = 12f + (r * kotlin.math.cos(angle)).toFloat()
                val y = 12.6f + (r * kotlin.math.sin(angle)).toFloat()
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
    }

    val Lock = icon("Lock") {
        stroke(2.6f) { moveTo(7.5f, 10.5f); lineTo(7.5f, 8f); curveTo(7.5f, 5.3f, 9.5f, 3.5f, 12f, 3.5f); curveTo(14.5f, 3.5f, 16.5f, 5.3f, 16.5f, 8f); lineTo(16.5f, 10.5f) }
        evenOdd { roundRect(4.5f, 10f, 19.5f, 21f, 3f); circle(12f, 15.4f, 1.7f) }
    }

    val Trophy = icon("Trophy") {
        fill { moveTo(6.5f, 3.5f); lineTo(17.5f, 3.5f); lineTo(17.5f, 9f); curveTo(17.5f, 12.4f, 15.2f, 14.6f, 12f, 14.6f); curveTo(8.8f, 14.6f, 6.5f, 12.4f, 6.5f, 9f); close() }
        stroke(2f) { moveTo(6.5f, 5.5f); lineTo(3.8f, 5.5f); curveTo(3.8f, 8.5f, 5f, 10f, 7f, 10.5f); moveTo(17.5f, 5.5f); lineTo(20.2f, 5.5f); curveTo(20.2f, 8.5f, 19f, 10f, 17f, 10.5f) }
        fill { roundRect(10.8f, 14f, 13.2f, 18f, 0.6f) }
        fill { roundRect(7.5f, 18f, 16.5f, 21f, 1.2f) }
    }

    val Calendar = icon("Calendar") {
        evenOdd { roundRect(3.5f, 5f, 20.5f, 21f, 3f); roundRect(5.8f, 10f, 18.2f, 18.8f, 1.2f) }
        fill { roundRect(7f, 2.5f, 9.4f, 7.5f, 1.2f) }
        fill { roundRect(14.6f, 2.5f, 17f, 7.5f, 1.2f) }
        fill { circle(9f, 13.2f, 1.3f) }
        fill { circle(13f, 13.2f, 1.3f) }
        fill { circle(9f, 16.4f, 1.3f) }
    }

    val Gift = icon("Gift") {
        fill { roundRect(3.5f, 8f, 20.5f, 12f, 1.4f) }
        fill { roundRect(5f, 12.8f, 11.2f, 21f, 1.4f) }
        fill { roundRect(12.8f, 12.8f, 19f, 21f, 1.4f) }
        stroke(2.2f) { moveTo(12f, 8f); curveTo(10f, 4f, 6.5f, 3.6f, 6.8f, 6f); curveTo(7f, 7.5f, 10f, 8f, 12f, 8f); curveTo(14f, 4f, 17.5f, 3.6f, 17.2f, 6f); curveTo(17f, 7.5f, 14f, 8f, 12f, 8f) }
    }

    val Crown = icon("Crown") {
        fill { moveTo(3f, 7.5f); lineTo(7.8f, 11.5f); lineTo(12f, 4.5f); lineTo(16.2f, 11.5f); lineTo(21f, 7.5f); lineTo(19.2f, 18f); lineTo(4.8f, 18f); close() }
        fill { roundRect(4.8f, 19f, 19.2f, 21f, 1f) }
    }

    val Music = icon("Music") {
        fill { circle(7.5f, 17.5f, 3f) }
        fill { circle(17f, 15.5f, 3f) }
        fill { moveTo(9.2f, 17.5f); lineTo(9.2f, 6.5f); lineTo(20f, 3.8f); lineTo(20f, 15.5f); lineTo(18.4f, 15.5f); lineTo(18.4f, 7.2f); lineTo(10.6f, 9.2f); lineTo(10.6f, 17.5f); close() }
    }

    val Sound = icon("Sound") {
        fill { moveTo(3.5f, 9f); lineTo(7.5f, 9f); lineTo(12.5f, 4.5f); lineTo(12.5f, 19.5f); lineTo(7.5f, 15f); lineTo(3.5f, 15f); close() }
        stroke(2.2f) { moveTo(15.5f, 9f); curveTo(16.8f, 10.5f, 16.8f, 13.5f, 15.5f, 15f); moveTo(18.2f, 6.5f); curveTo(21f, 9.5f, 21f, 14.5f, 18.2f, 17.5f) }
    }

    val SoundOff = icon("SoundOff") {
        fill { moveTo(3.5f, 9f); lineTo(7.5f, 9f); lineTo(12.5f, 4.5f); lineTo(12.5f, 19.5f); lineTo(7.5f, 15f); lineTo(3.5f, 15f); close() }
        stroke(2.4f) { moveTo(15.5f, 9.5f); lineTo(20.5f, 14.5f); moveTo(20.5f, 9.5f); lineTo(15.5f, 14.5f) }
    }

    val Home = icon("Home") {
        fill { moveTo(12f, 3.2f); lineTo(21f, 10.6f); lineTo(19f, 10.6f); lineTo(19f, 20f); curveTo(19f, 20.6f, 18.6f, 21f, 18f, 21f); lineTo(14.5f, 21f); lineTo(14.5f, 15f); lineTo(9.5f, 15f); lineTo(9.5f, 21f); lineTo(6f, 21f); curveTo(5.4f, 21f, 5f, 20.6f, 5f, 20f); lineTo(5f, 10.6f); lineTo(3f, 10.6f); close() }
    }

    val Chart = icon("Chart") {
        fill { roundRect(4f, 12f, 8f, 20f, 1.4f) }
        fill { roundRect(10f, 7f, 14f, 20f, 1.4f) }
        fill { roundRect(16f, 3.5f, 20f, 20f, 1.4f) }
    }

    val Paw = icon("Paw") {
        fill { moveTo(12f, 11.5f); curveTo(8.5f, 11.5f, 5.5f, 15f, 5.8f, 17.8f); curveTo(6f, 20f, 8.2f, 20.6f, 10f, 20f); curveTo(11.3f, 19.6f, 12.7f, 19.6f, 14f, 20f); curveTo(15.8f, 20.6f, 18f, 20f, 18.2f, 17.8f); curveTo(18.5f, 15f, 15.5f, 11.5f, 12f, 11.5f); close() }
        fill { circle(5.6f, 10.4f, 2.1f) }
        fill { circle(9.4f, 6.2f, 2.3f) }
        fill { circle(14.6f, 6.2f, 2.3f) }
        fill { circle(18.4f, 10.4f, 2.1f) }
    }

    val Bag = icon("Bag") {
        fill { moveTo(5f, 8f); lineTo(19f, 8f); lineTo(20f, 19.5f); curveTo(20.1f, 20.4f, 19.4f, 21f, 18.5f, 21f); lineTo(5.5f, 21f); curveTo(4.6f, 21f, 3.9f, 20.4f, 4f, 19.5f); close() }
        stroke(2.2f) { moveTo(8.5f, 10f); lineTo(8.5f, 7f); curveTo(8.5f, 4.8f, 10f, 3.3f, 12f, 3.3f); curveTo(14f, 3.3f, 15.5f, 4.8f, 15.5f, 7f); lineTo(15.5f, 10f) }
    }

    val Timer = icon("Timer") {
        evenOdd { circle(12f, 13.5f, 8.5f); circle(12f, 13.5f, 6.3f) }
        fill { roundRect(10f, 2f, 14f, 4.2f, 1f) }
        stroke(2.2f) { moveTo(12f, 13.5f); lineTo(12f, 9.5f); moveTo(12f, 13.5f); lineTo(14.6f, 15.2f) }
    }

    val Bolt = icon("Bolt") {
        fill { moveTo(13.5f, 2.5f); lineTo(5f, 13.5f); lineTo(11f, 13.5f); lineTo(10f, 21.5f); lineTo(19f, 10f); lineTo(13f, 10f); close() }
    }

    val Leaf = icon("Leaf") {
        fill { moveTo(5f, 19f); curveTo(4f, 11f, 9f, 4.5f, 20f, 4f); curveTo(20f, 14f, 14.5f, 19.5f, 7f, 19.2f); close() }
        stroke(1.8f) { moveTo(4f, 21f); curveTo(8f, 15f, 11f, 12f, 16f, 8f) }
    }

    val Vibration = icon("Vibration") {
        fill { roundRect(8f, 3.5f, 16f, 20.5f, 2.2f) }
        stroke(2f) { moveTo(4.5f, 8f); lineTo(4.5f, 16f); moveTo(19.5f, 8f); lineTo(19.5f, 16f) }
    }

    val Info = icon("Info") {
        evenOdd { circle(12f, 12f, 9.5f); roundRect(10.8f, 10.5f, 13.2f, 17.5f, 1.2f); circle(12f, 7.6f, 1.5f) }
    }

    val Refresh = icon("Refresh") {
        stroke(2.4f) {
            moveTo(19f, 12f); curveTo(19f, 15.9f, 15.9f, 19f, 12f, 19f); curveTo(8.1f, 19f, 5f, 15.9f, 5f, 12f); curveTo(5f, 8.1f, 8.1f, 5f, 12f, 5f); curveTo(14.2f, 5f, 16.1f, 6f, 17.4f, 7.6f)
            moveTo(18f, 3.8f); lineTo(18f, 8f); lineTo(13.8f, 8f)
        }
    }

    val Map = icon("Map") {
        fill { moveTo(3.5f, 6f); lineTo(9f, 3.8f); lineTo(15f, 6.2f); lineTo(20.5f, 4f); lineTo(20.5f, 18f); lineTo(15f, 20.2f); lineTo(9f, 17.8f); lineTo(3.5f, 20f); close() }
    }

    val Target = icon("Target") {
        evenOdd { circle(12f, 12f, 9.5f); circle(12f, 12f, 7f); circle(12f, 12f, 4.5f); circle(12f, 12f, 2f) }
    }

    val Sparkle = icon("Sparkle") {
        fill { moveTo(12f, 2.5f); curveTo(12.8f, 8.2f, 15.8f, 11.2f, 21.5f, 12f); curveTo(15.8f, 12.8f, 12.8f, 15.8f, 12f, 21.5f); curveTo(11.2f, 15.8f, 8.2f, 12.8f, 2.5f, 12f); curveTo(8.2f, 11.2f, 11.2f, 8.2f, 12f, 2.5f); close() }
    }

    val Palette = icon("Palette") {
        evenOdd {
            moveTo(12f, 3f); curveTo(6.5f, 3f, 3f, 7f, 3f, 11.8f); curveTo(3f, 17f, 7f, 21f, 12f, 21f); curveTo(13.5f, 21f, 14.2f, 20f, 13.6f, 18.8f); curveTo(13f, 17.4f, 13.8f, 16f, 15.4f, 16f); lineTo(17f, 16f); curveTo(19.4f, 16f, 21f, 14.4f, 21f, 12f); curveTo(21f, 7f, 17f, 3f, 12f, 3f); close()
            circle(7.8f, 11.5f, 1.5f); circle(10.5f, 7.6f, 1.5f); circle(15f, 7.6f, 1.5f); circle(17.4f, 11.2f, 1.4f)
        }
    }
}
