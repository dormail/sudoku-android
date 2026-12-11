package com.dormail.sudoku.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dormail.sudoku.engine.Difficulty
import com.dormail.sudoku.game.GameState
import com.dormail.sudoku.game.HintStage
import com.dormail.sudoku.game.HintUi
import com.dormail.sudoku.game.GameViewModel
import com.dormail.sudoku.game.NoteColor
import com.dormail.sudoku.game.Settings

@Composable
fun GameScreen(vm: GameViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val records by vm.records.collectAsStateWithLifecycle()
    val hint by vm.hint.collectAsStateWithLifecycle()
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showStats by rememberSaveable { mutableStateOf(false) }

    // The timer runs only while the game itself is on screen.
    LifecycleResumeEffect(showSettings, showStats) {
        if (!showSettings && !showStats) vm.onResume()
        onPauseOrDispose { vm.onPause() }
    }

    if (showSettings) {
        SettingsScreen(settings = settings, onChange = vm::updateSettings, onBack = { showSettings = false })
    } else if (showStats) {
        StatsScreen(records = records, onBack = { showStats = false })
    } else {
        GameContent(
            state = state,
            settings = settings,
            onOpenSettings = { showSettings = true },
            onOpenStats = { showStats = true },
            hint = hint,
            onHint = vm::requestHint,
            onHintStage = vm::showHintStage,
            onApplyHint = vm::applyHint,
            onCloseHint = vm::closeHint,
            onCellClick = vm::select,
            onDigit = vm::pressKey,
            onLongPressDigit = vm::toggleLock,
            onUndo = vm::undo,
            onErase = vm::erase,
            onNotes = vm::toggleNotesMode,
            onNoteColor = vm::toggleNoteColor,
            onNewGame = vm::newGame,
        )
    }
}

/** Stateless screen, so it can be previewed and screenshot-tested. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameContent(
    state: GameState,
    settings: Settings,
    onOpenSettings: () -> Unit,
    onCellClick: (Int) -> Unit,
    onDigit: (Int) -> Unit,
    onUndo: () -> Unit,
    onErase: () -> Unit,
    onNotes: () -> Unit,
    onNoteColor: () -> Unit,
    onNewGame: (Difficulty) -> Unit,
    onLongPressDigit: (Int) -> Unit = {},
    onOpenStats: () -> Unit = {},
    hint: HintUi? = null,
    onHint: () -> Unit = {},
    onHintStage: (HintStage) -> Unit = {},
    onApplyHint: () -> Unit = {},
    onCloseHint: () -> Unit = {},
) {
    var showNewGame by rememberSaveable { mutableStateOf(false) }

    val haptics = rememberHaptics(settings.haptics)
    var lastMistakes by remember { mutableIntStateOf(state.mistakes) }
    LaunchedEffect(state.mistakes) {
        if (state.mistakes > lastMistakes && settings.checkMistakes) haptics.reject()
        lastMistakes = state.mistakes
    }
    LaunchedEffect(state.isSolved) { if (state.isSolved) haptics.confirm() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Sudoku", fontWeight = FontWeight.SemiBold) },
                actions = {
                    TextButton(onClick = { showNewGame = true }) {
                        Icon(AppIcons.Add, contentDescription = null, Modifier.size(18.dp))
                        Text("  New game")
                    }
                    IconButton(onClick = onOpenStats) {
                        Icon(AppIcons.BarChart, contentDescription = "Statistics")
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(AppIcons.Settings, contentDescription = "Settings")
                    }
                },
            )
        },
    ) { padding ->
        val status: @Composable () -> Unit = {
            StatusRow(
                difficulty = state.difficulty.label,
                mistakes = state.mistakes.takeIf { settings.checkMistakes },
                // Without mistake checking, a full but unsolved board is the only hint you get.
                showFullButWrong = !settings.checkMistakes && state.isFull && !state.isSolved,
                seconds = state.elapsedSeconds.takeIf { settings.showTimer },
            )
        }
        val board: @Composable (Modifier) -> Unit = { modifier ->
            Box(modifier, contentAlignment = Alignment.TopCenter) {
                Box(contentAlignment = Alignment.Center) {
                    SudokuBoard(
                        state = state,
                        settings = settings,
                        onCellClick = { haptics.tap(); onCellClick(it) },
                        modifier = Modifier.testTag("board").alpha(if (state.isGenerating) 0.3f else 1f),
                        hint = boardHint(hint),
                    )
                    if (state.isGenerating) CircularProgressIndicator()
                }
            }
        }
        val actions: @Composable () -> Unit = {
            ActionRow(
                notesMode = state.notesMode,
                noteColor = state.noteColor.takeIf { settings.secondPencil },
                canUndo = state.canUndo,
                onUndo = onUndo,
                onErase = onErase,
                onNotes = onNotes,
                onNoteColor = onNoteColor,
                onHint = { haptics.tap(); onHint() },
            )
        }
        val hintPanel: @Composable () -> Unit = {
            hint?.let { HintPanel(it, onStage = onHintStage, onApply = onApplyHint, onClose = onCloseHint) }
        }
        val pad: @Composable (Boolean) -> Unit = { grid ->
            NumberPad(
                // Without mistake checking, wrong numbers count too, so the pad doesn't give them away.
                remaining = if (settings.showRemaining) {
                    state.placedCounts(onlyCorrect = settings.checkMistakes).map { 9 - it }
                } else {
                    null
                },
                notesInk = if (state.notesMode) pencilInk(state.noteColor) else null,
                lockedDigit = state.lockedDigit,
                finishedUsable = state.notesMode && settings.notesForFinished,
                grid = grid,
                onDigit = { haptics.tap(); onDigit(it) },
                onLongPress = if (settings.longPressLock) {
                    { d -> haptics.longPress(); onLongPressDigit(d) }
                } else {
                    null
                },
            )
        }

        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            val layout = gameLayout(maxWidth, maxHeight)
            if (layout.sideBySide) {
                Row(
                    Modifier.fillMaxSize().padding(vertical = SideVerticalPadding),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    board(Modifier.size(layout.boardSize))
                    Spacer(Modifier.width(SideGap))
                    Column(Modifier.width(layout.controlsWidth).fillMaxHeight()) {
                        status()
                        Spacer(Modifier.weight(1f))
                        if (hint != null) {
                            hintPanel()
                        } else {
                            actions()
                            Spacer(Modifier.height(16.dp))
                            pad(layout.gridPad)
                        }
                    }
                }
            } else {
                Column(Modifier.widthIn(max = MaxColumnWidth).fillMaxHeight()) {
                    status()
                    // The board gets whatever height the controls leave, up to the full width.
                    board(Modifier.weight(1f).fillMaxWidth().padding(bottom = 16.dp))
                    if (hint != null) {
                        hintPanel()
                        Spacer(Modifier.height(12.dp))
                    } else {
                        actions()
                        Spacer(Modifier.height(16.dp))
                        pad(false)
                        Spacer(Modifier.height(24.dp))
                    }
                }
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
                val mistakes = if (settings.checkMistakes) {
                    " with ${state.mistakes} mistake${if (state.mistakes == 1) "" else "s"}"
                } else {
                    ""
                }
                Text("${state.difficulty.label} in ${formatTime(state.elapsedSeconds)}$mistakes.")
            },
            confirmButton = { TextButton(onClick = { showNewGame = true }) { Text("New game") } },
        )
    }
}

private val MaxColumnWidth = 520.dp
private val SideGap = 24.dp
private val SideVerticalPadding = 8.dp
private val MinControlsWidth = 280.dp // fits the four action buttons
private val MaxControlsWidth = 480.dp

private data class GameLayout(
    val sideBySide: Boolean,
    val boardSize: Dp,
    val controlsWidth: Dp,
    val gridPad: Boolean,
)

/**
 * Board above the controls, or beside them: whichever gives the bigger board in a
 * [width] x [height] window. Side by side wins on phones in landscape, unfolded foldables held
 * sideways and tablets.
 */
