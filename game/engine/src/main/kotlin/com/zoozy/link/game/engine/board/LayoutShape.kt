package com.zoozy.link.game.engine.board

import kotlinx.serialization.Serializable
import kotlin.math.abs

/** Board silhouettes. Masked-out cells start empty and behave as free space for paths. */
@Serializable
enum class LayoutShape {
    RECTANGLE,
    DIAMOND,
    FRAME,
    CROSS,
    HOURGLASS,
    CHECKER_GAPS,
    CUT_CORNERS,
    TWIN_TOWERS,
    STRIPES,
    HEART;

    /** Builds the mask for the given size, guaranteeing an even and non-zero number of cells. */
    fun mask(rows: Int, cols: Int): BooleanArray {
        val mask = BooleanArray(rows * cols) { i -> includes(this, i / cols, i % cols, rows, cols) }
        if (mask.count { it } < 4) mask.fill(true)
        if (mask.count { it } % 2 != 0) {
            // Drop the cell closest to the center to restore an even tile count.
            val cr = (rows - 1) / 2.0
            val cc = (cols - 1) / 2.0
            val idx = mask.indices.filter { mask[it] }
                .minBy { abs(it / cols - cr) + abs(it % cols - cc) }
            mask[idx] = false
        }
        return mask
    }

}

private fun includes(shape: LayoutShape, r: Int, c: Int, rows: Int, cols: Int): Boolean {
    val cr = (rows - 1) / 2.0
    val cc = (cols - 1) / 2.0
    val dr = abs(r - cr)
    val dc = abs(c - cc)
    return when (shape) {
        LayoutShape.RECTANGLE -> true
        LayoutShape.DIAMOND -> dr / (rows / 2.0) + dc / (cols / 2.0) <= 1.15
        LayoutShape.FRAME -> {
            val inset = if (rows >= 8 && cols >= 6) 2 else 1
            !(r in inset until rows - inset && c in inset until cols - inset) ||
                (r == rows / 2 || r == (rows - 1) / 2)
        }
        LayoutShape.CROSS -> dr <= rows / 4.0 + 0.5 || dc <= cols / 4.0 + 0.5
        LayoutShape.HOURGLASS -> dc <= (dr / cr.coerceAtLeast(1.0)) * cc + 1.0
        LayoutShape.CHECKER_GAPS -> !(r % 3 == 1 && c % 3 == 1)
        LayoutShape.CUT_CORNERS -> !((r == 0 || r == rows - 1) && (c == 0 || c == cols - 1)) &&
            !((r == 0 || r == rows - 1) && (c == 1 || c == cols - 2) && cols > 5) &&
            !((r == 1 || r == rows - 2) && (c == 0 || c == cols - 1) && rows > 5)
        LayoutShape.TWIN_TOWERS -> cols < 5 || c != cols / 2 && !(cols % 2 == 0 && c == cols / 2 - 1 && cols >= 8)
        LayoutShape.STRIPES -> r % 4 != 3 || r == rows - 1
        LayoutShape.HEART -> {
            val x = (c - cc) / (cols / 2.0) * 1.25
            val y = (cr - r) / (rows / 2.0) * 1.25
            val a = x * x + y * y - 1
            a * a * a - x * x * y * y * y <= 0.05
        }
    }
}
