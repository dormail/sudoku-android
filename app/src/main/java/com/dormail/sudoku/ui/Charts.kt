package com.dormail.sudoku.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** One series of a bar chart: a value per slot, drawn side by side with the other series. */
class BarSeries(val name: String, val values: List<Float>, val color: Color)

/**
 * Bar chart drawn on a Canvas. Every series has a value per slot; [labels] name the slots
 * (empty strings are skipped), [valueText] gives the text above a bar (null for none).
 * [description] is read out by screen readers instead of the drawing.
 */
@Composable
fun BarChart(
    series: List<BarSeries>,
    labels: List<String>,
    description: String,
    modifier: Modifier = Modifier,
    height: Dp = 160.dp,
    maxValue: Float? = null,
    valueText: (series: Int, slot: Int) -> String? = { _, _ -> null },
) {
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val valueStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurface)
    val axis = MaterialTheme.colorScheme.outlineVariant
    Canvas(
        modifier
            .fillMaxWidth()
            .height(height)
            .semantics { contentDescription = description },
    ) {
        val slots = labels.size
        if (slots == 0) return@Canvas
        val labelHeight = measurer.measure("0", labelStyle).size.height.toFloat()
        val valueHeight = measurer.measure("0", valueStyle).size.height.toFloat()
        val top = valueHeight + 2.dp.toPx()
        val bottom = size.height - labelHeight - 4.dp.toPx()
        val max = (maxValue ?: series.flatMap { it.values }.maxOrNull() ?: 0f).coerceAtLeast(1e-6f)
        val slotWidth = size.width / slots
        val groupWidth = slotWidth * if (slots > 12) 0.8f else 0.6f
        val barWidth = groupWidth / series.size
        drawLine(axis, Offset(0f, bottom), Offset(size.width, bottom), 1.dp.toPx())

        for (slot in 0 until slots) {
            val groupLeft = slot * slotWidth + (slotWidth - groupWidth) / 2
            series.forEachIndexed { s, ser ->
                val v = ser.values.getOrElse(slot) { 0f }
                val h = (bottom - top) * (v / max).coerceIn(0f, 1f)
                val left = groupLeft + s * barWidth
                if (h > 0f) {
                    drawRoundRect(
                        ser.color,
                        topLeft = Offset(left + barWidth * 0.06f, bottom - h),
                        size = Size(barWidth * 0.88f, h),
                        cornerRadius = CornerRadius(minOf(4.dp.toPx(), barWidth / 3)),
                    )
                }
                valueText(s, slot)?.let { text ->
                    drawCentered(measurer, text, valueStyle, left + barWidth / 2, bottom - h - valueHeight - 1.dp.toPx())
                }
            }
            val label = labels[slot]
            if (label.isNotEmpty()) drawCentered(measurer, label, labelStyle, slot * slotWidth + slotWidth / 2, bottom + 3.dp.toPx())
        }
    }
}

/**
 * Line chart of [values] in order, with dots, a light area below the line and the lowest and
 * highest value labeled via [format].
 */
@Composable
fun LineChart(
    values: List<Float>,
    description: String,
    format: (Float) -> String,
    modifier: Modifier = Modifier,
    height: Dp = 160.dp,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val grid = MaterialTheme.colorScheme.outlineVariant
    Canvas(
        modifier
            .fillMaxWidth()
            .height(height)
            .semantics { contentDescription = description },
    ) {
        if (values.isEmpty()) return@Canvas
        val maxV = values.max()
        val minV = values.min()
        val maxText = measurer.measure(format(maxV), labelStyle)
        val minText = measurer.measure(format(minV), labelStyle)
        val left = maxOf(maxText.size.width, minText.size.width) + 8.dp.toPx()
        val top = maxText.size.height / 2f
        val bottom = size.height - minText.size.height / 2f
        val range = (maxV - minV).takeIf { it > 0f } ?: 1f
        fun y(v: Float) = bottom - (bottom - top) * (v - minV) / range
        fun x(i: Int) = if (values.size == 1) (left + size.width) / 2 else left + (size.width - left - 4.dp.toPx()) * i / (values.size - 1)

        drawLine(grid, Offset(left, y(maxV)), Offset(size.width, y(maxV)), 1.dp.toPx())
        drawLine(grid, Offset(left, y(minV)), Offset(size.width, y(minV)), 1.dp.toPx())
        drawText(maxText, topLeft = Offset(0f, y(maxV) - maxText.size.height / 2f))
        if (maxV != minV) drawText(minText, topLeft = Offset(0f, y(minV) - minText.size.height / 2f))

        val line = Path().apply {
            values.forEachIndexed { i, v -> if (i == 0) moveTo(x(i), y(v)) else lineTo(x(i), y(v)) }
        }
        if (values.size > 1) {
            val area = Path().apply {
                addPath(line)
                lineTo(x(values.lastIndex), bottom)
                lineTo(x(0), bottom)
                close()
            }
            drawPath(area, color.copy(alpha = 0.12f))
            drawPath(line, color, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        values.forEachIndexed { i, v -> drawCircle(color, 3.dp.toPx(), Offset(x(i), y(v))) }
    }
}

@Composable
fun ChartLegend(series: List<BarSeries>, modifier: Modifier = Modifier) {
    Row(modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        for (s in series) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).background(s.color, RoundedCornerShape(3.dp)))
                Spacer(Modifier.width(6.dp))
                Text(s.name, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

private fun DrawScope.drawCentered(measurer: TextMeasurer, text: String, style: TextStyle, centerX: Float, top: Float) {
    val layout = measurer.measure(text, style)
    val x = (centerX - layout.size.width / 2f).coerceIn(0f, (size.width - layout.size.width).coerceAtLeast(0f))
    drawText(layout, topLeft = Offset(x, top.coerceAtLeast(0f)))
}
