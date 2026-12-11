package com.dormail.sudoku.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.dormail.sudoku.engine.Difficulty
import com.dormail.sudoku.game.GameRecord
import com.dormail.sudoku.game.StatsSummary
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(records: List<GameRecord>, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val summary = remember(records) { StatsSummary.of(records) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Statistics") },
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.widthIn(max = 640.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (summary.played == 0) {
                    Text(
                        "No finished games yet. Solve or start a few puzzles and your statistics show up here.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 32.dp),
                    )
                } else {
                    Overview(summary)
                    WinRateCard(summary)
                    AverageTimeCard(summary)
                    TableCard(summary)
                    SolveTimesCard(summary)
                    TimeOfDayCard(summary)
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun Overview(s: StatsSummary) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Tile("Games", s.played.toString(), "${s.won} won")
            Tile("Win rate", percent(s.winRate), "${s.played - s.won} given up")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Tile("Win streak", s.currentStreak.toString(), "best ${s.bestStreak}")
            Tile("Time played", formatDuration(s.totalSeconds), "${s.hintsUsed} hints used")
        }
    }
}

@Composable
private fun RowScope.Tile(label: String, value: String, detail: String) {
    Card(
        Modifier.weight(1f),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
            Text(detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ChartCard(title: String, subtitle: String? = null, content: @Composable () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            subtitle?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

private val shortLabels = mapOf(
    Difficulty.EASY to "Easy", Difficulty.MEDIUM to "Med", Difficulty.HARD to "Hard",
    Difficulty.EXPERT to "Exp", Difficulty.EXTREME to "Ext",
)

@Composable
private fun WinRateCard(s: StatsSummary) {
    val per = s.perDifficulty
    ChartCard("Win rate by difficulty", "Games given up count as lost.") {
        BarChart(
            series = listOf(BarSeries("Win rate", per.map { (it.winRate ?: 0.0).toFloat() }, MaterialTheme.colorScheme.primary)),
            labels = per.map { shortLabels.getValue(it.difficulty) },
            maxValue = 1f,
            valueText = { _, i -> per[i].winRate?.let { "${percent(it)} of ${per[i].played}" } },
            description = per.joinToString { "${it.difficulty.label}: ${percent(it.winRate)} of ${it.played}" },
        )
    }
}

@Composable
private fun AverageTimeCard(s: StatsSummary) {
    val per = s.perDifficulty
    ChartCard("Average solve time", "Won games only.") {
        BarChart(
            series = listOf(BarSeries("Average", per.map { (it.avgSeconds ?: 0L).toFloat() }, MaterialTheme.colorScheme.tertiary)),
            labels = per.map { shortLabels.getValue(it.difficulty) },
            valueText = { _, i -> per[i].avgSeconds?.let(::formatTime) },
            description = per.joinToString { "${it.difficulty.label}: ${it.avgSeconds?.let(::formatTime) ?: "no wins"}" },
        )
    }
}

@Composable
private fun TableCard(s: StatsSummary) {
    ChartCard("By difficulty", "Times are for won games; errors are mistakes per won game.") {
        val header = MaterialTheme.typography.labelMedium
        val body = MaterialTheme.typography.bodyMedium
        Column {
            TableRow(listOf("", "Played", "Won", "Avg", "Best", "Errors"), header, MaterialTheme.colorScheme.onSurfaceVariant)
            for (d in s.perDifficulty) {
                TableRow(
                    listOf(
                        d.difficulty.label,
                        d.played.toString(),
                        d.won.toString(),
                        d.avgSeconds?.let(::formatTime) ?: "–",
                        d.bestSeconds?.let(::formatTime) ?: "–",
                        d.avgMistakes?.let { "%.1f".format(it) } ?: "–",
                    ),
                    body,
                    MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun TableRow(cells: List<String>, style: androidx.compose.ui.text.TextStyle, color: androidx.compose.ui.graphics.Color) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        cells.forEachIndexed { i, text ->
            Text(
                text,
                style = style,
                color = color,
                maxLines = 1,
                textAlign = if (i == 0) TextAlign.Start else TextAlign.End,
                modifier = Modifier.weight(if (i == 0) 1.5f else 1f),
            )
        }
    }
}

@Composable
private fun SolveTimesCard(s: StatsSummary) {
    val withWins = s.perDifficulty.filter { it.times.isNotEmpty() }
    if (withWins.isEmpty()) return
    var chosen by rememberSaveable { mutableStateOf(withWins.last().difficulty) }
    val stats = withWins.firstOrNull { it.difficulty == chosen } ?: withWins.last()
    val times = stats.times.takeLast(30)
    ChartCard("Solve times", "Your last ${times.size} won ${stats.difficulty.label} games, oldest first.") {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (d in withWins) {
                FilterChip(
                    selected = d.difficulty == stats.difficulty,
                    onClick = { chosen = d.difficulty },
                    label = { Text(d.difficulty.label) },
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        LineChart(
            values = times.map { it.toFloat() },
            format = { formatTime(it.roundToInt().toLong()) },
            description = "Solve times: " + times.joinToString { formatTime(it) },
        )
    }
}

@Composable
private fun TimeOfDayCard(s: StatsSummary) {
    val series = listOf(
        BarSeries("Started", s.startHours.map { it.toFloat() }, MaterialTheme.colorScheme.secondary),
        BarSeries("Solved", s.finishHours.map { it.toFloat() }, MaterialTheme.colorScheme.primary),
    )
    ChartCard("Time of day", "When you start games and when you solve them, by hour.") {
        BarChart(
            series = series,
            labels = (0 until 24).map { if (it % 3 == 0) it.toString() else "" },
            height = 140.dp,
            description = (0 until 24).filter { s.startHours[it] + s.finishHours[it] > 0 }
                .joinToString { "$it:00 ${s.startHours[it]} started, ${s.finishHours[it]} solved" },
        )
        ChartLegend(series)
    }
}

private fun percent(rate: Double?) = rate?.let { "${(it * 100).roundToInt()}%" } ?: "–"

private fun formatDuration(seconds: Long): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    return if (h > 0) "${h}h ${m}m" else "${m}m"
}
