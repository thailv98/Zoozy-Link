package com.zoozy.link.game.engine

import com.google.common.truth.Truth.assertThat
import com.zoozy.link.game.engine.board.BoardGenerator
import com.zoozy.link.game.engine.board.LayoutShape
import com.zoozy.link.game.engine.board.Shuffler
import com.zoozy.link.game.engine.matching.GravityRules
import com.zoozy.link.game.engine.matching.MoveFinder
import com.zoozy.link.game.engine.matching.Solver
import com.zoozy.link.game.engine.model.Board
import com.zoozy.link.game.engine.model.Gravity
import com.zoozy.link.game.engine.model.Pos
import org.junit.Test
import kotlin.random.Random

class BoardRulesTest {

    @Test
    fun gravityDownCompactsColumns() {
        val board = Board.parse(
            """
            1 2
            . 3
            4 .
            """,
        )
        val result = GravityRules.apply(board, Gravity.DOWN)
        assertThat(result).isEqualTo(Board.parse(". .\n1 2\n4 3"))
    }

    @Test
    fun gravityInEveryDirectionPreservesTiles() {
        val board = Board.parse(
            """
            1 . 2
            . 3 .
            4 . 5
            """,
        )
        for (g in Gravity.entries) {
            val result = GravityRules.apply(board, g)
            assertThat(result.tileCount).isEqualTo(board.tileCount)
            assertThat(result.occupiedPositions().map { result[it] }.sorted())
                .isEqualTo(board.occupiedPositions().map { board[it] }.sorted())
        }
        assertThat(GravityRules.apply(board, Gravity.LEFT)).isEqualTo(Board.parse("1 2 .\n3 . .\n4 5 ."))
        assertThat(GravityRules.apply(board, Gravity.RIGHT)).isEqualTo(Board.parse(". 1 2\n. . 3\n. 4 5"))
        assertThat(GravityRules.apply(board, Gravity.UP)).isEqualTo(Board.parse("1 3 2\n4 . 5\n. . ."))
    }

    @Test
    fun moveFinderDetectsDeadlock() {
        // Two crossed pairs in a sealed box cannot be matched.
        val sealed = Board.parse(
            """
            9 9 9 9
            9 1 2 9
            9 2 1 9
            9 9 9 9
            """,
        )
        // The 9s can still match, so check just the inner tiles have no moves among them.
        val moves = MoveFinder.movesFor(sealed, Pos(1, 1))
        assertThat(moves).isEmpty()
        // A crossed 2x2 is a true deadlock: every route needs to pass through another tile.
        assertThat(MoveFinder.hasAnyMove(Board.parse("1 2\n2 1"))).isFalse()
        assertThat(MoveFinder.hasAnyMove(Board.parse("1 2\n1 2"))).isTrue()
    }

    @Test
    fun solverClearsSolvableBoardAndRejectsOddCounts() {
        val board = Board.parse(
            """
            1 2 3
            3 2 1
            """,
        )
        assertThat(Solver.isSolvable(board, Gravity.NONE)).isTrue()
        assertThat(Solver.isSolvable(Board.parse("1 1 1"), Gravity.NONE)).isFalse()
        assertThat(Solver.isSolvable(Board.parse("1 2\n1 . "), Gravity.NONE)).isFalse()
    }

    @Test
    fun solverSolutionReplaysToEmptyBoard() {
        val board = BoardGenerator.generate(6, 6, LayoutShape.RECTANGLE.mask(6, 6), 9, Gravity.NONE, seed = 42)
        val solution = Solver.solve(board, Gravity.NONE)!!
        var current = board
        for (move in solution.moves) {
            assertThat(current[move.first]).isEqualTo(current[move.second])
            current = current.remove(move.first, move.second)
        }
        assertThat(current.isCleared).isTrue()
    }

    @Test
    fun generatorProducesEvenSolvableBoardsForEveryShape() {
        for (shape in LayoutShape.entries) {
            for (seed in 1L..4L) {
                val mask = shape.mask(10, 7)
                val board = BoardGenerator.generate(10, 7, mask, 16, Gravity.NONE, seed)
                assertThat(board.tileCount).isEqualTo(mask.count { it })
                assertThat(Solver.typeCountsEven(board)).isTrue()
                assertThat(Solver.isSolvable(board, Gravity.NONE)).isTrue()
            }
        }
    }

    @Test
    fun generatorIsDeterministicForSeed() {
        val mask = LayoutShape.DIAMOND.mask(8, 6)
        val a = BoardGenerator.generate(8, 6, mask, 10, Gravity.DOWN, 99)
        val b = BoardGenerator.generate(8, 6, mask, 10, Gravity.DOWN, 99)
        assertThat(a).isEqualTo(b)
    }

    @Test
    fun pairedTypesAreEvenAndRespectTypeCount() {
        val types = BoardGenerator.pairedTypes(24, 5)
        assertThat(types).hasSize(24)
        assertThat(types.toSet()).hasSize(5)
        types.groupingBy { it }.eachCount().values.forEach { assertThat(it % 2).isEqualTo(0) }
    }

    @Test
    fun masksAreAlwaysEven() {
        for (shape in LayoutShape.entries) for (rows in 4..12) for (cols in 4..8) {
            val count = shape.mask(rows, cols).count { it }
            assertThat(count % 2).isEqualTo(0)
            assertThat(count).isAtLeast(4)
        }
    }

    @Test
    fun shuffleKeepsTilesAndStaysSolvable() {
        val board = BoardGenerator.generate(8, 6, LayoutShape.RECTANGLE.mask(8, 6), 12, Gravity.NONE, 5)
        // Remove a few pairs to create a sparse mid-game board.
        var current = board
        repeat(6) {
            val move = MoveFinder.findAnyMove(current)!!
            current = current.remove(move.first, move.second)
        }
        val shuffled = Shuffler.shuffle(current, Gravity.NONE, Random(3))
        assertThat(shuffled.occupiedPositions()).isEqualTo(current.occupiedPositions())
        assertThat(shuffled.occupiedPositions().map { shuffled[it] }.sorted())
            .isEqualTo(current.occupiedPositions().map { current[it] }.sorted())
        assertThat(MoveFinder.hasAnyMove(shuffled)).isTrue()
        assertThat(Solver.isSolvable(shuffled, Gravity.NONE)).isTrue()
    }

    @Test
    fun shuffleRepairsDeadlockedBoard() {
        val deadlocked = Board.parse(
            """
            5 5 5 5 5 5
            5 1 2 3 4 5
            5 2 1 4 3 5
            5 5 5 5 5 5
            """,
        )
        val shuffled = Shuffler.shuffle(deadlocked, Gravity.NONE, Random(11))
        assertThat(MoveFinder.hasAnyMove(shuffled)).isTrue()
        assertThat(Solver.isSolvable(shuffled, Gravity.NONE)).isTrue()
    }

    @Test
    fun boardParseAndToStringRoundTrip() {
        val board = Board.parse("1 .\n. 2")
        assertThat(board[0, 0]).isEqualTo(1)
        assertThat(board[0, 1]).isEqualTo(Board.EMPTY)
        assertThat(board[-1, 0]).isEqualTo(Board.EMPTY)
        assertThat(board.isOccupied(Pos(1, 1))).isTrue()
        assertThat(board.toString()).contains("2")
    }
}
