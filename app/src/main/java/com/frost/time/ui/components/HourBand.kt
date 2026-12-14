package com.frost.time.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.frost.time.data.HourlyUsage
import com.frost.time.ui.theme.Console
import com.frost.time.ui.theme.ConsoleMotion

/**
 * The day as 24 full-height tracks with the measured hours rising from the floor.
 *
 * The empty tracks are drawn, not left blank: a quiet day then reads as a mostly-empty
 * grid rather than a number floating over nothing. One amber hour marks the peak (or the
 * chosen one); other used hours are cool blue.
 *
 * The bars grow from the floor once when the data arrives, and never re-animate on the
 * ten-second refresh — a record that twitches while you read it is worse than a still one.
 * Tapping a column selects its hour, which is how a person asks "what was happening then?"
 */
@Composable
fun HourBand(
    hourDurations: List<Long>,
    highlightHour: Int,
    modifier: Modifier = Modifier,
    height: Dp = 112.dp,
    onHourClick: ((Int) -> Unit)? = null,
    animateKey: Any? = null,
    highlightNoun: String = "Peak hour",
) {
    val maxDuration = hourDurations.maxOrNull()?.coerceAtLeast(1L) ?: 1L

    // Keyed on the caller's range identity: a range change replays the grow, but the
    // ten-second refresh of a live range — same key, new values — never does. A record
    // that twitches while you read it is worse than a still one.
    val grow = remember(animateKey) { Animatable(0f) }
    LaunchedEffect(animateKey) {
        grow.animateTo(1f, tween(ConsoleMotion.CHART_MS, easing = FastOutSlowInEasing))
    }

    val usedHours = hourDurations.count { it > 0 }
    val description = buildString {
        append("Hourly usage chart. $usedHours of 24 hours had use. ")
        if (highlightHour in 0..23 && hourDurations.getOrElse(highlightHour) { 0L } > 0) {
            append("$highlightNoun is ${formatHour(highlightHour)}.")
        }
        if (onHourClick != null) append(" Tap a column to select that hour.")
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .semantics { contentDescription = description }
            .then(
                if (onHourClick != null) {
                    Modifier.pointerInput(onHourClick) {
                        detectTapGestures { offset ->
                            val hour = ((offset.x / (size.width / 24f)).toInt()).coerceIn(0, 23)
                            onHourClick(hour)
                        }
                    }
                } else {
                    Modifier
                }
            ),
    ) {
        val cell = size.width / 24f
        val innerGap = cell * 0.16f
        val barWidth = cell - innerGap
        val radius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
        val floor = 3.dp.toPx()
        val floorY = size.height - floor

        // The floor rule: the instrument's zero, always drawn.
        drawRect(
            color = Console.Rule,
            topLeft = Offset(0f, floorY),
            size = Size(size.width, floor),
        )

        val progress = grow.value
        for (hour in 0..23) {
            val left = cell * hour + innerGap / 2f

            // The track: the whole day, so the empty field is structure rather than void.
            drawRoundRect(
                color = Color.White.copy(alpha = 0.028f),
                topLeft = Offset(left, 0f),
                size = Size(barWidth, floorY),
                cornerRadius = radius,
            )

            val duration = hourDurations.getOrElse(hour) { 0L }
            val selected = hour == highlightHour
            if (duration <= 0) {
                // An empty hour can still be selected. Without this tick the band would
                // show no amber at all and the reader would lose the column they tapped.
                if (selected) {
                    drawRoundRect(
                        color = Console.Accent,
                        topLeft = Offset(left, floorY),
                        size = Size(barWidth, floor),
                        cornerRadius = radius,
                    )
                }
                continue
            }

            val share = duration.toFloat() / maxDuration.toFloat()
            val fullHeight = (floorY * (0.20f + 0.80f * share)).coerceAtLeast(floor * 3)
            val barHeight = fullHeight * progress

            drawRoundRect(
                color = if (selected) Console.Accent else Console.Cool.copy(alpha = 0.72f),
                topLeft = Offset(left, size.height - barHeight),
                size = Size(barWidth, barHeight),
                cornerRadius = radius,
            )

            // The selected column gets a hairline cap so it is findable at a glance even
            // when its bar is short.
            if (selected) {
                drawRoundRect(
                    color = Console.Accent,
                    topLeft = Offset(left, size.height - barHeight - 1.5f.dp.toPx()),
                    size = Size(barWidth, 1.5f.dp.toPx()),
                    cornerRadius = radius,
                )
            }
        }
    }
}

/** The hour axis under a band: 12 am, 6 am, noon, 6 pm, 12 am. */
@Composable
fun HourAxis(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        for (label in listOf("12 am", "6 am", "noon", "6 pm", "12 am")) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = Console.Muted)
        }
    }
}

/** Buckets to plain durations; a band only needs the length of each hour. */
internal fun List<HourlyUsage>.toHourDurations(): List<Long> =
    (0..23).map { hour -> find { it.hour == hour }?.durationMs ?: 0L }
