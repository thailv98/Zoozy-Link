package com.zoozy.link.game.engine.matching

import com.zoozy.link.game.engine.model.Board
import com.zoozy.link.game.engine.model.Gravity

/** Applies tile sliding after removals for levels that use gravity. */
object GravityRules {

    fun apply(board: Board, gravity: Gravity): Board {
        if (gravity == Gravity.NONE) return board
        val cells = board.toArray()
        val rows = board.rows
        val cols = board.cols
        when (gravity) {
            Gravity.DOWN, Gravity.UP -> for (c in 0 until cols) {
                val column = (0 until rows).map { cells[it * cols + c] }.filter { it != Board.EMPTY }
                val padding = List(rows - column.size) { Board.EMPTY }
                val result = if (gravity == Gravity.DOWN) padding + column else column + padding
                for (r in 0 until rows) cells[r * cols + c] = result[r]
            }
            Gravity.LEFT, Gravity.RIGHT -> for (r in 0 until rows) {
                val row = (0 until cols).map { cells[r * cols + it] }.filter { it != Board.EMPTY }
                val padding = List(cols - row.size) { Board.EMPTY }
                val result = if (gravity == Gravity.RIGHT) padding + row else row + padding
                for (c in 0 until cols) cells[r * cols + c] = result[c]
            }
            Gravity.NONE -> Unit
        }
        return Board(rows, cols, cells)
    }
}
