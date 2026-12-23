package com.zoozy.link.game.engine.model

import kotlinx.serialization.Serializable

/** A grid coordinate. Coordinates outside the board (-1 or size) represent the free margin. */
@Serializable
data class Pos(val row: Int, val col: Int)

/** Direction in which remaining tiles slide after a pair is removed. */
@Serializable
enum class Gravity { NONE, DOWN, UP, LEFT, RIGHT }

/**
 * Immutable puzzle board. Each cell holds a tile type (>= 0) or [EMPTY].
 * The area around the board is always free, so paths may route through the margin.
 */
class Board(val rows: Int, val cols: Int, cells: IntArray) {
    private val data: IntArray = cells.copyOf()

    init {
        require(rows > 0 && cols > 0) { "Board must have positive dimensions" }
        require(cells.size == rows * cols) { "Cell array does not match board size" }
    }

    operator fun get(row: Int, col: Int): Int =
        if (row in 0 until rows && col in 0 until cols) data[row * cols + col] else EMPTY

    operator fun get(pos: Pos): Int = get(pos.row, pos.col)

    fun isInside(pos: Pos): Boolean = pos.row in 0 until rows && pos.col in 0 until cols

    /** True if the position is free (empty cell or outside margin). */
    fun isFree(row: Int, col: Int): Boolean = get(row, col) == EMPTY

    fun isOccupied(pos: Pos): Boolean = isInside(pos) && get(pos) != EMPTY

    val tileCount: Int get() = data.count { it != EMPTY }

    val isCleared: Boolean get() = data.all { it == EMPTY }

    fun occupiedPositions(): List<Pos> = buildList {
        for (r in 0 until rows) for (c in 0 until cols) if (data[r * cols + c] != EMPTY) add(Pos(r, c))
    }

    fun toArray(): IntArray = data.copyOf()

    fun with(changes: Map<Pos, Int>): Board {
        val copy = data.copyOf()
        changes.forEach { (p, v) -> copy[p.row * cols + p.col] = v }
        return Board(rows, cols, copy)
    }

    fun remove(a: Pos, b: Pos): Board = with(mapOf(a to EMPTY, b to EMPTY))

    override fun equals(other: Any?): Boolean =
        other is Board && other.rows == rows && other.cols == cols && other.data.contentEquals(data)

    override fun hashCode(): Int = 31 * (31 * rows + cols) + data.contentHashCode()

    override fun toString(): String = buildString {
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val v = get(r, c)
                append(if (v == EMPTY) " ." else v.toString().padStart(2))
                append(' ')
            }
            if (r < rows - 1) append('\n')
        }
    }

    companion object {
        const val EMPTY = -1

        /** Parses a whitespace separated grid where '.' is empty. Handy for tests and fixtures. */
        fun parse(text: String): Board {
            val lines = text.trim().lines().map { it.trim() }.filter { it.isNotEmpty() }
            val grid = lines.map { line -> line.split(Regex("\\s+")).map { if (it == ".") EMPTY else it.toInt() } }
            val cols = grid.first().size
            require(grid.all { it.size == cols }) { "Ragged board text" }
            return Board(grid.size, cols, grid.flatten().toIntArray())
        }
    }
}

/** A connection between two tiles described by its corner points, including both endpoints. */
data class Path(val points: List<Pos>) {
    val turns: Int get() = (points.size - 2).coerceAtLeast(0)
    val length: Int
        get() = points.zipWithNext().sumOf { (a, b) -> kotlin.math.abs(a.row - b.row) + kotlin.math.abs(a.col - b.col) }
}

/** A matchable pair that the player could remove right now. */
data class Move(val first: Pos, val second: Pos, val path: Path)