private fun gameLayout(width: Dp, height: Dp): GameLayout {
    // Height of everything but the board when stacked: status row, gaps, action buttons with
    // labels and a row of number keys (aspect ratio 0.66).
    val columnWidth = minOf(width, MaxColumnWidth)
    val keyRowHeight = (columnWidth - 32.dp) / 9 / 0.66f
    val stackedBoard = minOf(columnWidth, height - 170.dp - keyRowHeight)

    val sideHeight = height - SideVerticalPadding * 2
    val sideBoard = minOf(sideHeight, width - SideGap - MinControlsWidth)
    if (sideBoard <= stackedBoard) return GameLayout(false, stackedBoard, columnWidth, gridPad = false)

    val controlsWidth = minOf(width - SideGap - sideBoard, MaxControlsWidth)
    // A narrow column gets a 3x3 pad, unless the window is too short for it.
    val gridPad = controlsWidth < 420.dp && sideHeight >= 400.dp
    return GameLayout(true, sideBoard, controlsWidth, gridPad)
}

/** [mistakes] and [seconds] are null when hidden in settings. */
@Composable
private fun StatusRow(difficulty: String, mistakes: Int?, showFullButWrong: Boolean, seconds: Long?) {
    val style = MaterialTheme.typography.labelLarge
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(difficulty, style = style, color = cs.primary)
        if (mistakes != null) Text("Mistakes: $mistakes", style = style, color = cs.onSurfaceVariant)
        if (showFullButWrong) Text("Not solved yet", style = style, color = cs.error)
        if (seconds != null) Text(formatTime(seconds), style = style, color = cs.onSurfaceVariant)
    }
}

