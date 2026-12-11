package com.dormail.sudoku.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameStateTest {

    // A valid solved grid; cell 0 is 1, its row neighbour cell 1 is 2.
    private val solution = IntArray(81) { i -> (i / 9 * 3 + i / 27 + i % 9) % 9 + 1 }
    private val checking = Settings()
    private val noChecking = Settings(checkMistakes = false)

    /** Empty board with cell 0 selected and note [note] in its neighbour, cell 1. */
    private fun board(note: Int? = null) = GameState(
        cells = List(81) { i -> if (i == 1 && note != null) Cell(notes = mapOf(note to NoteColor.FIRST)) else Cell() },
        solution = solution,
        selected = 0,
        isGenerating = false,
    )

    @Test
    fun correctNumberIsLockedOnlyWhenMistakesAreShown() {
        assertNull(board().input(1, checking)!!.input(2, checking))
        assertNull(board().input(1, checking)!!.erase(checking))

        assertEquals(2, board().input(1, noChecking)!!.input(2, noChecking)!!.cells[0].value)
        assertEquals(0, board().input(1, noChecking)!!.erase(noChecking)!!.cells[0].value)
    }

    @Test
    fun wrongNumberKeepsNeighbourNotesOnlyWhenMistakesAreShown() {
        val shown = board(note = 5).input(5, checking)!!
        assertTrue(5 in shown.cells[1].notes)
        assertEquals(1, shown.mistakes)

        val hidden = board(note = 5).input(5, noChecking)!!
        assertTrue(5 !in hidden.cells[1].notes)
    }

    @Test
    fun correctNumberRemovesNeighbourNotesUnlessSwitchedOff() {
        assertTrue(1 !in board(note = 1).input(1, checking)!!.cells[1].notes)
        assertTrue(1 in board(note = 1).input(1, Settings(autoRemoveNotes = false))!!.cells[1].notes)
    }

    @Test
    fun countsIncludeWrongNumbersWhenAsked() {
        val s = board().input(5, noChecking)!!
        assertEquals(0, s.placedCounts(onlyCorrect = true)[5])
        assertEquals(1, s.placedCounts(onlyCorrect = false)[5])
    }

    @Test
    fun notesModeWritesWithActivePencil() {
        val s = board().copy(notesMode = true, noteColor = NoteColor.SECOND).input(7, checking)
        assertNotNull(s)
        assertEquals(mapOf(7 to NoteColor.SECOND), s!!.cells[0].notes)
    }
}
