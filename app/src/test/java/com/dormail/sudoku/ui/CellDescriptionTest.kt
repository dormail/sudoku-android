package com.dormail.sudoku.ui

import com.dormail.sudoku.game.Cell
import com.dormail.sudoku.game.NoteColor
import org.junit.Assert.assertEquals
import org.junit.Test

class CellDescriptionTest {

    @Test
    fun describesValuesNotesAndEmptyCells() {
        assertEquals("Row 3, column 5, 7, given", cellDescription(2, 4, Cell(value = 7, given = true), isWrong = false))
        assertEquals("Row 1, column 1, 4, wrong", cellDescription(0, 0, Cell(value = 4), isWrong = true))
        assertEquals("Row 9, column 9, empty", cellDescription(8, 8, Cell(), isWrong = false))
        val notes = mapOf(3 to NoteColor.FIRST, 1 to NoteColor.FIRST, 9 to NoteColor.SECOND, 2 to NoteColor.SECOND)
        assertEquals(
            "Row 1, column 2, notes 1, 3, second pencil 2, 9",
            cellDescription(0, 1, Cell(notes = notes), isWrong = false),
        )
        assertEquals("Row 1, column 2, second pencil 5", cellDescription(0, 1, Cell(notes = mapOf(5 to NoteColor.SECOND)), isWrong = false))
    }
}
