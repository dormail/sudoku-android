package com.dormail.sudoku.game

import com.dormail.sudoku.engine.Difficulty
import com.dormail.sudoku.engine.SudokuSolver

/** The two pencils for notes, e.g. one for candidates and one to mark exclusions. */
enum class NoteColor { FIRST, SECOND }

data class Cell(
    val value: Int = 0,
    val given: Boolean = false,
    /** Pencil marks: digit -> the pencil it was written with. */
    val notes: Map<Int, NoteColor> = emptyMap(),
) {
    /**
     * A notes-mode tap: writes [digit] with [color]. Tapping it again with the same pencil
     * erases it; with the other pencil it is recolored instead.
     */
    fun toggleNote(digit: Int, color: NoteColor): Cell =
        copy(notes = if (notes[digit] == color) notes - digit else notes + (digit to color))
}

data class GameState(
    val cells: List<Cell> = List(81) { Cell() },
    val solution: IntArray = IntArray(81),
    val difficulty: Difficulty = Difficulty.EASY,
    val selected: Int? = null,
    val notesMode: Boolean = false,
    val noteColor: NoteColor = NoteColor.FIRST,
    val mistakes: Int = 0,
    val elapsedSeconds: Long = 0,
    val isGenerating: Boolean = true,
    val canUndo: Boolean = false,
) {
    val isSolved: Boolean
        get() = !isGenerating && cells.indices.all { cells[it].value == solution[it] }

    fun isWrong(i: Int) = cells[i].value != 0 && cells[i].value != solution[i]

    /** How many of each digit are placed correctly; index 1..9. */
    fun placedCounts(): IntArray {
        val counts = IntArray(10)
        cells.forEachIndexed { i, c -> if (c.value != 0 && c.value == solution[i]) counts[c.value]++ }
        return counts
    }

    companion object {
        fun peers(i: Int): Sequence<Int> = (0 until 81).asSequence().filter {
            it != i && (SudokuSolver.row(it) == SudokuSolver.row(i) ||
                SudokuSolver.col(it) == SudokuSolver.col(i) ||
                SudokuSolver.box(it) == SudokuSolver.box(i))
        }
    }

    // IntArray breaks data-class equality; compare by content.
    override fun equals(other: Any?): Boolean = other is GameState &&
        cells == other.cells && solution.contentEquals(other.solution) &&
        difficulty == other.difficulty && selected == other.selected &&
        notesMode == other.notesMode && noteColor == other.noteColor && mistakes == other.mistakes &&
        elapsedSeconds == other.elapsedSeconds && isGenerating == other.isGenerating &&
        canUndo == other.canUndo

    override fun hashCode(): Int = cells.hashCode() * 31 + solution.contentHashCode()
}
