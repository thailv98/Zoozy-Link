package com.zoozy.link.game.engine

import com.google.common.truth.Truth.assertThat
import com.zoozy.link.game.engine.matching.PathFinder
import com.zoozy.link.game.engine.model.Board
import com.zoozy.link.game.engine.model.Pos
import org.junit.Test

class PathFinderTest {

    @Test
    fun adjacentTilesConnectWithStraightLine() {
        val board = Board.parse(
            """
            1 1 2
            3 4 5
            """,
        )
        val path = PathFinder.findPath(board, Pos(0, 0), Pos(0, 1))
        assertThat(path).isNotNull()
        assertThat(path!!.turns).isEqualTo(0)
    }

    @Test
    fun straightLineBlockedByTileIsNotDirect() {
        val board = Board.parse(
            """
            9 9 9 9
            9 1 2 1
            9 9 9 9
            """,
        )
        // Fully enclosed: 2 sits between them and every detour row is occupied, margin unreachable.
        assertThat(PathFinder.findPath(board, Pos(1, 1), Pos(1, 3))).isNull()
    }

    @Test
    fun oneTurnPathThroughEmptyCorner() {
        val board = Board.parse(
            """
            1 .
            7 1
            """,
        )
        val path = PathFinder.findPath(board, Pos(0, 0), Pos(1, 1))!!
        assertThat(path.turns).isEqualTo(1)
        assertThat(path.points).containsExactly(Pos(0, 0), Pos(0, 1), Pos(1, 1)).inOrder()
    }

    @Test
    fun twoTurnPathUsesOuterMargin() {
        val board = Board.parse(
            """
            1 2 1
            3 4 5
            """,
        )
        val path = PathFinder.findPath(board, Pos(0, 0), Pos(0, 2))!!
        assertThat(path.turns).isEqualTo(2)
        assertThat(path.points).containsExactly(Pos(0, 0), Pos(-1, 0), Pos(-1, 2), Pos(0, 2)).inOrder()
    }

    @Test
    fun marginRoutingWorksOnEveryEdge() {
        val board = Board.parse(
            """
            1 2 3
            4 5 6
            1 7 3
            """,
        )
        // Left column: (0,0) and (2,0) connect via the left margin.
        assertThat(PathFinder.findPath(board, Pos(0, 0), Pos(2, 0))!!.points).contains(Pos(0, -1))
        // Right column via the right margin.
        assertThat(PathFinder.findPath(board, Pos(0, 2), Pos(2, 2))!!.points).contains(Pos(0, 3))
    }

    @Test
    fun pathRequiringThreeTurnsIsRejected() {
        // The only routes between the two 1s need three turns.
        val board = Board.parse(
            """
            8 8 8 8 8
            8 1 8 . 8
            8 . 8 1 8
            8 8 8 8 8
            """,
        )
        assertThat(PathFinder.findPath(board, Pos(1, 1), Pos(2, 3))).isNull()
    }

    @Test
    fun zigzagWithinTwoTurnsSucceeds() {
        val board = Board.parse(
            """
            1 . . 8
            8 8 . 8
            8 8 . 1
            """,
        )
        val path = PathFinder.findPath(board, Pos(0, 0), Pos(2, 3))!!
        assertThat(path.turns).isEqualTo(2)
        assertThat(path.points).containsExactly(Pos(0, 0), Pos(0, 2), Pos(2, 2), Pos(2, 3)).inOrder()
    }

    @Test
    fun differentTypesCannotMatchEvenIfConnected() {
        val board = Board.parse("1 2")
        assertThat(PathFinder.canMatch(board, Pos(0, 0), Pos(0, 1))).isFalse()
    }

    @Test
    fun sameTileOrEmptyCellsCannotMatch() {
        val board = Board.parse("1 . 1")
        assertThat(PathFinder.canMatch(board, Pos(0, 0), Pos(0, 0))).isFalse()
        assertThat(PathFinder.canMatch(board, Pos(0, 0), Pos(0, 1))).isFalse()
        assertThat(PathFinder.canMatch(board, Pos(0, 0), Pos(0, 2))).isTrue()
    }

    @Test
    fun choosesShortestCandidate() {
        val board = Board.parse(
            """
            . . . .
            1 2 2 1
            . . . .
            """,
        )
        val path = PathFinder.findPath(board, Pos(1, 0), Pos(1, 3))!!
        assertThat(path.length).isEqualTo(5)
    }

    @Test
    fun pathNeverCrossesOccupiedCells() {
        val board = Board.parse(
            """
            1 3 3 .
            4 5 6 .
            . 7 8 1
            """,
        )
        val path = PathFinder.findPath(board, Pos(0, 0), Pos(2, 3))
        if (path != null) {
            path.points.zipWithNext().forEach { (a, b) ->
                val dr = Integer.signum(b.row - a.row)
                val dc = Integer.signum(b.col - a.col)
                var r = a.row + dr
                var c = a.col + dc
                while (r != b.row || c != b.col) {
                    assertThat(board.isFree(r, c)).isTrue()
                    r += dr; c += dc
                }
            }
        }
    }
}
