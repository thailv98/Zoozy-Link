package com.zoozy.link.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.toSize

/** Draws an original Zoozy animal face in the current draw scope, scaled to its size. */
fun DrawScope.drawAnimal(look: AnimalLook) {
    val s = size.minDimension
    val ox = (size.width - s) / 2f
    val oy = (size.height - s) / 2f
    translate(ox, oy) { AnimalPainter(this, s, look).paint() }
}

private class AnimalPainter(private val d: DrawScope, private val s: Float, private val look: AnimalLook) {
    private val ink = Color(0xFF3B2A3D)
    private val white = Color.White

    private fun p(x: Float, y: Float) = Offset(x * s, y * s)
    private fun r(v: Float) = v * s

    private val faceCenter = when (look.shape) {
        FaceShape.TALL -> p(0.5f, 0.55f)
        else -> p(0.5f, 0.57f)
    }
    private val faceRx = when (look.shape) { FaceShape.ROUND -> 0.33f; FaceShape.WIDE -> 0.38f; FaceShape.TALL -> 0.29f }
    private val faceRy = when (look.shape) { FaceShape.ROUND -> 0.31f; FaceShape.WIDE -> 0.29f; FaceShape.TALL -> 0.34f }
    private val eyeY = if (look.shape == FaceShape.TALL) 0.52f else 0.54f
    private val eyeDx = if (look.shape == FaceShape.WIDE) 0.13f else 0.115f

    private fun oval(color: Color, cx: Float, cy: Float, rx: Float, ry: Float) =
        d.drawOval(color, topLeft = p(cx - rx, cy - ry), size = Size(r(rx * 2), r(ry * 2)))

    private fun circle(color: Color, cx: Float, cy: Float, radius: Float) = d.drawCircle(color, r(radius), p(cx, cy))

    private fun poly(color: Color, vararg pts: Pair<Float, Float>) {
        val path = Path().apply {
            pts.forEachIndexed { i, (x, y) -> if (i == 0) moveTo(x * s, y * s) else lineTo(x * s, y * s) }
            close()
        }
        d.drawPath(path, color)
    }

    private fun line(color: Color, x1: Float, y1: Float, x2: Float, y2: Float, w: Float) =
        d.drawLine(color, p(x1, y1), p(x2, y2), strokeWidth = r(w), cap = StrokeCap.Round)

    private fun darker(c: Color, f: Float = 0.82f) = Color(c.red * f, c.green * f, c.blue * f, c.alpha)

    fun paint() {
        drawBehind()
        drawEars()
        drawFace()
        drawFaceMarks()
        if (look.ears == Ears.FLOPPY) drawFloppyEars()
        drawEyes()
        drawMuzzle()
        look.cheeks?.let { c ->
            circle(c.copy(alpha = 0.55f), 0.5f - eyeDx - 0.07f, eyeY + 0.11f, 0.05f)
            circle(c.copy(alpha = 0.55f), 0.5f + eyeDx + 0.07f, eyeY + 0.11f, 0.05f)
        }
        drawFront()
    }

