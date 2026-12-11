package com.dormail.sudoku.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import com.dormail.sudoku.engine.Difficulty
import com.dormail.sudoku.game.GameRecord
import com.dormail.sudoku.game.GameResult
import com.dormail.sudoku.game.StatsStore
import com.dormail.sudoku.ui.theme.SudokuTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w400dp-h860dp-xhdpi")
class StatsUiTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    /** A plausible few weeks of games. */
    private fun sampleRecords(): List<GameRecord> {
        val random = Random(3)
        val base = LocalDate.of(2026, 11, 1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        return (0 until 60).map { i ->
            val d = Difficulty.entries[random.nextInt(5)]
            val start = base + i * 86_400_000L / 2 + (7 + random.nextInt(16)) * 3_600_000L
            val won = random.nextDouble() < 0.9 - d.ordinal * 0.12
            val seconds = (300 + d.ordinal * 600 + random.nextInt(600)).toLong()
            GameRecord(
                startedAt = start, difficulty = d,
                result = if (won) GameResult.WON else GameResult.ABANDONED,
                endedAt = start + seconds * 1000, seconds = seconds,
                mistakes = random.nextInt(4), hints = random.nextInt(2), moved = true,
            )
        }
    }

    private fun screenshot(name: String) {
        compose.waitForIdle()
        val view = compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val dir = File("build/screenshots").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun statsScreenShowsChartsAndTable() {
        compose.setContent { SudokuTheme { StatsScreen(records = sampleRecords(), onBack = {}) } }
        compose.onNodeWithText("Win rate by difficulty").assertExists()
        screenshot("13-stats-top")
        compose.onNodeWithText("Time of day").performScrollTo()
        screenshot("14-stats-bottom")
    }

    @Test
    fun emptyStatsSaySo() {
        compose.setContent { SudokuTheme { StatsScreen(records = emptyList(), onBack = {}) } }
        compose.onNodeWithText("No finished games yet", substring = true).assertExists()
    }

    @Test
    fun storeKeepsHistoryAndGivesUpStaleGames() {
        val file = File(compose.activity.filesDir, "stats-test.json").apply { delete() }
        val store = StatsStore(file)
        val won = sampleRecords().first().copy(result = GameResult.WON)
        store.upsert(won)
        store.upsert(GameRecord(startedAt = 1, difficulty = Difficulty.HARD, moved = true, seconds = 50))
        store.upsert(GameRecord(startedAt = 2, difficulty = Difficulty.EASY)) // never touched

        val reloaded = StatsStore(file).records.value
        assertEquals(listOf(won.startedAt, 1L), reloaded.map { it.startedAt })
        assertEquals(won, reloaded[0])
        assertEquals(GameResult.ABANDONED, reloaded[1].result)
    }
}
