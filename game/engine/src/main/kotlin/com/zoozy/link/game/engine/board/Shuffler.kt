package com.zoozy.link.game.engine.board

import com.zoozy.link.game.engine.matching.MoveFinder
import com.zoozy.link.game.engine.matching.Solver
import com.zoozy.link.game.engine.model.Board
import com.zoozy.link.game.engine.model.Gravity
import com.zoozy.link.game.engine.model.Pos
import kotlin.random.Random

/** Rearranges the remaining tiles while keeping the board solvable. */
object Shuffler {

    private const val ATTEMPTS = 200

    fun shuffle(board: Board, gravity: Gravity, random: Random): Board {
        val positions = board.occupiedPositions()
        if (positions.size < 2) return board
        val types = positions.map { board[it] }
        var fallback: Board? = null
        repeat(ATTEMPTS) {
            val shuffled = types.shuffled(random)
            val candidate = board.with(positions.zip(shuffled).toMap())
            if (MoveFinder.hasAnyMove(candidate)) {
                if (fallback == null) fallback = candidate
                if (Solver.isSolvable(candidate, gravity, attempts = 3)) return candidate
            }
        }
        if (gravity == Gravity.NONE) {
            repeat(20) {
                BoardGenerator.constructive(board.rows, board.cols, positions, types.sorted(), random)?.let { return it }
            }
        }
        return fallback ?: guaranteeMove(board, positions, types)
    }

    /** Ensures at least one immediately matchable pair by putting two equal tiles side by side. */
    private fun guaranteeMove(board: Board, positions: List<Pos>, types: List<Int>): Board {
        val ordered = positions.sortedWith(compareBy({ it.row }, { it.col }))
        val sortedTypes = types.sorted()
        return board.with(ordered.zip(sortedTypes).toMap())
    }
}
