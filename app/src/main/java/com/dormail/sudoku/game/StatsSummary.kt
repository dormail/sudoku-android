package com.dormail.sudoku.game

import com.dormail.sudoku.engine.Difficulty
import java.time.Instant
import java.time.ZoneId

data class DifficultyStats(
    val difficulty: Difficulty,
    val played: Int,
    val won: Int,
    val avgSeconds: Long?,
    val bestSeconds: Long?,
    val avgMistakes: Double?,
    /** Solve times of won games, oldest first. */
    val times: List<Long>,
) {
    val winRate: Double? get() = if (played == 0) null else won.toDouble() / played
}

/** Everything the statistics screen shows, worked out from the game history. */
data class StatsSummary(
    val played: Int,
    val won: Int,
    val currentStreak: Int,
    val bestStreak: Int,
    val totalSeconds: Long,
    val hintsUsed: Int,
    val perDifficulty: List<DifficultyStats>,
    /** Games started / won in each hour of the day, 0..23, in the phone's time zone. */
    val startHours: IntArray,
    val finishHours: IntArray,
) {
    val winRate: Double? get() = if (played == 0) null else won.toDouble() / played

    companion object {
        fun of(records: List<GameRecord>, zone: ZoneId = ZoneId.systemDefault()): StatsSummary {
            val done = records.filter { it.result != GameResult.IN_PROGRESS }.sortedBy { it.startedAt }
            val wins = done.filter { it.result == GameResult.WON }

            var current = 0
            var best = 0
            for (r in done) {
                current = if (r.result == GameResult.WON) current + 1 else 0
                best = maxOf(best, current)
            }

            fun hour(ms: Long) = Instant.ofEpochMilli(ms).atZone(zone).hour
            val startHours = IntArray(24)
            done.forEach { startHours[hour(it.startedAt)]++ }
            val finishHours = IntArray(24)
            wins.forEach { r -> r.endedAt?.let { finishHours[hour(it)]++ } }

            val per = Difficulty.entries.map { d ->
                val all = done.filter { it.difficulty == d }
                val won = all.filter { it.result == GameResult.WON }
                DifficultyStats(
                    difficulty = d,
                    played = all.size,
                    won = won.size,
                    avgSeconds = if (won.isEmpty()) null else won.sumOf { it.seconds } / won.size,
                    bestSeconds = won.minOfOrNull { it.seconds },
                    avgMistakes = if (won.isEmpty()) null else won.sumOf { it.mistakes }.toDouble() / won.size,
                    times = won.map { it.seconds },
                )
            }

            return StatsSummary(
                played = done.size,
                won = wins.size,
                currentStreak = current,
                bestStreak = best,
                totalSeconds = done.sumOf { it.seconds },
                hintsUsed = done.sumOf { it.hints },
                perDifficulty = per,
                startHours = startHours,
                finishHours = finishHours,
            )
        }
    }
}