    private fun drawBehind() {
        val e = look.extras
        if (Extra.MANE in e) {
            val maneColor = look.accent
            val cx = faceCenter.x / s
            val cy = faceCenter.y / s
            for (i in 0 until 12) {
                val a = Math.toRadians(i * 30.0)
                circle(maneColor, cx + (0.33f * kotlin.math.cos(a)).toFloat(), cy + (0.31f * kotlin.math.sin(a)).toFloat(), 0.12f)
            }
            circle(maneColor, cx, cy, 0.36f)
        }
        if (Extra.SPIKES in e) {
            val spike = look.accent
            for (i in 0..8) {
                val a = Math.toRadians(180.0 + i * 22.5)
                val bx = 0.5f + (0.3f * kotlin.math.cos(a)).toFloat()
                val by = 0.57f + (0.28f * kotlin.math.sin(a)).toFloat()
                val tx = 0.5f + (0.47f * kotlin.math.cos(a)).toFloat()
                val ty = 0.57f + (0.45f * kotlin.math.sin(a)).toFloat()
                val nx = (-kotlin.math.sin(a) * 0.07).toFloat()
                val ny = (kotlin.math.cos(a) * 0.07).toFloat()
                poly(spike, bx + nx to by + ny, tx to ty, bx - nx to by - ny)
            }
            circle(spike, 0.5f, 0.52f, 0.34f)
        }
        if (Extra.TAIL in e) {
            val tail = Path().apply {
                moveTo(r(0.7f), r(0.85f))
                cubicTo(r(1.02f), r(0.85f), r(1.02f), r(0.3f), r(0.82f), r(0.12f))
                cubicTo(r(0.7f), r(0.02f), r(0.58f), r(0.14f), r(0.7f), r(0.22f))
                cubicTo(r(0.86f), r(0.34f), r(0.86f), r(0.6f), r(0.66f), r(0.7f))
                close()
            }
            d.drawPath(tail, darker(look.face, 0.92f))
            d.drawPath(tail, look.accent.copy(alpha = 0.35f), style = Stroke(r(0.02f)))
        }
        if (Extra.FLAME_CREST in e) {
            poly(Color(0xFFFFC23F), 0.36f to 0.32f, 0.4f to 0.05f, 0.47f to 0.28f)
            poly(Color(0xFFFF5E3A), 0.42f to 0.3f, 0.52f to 0.0f, 0.58f to 0.3f)
            poly(Color(0xFFFFC23F), 0.53f to 0.28f, 0.62f to 0.08f, 0.65f to 0.33f)
        }
        if (Extra.WINGS in e) {
            val wing = darker(look.face, 0.88f)
            d.rotate(-25f, p(0.17f, 0.72f)) { oval(wing, 0.17f, 0.72f, 0.07f, 0.15f) }
            d.rotate(25f, p(0.83f, 0.72f)) { oval(wing, 0.83f, 0.72f, 0.07f, 0.15f) }
        }
        if (Extra.FLUFF in e) {
            val c = look.accent
            poly(c, 0.16f to 0.6f, 0.07f to 0.7f, 0.18f to 0.74f, 0.1f to 0.82f, 0.24f to 0.8f)
            poly(c, 0.84f to 0.6f, 0.93f to 0.7f, 0.82f to 0.74f, 0.9f to 0.82f, 0.76f to 0.8f)
        }
    }

