package com.dormail.sudoku.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.dormail.sudoku.game.GameViewModel
import com.dormail.sudoku.game.NoteColor
import com.dormail.sudoku.ui.theme.SudokuTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Runs the real game screen on the JVM (Robolectric, no emulator or phone needed), taps through
 * it and saves screenshots to app/build/screenshots/ to look at.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w400dp-h860dp-xhdpi")
class GameUiTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private lateinit var vm: GameViewModel
    private val state get() = vm.state.value

    private fun launch() {
        vm = GameViewModel(compose.activity.application)
        compose.setContent { SudokuTheme { GameScreen(vm) } }
        compose.waitUntil(timeoutMillis = 30_000) { !state.isGenerating }
        compose.waitForIdle()
    }

    private fun emptyCells() = state.cells.indices.filter { state.cells[it].value == 0 }

    private fun wrongDigit(i: Int) = state.solution[i] % 9 + 1

    private fun screenshot(name: String) {
        compose.waitForIdle()
        val view = compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val dir = File("build/screenshots").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** Notes in both pencils, a wrong number, and a given number selected to show highlighting. */
    private fun playSomeMoves() {
        val (notesCell, wrongCell) = emptyCells()
        vm.select(notesCell)
        compose.onNodeWithContentDescription("Notes").performClick()
        listOf(1, 2, 3, 7).forEach(vm::input)
        compose.onNodeWithContentDescription("Pencil 1").performClick()
        listOf(2, 9).forEach(vm::input) // recolors 2, writes 9 in the second pencil
        compose.waitForIdle()
        assertEquals(
            mapOf(1 to NoteColor.FIRST, 2 to NoteColor.SECOND, 3 to NoteColor.FIRST, 7 to NoteColor.FIRST, 9 to NoteColor.SECOND),
            state.cells[notesCell].notes,
        )

        compose.onNodeWithContentDescription("Notes on").performClick()
        vm.select(wrongCell)
        vm.input(wrongDigit(wrongCell))
        compose.waitForIdle()

        // Select a given 2, so the orange 2 note shows as highlighted.
        vm.select(state.cells.indices.first { state.cells[it].given && state.cells[it].value == 2 })
    }

    @Test
    fun notesInTwoPencilColors() {
        launch()
        playSomeMoves()
        assertEquals(1, state.mistakes)
        compose.onNodeWithText("Mistakes: 1").assertExists()
        screenshot("1-game-light")
    }

    @Test
    @Config(qualifiers = "+night")
    fun notesInTwoPencilColorsDark() {
        launch()
        playSomeMoves()
        screenshot("2-game-dark")
    }

    @Test
    fun settingsSwitchOffCheckingAndSecondPencil() {
        launch()
        compose.onNodeWithContentDescription("Settings").performClick()
        screenshot("3-settings")

        compose.onNodeWithText("Show mistakes").performScrollTo().performClick()
        compose.onNodeWithText("Second pencil color").performScrollTo().performClick()
        compose.onNodeWithText("Same numbers").performScrollTo().performClick()
        compose.waitForIdle()
        assertFalse(vm.settings.value.checkMistakes)
        assertFalse(vm.settings.value.secondPencil)
        screenshot("4-settings-changed")

        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithContentDescription("Pencil 1").assertDoesNotExist()
        compose.onNodeWithText("Mistakes", substring = true).assertDoesNotExist()

        // A correct number stays editable when checking is off.
        val cell = emptyCells().first()
        vm.select(cell)
        vm.input(state.solution[cell])
        vm.input(wrongDigit(cell))
        assertEquals(wrongDigit(cell), state.cells[cell].value)
        screenshot("5-game-no-checking")
    }

    @Test
    fun fullBoardWithoutCheckingSaysNotSolved() {
        launch()
        vm.updateSettings(vm.settings.value.copy(checkMistakes = false))
        val empty = emptyCells()
        empty.forEachIndexed { k, i ->
            vm.select(i)
            vm.input(if (k == empty.lastIndex) wrongDigit(i) else state.solution[i])
        }
        compose.onNodeWithText("Not solved yet").assertExists()
        screenshot("6-full-board-not-solved")
    }
}
