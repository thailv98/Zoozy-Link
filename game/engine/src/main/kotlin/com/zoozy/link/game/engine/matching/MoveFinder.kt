package com.zoozy.link.game.engine.matching

import com.zoozy.link.game.engine.model.Board
import com.zoozy.link.game.engine.model.Move
import com.zoozy.link.game.engine.model.Pos
import kotlin.random.Random

/** Locates available moves on a board. Used for hints, deadlock detection and solving. */
object MoveFinder {

    /** Returns the first available move scanning in reading order, or null when deadlocked. */
    fun findAnyMove(board: Board): Move? = findMove(board, null)

    /** Returns an available move, choosing randomly among tile groups when [random] is provided. */
    fun findMove(board: Board, random: Random?): Move? {
        val groups = board.occupiedPositions().groupBy { board[it] }.values.toMutableList()
        if (random != null) groups.shuffle(random)
        for (group in groups) {
            val ordered = if (random != null) group.shuffled(random) else group
            for (i in ordered.indices) {
                for (j in i + 1 until ordered.size) {
                    val path = PathFinder.findPath(board, ordered[i], ordered[j])
                    if (path != null) return Move(ordered[i], ordered[j], path)
                }
            }
        }
        return null
    }

    fun hasAnyMove(board: Board): Boolean = findAnyMove(board) != null

    /** Counts every distinct matchable pair. Useful for difficulty tuning. */
    fun countMoves(board: Board): Int {
        var count = 0
        val groups = board.occupiedPositions().groupBy { board[it] }.values
        for (group in groups) for (i in group.indices) for (j in i + 1 until group.size) {
            if (PathFinder.findPath(board, group[i], group[j]) != null) count++
        }
        return count
    }

    /** Finds a move involving a specific tile, used to suggest partners for a selected tile. */
    fun movesFor(board: Board, pos: Pos): List<Move> {
        if (!board.isOccupied(pos)) return emptyList()
        val type = board[pos]
        return board.occupiedPositions()
            .filter { it != pos && board[it] == type }
            .mapNotNull { other -> PathFinder.findPath(board, pos, other)?.let { Move(pos, other, it) } }
    }
}
