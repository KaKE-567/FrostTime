package com.frost.time.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.frost.time.ui.theme.Console
import com.frost.time.data.HourlyUsage

/**
 * The day as 24 full-height tracks with the measured hours rising from the floor.
 *
 * The empty tracks are drawn, not left blank: a quiet day then reads as a mostly-empty
 * grid rather than a number floating over nothing. One amber hour marks the peak (or the
 * chosen one); other used hours are cool blue.
 */
@Composable
fun HourBand(
    hourDurations: List<Long>,
    highlightHour: Int,
    modifier: Modifier = Modifier,
    height: Dp = 112.dp,
) {
    val maxDuration = hourDurations.maxOrNull()?.coerceAtLeast(1L) ?: 1L

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
    ) {
        val cell = size.width / 24f
        val innerGap = cell * 0.16f
        val barWidth = cell - innerGap
        val radius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
        val floor = 3.dp.toPx()

        drawRect(
            color = Console.Rule,
            topLeft = Offset(0f, size.height - floor),
            size = Size(size.width, floor),
        )

        for (hour in 0..23) {
            val left = cell * hour + innerGap / 2f
            // The track: the whole day, so the empty field is structure rather than void.
            drawRoundRect(
                color = Color.White.copy(alpha = 0.028f),
                topLeft = Offset(left, 0f),
                size = Size(barWidth, size.height - floor),
                cornerRadius = radius,
            )

            val duration = hourDurations.getOrElse(hour) { 0L }
            if (duration <= 0) continue

            val share = duration.toFloat() / maxDuration.toFloat()
            val barHeight = (size.height * (0.20f + 0.80f * share)).coerceAtLeast(floor * 3)
            drawRoundRect(
                color = if (hour == highlightHour) Console.Accent else Console.Cool.copy(alpha = 0.8f),
                topLeft = Offset(left, size.height - barHeight),
                size = Size(barWidth, barHeight),
                cornerRadius = radius,
            )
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
