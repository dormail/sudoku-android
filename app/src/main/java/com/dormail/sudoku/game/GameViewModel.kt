package com.dormail.sudoku.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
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

class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsStore = SettingsStore(application)
    val settings: StateFlow<Settings> = settingsStore.settings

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

    fun updateSettings(settings: Settings) {
        settingsStore.update(settings)
        // Hiding the pencil button would otherwise leave you stuck writing with the second pencil.
        if (!settings.secondPencil) _state.update { it.copy(noteColor = NoteColor.FIRST) }
        if (!settings.longPressLock) _state.update { it.copy(lockedDigit = null) }
    }

    /** Selects a cell; with a number locked in, also enters it there. */
    fun select(i: Int) {
        _state.update { it.copy(selected = i) }
        _state.value.lockedDigit?.let(::input)
    }

    /**
     * A tap on a number key. With a number locked in, tapping it again releases it and tapping
     * another number moves the lock there; otherwise the number goes into the selected cell.
     */
    fun pressKey(digit: Int) {
        val locked = _state.value.lockedDigit
        if (locked == null) input(digit)
        else _state.update { it.copy(lockedDigit = if (digit == locked) null else digit) }
    }

    /** A long press on a number key: locks it in, or releases it if it already was. */
    fun toggleLock(digit: Int) {
        if (!settings.value.longPressLock) return
        _state.update { it.copy(lockedDigit = if (it.lockedDigit == digit) null else digit) }
    }

    fun toggleNotesMode() = _state.update { it.copy(notesMode = !it.notesMode) }

    /** Switches to the other pencil and turns notes mode on, since that's what the pencil is for. */
    fun toggleNoteColor() = _state.update {
        val next = if (it.noteColor == NoteColor.FIRST) NoteColor.SECOND else NoteColor.FIRST
        it.copy(noteColor = next, notesMode = true)
    }

    fun input(digit: Int) {
        val s = _state.value
        val next = s.input(digit, settings.value) ?: return
        commit(s, next.cells, next.mistakes)
        if (_state.value.isSolved) timerJob?.cancel()
    }

    fun erase() {
        val s = _state.value
        val next = s.erase(settings.value) ?: return
        commit(s, next.cells, s.mistakes)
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