    private fun drawEars() {
        val ec = look.earColor
        val inner = look.innerEar
        when (look.ears) {
            Ears.NONE, Ears.FLOPPY -> Unit
            Ears.ROUND -> listOf(0.25f, 0.75f).forEach { x ->
                circle(ec, x, 0.31f, 0.115f)
                inner?.let { circle(it, x, 0.315f, 0.065f) }
            }
            Ears.BIG_ROUND -> listOf(0.2f, 0.8f).forEach { x ->
                circle(ec, x, 0.33f, 0.16f)
                inner?.let { circle(it, x, 0.34f, 0.1f) }
            }
            Ears.SMALL -> listOf(0.3f, 0.7f).forEach { x ->
                circle(ec, x, 0.31f, 0.075f)
                inner?.let { circle(it, x, 0.315f, 0.04f) }
            }
            Ears.POINTY -> {
                poly(ec, 0.18f to 0.45f, 0.22f to 0.1f, 0.45f to 0.3f)
                poly(ec, 0.82f to 0.45f, 0.78f to 0.1f, 0.55f to 0.3f)
                inner?.let {
                    poly(it, 0.24f to 0.4f, 0.255f to 0.19f, 0.39f to 0.31f)
                    poly(it, 0.76f to 0.4f, 0.745f to 0.19f, 0.61f to 0.31f)
                }
            }
            Ears.LONG -> listOf(0.37f, 0.63f).forEachIndexed { i, x ->
                d.rotate(if (i == 0) -8f else 8f, p(x, 0.32f)) {
                    oval(ec, x, 0.2f, 0.075f, 0.2f)
                    inner?.let { oval(it, x, 0.21f, 0.035f, 0.15f) }
                }
            }
            Ears.COW -> {
                poly(Color(0xFFF7E3B8), 0.3f to 0.3f, 0.26f to 0.12f, 0.36f to 0.27f)
                poly(Color(0xFFF7E3B8), 0.7f to 0.3f, 0.74f to 0.12f, 0.64f to 0.27f)
                d.rotate(-20f, p(0.15f, 0.42f)) { oval(ec, 0.15f, 0.42f, 0.11f, 0.06f) }
                d.rotate(20f, p(0.85f, 0.42f)) { oval(ec, 0.85f, 0.42f, 0.11f, 0.06f) }
                inner?.let {
                    d.rotate(-20f, p(0.15f, 0.42f)) { oval(it, 0.15f, 0.42f, 0.065f, 0.03f) }
                    d.rotate(20f, p(0.85f, 0.42f)) { oval(it, 0.85f, 0.42f, 0.065f, 0.03f) }
                }
            }
            Ears.ANTLERS -> {
                val a = ec
                line(a, 0.34f, 0.32f, 0.24f, 0.08f, 0.035f); line(a, 0.28f, 0.18f, 0.16f, 0.14f, 0.03f)
                line(a, 0.66f, 0.32f, 0.76f, 0.08f, 0.035f); line(a, 0.72f, 0.18f, 0.84f, 0.14f, 0.03f)
                d.rotate(-30f, p(0.18f, 0.4f)) { oval(look.face, 0.18f, 0.4f, 0.1f, 0.05f) }
                d.rotate(30f, p(0.82f, 0.4f)) { oval(look.face, 0.82f, 0.4f, 0.1f, 0.05f) }
                inner?.let {
                    d.rotate(-30f, p(0.18f, 0.4f)) { oval(it, 0.18f, 0.4f, 0.06f, 0.025f) }
                    d.rotate(30f, p(0.82f, 0.4f)) { oval(it, 0.82f, 0.4f, 0.06f, 0.025f) }
                }
            }
            Ears.TUFTS -> {
                poly(ec, 0.22f to 0.38f, 0.2f to 0.15f, 0.4f to 0.3f)
                poly(ec, 0.78f to 0.38f, 0.8f to 0.15f, 0.6f to 0.3f)
            }
            Ears.FINS -> {
                poly(ec, 0.42f to 0.3f, 0.5f to 0.1f, 0.58f to 0.3f)
                poly(ec, 0.14f to 0.55f, 0.04f to 0.42f, 0.22f to 0.45f)
                poly(ec, 0.86f to 0.55f, 0.96f to 0.42f, 0.78f to 0.45f)
            }
        }
    }

    private fun drawFace() {
        val cx = faceCenter.x / s
        val cy = faceCenter.y / s
        oval(darker(look.face, 0.9f), cx, cy + 0.015f, faceRx, faceRy)
        oval(look.face, cx, cy, faceRx, faceRy)
        // Soft highlight for a rounded, toy-like look.
        oval(white.copy(alpha = 0.28f), cx - faceRx * 0.38f, cy - faceRy * 0.52f, faceRx * 0.38f, faceRy * 0.2f)
    }

