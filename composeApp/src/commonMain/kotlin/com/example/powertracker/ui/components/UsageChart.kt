package com.example.powertracker.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.powertracker.ui.theme.PowerTheme
import com.example.powertracker.ui.theme.tabular
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

/**
 * @param label how the bar is named when it is selected, e.g. "14:00 to 15:00"
 * @param kwh null when there is no reading, which draws a gap rather than a zero
 * @param tick text for the axis under this bar, if it should have any
 */
data class UsageBar(val label: String, val kwh: Float?, val tick: String? = null)

/**
 * Bar chart of energy use. Touching or dragging across it picks out one bar and shows that
 * bar's reading in the header in place of the total.
 */
@Composable
fun UsageChart(
    title: String,
    total: String,
    bars: List<UsageBar>,
    emptyText: String,
    modifier: Modifier = Modifier,
    plotHeight: Dp = 120.dp,
) {
    var selected by remember(bars) { mutableStateOf<Int?>(null) }
    val selectedBar = selected?.let(bars::getOrNull)
    val max = bars.maxOfOrNull { it.kwh ?: 0f } ?: 0f

    Column(modifier.padding(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = selectedBar?.label ?: title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = when {
                    selectedBar == null -> total
                    selectedBar.kwh == null -> "No reading"
                    else -> formatKwh(selectedBar.kwh.toDouble())
                },
                style = MaterialTheme.typography.titleMedium.tabular
            )
        }
        Spacer(Modifier.height(16.dp))
        if (max <= 0f) {
            Text(
                text = emptyText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            BarPlot(
                bars = bars,
                axisMax = niceCeiling(max),
                selected = selected,
                onSelect = { selected = it },
                plotHeight = plotHeight,
                modifier = Modifier.semantics {
                    val peak = bars.maxBy { it.kwh ?: 0f }
                    contentDescription =
                        "$title, $total. Highest: ${peak.label}, ${formatKwh((peak.kwh ?: 0f).toDouble())}."
                }
            )
        }
    }
}

@Composable
private fun BarPlot(
    bars: List<UsageBar>,
    axisMax: Float,
    selected: Int?,
    onSelect: (Int?) -> Unit,
    plotHeight: Dp,
    modifier: Modifier,
) {
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.tabular
        .copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val barColor = PowerTheme.colors.chart
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val zeroColor = MaterialTheme.colorScheme.outline

    val currentSelected by rememberUpdatedState(selected)

    Canvas(
        modifier
            .fillMaxWidth()
            .height(plotHeight + 36.dp)
            .pointerInput(bars) {
                detectTapGestures { offset ->
                    val index = barAt(offset.x, size.width, bars.size)
                    onSelect(if (index == currentSelected) null else index)
                }
            }
            .pointerInput(bars) {
                detectHorizontalDragGestures(
                    onDragEnd = { onSelect(null) },
                    onDragCancel = { onSelect(null) },
                ) { change, _ ->
                    change.consume()
                    onSelect(barAt(change.position.x, size.width, bars.size))
                }
            }
    ) {
        val top = 16.dp.toPx()
        val base = top + plotHeight.toPx()
        val hairline = 1.dp.toPx()
        val slot = size.width / bars.size
        val barWidth = (slot - 2.dp.toPx()).coerceIn(1f, 24.dp.toPx())
        val radius = CornerRadius(minOf(4.dp.toPx(), barWidth / 2))

        // The scale: a line at the top of the axis with its value, and the baseline.
        drawLine(gridColor, Offset(0f, top), Offset(size.width, top), hairline)
        drawLine(gridColor, Offset(0f, base), Offset(size.width, base), hairline)
        val scale = measurer.measure("${axisLabel(axisMax)} kWh", labelStyle)
        drawText(scale, topLeft = Offset(0f, top - scale.size.height - 2.dp.toPx()))

        bars.forEachIndexed { index, bar ->
            val center = (index + 0.5f) * slot
            val left = center - barWidth / 2
            val alpha = if (selected == null || selected == index) 1f else 0.35f
            val kwh = bar.kwh
            if (kwh != null && kwh > 0f) {
                val height = (kwh / axisMax * (base - top)).coerceAtLeast(2.dp.toPx())
                val shape = Path().apply {
                    addRoundRect(
                        RoundRect(
                            rect = Rect(Offset(left, base - height), Size(barWidth, height)),
                            topLeft = radius,
                            topRight = radius,
                        )
                    )
                }
                drawPath(shape, barColor, alpha = alpha)
            } else if (kwh != null) {
                drawRect(
                    color = zeroColor,
                    topLeft = Offset(left, base - 2.dp.toPx()),
                    size = Size(barWidth, 2.dp.toPx()),
                    alpha = alpha
                )
            }
            bar.tick?.let { tick ->
                val text = measurer.measure(tick, labelStyle)
                val x = (center - text.size.width / 2).coerceIn(0f, size.width - text.size.width)
                drawText(text, topLeft = Offset(x, base + 6.dp.toPx()))
            }
        }
    }
}

private fun barAt(x: Float, width: Int, count: Int): Int =
    (x / width * count).toInt().coerceIn(0, count - 1)

/** Rounds up to a clean number for the top of the axis. */
internal fun niceCeiling(value: Float): Float {
    val magnitude = 10f.pow(floor(log10(value)))
    val step = listOf(1f, 1.5f, 2f, 3f, 4f, 5f, 6f, 8f, 10f).first { value <= it * magnitude * 1.0001f }
    return step * magnitude
}

private fun axisLabel(value: Float): String =
    formatNumber(value.toDouble(), 3).trimEnd('0').trimEnd('.')
