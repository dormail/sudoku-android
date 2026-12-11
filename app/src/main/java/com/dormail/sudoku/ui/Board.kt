package com.dormail.sudoku.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.dormail.sudoku.engine.SudokuSolver
import com.dormail.sudoku.game.Cell
import com.dormail.sudoku.game.GameState
import com.dormail.sudoku.game.NoteColor
import com.dormail.sudoku.game.Settings

/** Cells the teacher points at: a light [area], the [focus] of the pattern and the [targets] it changes. */
data class BoardHint(val area: Set<Int> = emptySet(), val focus: Set<Int> = emptySet(), val targets: Set<Int> = emptySet())

@Composable
fun SudokuBoard(
    state: GameState,
    settings: Settings,
    onCellClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    hint: BoardHint? = null,
) {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(10.dp)
    BoxWithConstraints(
        modifier
            .aspectRatio(1f)
            .clip(shape)
            .background(cs.surfaceContainerLowest)
            .border(2.dp, cs.onSurface, shape),
    ) {
        val cellSize = maxWidth / 9
        val density = LocalDensity.current
        val valueSize = with(density) { (cellSize * 0.58f).toSp() }
        val noteSize = with(density) { (cellSize * 0.27f).toSp() }

        val sel = state.selected
        // A locked-in number is highlighted everywhere, whichever cell is selected.
        val selValue = if (!settings.highlightSameNumbers) 0
        else state.lockedDigit ?: sel?.let { state.cells[it].value } ?: 0

        Column {
            for (r in 0 until 9) Row {
                for (c in 0 until 9) {
                    val i = r * 9 + c
                    val related = settings.highlightRegion && sel != null && i != sel && (
                        SudokuSolver.row(i) == SudokuSolver.row(sel) ||
                            SudokuSolver.col(i) == SudokuSolver.col(sel) ||
                            SudokuSolver.box(i) == SudokuSolver.box(sel))
                    val isWrong = settings.checkMistakes && state.isWrong(i)
                    BoardCell(
                        cell = state.cells[i],
                        description = cellDescription(r, c, state.cells[i], isWrong),
                        size = cellSize,
                        isSelected = i == sel,
                        isRelated = related,
                        isSameValue = selValue != 0 && state.cells[i].value == selValue && i != sel,
                        isWrong = isWrong,
                        hintLevel = when {
                            hint == null -> 0
                            i in hint.targets -> 3
                            i in hint.focus -> 2
                            i in hint.area -> 1
                            else -> 0
                        },
                        highlightNote = selValue,
                        valueSize = valueSize,
                        noteSize = noteSize,
                        onClick = { onCellClick(i) },
                    )
                }
            }
        }

        val thin = cs.outlineVariant
        val thick = cs.onSurface
        Canvas(Modifier.fillMaxSize()) {
            val step = size.width / 9f
            for (k in 1 until 9) {
                val major = k % 3 == 0
                val color = if (major) thick else thin
                val w = if (major) 2.dp.toPx() else 1.dp.toPx()
                val p = k * step
                drawLine(color, Offset(p, 0f), Offset(p, size.height), w)
                drawLine(color, Offset(0f, p), Offset(size.width, p), w)
            }
        }
    }
}

/**
 * Ink for pencil marks. The second pencil is a fixed orange rather than a theme color, so it
 * stays clearly distinct from the gray first pencil at note size with any wallpaper colors.
 */
@Composable
@ReadOnlyComposable
internal fun pencilInk(color: NoteColor): Color {
    val cs = MaterialTheme.colorScheme
    return when (color) {
        NoteColor.FIRST -> cs.onSurfaceVariant
        NoteColor.SECOND -> if (cs.surface.luminance() < 0.5f) Color(0xFFFFB74D) else Color(0xFFE65100)
    }
}

/**
 * What a screen reader (TalkBack) says for a cell, e.g. "Row 3, column 5, 7, given" or
 * "Row 1, column 1, notes 1, 3, second pencil 2, 9".
 */
internal fun cellDescription(row: Int, col: Int, cell: Cell, isWrong: Boolean): String {
    val content = when {
        cell.value != 0 -> buildString {
            append(cell.value)
            if (cell.given) append(", given")
            if (isWrong) append(", wrong")
        }
        cell.notes.isEmpty() -> "empty"
        else -> listOfNotNull(
            notesOf(cell, NoteColor.FIRST)?.let { "notes $it" },
            notesOf(cell, NoteColor.SECOND)?.let { "second pencil $it" },
        ).joinToString(", ")
    }
    return "Row ${row + 1}, column ${col + 1}, $content"
}

private fun notesOf(cell: Cell, color: NoteColor): String? =
    cell.notes.filterValues { it == color }.keys.sorted().takeIf { it.isNotEmpty() }?.joinToString(", ")

@Composable
private fun BoardCell(
    cell: Cell,
    description: String,
    size: Dp,
    isSelected: Boolean,
    isRelated: Boolean,
    isSameValue: Boolean,
    isWrong: Boolean,
    hintLevel: Int,
    highlightNote: Int,
    valueSize: TextUnit,
    noteSize: TextUnit,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val bg = when {
        isSelected -> cs.primary.copy(alpha = 0.30f)
        isWrong -> cs.error.copy(alpha = 0.12f)
        hintLevel == 3 -> cs.tertiary.copy(alpha = 0.45f)
        hintLevel == 2 -> cs.tertiary.copy(alpha = 0.28f)
        hintLevel == 1 -> cs.tertiary.copy(alpha = 0.10f)
        isSameValue -> cs.primary.copy(alpha = 0.18f)
        isRelated -> cs.primary.copy(alpha = 0.07f)
        else -> Color.Transparent
    }
    Box(
        Modifier
            .size(size)
            .background(bg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            // One spoken label per cell instead of its loose digits.
            .clearAndSetSemantics {
                contentDescription = description
                selected = isSelected
                role = Role.Button
                onClick { onClick(); true }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (cell.value != 0) {
            Text(
                text = cell.value.toString(),
                fontSize = valueSize,
                fontWeight = if (cell.given) FontWeight.SemiBold else FontWeight.Normal,
                color = when {
                    isWrong -> cs.error
                    cell.given -> cs.onSurface
                    else -> cs.primary
                },
            )
        } else if (cell.notes.isNotEmpty()) {
            Column(Modifier.fillMaxSize()) {
                for (nr in 0 until 3) Row(Modifier.weight(1f).fillMaxWidth()) {
                    for (nc in 0 until 3) {
                        val d = nr * 3 + nc + 1
                        Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                            val pencil = cell.notes[d]
                            if (pencil != null) {
                                val hl = d == highlightNote
                                Text(
                                    text = d.toString(),
                                    fontSize = noteSize,
                                    lineHeight = noteSize,
                                    fontWeight = if (hl) FontWeight.Bold else FontWeight.Normal,
                                    // A highlighted second-pencil note keeps its color so the mark isn't lost.
                                    color = if (hl && pencil == NoteColor.FIRST) cs.primary else pencilInk(pencil),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
