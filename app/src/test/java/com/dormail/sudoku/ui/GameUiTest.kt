package com.dormail.sudoku.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import com.dormail.sudoku.game.GameViewModel
import com.dormail.sudoku.game.NoteColor
import com.dormail.sudoku.ui.theme.SudokuTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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

        // Select a given 2 if there is one, so the orange 2 note shows as highlighted.
        val givens = state.cells.indices.filter { state.cells[it].given }
        vm.select(givens.firstOrNull { state.cells[it].value == 2 } ?: givens.first())
    }

    /**
     * Plays a few moves at the current window size and checks that the board, the action
     * buttons and all number keys are fully on screen, don't overlap the board and are big
     * enough to tap.
     */
    private fun checkFits(name: String) {
        launch()
        playSomeMoves()
        screenshot(name)

        val window = compose.onRoot().getBoundsInRoot()
        val board = compose.onNodeWithTag("board").getBoundsInRoot()
        val buttons = listOf("Undo", "Erase", "Notes", "Pencil 2")
            .map { compose.onNodeWithContentDescription(it).getBoundsInRoot() }
        val keys = (1..9).map { compose.onNodeWithTag("key_$it").getBoundsInRoot() }

        for (r in listOf(board) + buttons + keys) assertTrue("$r is outside the window $window", r.isInside(window))
        for (r in buttons + keys) assertFalse("$r overlaps the board $board", r.overlaps(board))
        for (k in keys) assertTrue("number key $k is too small", k.width >= 28.dp && k.height >= 40.dp)
        assertTrue("board $board is too small", board.width >= 280.dp)
    }

    private fun DpRect.isInside(o: DpRect) =
        left >= o.left - 0.5.dp && top >= o.top - 0.5.dp && right <= o.right + 0.5.dp && bottom <= o.bottom + 0.5.dp

    private fun DpRect.overlaps(o: DpRect) =
        left < o.right - 0.5.dp && o.left < right - 0.5.dp && top < o.bottom - 0.5.dp && o.top < bottom - 0.5.dp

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
    fun screenReaderCanFindAndUseCells() {
        launch()
        val i = emptyCells().first()
        val where = "Row ${i / 9 + 1}, column ${i % 9 + 1}"
        compose.onNodeWithContentDescription("$where, empty").performClick()
        assertEquals(i, state.selected)

        compose.onNodeWithContentDescription("Notes").performClick()
        compose.onNodeWithContentDescription("Note 4", substring = true).performClick()
        compose.onNodeWithContentDescription("Pencil 1").performClick()
        compose.onNodeWithContentDescription("Note 6", substring = true).performClick()
        compose.onNodeWithContentDescription("$where, notes 4, second pencil 6").assertExists()

        val g = state.cells.indices.first { state.cells[it].given }
        compose.onNodeWithContentDescription("Row ${g / 9 + 1}, column ${g % 9 + 1}, ${state.cells[g].value}, given")
            .assertExists()
    }

    // Window sizes leave room for the status and navigation bars, which Robolectric doesn't draw.

    @Test
    @Config(qualifiers = "w841dp-h640dp-land-xhdpi")
    fun foldableOpenLandscape() = checkFits("7-fold-open-landscape")

    @Test
    @Config(qualifiers = "w701dp-h780dp-port-xhdpi")
    fun foldableOpenPortrait() = checkFits("8-fold-open-portrait")

    @Test
    @Config(qualifiers = "w860dp-h360dp-land-xhdpi")
    fun phoneLandscape() = checkFits("9-phone-landscape")

    @Test
    @Config(qualifiers = "w360dp-h600dp-port-xhdpi")
    fun smallPhone() = checkFits("10-small-phone")

    @Test
    @Config(qualifiers = "w1280dp-h760dp-land-mdpi")
    fun tabletLandscape() = checkFits("11-tablet-landscape")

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

    private fun cellNode(i: Int) =
        compose.onNodeWithContentDescription("Row ${i / 9 + 1}, column ${i % 9 + 1}", substring = true)

    @Test
    fun longPressLocksNumberForSolvingAndNotes() {
        launch()
        val d = state.solution[emptyCells().first()]
        compose.onNodeWithTag("key_$d").performTouchInput { longClick() }
        compose.waitForIdle()
        assertEquals(d, state.lockedDigit)

        // Solve mode: tapping cells enters the locked number.
        val targets = emptyCells().filter { state.solution[it] == d }.take(2)
        targets.forEach { cellNode(it).performClick() }
        targets.forEach { assertEquals(d, state.cells[it].value) }

        // Notes mode: tapping cells toggles the locked number's note.
        compose.onNodeWithContentDescription("Notes").performClick()
        val noteCells = emptyCells().take(3)
        noteCells.forEach { cellNode(it).performClick() }
        noteCells.forEach { assertTrue(d in state.cells[it].notes) }
        cellNode(noteCells.last()).performClick()
        assertFalse(d in state.cells[noteCells.last()].notes)
        screenshot("12-number-locked")

        // Tapping another key moves the lock, tapping it again releases it.
        val other = d % 9 + 1
        compose.onNodeWithTag("key_$other").performClick()
        assertEquals(other, state.lockedDigit)
        compose.onNodeWithTag("key_$other").performClick()
        assertEquals(null, state.lockedDigit)
    }

    @Test
    fun finishedNumberKeyStillTakesNotes() {
        launch()
        val d = state.solution[emptyCells().first()]
        emptyCells().filter { state.solution[it] == d }.forEach { vm.select(it); vm.input(d) }
        compose.onNodeWithTag("key_$d").assertIsNotEnabled()

        compose.onNodeWithContentDescription("Notes").performClick()
        compose.onNodeWithTag("key_$d").assertIsEnabled()
        val cell = emptyCells().first()
        vm.select(cell)
        compose.onNodeWithTag("key_$d").performClick()
        assertTrue(d in state.cells[cell].notes)
        compose.onNodeWithTag("key_$d").performClick()
        assertFalse(d in state.cells[cell].notes)

        vm.updateSettings(vm.settings.value.copy(notesForFinished = false))
        compose.onNodeWithTag("key_$d").assertIsNotEnabled()
    }

    @Test
    fun teacherOpensStepByStepAndFillsIn() {
        launch()
        compose.onNodeWithContentDescription("Hint").performClick()
        compose.onNodeWithTag("hint").assertExists()
        compose.onNodeWithText("Where?").performClick()
        compose.onNodeWithText("Explain").performClick()
        compose.onNodeWithText("How it works").performClick()
        screenshot("15-hint-explained")

        val before = emptyCells().size
        compose.onNodeWithText("Fill in").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("hint").assertDoesNotExist()
        assertEquals(before - 1, emptyCells().size)
        assertEquals(0, state.cells.indices.count { state.isWrong(it) })
    }

    @Test
    fun teacherFlagsAWrongNumber() {
        launch()
        val cell = emptyCells().first()
        vm.select(cell)
        vm.input(wrongDigit(cell))
        compose.onNodeWithContentDescription("Hint").performClick()
        compose.onNodeWithText("Mistake on the board").assertExists()
        compose.onNodeWithText("Where?").performClick()
        screenshot("16-hint-mistake")
        compose.onNodeWithText("Clear").performClick()
        compose.waitForIdle()
        assertEquals(0, state.cells[cell].value)
    }
}
