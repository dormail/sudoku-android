package com.dormail.sudoku.game

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Helpers the player can switch off. All on by default. */
data class Settings(
    /** Shade the row, column and box of the selected cell. */
    val highlightRegion: Boolean = true,
    /** Shade cells with the selected number and bold it in notes. */
    val highlightSameNumbers: Boolean = true,
    /**
     * Mark wrong numbers in red, count mistakes and lock correct numbers. When off, nothing
     * reveals whether a number is right until the board is full.
     */
    val checkMistakes: Boolean = true,
    /** Placing a number removes it from the notes in its row, column and box. */
    val autoRemoveNotes: Boolean = true,
    /** Number pad shows how many of each number are left and greys out finished ones. */
    val showRemaining: Boolean = true,
    /** Show the button that switches between the two pencil colors. */
    val secondPencil: Boolean = true,
    val showTimer: Boolean = true,
    /** Keep finished numbers' keys usable in notes mode, so their notes can still be changed. */
    val notesForFinished: Boolean = true,
    /** Long-pressing a number key locks it in; tapping cells then enters that number. */
    val longPressLock: Boolean = true,
    /** Vibrate on taps, locking a number, mistakes and solving. */
    val haptics: Boolean = true,
)

/** Keeps [Settings] in SharedPreferences so they survive restarts. */
class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    fun update(settings: Settings) {
        _settings.value = settings
        prefs.edit {
            putBoolean(HIGHLIGHT_REGION, settings.highlightRegion)
            putBoolean(HIGHLIGHT_SAME, settings.highlightSameNumbers)
            putBoolean(CHECK_MISTAKES, settings.checkMistakes)
            putBoolean(AUTO_REMOVE_NOTES, settings.autoRemoveNotes)
            putBoolean(SHOW_REMAINING, settings.showRemaining)
            putBoolean(SECOND_PENCIL, settings.secondPencil)
            putBoolean(SHOW_TIMER, settings.showTimer)
            putBoolean(NOTES_FOR_FINISHED, settings.notesForFinished)
            putBoolean(LONG_PRESS_LOCK, settings.longPressLock)
            putBoolean(HAPTICS, settings.haptics)
        }
    }

    private fun load(): Settings {
        val d = Settings()
        return Settings(
            highlightRegion = prefs.getBoolean(HIGHLIGHT_REGION, d.highlightRegion),
            highlightSameNumbers = prefs.getBoolean(HIGHLIGHT_SAME, d.highlightSameNumbers),
            checkMistakes = prefs.getBoolean(CHECK_MISTAKES, d.checkMistakes),
            autoRemoveNotes = prefs.getBoolean(AUTO_REMOVE_NOTES, d.autoRemoveNotes),
            showRemaining = prefs.getBoolean(SHOW_REMAINING, d.showRemaining),
            secondPencil = prefs.getBoolean(SECOND_PENCIL, d.secondPencil),
            showTimer = prefs.getBoolean(SHOW_TIMER, d.showTimer),
            notesForFinished = prefs.getBoolean(NOTES_FOR_FINISHED, d.notesForFinished),
            longPressLock = prefs.getBoolean(LONG_PRESS_LOCK, d.longPressLock),
            haptics = prefs.getBoolean(HAPTICS, d.haptics),
        )
    }

    private companion object {
        const val HIGHLIGHT_REGION = "highlight_region"
        const val HIGHLIGHT_SAME = "highlight_same_numbers"
        const val CHECK_MISTAKES = "check_mistakes"
        const val AUTO_REMOVE_NOTES = "auto_remove_notes"
        const val SHOW_REMAINING = "show_remaining"
        const val SECOND_PENCIL = "second_pencil"
        const val SHOW_TIMER = "show_timer"
        const val NOTES_FOR_FINISHED = "notes_for_finished"
        const val LONG_PRESS_LOCK = "long_press_lock"
        const val HAPTICS = "haptics"
    }
}