    private fun drawFaceMarks() {
        val e = look.extras
        val cx = faceCenter.x / s
        val cy = faceCenter.y / s
        if (Extra.FACE_MASK in e) {
            oval(look.accent, cx, cy + faceRy * 0.38f, faceRx * 0.82f, faceRy * 0.58f)
        }
        if (Extra.SPOTS in e) {
            val spot = look.accent
            oval(spot, cx - faceRx * 0.55f, cy - faceRy * 0.45f, 0.07f, 0.055f)
            oval(spot, cx + faceRx * 0.6f, cy - faceRy * 0.2f, 0.05f, 0.065f)
            oval(spot, cx + faceRx * 0.25f, cy - faceRy * 0.7f, 0.04f, 0.03f)
            if (look.shape == FaceShape.TALL) oval(spot, cx - faceRx * 0.62f, cy + faceRy * 0.2f, 0.035f, 0.045f)
        }
        if (Extra.STRIPES in e) {
            val st = look.accent
            line(st, cx, cy - faceRy * 0.95f, cx, cy - faceRy * 0.6f, 0.03f)
            line(st, cx - 0.07f, cy - faceRy * 0.9f, cx - 0.05f, cy - faceRy * 0.62f, 0.025f)
            line(st, cx + 0.07f, cy - faceRy * 0.9f, cx + 0.05f, cy - faceRy * 0.62f, 0.025f)
            line(st, cx - faceRx * 0.98f, cy, cx - faceRx * 0.7f, cy + 0.02f, 0.025f)
            line(st, cx - faceRx * 0.95f, cy + 0.08f, cx - faceRx * 0.72f, cy + 0.07f, 0.025f)
            line(st, cx + faceRx * 0.98f, cy, cx + faceRx * 0.7f, cy + 0.02f, 0.025f)
            line(st, cx + faceRx * 0.95f, cy + 0.08f, cx + faceRx * 0.72f, cy + 0.07f, 0.025f)
        }
        if (Extra.FOREHEAD_STRIPE in e) {
            d.drawRoundRect(
                look.accent,
                topLeft = p(cx - 0.035f, cy - faceRy * 0.98f),
                size = Size(r(0.07f), r(faceRy * 0.72f)),
                cornerRadius = CornerRadius(r(0.035f)),
            )
        }
        if (Extra.EYE_PATCH_WHITE in e) {
            oval(look.accent, 0.5f + eyeDx, eyeY - 0.01f, 0.085f, 0.075f)
            if (look.ears == Ears.FINS) oval(look.accent, 0.5f - eyeDx, eyeY - 0.01f, 0.085f, 0.075f)
        }
        if (Extra.FRECKLES in e) {
            val f = darker(look.accent, 0.85f).copy(alpha = 0.7f)
            listOf(-1f, 1f).forEach { side ->
                circle(f, 0.5f + side * (eyeDx + 0.09f), eyeY + 0.08f, 0.012f)
                circle(f, 0.5f + side * (eyeDx + 0.12f), eyeY + 0.11f, 0.012f)
                circle(f, 0.5f + side * (eyeDx + 0.06f), eyeY + 0.12f, 0.012f)
            }
        }
    }

    private fun drawFloppyEars() {
        val ec = look.earColor
        d.rotate(18f, p(0.18f, 0.48f)) { oval(ec, 0.18f, 0.5f, 0.09f, if (look.muzzle == Muzzle.TRUNK) 0.2f else 0.16f) }
        d.rotate(-18f, p(0.82f, 0.48f)) { oval(ec, 0.82f, 0.5f, 0.09f, if (look.muzzle == Muzzle.TRUNK) 0.2f else 0.16f) }
        look.innerEar?.let {
            d.rotate(18f, p(0.18f, 0.48f)) { oval(it, 0.19f, 0.52f, 0.05f, 0.11f) }
            d.rotate(-18f, p(0.82f, 0.48f)) { oval(it, 0.81f, 0.52f, 0.05f, 0.11f) }
        }
    }

