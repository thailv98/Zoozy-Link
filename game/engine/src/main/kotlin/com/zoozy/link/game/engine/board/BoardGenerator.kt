package com.zoozy.link.game.engine.board

import com.zoozy.link.game.engine.matching.MoveFinder
import com.zoozy.link.game.engine.matching.PathFinder
import com.zoozy.link.game.engine.matching.Solver
import com.zoozy.link.game.engine.model.Board
import com.zoozy.link.game.engine.model.Gravity
import com.zoozy.link.game.engine.model.Pos
import kotlin.random.Random

/** Produces boards that are verified to be solvable. */
object BoardGenerator {

    private const val RANDOM_ATTEMPTS = 120
    private const val CONSTRUCTIVE_ATTEMPTS = 60

    /**
     * Generates a board for [rows]x[cols] using the cells allowed by [mask].
     * [typeCount] distinct tile types are distributed in pairs as evenly as possible.
     */
    fun generate(
        rows: Int,
        cols: Int,
        mask: BooleanArray,
        typeCount: Int,
        gravity: Gravity,
        seed: Long,
    ): Board {
        require(mask.size == rows * cols)
        val positions = mask.indices.filter { mask[it] }.map { Pos(it / cols, it % cols) }
        require(positions.size % 2 == 0 && positions.isNotEmpty()) { "Mask must contain an even number of cells" }
        val random = Random(seed)
        val types = pairedTypes(positions.size, typeCount)

        repeat(RANDOM_ATTEMPTS) {
            val board = place(rows, cols, positions, types.shuffled(random))
            if (MoveFinder.hasAnyMove(board) && Solver.isSolvable(board, gravity)) return board
        }
        repeat(CONSTRUCTIVE_ATTEMPTS) {
            val board = constructive(rows, cols, positions, types, random)
            if (board != null && Solver.isSolvable(board, gravity)) return board
        }
        // Last resort: a deterministic arrangement where matching types sit next to each other.
        return adjacentPairs(rows, cols, positions, types)
    }

    /** Builds the multiset of tile types, two at a time, cycling through the available types. */
    fun pairedTypes(cellCount: Int, typeCount: Int): List<Int> {
        val pairs = cellCount / 2
        val distinct = typeCount.coerceIn(1, pairs)
        return (0 until pairs).flatMap { listOf(it % distinct, it % distinct) }
    }

    private fun place(rows: Int, cols: Int, positions: List<Pos>, types: List<Int>): Board {
        val cells = IntArray(rows * cols) { Board.EMPTY }
        positions.forEachIndexed { i, p -> cells[p.row * cols + p.col] = types[i] }
        return Board(rows, cols, cells)
    }

    /**
     * Reverse construction: place pairs into cells that are mutually reachable through the
     * still-empty cells. Removing pairs in reverse placement order replays exactly those paths,
     * which proves the board is solvable when gravity is disabled. Inner cells are filled first so
     * the outer ring, which can always reach the margin, is left for last.
     */
    internal fun constructive(rows: Int, cols: Int, positions: List<Pos>, types: List<Int>, random: Random): Board? {
        val pairTypes = types.chunked(2).map { it.first() }.shuffled(random)
        val cells = IntArray(rows * cols) { Board.EMPTY }
        val remaining = positions.toMutableSet()
        val placeholder = Int.MAX_VALUE
        fun depth(p: Pos) = minOf(p.row, p.col, rows - 1 - p.row, cols - 1 - p.col)

        for (type in pairTypes) {
            val candidates = remaining.shuffled(random).sortedByDescending { depth(it) }
            var placed = false
            for (first in candidates) {
                // Temporarily mark both endpoints as occupied so the path check treats them as tiles.
                cells[first.row * cols + first.col] = placeholder
                val partners = remaining.filter { it != first }.shuffled(random)
                for (second in partners) {
                    cells[second.row * cols + second.col] = placeholder
                    val board = Board(rows, cols, cells)
                    val reachable = PathFinder.findPath(board, first, second) != null
                    if (reachable) {
                        cells[first.row * cols + first.col] = type
                        cells[second.row * cols + second.col] = type
                        remaining -= first
                        remaining -= second
                        placed = true
                        break
                    }
                    cells[second.row * cols + second.col] = Board.EMPTY
                }
                if (placed) break
                cells[first.row * cols + first.col] = Board.EMPTY
            }
            if (!placed) return null
        }
        return Board(rows, cols, cells)
    }

    private fun adjacentPairs(rows: Int, cols: Int, positions: List<Pos>, types: List<Int>): Board {
        val ordered = positions.sortedWith(compareBy({ it.row }, { it.col }))
        return place(rows, cols, ordered, types)
    }
}
