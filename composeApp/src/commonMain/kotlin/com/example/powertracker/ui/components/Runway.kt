package com.example.powertracker.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.example.powertracker.ui.theme.PowerTheme

const val RunwayDays = 30
const val LowRunwayDays = 5

/**
 * How long the balance will last: one tick per day for the next 30 days, lit while there is
 * still power. Decorative to screen readers; put the number of days in text next to it.
 */
@Composable
fun Runway(daysLeft: Int?, modifier: Modifier = Modifier) {
    val colors = PowerTheme.colors
    var target by remember { mutableStateOf(0f) }
    LaunchedEffect(daysLeft) { target = (daysLeft ?: 0).coerceIn(0, RunwayDays).toFloat() }
    val lit by animateFloatAsState(target, tween(900, easing = FastOutSlowInEasing))
    val litColor = if (daysLeft != null && daysLeft <= LowRunwayDays) colors.low else colors.bolt

    Canvas(modifier.fillMaxWidth().height(36.dp).clearAndSetSemantics {}) {
        val tick = 4.dp.toPx()
        val step = (size.width - tick) / (RunwayDays - 1)
        repeat(RunwayDays) { day ->
            drawRoundRect(
                color = lerp(colors.panelTrack, litColor, (lit - day).coerceIn(0f, 1f)),
                topLeft = Offset(day * step, 0f),
                size = Size(tick, size.height),
                cornerRadius = CornerRadius(tick / 2)
            )
        }
    }
}
