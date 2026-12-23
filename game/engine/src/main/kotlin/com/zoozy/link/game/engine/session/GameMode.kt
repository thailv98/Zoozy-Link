package com.zoozy.link.game.engine.session

import kotlinx.serialization.Serializable

@Serializable
enum class GameMode {
    CLASSIC, TIMED, RELAX, DAILY;

    /** Whether the board has a countdown. */
    val isTimed: Boolean get() = this != RELAX

    /** Undo is offered where it cannot be used to exploit the clock or leaderboards. */
    val allowsUndo: Boolean get() = this == RELAX || this == CLASSIC

    /** Relax mode gives unlimited free shuffles; other modes spend inventory. */
    val freeShuffles: Boolean get() = this == RELAX

    /** Maximum undo steps per board. */
    val undoLimit: Int get() = when (this) { RELAX -> Int.MAX_VALUE; CLASSIC -> 3; else -> 0 }
}

@Serializable
enum class GameStatus { PLAYING, PAUSED, WON, LOST }
