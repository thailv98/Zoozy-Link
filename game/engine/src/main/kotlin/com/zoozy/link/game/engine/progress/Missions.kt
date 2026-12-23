package com.zoozy.link.game.engine.progress

import com.zoozy.link.game.engine.economy.Reward
import com.zoozy.link.game.engine.session.GameMode
import java.time.LocalDate
import kotlin.random.Random

enum class MissionType(val title: (Int) -> String) {
    MATCH_PAIRS({ "Match $it pairs" }),
    COMPLETE_LEVELS({ "Complete $it classic levels" }),
    EARN_STARS({ "Earn $it stars" }),
    REACH_COMBO({ "Reach a x$it combo" }),
    PLAY_TIMED({ "Play $it Timed Challenges" }),
    TIMED_SCORE({ "Score $it in Timed Challenge" }),
    PLAY_RELAX({ "Finish $it Relax boards" }),
    WIN_DAILY({ "Win the Daily Challenge" }),
    PERFECT_LEVEL({ "Clear $it levels without hints" }),
}

data class MissionDefinition(val id: String, val type: MissionType, val target: Int, val reward: Reward) {
    val title: String get() = type.title(target)
}

/** Generates three daily missions per date, identical for everyone on that day. */
object DailyMissions {
    private data class Template(val type: MissionType, val targets: List<Int>, val coins: Int)

    private val templates = listOf(
        Template(MissionType.MATCH_PAIRS, listOf(40, 60, 80), 60),
        Template(MissionType.COMPLETE_LEVELS, listOf(2, 3, 5), 80),
        Template(MissionType.EARN_STARS, listOf(4, 6, 9), 70),
        Template(MissionType.REACH_COMBO, listOf(4, 5, 6), 60),
        Template(MissionType.PLAY_TIMED, listOf(1, 2), 70),
        Template(MissionType.TIMED_SCORE, listOf(800, 1500, 2500), 90),
        Template(MissionType.PLAY_RELAX, listOf(1, 2), 50),
        Template(MissionType.WIN_DAILY, listOf(1), 100),
        Template(MissionType.PERFECT_LEVEL, listOf(1, 2, 3), 80),
    )

    fun forDate(date: LocalDate): List<MissionDefinition> {
        val random = Random(date.toEpochDay() * 1_103_515_245L + 12_345L)
        return templates.shuffled(random).take(3).mapIndexed { i, t ->
            val tier = random.nextInt(t.targets.size)
            val target = t.targets[tier]
            val coins = t.coins + tier * 30
            val bonus = if (i == 2) Reward(hints = 1) else Reward()
            MissionDefinition("${date}_${t.type.name}", t.type, target, Reward(coins = coins) + bonus)
        }
    }

    /** Progress delta a finished game contributes to a mission. */
    fun progressFor(type: MissionType, result: GameResult): Int = when (type) {
        MissionType.MATCH_PAIRS -> result.pairsMatched
        MissionType.COMPLETE_LEVELS -> if (result.mode == GameMode.CLASSIC && result.won) 1 else 0
        MissionType.EARN_STARS -> if (result.mode == GameMode.CLASSIC && result.won) result.stars else 0
        MissionType.REACH_COMBO -> -result.maxCombo // negative = "set to max of" semantic
        MissionType.PLAY_TIMED -> if (result.mode == GameMode.TIMED) 1 else 0
        MissionType.TIMED_SCORE -> if (result.mode == GameMode.TIMED) -result.score else 0
        MissionType.PLAY_RELAX -> if (result.mode == GameMode.RELAX && result.won) 1 else 0
        MissionType.WIN_DAILY -> if (result.mode == GameMode.DAILY && result.won) 1 else 0
        MissionType.PERFECT_LEVEL -> if (result.mode == GameMode.CLASSIC && result.won && result.hintsUsed == 0) 1 else 0
    }

    /** Applies a delta: positive deltas accumulate, negative deltas represent a "best value" to compare. */
    fun applyProgress(current: Int, delta: Int, target: Int): Int {
        val updated = if (delta < 0) maxOf(current, -delta) else current + delta
        return updated.coerceAtMost(target)
    }
}