    private fun drawEyes() {
        val lx = 0.5f - eyeDx
        val rx = 0.5f + eyeDx
        when (look.eyes) {
            Eyes.DOT -> listOf(lx, rx).forEach { x ->
                circle(ink, x, eyeY, 0.042f)
                circle(white, x - 0.013f, eyeY - 0.015f, 0.014f)
            }
            Eyes.SPARKLE -> listOf(lx, rx).forEach { x ->
                oval(ink, x, eyeY, 0.05f, 0.057f)
                circle(white, x - 0.016f, eyeY - 0.02f, 0.018f)
                circle(white, x + 0.016f, eyeY + 0.018f, 0.009f)
            }
            Eyes.SLEEPY -> listOf(lx, rx).forEach { x ->
                d.drawArc(
                    ink, startAngle = 200f, sweepAngle = 140f, useCenter = false,
                    topLeft = p(x - 0.045f, eyeY - 0.03f), size = Size(r(0.09f), r(0.07f)),
                    style = Stroke(width = r(0.025f), cap = StrokeCap.Round),
                )
            }
            Eyes.OWL -> listOf(lx - 0.01f, rx + 0.01f).forEach { x ->
                circle(look.accent, x, eyeY - 0.02f, 0.11f)
                circle(white, x, eyeY - 0.02f, 0.085f)
                circle(ink, x, eyeY - 0.015f, 0.048f)
                circle(white, x - 0.015f, eyeY - 0.035f, 0.016f)
            }
            Eyes.PANDA -> {
                d.rotate(25f, p(lx, eyeY)) { oval(Color(0xFF3D3446), lx, eyeY + 0.005f, 0.07f, 0.085f) }
                d.rotate(-25f, p(rx, eyeY)) { oval(Color(0xFF3D3446), rx, eyeY + 0.005f, 0.07f, 0.085f) }
                listOf(lx, rx).forEach { x ->
                    circle(white, x, eyeY, 0.032f)
                    circle(ink, x + 0.004f, eyeY + 0.004f, 0.02f)
                }
            }
            Eyes.MASK -> {
                d.drawRoundRect(
                    Color(0xFF4A4660), topLeft = p(0.5f - faceRx * 0.95f, eyeY - 0.07f),
                    size = Size(r(faceRx * 1.9f), r(0.13f)), cornerRadius = CornerRadius(r(0.065f)),
                )
                listOf(lx, rx).forEach { x ->
                    circle(white, x, eyeY, 0.038f)
                    circle(ink, x, eyeY, 0.024f)
                }
            }
            Eyes.FROG -> listOf(0.33f, 0.67f).forEach { x ->
                circle(look.face, x, 0.33f, 0.12f)
                circle(white, x, 0.33f, 0.085f)
                circle(ink, x, 0.34f, 0.045f)
                circle(white, x - 0.014f, 0.32f, 0.014f)
            }
        }
    }

    private fun drawNoseAndMouth(noseY: Float, mouth: Boolean = true) {
        val nose = Path().apply {
            moveTo(r(0.5f - 0.035f), r(noseY - 0.02f))
            quadraticTo(r(0.5f), r(noseY - 0.04f), r(0.5f + 0.035f), r(noseY - 0.02f))
            quadraticTo(r(0.5f + 0.02f), r(noseY + 0.03f), r(0.5f), r(noseY + 0.03f))
            quadraticTo(r(0.5f - 0.02f), r(noseY + 0.03f), r(0.5f - 0.035f), r(noseY - 0.02f))
            close()
        }
        d.drawPath(nose, look.nose)
        if (mouth) {
            val stroke = Stroke(width = r(0.018f), cap = StrokeCap.Round)
            d.drawArc(ink, 10f, 140f, false, p(0.5f - 0.06f, noseY + 0.0f), Size(r(0.06f), r(0.06f)), style = stroke)
            d.drawArc(ink, 30f, 140f, false, p(0.5f, noseY + 0.0f), Size(r(0.06f), r(0.06f)), style = stroke)
        }
    }

