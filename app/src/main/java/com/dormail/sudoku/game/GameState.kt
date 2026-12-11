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
    /** Number locked in by a long press: tapping a cell then enters it (or toggles its note). */
    val lockedDigit: Int? = null,
) {
    val isSolved: Boolean
        get() = !isGenerating && cells.indices.all { cells[it].value == solution[it] }

    /** Every cell has a number, right or wrong. */
    val isFull: Boolean
        get() = !isGenerating && cells.all { it.value != 0 }

    fun isWrong(i: Int) = cells[i].value != 0 && cells[i].value != solution[i]

    private fun isCorrect(i: Int) = cells[i].value != 0 && cells[i].value == solution[i]

    /**
     * How many of each digit are on the board; index 1..9. Counts only correct ones when
     * [onlyCorrect], otherwise wrong ones too, so the count doesn't reveal mistakes.
     */
    fun placedCounts(onlyCorrect: Boolean = true): IntArray {
        val counts = IntArray(10)
        cells.forEachIndexed { i, c -> if (c.value != 0 && (!onlyCorrect || isCorrect(i))) counts[c.value]++ }
        return counts
    }

    /** The state after tapping [digit] for the selected cell, or null if the tap does nothing. */
    fun input(digit: Int, settings: Settings): GameState? {
        val i = selected ?: return null
        val cell = cells[i]
        if (isGenerating || isSolved || cell.given) return null
        // A correct number is locked only when mistakes are shown; otherwise the lock would give it away.
        if (settings.checkMistakes && isCorrect(i)) return null

        val next = cells.toMutableList()
        var mistakeCount = mistakes
        if (notesMode) {
            if (cell.value != 0) return null
            next[i] = cell.toggleNote(digit, noteColor)
        } else {
            if (cell.value == digit) return null
            next[i] = cell.copy(value = digit, notes = emptyMap())
            val correct = digit == solution[i]
            if (!correct) mistakeCount++
            // With mistakes shown, a wrong number keeps the notes around it. Without, notes are
            // cleared for any number, so that doesn't reveal whether it was right.
            if (settings.autoRemoveNotes && (correct || !settings.checkMistakes)) {
                peers(i).forEach { p ->
                    if (digit in next[p].notes) next[p] = next[p].copy(notes = next[p].notes - digit)
                }
            }
        }
        return copy(cells = next, mistakes = mistakeCount)
    }

    /** The state after erasing the selected cell, or null if there's nothing to erase. */
    fun erase(settings: Settings): GameState? {
        val i = selected ?: return null
        val cell = cells[i]
        if (isGenerating || isSolved || cell.given || (cell.value == 0 && cell.notes.isEmpty())) return null
        if (settings.checkMistakes && isCorrect(i)) return null
        return copy(cells = cells.toMutableList().also { it[i] = Cell() })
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
        canUndo == other.canUndo && lockedDigit == other.lockedDigit

    override fun hashCode(): Int = cells.hashCode() * 31 + solution.contentHashCode()
}
