package com.zoozy.link.game.engine.matching

import com.zoozy.link.game.engine.model.Board
import com.zoozy.link.game.engine.model.Path
import com.zoozy.link.game.engine.model.Pos

/**
 * Finds connection paths with at most two turns (three straight segments) that only travel
 * through empty cells or the free margin surrounding the board.
 */
object PathFinder {

    const val MAX_TURNS = 2

    /** Returns the shortest valid path between [a] and [b], or null if they cannot be connected. */
    fun findPath(board: Board, a: Pos, b: Pos): Path? {
        if (a == b) return null
        if (!board.isOccupied(a) || !board.isOccupied(b)) return null

        // Zero turns: straight line.
        if ((a.row == b.row || a.col == b.col) && segmentClear(board, a, b)) {
            return Path(listOf(a, b))
        }

        // One turn: corner at (a.row, b.col) or (b.row, a.col).
        var best: Path? = null
        for (corner in listOf(Pos(a.row, b.col), Pos(b.row, a.col))) {
            if (corner == a || corner == b) continue
            if (board.isFree(corner.row, corner.col) && segmentClear(board, a, corner) && segmentClear(board, corner, b)) {
                best = shorter(best, Path(listOf(a, corner, b)))
            }
        }
        if (best != null) return best

        // Two turns: sweep every row and column including the outer margin.
        if (a.col != b.col) for (r in -1..board.rows) {
            if (r == a.row || r == b.row) continue
            val c1 = Pos(r, a.col)
            val c2 = Pos(r, b.col)
            if (board.isFree(c1.row, c1.col) && board.isFree(c2.row, c2.col) &&
                segmentClear(board, a, c1) && segmentClear(board, c1, c2) && segmentClear(board, c2, b)
            ) {
                best = shorter(best, Path(listOf(a, c1, c2, b)))
            }
        }
        if (a.row != b.row) for (c in -1..board.cols) {
            if (c == a.col || c == b.col) continue
            val c1 = Pos(a.row, c)
            val c2 = Pos(b.row, c)
            if (board.isFree(c1.row, c1.col) && board.isFree(c2.row, c2.col) &&
                segmentClear(board, a, c1) && segmentClear(board, c1, c2) && segmentClear(board, c2, b)
            ) {
                best = shorter(best, Path(listOf(a, c1, c2, b)))
            }
        }
        return best
    }

    /** True when the two tiles hold the same type and can be connected. */
    fun canMatch(board: Board, a: Pos, b: Pos): Boolean =
        a != b && board.isOccupied(a) && board.isOccupied(b) && board[a] == board[b] && findPath(board, a, b) != null

    /** Checks that every cell strictly between [from] and [to] (aligned) is free. */
    internal fun segmentClear(board: Board, from: Pos, to: Pos): Boolean {
        require(from.row == to.row || from.col == to.col) { "Segment must be axis aligned" }
        val dr = Integer.signum(to.row - from.row)
        val dc = Integer.signum(to.col - from.col)
        var r = from.row + dr
        var c = from.col + dc
        while (r != to.row || c != to.col) {
            if (!board.isFree(r, c)) return false
            r += dr
            c += dc
        }
        return true
    }

    private fun shorter(current: Path?, candidate: Path): Path =
        if (current == null || candidate.length < current.length ||
            (candidate.length == current.length && candidate.turns < current.turns)
        ) candidate else current
}
