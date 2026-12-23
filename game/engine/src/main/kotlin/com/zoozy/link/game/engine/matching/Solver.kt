package com.zoozy.link.game.engine.matching

import com.zoozy.link.game.engine.model.Board
import com.zoozy.link.game.engine.model.Gravity
import com.zoozy.link.game.engine.model.Move
import kotlin.random.Random

/**
 * Verifies that a board can be fully cleared.
 *
 * Removing tiles only frees cells, so without gravity any found move keeps all other paths valid.
 * When a type appears more than twice the pairing choice matters, so several randomized greedy
 * runs are attempted. A successful run is a constructive proof of solvability.
 */
object Solver {

    data class Solution(val moves: List<Move>)

    fun solve(board: Board, gravity: Gravity, attempts: Int = 6, seed: Long = 7L): Solution? {
        if (board.tileCount % 2 != 0) return null
        if (!typeCountsEven(board)) return null
        val random = Random(seed)
        repeat(attempts) { attempt ->
            val result = greedyRun(board, gravity, if (attempt == 0) null else random)
            if (result != null) return Solution(result)
        }
        return null
    }

    fun isSolvable(board: Board, gravity: Gravity, attempts: Int = 6): Boolean = solve(board, gravity, attempts) != null

    fun typeCountsEven(board: Board): Boolean =
        board.occupiedPositions().groupingBy { board[it] }.eachCount().values.all { it % 2 == 0 }

    private fun greedyRun(start: Board, gravity: Gravity, random: Random?): List<Move>? {
        var board = start
        val moves = ArrayList<Move>(board.tileCount / 2)
        while (!board.isCleared) {
            val move = MoveFinder.findMove(board, random) ?: return null
            moves += move
            board = GravityRules.apply(board.remove(move.first, move.second), gravity)
        }
        return moves
    }
}
