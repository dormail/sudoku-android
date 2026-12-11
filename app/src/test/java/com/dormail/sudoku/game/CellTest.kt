package com.dormail.sudoku.game

import org.junit.Assert.assertEquals
import org.junit.Test

class CellTest {

    @Test
    fun tapWritesNoteWithActivePencil() {
        val cell = Cell().toggleNote(4, NoteColor.SECOND)
        assertEquals(mapOf(4 to NoteColor.SECOND), cell.notes)
    }

    @Test
    fun samePencilErasesNote() {
        val cell = Cell().toggleNote(4, NoteColor.FIRST).toggleNote(4, NoteColor.FIRST)
        assertEquals(emptyMap<Int, NoteColor>(), cell.notes)
    }

    @Test
    fun otherPencilRecolorsNoteAndLeavesOthersAlone() {
        val cell = Cell()
            .toggleNote(1, NoteColor.FIRST)
            .toggleNote(4, NoteColor.FIRST)
            .toggleNote(4, NoteColor.SECOND)
        assertEquals(mapOf(1 to NoteColor.FIRST, 4 to NoteColor.SECOND), cell.notes)
    }
}