    private fun drawMuzzle() {
        val my = eyeY + 0.12f
        when (look.muzzle) {
            Muzzle.OVAL -> {
                oval(look.muzzleColor, 0.5f, my + 0.015f, 0.13f, 0.095f)
                drawNoseAndMouth(my - 0.02f)
            }
            Muzzle.SMALL -> drawNoseAndMouth(my - 0.01f)
            Muzzle.BIG_NOSE -> {
                oval(look.nose, 0.5f, my - 0.01f, 0.065f, 0.085f)
                oval(white.copy(alpha = 0.35f), 0.48f, my - 0.05f, 0.02f, 0.025f)
                d.drawArc(ink, 20f, 140f, false, p(0.46f, my + 0.04f), Size(r(0.08f), r(0.05f)), style = Stroke(r(0.016f), cap = StrokeCap.Round))
            }
            Muzzle.NONE -> drawNoseAndMouth(my - 0.015f)
            Muzzle.SNOUT -> {
                oval(look.muzzleColor, 0.5f, my + 0.01f, 0.12f, 0.085f)
                oval(darker(look.muzzleColor, 0.7f), 0.46f, my + 0.01f, 0.018f, 0.028f)
                oval(darker(look.muzzleColor, 0.7f), 0.54f, my + 0.01f, 0.018f, 0.028f)
            }
            Muzzle.BEAK -> {
                poly(look.muzzleColor, 0.43f to my - 0.03f, 0.57f to my - 0.03f, 0.5f to my + 0.05f)
                poly(darker(look.muzzleColor, 0.85f), 0.45f to my + 0.0f, 0.55f to my + 0.0f, 0.5f to my + 0.05f)
            }
            Muzzle.BILL -> {
                d.drawRoundRect(look.muzzleColor, topLeft = p(0.37f, my - 0.04f), size = Size(r(0.26f), r(0.1f)), cornerRadius = CornerRadius(r(0.05f)))
                line(darker(look.muzzleColor, 0.75f), 0.41f, my + 0.01f, 0.59f, my + 0.01f, 0.012f)
            }
            Muzzle.TRUNK -> {
                val trunk = Path().apply {
                    moveTo(r(0.44f), r(my - 0.06f))
                    quadraticTo(r(0.42f), r(my + 0.12f), r(0.5f), r(my + 0.2f))
                    quadraticTo(r(0.6f), r(my + 0.26f), r(0.63f), r(my + 0.16f))
                    lineTo(r(0.58f), r(my + 0.14f))
                    quadraticTo(r(0.55f), r(my + 0.18f), r(0.52f), r(my + 0.13f))
                    quadraticTo(r(0.56f), r(my + 0.05f), r(0.56f), r(my - 0.06f))
                    close()
                }
                d.drawPath(trunk, darker(look.muzzleColor, 0.93f))
                line(darker(look.muzzleColor, 0.75f), 0.46f, my + 0.02f, 0.54f, my + 0.02f, 0.01f)
                line(darker(look.muzzleColor, 0.75f), 0.47f, my + 0.07f, 0.545f, my + 0.075f, 0.01f)
            }
        }
    }

