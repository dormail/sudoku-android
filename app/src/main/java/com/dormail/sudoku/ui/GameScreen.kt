package com.dormail.sudoku.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dormail.sudoku.engine.Difficulty
import com.dormail.sudoku.game.GameState
import com.dormail.sudoku.game.GameViewModel
import com.dormail.sudoku.game.NoteColor

@Composable
fun GameScreen(vm: GameViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()

    LifecycleResumeEffect(Unit) {
        vm.onResume()
        onPauseOrDispose { vm.onPause() }
    }

    GameContent(
        state = state,
        onCellClick = vm::select,
        onDigit = vm::input,
        onUndo = vm::undo,
        onErase = vm::erase,
        onNotes = vm::toggleNotesMode,
        onNoteColor = vm::toggleNoteColor,
        onNewGame = vm::newGame,
    )
}

/** Stateless screen, so it can be previewed and screenshot-tested. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameContent(
    state: GameState,
    onCellClick: (Int) -> Unit,
    onDigit: (Int) -> Unit,
    onUndo: () -> Unit,
    onErase: () -> Unit,
    onNotes: () -> Unit,
    onNoteColor: () -> Unit,
    onNewGame: (Difficulty) -> Unit,
) {
    var showNewGame by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Sudoku", fontWeight = FontWeight.SemiBold) },
                actions = {
                    TextButton(onClick = { showNewGame = true }) {
                        Icon(AppIcons.Add, contentDescription = null, Modifier.size(18.dp))
                        Text("  New game")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.widthIn(max = 520.dp).weight(1f)) {
                StatusRow(
                    difficulty = state.difficulty.label,
                    mistakes = state.mistakes,
                    seconds = state.elapsedSeconds,
                )
                Box(contentAlignment = Alignment.Center) {
                    SudokuBoard(
                        state = state,
                        onCellClick = onCellClick,
                        modifier = Modifier.fillMaxWidth().alpha(if (state.isGenerating) 0.3f else 1f),
                    )
                    if (state.isGenerating) CircularProgressIndicator()
                }
                Spacer(Modifier.weight(1f).heightIn(min = 16.dp))
                ActionRow(
                    notesMode = state.notesMode,
                    noteColor = state.noteColor,
                    canUndo = state.canUndo,
                    onUndo = onUndo,
                    onErase = onErase,
                    onNotes = onNotes,
                    onNoteColor = onNoteColor,
                )
                Spacer(Modifier.height(16.dp))
                NumberPad(
                    counts = state.placedCounts(),
                    notesInk = if (state.notesMode) pencilInk(state.noteColor) else null,
                    onDigit = onDigit,
                )
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showNewGame) {
        NewGameDialog(
            onDismiss = { showNewGame = false },
            onPick = { showNewGame = false; onNewGame(it) },
        )
    }

    if (state.isSolved && !showNewGame) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Solved!") },
            text = {
                Text(
                    "${state.difficulty.label} in ${formatTime(state.elapsedSeconds)}" +
                        " with ${state.mistakes} mistake${if (state.mistakes == 1) "" else "s"}.",
                )
            },
            confirmButton = { TextButton(onClick = { showNewGame = true }) { Text("New game") } },
        )
    }
}

@Composable
private fun StatusRow(difficulty: String, mistakes: Int, seconds: Long) {
    val style = MaterialTheme.typography.labelLarge
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(difficulty, style = style, color = MaterialTheme.colorScheme.primary)
        Text("Mistakes: $mistakes", style = style, color = muted)
        Text(formatTime(seconds), style = style, color = muted)
    }
}

@Composable
private fun ActionRow(
    notesMode: Boolean,
    noteColor: NoteColor,
    canUndo: Boolean,
    onUndo: () -> Unit,
    onErase: () -> Unit,
    onNotes: () -> Unit,
    onNoteColor: () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        ActionButton(AppIcons.Undo, "Undo", enabled = canUndo, onClick = onUndo)
        ActionButton(AppIcons.Erase, "Erase", onClick = onErase)
        ActionButton(AppIcons.Pencil, if (notesMode) "Notes on" else "Notes", active = notesMode, onClick = onNotes)
        ActionButton(
            AppIcons.Dot,
            if (noteColor == NoteColor.FIRST) "Pencil 1" else "Pencil 2",
            iconTint = pencilInk(noteColor),
            onClick = onNoteColor,
        )
    }
}

@Composable
private fun ActionButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean = true,
    active: Boolean = false,
    iconTint: Color? = null,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            onClick = onClick,
            enabled = enabled,
            shape = RoundedCornerShape(16.dp),
            color = if (active) cs.primary else cs.secondaryContainer,
            contentColor = if (active) cs.onPrimary else cs.onSecondaryContainer,
            modifier = Modifier.size(width = 64.dp, height = 48.dp).alpha(if (enabled) 1f else 0.4f),
        ) {
            Box(contentAlignment = Alignment.Center) { Icon(icon, contentDescription = label, tint = iconTint ?: LocalContentColor.current) }
        }
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = if (active) cs.primary else cs.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/** [notesInk] is the active pencil's color in notes mode, null when placing numbers. */
@Composable
private fun NumberPad(counts: IntArray, notesInk: Color?, onDigit: (Int) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (d in 1..9) {
            val done = counts[d] >= 9
            Surface(
                onClick = { onDigit(d) },
                enabled = !done,
                shape = RoundedCornerShape(12.dp),
                color = if (done) cs.surfaceContainer else cs.surfaceContainerHigh,
                modifier = Modifier.weight(1f).aspectRatio(0.66f),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        d.toString(),
                        fontSize = if (notesInk != null) 20.sp else 28.sp,
                        fontWeight = FontWeight.Medium,
                        color = when {
                            done -> cs.outlineVariant
                            notesInk != null -> notesInk
                            else -> cs.primary
                        },
                    )
                    Text(
                        if (done) "" else (9 - counts[d]).toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun NewGameDialog(onDismiss: () -> Unit, onPick: (Difficulty) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New game") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (d in Difficulty.entries) {
                    Surface(
                        onClick = { onPick(d) },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            d.label,
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(vertical = 14.dp),
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private fun formatTime(seconds: Long): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}
