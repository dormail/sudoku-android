package com.dormail.sudoku.game

import com.dormail.sudoku.engine.Difficulty
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneOffset

class StatsSummaryTest {
    private val hour = 3_600_000L

    private fun game(start: Long, d: Difficulty, won: Boolean, seconds: Long, mistakes: Int = 0) = GameRecord(
        startedAt = start,
        difficulty = d,
        result = if (won) GameResult.WON else GameResult.ABANDONED,
        endedAt = start + seconds * 1000,
        seconds = seconds,
        mistakes = mistakes,
        moved = true,
    )

    @Test
    fun summarizesWinsTimesStreaksAndHours() {
        val records = listOf(
            game(8 * hour, Difficulty.EASY, won = true, seconds = 300, mistakes = 2),
            game(9 * hour, Difficulty.EASY, won = true, seconds = 500),
            game(10 * hour, Difficulty.HARD, won = false, seconds = 100),
            game(22 * hour, Difficulty.HARD, won = true, seconds = 1800),
            game(23 * hour, Difficulty.HARD, won = true, seconds = 2000),
            GameRecord(startedAt = 30 * hour, difficulty = Difficulty.EXPERT), // in progress: ignored
        )
        val s = StatsSummary.of(records, ZoneOffset.UTC)

        assertEquals(5, s.played)
        assertEquals(4, s.won)
        assertEquals(2, s.currentStreak)
        assertEquals(2, s.bestStreak)
        assertEquals(4700L, s.totalSeconds)

        val easy = s.perDifficulty.first { it.difficulty == Difficulty.EASY }
        assertEquals(400L, easy.avgSeconds)
        assertEquals(300L, easy.bestSeconds)
        assertEquals(1.0, easy.avgMistakes!!, 1e-9)
        val hard = s.perDifficulty.first { it.difficulty == Difficulty.HARD }
        assertEquals(2.0 / 3, hard.winRate!!, 1e-9)
        assertEquals(listOf(1800L, 2000L), hard.times)
        assertEquals(0, s.perDifficulty.first { it.difficulty == Difficulty.EXPERT }.played)

        assertEquals(1, s.startHours[8])
        assertEquals(1, s.startHours[10])
        assertEquals(1, s.finishHours[22]) // 22:00 + 30 min
        assertEquals(1, s.finishHours[23])
        assertEquals(0, s.finishHours[10]) // given up, not solved
    }
}
