package com.dormail.sudoku.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dormail.sudoku.engine.Difficulty
import com.dormail.sudoku.engine.Hint
import com.dormail.sudoku.engine.LogicSolver
import com.dormail.sudoku.engine.SudokuGenerator
import com.dormail.sudoku.engine.Teacher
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
import java.io.File

class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsStore = SettingsStore(application)
    val settings: StateFlow<Settings> = settingsStore.settings

    private val generator = SudokuGenerator()

    private val statsStore = StatsStore(File(application.filesDir, "stats.json"))
    val records: StateFlow<List<GameRecord>> = statsStore.records
    /** The current game's entry in the history, null while a puzzle is being generated. */
    private var record: GameRecord? = null
    private val statsIo = Dispatchers.IO.limitedParallelism(1)
    private val _state = MutableStateFlow(GameState())
    val state: StateFlow<GameState> = _state.asStateFlow()

    private val _hint = MutableStateFlow<HintUi?>(null)
    /** The open hint, if any. It's closed by any change to the board. */
    val hint: StateFlow<HintUi?> = _hint.asStateFlow()

    private val undoStack = ArrayDeque<List<Cell>>()
    private var timerJob: Job? = null
    private var resumed = false

    init {
        newGame(Difficulty.EASY)
    }

    fun newGame(difficulty: Difficulty) {
        finishRecord()
        _hint.value = null
        _state.update { it.copy(isGenerating = true, difficulty = difficulty) }
        viewModelScope.launch {
            val puzzle = withContext(Dispatchers.Default) { generator.generate(difficulty) }
            undoStack.clear()
            record = GameRecord(startedAt = System.currentTimeMillis(), difficulty = difficulty)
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
        if (_state.value.isSolved) {
            timerJob?.cancel()
            val now = _state.value
            saveRecord { it.copy(result = GameResult.WON, endedAt = System.currentTimeMillis(), seconds = now.elapsedSeconds, mistakes = now.mistakes) }
        }
    }

    fun erase() {
        val s = _state.value
        val next = s.erase(settings.value) ?: return
        commit(s, next.cells, s.mistakes)
    }

    /** Asks the teacher about the current board. Counts as a hint used in the statistics. */
    fun requestHint() {
        val s = _state.value
        if (s.isGenerating || s.isSolved) return
        val values = IntArray(81) { s.cells[it].value }
        val notes = s.cells.map { c -> c.notes.filterValues { it == NoteColor.FIRST }.keys }
        val hint = Teacher.hint(values, notes, s.solution)
        _hint.value = HintUi(hint, Teacher.text(hint))
        saveRecord { it.copy(hints = it.hints + 1) }
    }

    fun showHintStage(stage: HintStage) = _hint.update { it?.let { h -> HintUi(h.hint, h.text, stage) } }

    fun closeHint() { _hint.value = null }

    /** Does what the hint says: clears wrong numbers, redoes wrong notes, or makes the move. */
    fun applyHint() {
        val h = _hint.value?.hint ?: return
        val s = _state.value
        val cells = s.cells.toMutableList()
        val values = IntArray(81) { cells[it].value }
        // Second-pencil marks are the player's own, kept as they are.
        fun withFirstPencil(cell: Cell, digits: Iterable<Int>) =
            cell.copy(notes = cell.notes.filterValues { it == NoteColor.SECOND } + digits.associateWith { NoteColor.FIRST })
        when (h) {
            is Hint.WrongNumbers -> h.cells.forEach { cells[it] = Cell() }
            is Hint.WrongNotes -> {
                val allowed = LogicSolver.candidates(values)
                h.cells.forEach { i -> cells[i] = withFirstPencil(cells[i], (1..9).filter { allowed[i] and (1 shl it) != 0 }) }
            }
            is Hint.Move -> {
                val step = h.step
                if (step.isPlacement) {
                    val i = step.placement
                    cells[i] = Cell(value = step.digit)
                    if (settings.value.autoRemoveNotes) GameState.peers(i).forEach { p ->
                        if (step.digit in cells[p].notes) cells[p] = cells[p].copy(notes = cells[p].notes - step.digit)
                    }
                } else {
                    for ((i, mask) in step.eliminations) {
                        val keep = h.candidates[i] and mask.inv()
                        cells[i] = withFirstPencil(cells[i], (1..9).filter { keep and (1 shl it) != 0 })
                    }
                }
            }
            Hint.Stuck -> return
        }
        commit(s, cells, s.mistakes)
        if (_state.value.isSolved) {
            timerJob?.cancel()
            val now = _state.value
            saveRecord { it.copy(result = GameResult.WON, endedAt = System.currentTimeMillis(), seconds = now.elapsedSeconds, mistakes = now.mistakes) }
        }
    }

    fun undo() {
        _hint.value = null
        val prev = undoStack.removeLastOrNull() ?: return
        _state.update { it.copy(cells = prev, canUndo = undoStack.isNotEmpty()) }
    }

    private fun commit(s: GameState, cells: List<Cell>, mistakes: Int) {
        undoStack.addLast(s.cells)
        if (undoStack.size > 200) undoStack.removeFirst()
        _state.value = s.copy(cells = cells, mistakes = mistakes, canUndo = true)
        _hint.value = null
        if (record?.moved == false) saveRecord { it.copy(moved = true) }
    }

    private fun saveRecord(change: (GameRecord) -> GameRecord) {
        val updated = change(record ?: return)
        record = updated
        viewModelScope.launch(statsIo) { statsStore.upsert(updated) }
    }

    /** Leaving a game: it counts as given up once a move was made, otherwise it's dropped. */
    private fun finishRecord() {
        val r = record ?: return
        record = null
        if (r.result != GameResult.IN_PROGRESS) return
        val s = _state.value
        viewModelScope.launch(statsIo) {
            if (r.moved) {
                statsStore.upsert(
                    r.copy(result = GameResult.ABANDONED, endedAt = System.currentTimeMillis(), seconds = s.elapsedSeconds, mistakes = s.mistakes),
                )
            } else {
                statsStore.remove(r.startedAt)
            }
        }
    }

    // Timer only runs while the app is in the foreground.
    fun onResume() { resumed = true; restartTimer() }
    fun onPause() {
        resumed = false
        timerJob?.cancel()
        // Keep the time and mistakes current, in case the app is closed for good now.
        val s = _state.value
        if (record?.let { it.moved && it.result == GameResult.IN_PROGRESS } == true) {
            saveRecord { it.copy(seconds = s.elapsedSeconds, mistakes = s.mistakes) }
        }
    }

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
