package com.dormail.sudoku.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dormail.sudoku.engine.Difficulty
import com.dormail.sudoku.engine.SudokuGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class GameViewModel : ViewModel() {

    private val generator = SudokuGenerator()
    private val _state = MutableStateFlow(GameState())
    val state: StateFlow<GameState> = _state.asStateFlow()

    private val undoStack = ArrayDeque<List<Cell>>()
    private var timerJob: Job? = null
    private var resumed = false

    init {
        newGame(Difficulty.EASY)
    }

    fun newGame(difficulty: Difficulty) {
        _state.update { it.copy(isGenerating = true, difficulty = difficulty) }
        viewModelScope.launch {
            val puzzle = withContext(Dispatchers.Default) { generator.generate(difficulty) }
            undoStack.clear()
            _state.value = GameState(
                cells = puzzle.givens.map { Cell(value = it, given = it != 0) },
                solution = puzzle.solution,
                difficulty = difficulty,
                isGenerating = false,
            )
            restartTimer()
        }
    }

    fun select(i: Int) = _state.update { it.copy(selected = i) }

    fun toggleNotesMode() = _state.update { it.copy(notesMode = !it.notesMode) }

    /** Switches to the other pencil and turns notes mode on, since that's what the pencil is for. */
    fun toggleNoteColor() = _state.update {
        val next = if (it.noteColor == NoteColor.FIRST) NoteColor.SECOND else NoteColor.FIRST
        it.copy(noteColor = next, notesMode = true)
    }

    fun input(digit: Int) {
        val s = _state.value
        val i = s.selected ?: return
        val cell = s.cells[i]
        if (s.isGenerating || s.isSolved || cell.given) return
        if (cell.value != 0 && cell.value == s.solution[i]) return // already correct, lock it

        val cells = s.cells.toMutableList()
        var mistakes = s.mistakes
        if (s.notesMode) {
            if (cell.value != 0) return
            cells[i] = cell.toggleNote(digit, s.noteColor)
        } else {
            if (cell.value == digit) return
            cells[i] = cell.copy(value = digit, notes = emptyMap())
            if (digit != s.solution[i]) {
                mistakes++
            } else {
                // Clear this digit from the notes of all peers.
                GameState.peers(i).forEach { p ->
                    if (digit in cells[p].notes) cells[p] = cells[p].copy(notes = cells[p].notes - digit)
                }
            }
        }
        commit(s, cells, mistakes)
        if (_state.value.isSolved) timerJob?.cancel()
    }

    fun erase() {
        val s = _state.value
        val i = s.selected ?: return
        val cell = s.cells[i]
        if (s.isGenerating || cell.given || (cell.value == 0 && cell.notes.isEmpty())) return
        if (cell.value != 0 && cell.value == s.solution[i]) return
        val cells = s.cells.toMutableList()
        cells[i] = Cell()
        commit(s, cells, s.mistakes)
    }

    fun undo() {
        val prev = undoStack.removeLastOrNull() ?: return
        _state.update { it.copy(cells = prev, canUndo = undoStack.isNotEmpty()) }
    }

    private fun commit(s: GameState, cells: List<Cell>, mistakes: Int) {
        undoStack.addLast(s.cells)
        if (undoStack.size > 200) undoStack.removeFirst()
        _state.value = s.copy(cells = cells, mistakes = mistakes, canUndo = true)
    }

    // Timer only runs while the app is in the foreground.
    fun onResume() { resumed = true; restartTimer() }
    fun onPause() { resumed = false; timerJob?.cancel() }

    private fun restartTimer() {
        timerJob?.cancel()
        if (!resumed) return
        timerJob = viewModelScope.launch {
            while (isActive) {
                delay(1000)
                val s = _state.value
                if (s.isGenerating || s.isSolved) break
                _state.update { it.copy(elapsedSeconds = it.elapsedSeconds + 1) }
            }
        }
    }
}