/** [noteColor] is null when the second pencil is switched off in settings. */
@Composable
private fun ActionRow(
    notesMode: Boolean,
    noteColor: NoteColor?,
    canUndo: Boolean,
    onUndo: () -> Unit,
    onErase: () -> Unit,
    onNotes: () -> Unit,
    onNoteColor: () -> Unit,
    onHint: () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val each = Modifier.weight(1f)
        ActionButton(AppIcons.Undo, "Undo", each, enabled = canUndo, onClick = onUndo)
        ActionButton(AppIcons.Erase, "Erase", each, onClick = onErase)
        ActionButton(AppIcons.Pencil, if (notesMode) "Notes on" else "Notes", each, active = notesMode, onClick = onNotes)
        if (noteColor != null) {
            ActionButton(
                AppIcons.Dot,
                if (noteColor == NoteColor.FIRST) "Pencil 1" else "Pencil 2",
                each,
                iconTint = pencilInk(noteColor),
                onClick = onNoteColor,
            )
        }
        ActionButton(AppIcons.Lightbulb, "Hint", each, onClick = onHint)
    }
}

@Composable
private fun ActionButton(
    icon: ImageVector,
    label: String,
    modifier: Modifier,
    enabled: Boolean = true,
    active: Boolean = false,
    iconTint: Color? = null,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            onClick = onClick,
            enabled = enabled,
            shape = RoundedCornerShape(16.dp),
            color = if (active) cs.primary else cs.secondaryContainer,
            contentColor = if (active) cs.onPrimary else cs.onSecondaryContainer,
            modifier = Modifier.widthIn(max = 72.dp).fillMaxWidth().height(48.dp).alpha(if (enabled) 1f else 0.4f),
        ) {
            Box(contentAlignment = Alignment.Center) { Icon(icon, contentDescription = label, tint = iconTint ?: LocalContentColor.current) }
        }
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = if (active) cs.primary else cs.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/**
 * [remaining] is how many of each number (index 1..9) are left to place, or null to show no
 * counts. [notesInk] is the active pencil's color in notes mode, null when placing numbers.
 * [lockedDigit] is the number locked in by a long press. [finishedUsable] keeps finished numbers'
 * keys tappable (for their notes). [onLongPress] is null when locking is switched off.
 * [grid] lays the keys out 3x3 instead of in one row.
 */
@Composable
private fun NumberPad(
    remaining: List<Int>?,
    notesInk: Color?,
    lockedDigit: Int?,
    finishedUsable: Boolean,
    grid: Boolean,
    onDigit: (Int) -> Unit,
    onLongPress: ((Int) -> Unit)?,
) {
    val key: @Composable (Int, Modifier) -> Unit = { d, modifier ->
        NumberKey(
            d = d,
            remaining = remaining?.get(d),
            notesInk = notesInk,
            locked = d == lockedDigit,
            finishedUsable = finishedUsable,
            onTap = { onDigit(d) },
            onLongPress = onLongPress?.let { { it(d) } },
            modifier = modifier,
        )
    }
    if (grid) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (row in 0 until 3) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (col in 1..3) key(row * 3 + col, Modifier.weight(1f).aspectRatio(1.4f))
                }
            }
        }
    } else {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (d in 1..9) key(d, Modifier.weight(1f).aspectRatio(0.66f))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NumberKey(
    d: Int,
    remaining: Int?,
    notesInk: Color?,
    locked: Boolean,
    finishedUsable: Boolean,
    onTap: () -> Unit,
    onLongPress: (() -> Unit)?,
    modifier: Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val finished = remaining != null && remaining <= 0
    // A finished key stays usable in notes mode (if allowed), and while locked so it can be released.
    val enabled = !finished || finishedUsable || locked
    val dimmed = finished && !locked && !finishedUsable
    val description = buildString {
        append(if (notesInk != null) "Note $d" else "$d")
        when {
            finished -> append(", all placed")
            remaining != null -> append(", $remaining left")
        }
        if (locked) append(", locked")
    }
    val shape = RoundedCornerShape(12.dp)
    Surface(
        shape = shape,
        color = when {
            locked -> cs.primary
            dimmed -> cs.surfaceContainer
            else -> cs.surfaceContainerHigh
        },
        modifier = modifier
            .testTag("key_$d")
            .clip(shape)
            .combinedClickable(
                enabled = enabled,
                role = Role.Button,
                onLongClickLabel = if (onLongPress == null) null else if (locked) "Release $d" else "Lock $d",
                onLongClick = onLongPress,
                onClick = onTap,
            )
            .semantics { contentDescription = description },
    ) {
        Column(
            Modifier.clearAndSetSemantics {},
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                d.toString(),
                fontSize = if (notesInk != null) 20.sp else 28.sp,
                fontWeight = FontWeight.Medium,
                color = when {
                    locked -> cs.onPrimary
                    dimmed -> cs.outlineVariant
                    finished -> cs.onSurfaceVariant
                    notesInk != null -> notesInk
                    else -> cs.primary
                },
            )
            Text(
                if (remaining == null || finished) "" else remaining.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = if (locked) cs.onPrimary else cs.onSurfaceVariant,
            )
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

internal fun formatTime(seconds: Long): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}