    private fun drawFront() {
        val e = look.extras
        val top = faceCenter.y / s - faceRy
        if (Extra.WHISKERS in e) {
            val w = ink.copy(alpha = 0.55f)
            val y = eyeY + 0.12f
            line(w, 0.36f, y, 0.18f, y - 0.03f, 0.01f); line(w, 0.36f, y + 0.03f, 0.18f, y + 0.05f, 0.01f)
            line(w, 0.64f, y, 0.82f, y - 0.03f, 0.01f); line(w, 0.64f, y + 0.03f, 0.82f, y + 0.05f, 0.01f)
        }
        if (Extra.TOOTHY in e) {
            val y = eyeY + 0.165f
            d.drawRoundRect(white, topLeft = p(0.472f, y), size = Size(r(0.026f), r(0.04f)), cornerRadius = CornerRadius(r(0.008f)))
            d.drawRoundRect(white, topLeft = p(0.502f, y), size = Size(r(0.026f), r(0.04f)), cornerRadius = CornerRadius(r(0.008f)))
        }
        if (Extra.TUSKS in e) {
            val y = eyeY + 0.16f
            poly(white, 0.43f to y, 0.47f to y, 0.45f to y + 0.15f)
            poly(white, 0.53f to y, 0.57f to y, 0.55f to y + 0.15f)
        }
        if (Extra.WOOL in e) {
            val wool = look.accent
            listOf(0.3f to 0.3f, 0.4f to 0.24f, 0.5f to 0.22f, 0.6f to 0.24f, 0.7f to 0.3f, 0.36f to 0.34f, 0.5f to 0.31f, 0.64f to 0.34f)
                .forEach { (x, y) -> circle(wool, x, y, 0.075f) }
            listOf(0.18f to 0.55f, 0.82f to 0.55f, 0.22f to 0.7f, 0.78f to 0.7f).forEach { (x, y) -> circle(wool, x, y, 0.07f) }
        }
        if (Extra.CREST in e) {
            val c = if (look.extras.contains(Extra.STRIPES)) look.accent else darker(look.accent, 0.95f)
            d.drawArc(c, 200f, 140f, false, p(0.43f, top - 0.07f), Size(r(0.08f), r(0.12f)), style = Stroke(r(0.03f), cap = StrokeCap.Round))
            d.drawArc(c, 200f, 140f, false, p(0.5f, top - 0.09f), Size(r(0.08f), r(0.14f)), style = Stroke(r(0.03f), cap = StrokeCap.Round))
        }
        if (Extra.UNICORN_HORN in e) {
            poly(Color(0xFFFFD45C), 0.46f to top + 0.04f, 0.5f to top - 0.2f, 0.54f to top + 0.04f)
            line(Color(0xFFF2A93B), 0.475f, top - 0.0f, 0.525f, top - 0.04f, 0.01f)
            line(Color(0xFFF2A93B), 0.485f, top - 0.07f, 0.515f, top - 0.1f, 0.01f)
            circle(Color(0xFFFF9EC9), 0.35f, top + 0.06f, 0.05f)
            circle(Color(0xFF9EE6FF), 0.65f, top + 0.06f, 0.05f)
        }
        if (Extra.DRAGON_HORNS in e) {
            poly(Color(0xFFFFE08A), 0.35f to top + 0.06f, 0.3f to top - 0.12f, 0.42f to top + 0.03f)
            poly(Color(0xFFFFE08A), 0.65f to top + 0.06f, 0.7f to top - 0.12f, 0.58f to top + 0.03f)
            oval(darker(look.face, 0.7f), 0.47f, eyeY + 0.1f, 0.012f, 0.018f)
            oval(darker(look.face, 0.7f), 0.53f, eyeY + 0.1f, 0.012f, 0.018f)
        }
        if (Extra.GIRAFFE_HORNS in e) {
            line(look.accent, 0.42f, top + 0.04f, 0.4f, top - 0.08f, 0.028f)
            line(look.accent, 0.58f, top + 0.04f, 0.6f, top - 0.08f, 0.028f)
            circle(darker(look.accent, 0.85f), 0.4f, top - 0.09f, 0.03f)
            circle(darker(look.accent, 0.85f), 0.6f, top - 0.09f, 0.03f)
        }
        if (Extra.LEAF in e) {
            d.rotate(-35f, p(0.8f, 0.8f)) { oval(Color(0xFF6FCF6F), 0.8f, 0.8f, 0.04f, 0.1f) }
            line(Color(0xFF4FA84F), 0.74f, 0.88f, 0.84f, 0.72f, 0.01f)
        }
        if (Extra.BLUSH_HEART in e) {
            val hx = 0.5f
            val hy = top + 0.1f
            circle(Color(0xFFFF8FC8), hx - 0.018f, hy, 0.022f)
            circle(Color(0xFFFF8FC8), hx + 0.018f, hy, 0.022f)
            poly(Color(0xFFFF8FC8), hx - 0.04f to hy + 0.006f, hx + 0.04f to hy + 0.006f, hx to hy + 0.05f)
        }
        if (Extra.FLUFF in e && look.ears != Ears.TUFTS) {
            val c = look.accent
            circle(c, 0.46f, top + 0.02f, 0.04f)
            circle(c, 0.54f, top + 0.015f, 0.045f)
        }
    }
}

/** Renders an animal face; [contentDescription] makes it accessible. */
@Composable
fun AnimalFace(animalId: String, contentDescription: String?, modifier: Modifier = Modifier) {
    val look = remember(animalId) { AnimalLooks.look(animalId) }
    Canvas(modifier.then(if (contentDescription != null) Modifier.semantics { this.contentDescription = contentDescription } else Modifier)) {
        drawAnimal(look)
    }
}

/** Pre-renders animal faces into bitmaps so large boards draw cheaply. */
object AnimalBitmapCache {
    private val cache = object : LinkedHashMap<String, ImageBitmap>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>?): Boolean = size > 96
    }

    fun get(animalId: String, sizePx: Int, density: Density): ImageBitmap {
        val key = "$animalId@$sizePx"
        synchronized(cache) { cache[key]?.let { return it } }
        val bitmap = ImageBitmap(sizePx, sizePx)
        val canvas = androidx.compose.ui.graphics.Canvas(bitmap)
        CanvasDrawScope().draw(density, LayoutDirection.Ltr, canvas, IntSize(sizePx, sizePx).toSize()) {
            drawAnimal(AnimalLooks.look(animalId))
        }
        synchronized(cache) { cache[key] = bitmap }
        return bitmap
    }

    /** Frees cached bitmaps, e.g. when the system reports memory pressure. */
    fun clear() = synchronized(cache) { cache.clear() }
}
