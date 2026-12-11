package com.dormail.sudoku.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dormail.sudoku.engine.Hint
import com.dormail.sudoku.engine.LogicSolver
import com.dormail.sudoku.engine.Technique
import com.dormail.sudoku.game.HintStage
import com.dormail.sudoku.game.HintUi

/** The teacher's card: the hint opens step by step, and can do the move for you. */
@Composable
fun HintPanel(
    hint: HintUi,
    onStage: (HintStage) -> Unit,
    onApply: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val text = hint.text
    var showHowTo by rememberSaveable(text.title) { mutableStateOf(false) }
    Card(
        modifier.fillMaxWidth().testTag("hint"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
    ) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(AppIcons.Lightbulb, contentDescription = null, Modifier.size(20.dp))
                Spacer(Modifier.size(8.dp))
                Text(text.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                TextButton(onClick = onClose) { Text("Close") }
            }
            Column(
                Modifier.heightIn(max = 200.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(text.nudge, style = MaterialTheme.typography.bodyMedium)
                if (hint.stage >= HintStage.WHERE) Text(text.where, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                if (hint.stage == HintStage.EXPLAIN) Text(text.explanation, style = MaterialTheme.typography.bodyMedium)
                if (showHowTo && text.howTo != null) {
                    Text(
                        "How it works: " + text.howTo,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f),
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (text.howTo != null && !showHowTo) {
                    TextButton(onClick = { showHowTo = true }) { Text("How it works") }
                }
                when (hint.stage) {
                    HintStage.NUDGE -> FilledTonalButton(onClick = { onStage(HintStage.WHERE) }) { Text("Where?") }
                    HintStage.WHERE -> FilledTonalButton(onClick = { onStage(HintStage.EXPLAIN) }) { Text("Explain") }
                    HintStage.EXPLAIN -> {}
                }
                if (hint.hint != Hint.Stuck) Button(onClick = onApply) { Text(applyLabel(hint.hint)) }
            }
        }
    }
}

private fun applyLabel(hint: Hint) = when (hint) {
    is Hint.WrongNumbers -> "Clear"
    is Hint.WrongNotes -> "Fix notes"
    is Hint.Move -> if (hint.step.isPlacement) "Fill in" else "Remove"
    Hint.Stuck -> ""
}

/** Which cells the board highlights for the hint at its current stage. */
fun boardHint(hint: HintUi?): BoardHint? {
    if (hint == null || hint.stage == HintStage.NUDGE) return null
    val explain = hint.stage == HintStage.EXPLAIN
    return when (val h = hint.hint) {
        is Hint.WrongNumbers -> BoardHint(focus = h.cells.toSet())
        is Hint.WrongNotes -> BoardHint(focus = h.cells.toSet())
        Hint.Stuck -> null
        is Hint.Move -> {
            val step = h.step
            fun cellsOf(units: List<Int>) = units.flatMap { LogicSolver.UNITS[it].toList() }.toSet()
            if (explain) {
                BoardHint(
                    area = cellsOf(step.units),
                    focus = step.pattern.toSet(),
                    targets = if (step.isPlacement) setOf(step.placement) else step.eliminations.keys,
                )
            } else {
                when (step.technique) {
                    Technique.NAKED_SINGLE -> BoardHint(focus = setOf(step.placement))
                    Technique.XY_WING, Technique.XYZ_WING -> BoardHint(focus = setOf(step.pattern.first()))
                    Technique.X_WING -> BoardHint(area = cellsOf(step.units.take(2)))
                    Technique.SWORDFISH -> BoardHint(area = cellsOf(step.units.take(3)))
                    else -> BoardHint(area = cellsOf(step.units.take(1)))
                }
            }
        }
    }
}
