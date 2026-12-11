package com.dormail.sudoku.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.dormail.sudoku.game.Settings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(settings: Settings, onChange: (Settings) -> Unit, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(AppIcons.Back, contentDescription = "Back") }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
        ) {
            SectionTitle("Highlighting")
            SettingRow(
                "Row, column and box",
                "Shade the cells that share a row, column or box with the selected cell.",
                settings.highlightRegion,
            ) { onChange(settings.copy(highlightRegion = it)) }
            SettingRow(
                "Same numbers",
                "Shade other cells with the selected number and bold it in notes.",
                settings.highlightSameNumbers,
            ) { onChange(settings.copy(highlightSameNumbers = it)) }

            SectionTitle("Checking")
            SettingRow(
                "Show mistakes",
                "Mark wrong numbers in red, count mistakes and lock correct numbers. " +
                    "When off, nothing tells you whether a number is right until the board is full.",
                settings.checkMistakes,
            ) { onChange(settings.copy(checkMistakes = it)) }

            SectionTitle("Helpers")
            SettingRow(
                "Remove notes automatically",
                "Placing a number removes it from the notes in its row, column and box.",
                settings.autoRemoveNotes,
            ) { onChange(settings.copy(autoRemoveNotes = it)) }
            SettingRow(
                "Numbers left",
                "Show on the number pad how many of each number are left, and grey out finished ones.",
                settings.showRemaining,
            ) { onChange(settings.copy(showRemaining = it)) }
            SettingRow(
                "Second pencil color",
                "Show the button that switches notes between gray and orange.",
                settings.secondPencil,
            ) { onChange(settings.copy(secondPencil = it)) }
            SettingRow("Timer", "Show the time spent on the puzzle.", settings.showTimer) {
                onChange(settings.copy(showTimer = it))
            }

            SectionTitle("Input")
            SettingRow(
                "Notes for finished numbers",
                "Keep a number's key usable in notes mode after all nine are placed, " +
                    "so you can still add or remove its notes.",
                settings.notesForFinished,
            ) { onChange(settings.copy(notesForFinished = it)) }
            SettingRow(
                "Long-press to lock a number",
                "Long-press a number key to lock it in, then tap cells to enter it, " +
                    "or to toggle its note in notes mode. Tap the key again to release it.",
                settings.longPressLock,
            ) { onChange(settings.copy(longPressLock = it)) }
            SettingRow(
                "Haptic feedback",
                "Vibrate on taps, when locking a number, on mistakes and when solved.",
                settings.haptics,
            ) { onChange(settings.copy(haptics = it)) }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    HorizontalDivider(Modifier.padding(top = 8.dp))
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
    )
}

@Composable
private fun SettingRow(title: String, description: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // The whole row toggles, so the switch itself takes no clicks.
        Switch(checked = checked, onCheckedChange = null)
    }
}
