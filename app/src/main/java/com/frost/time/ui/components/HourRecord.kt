package com.frost.time.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.frost.time.data.AppUsageInfo
import com.frost.time.data.HourlyUsage
import com.frost.time.ui.theme.Console
import com.frost.time.ui.theme.MeasuredStyle
import java.util.concurrent.TimeUnit

/**
 * The signature: a 24-hour record. Each hour is a hairline tick on the ground; the hours the
 * phone was in use are filled. It replaces the donut, because screen time is a record over
 * a day, not a share of a circle.
 *
 * Also acts as the summary: the reading, its unit, and when the day started and ended.
 */
@Composable
fun HourRecord(
    totalScreenTimeMs: Long,
    hourlyBuckets: List<HourlyUsage>,
    rangeTitle: String,
    modifier: Modifier = Modifier,
) {
    val hours = TimeUnit.MILLISECONDS.toHours(totalScreenTimeMs)
    val minutes = TimeUnit.MILLISECONDS.toMinutes(totalScreenTimeMs) % 60

    val firstHour = hourlyBuckets.firstOrNull { it.durationMs > 0 }?.hour
    val lastHour = hourlyBuckets.lastOrNull { it.durationMs > 0 }?.hour
    val maxHour = hourlyBuckets.maxOfOrNull { it.durationMs }?.coerceAtLeast(1L) ?: 1L

    // The record draws once, when its source changes.
    val fill by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 500),
        label = "recordFill",
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Column {
                PanelLabel("Screen time")
                Spacer(Modifier.height(6.dp))
                Reading(
                    value = formatHoursMinutes(hours, minutes),
                    size = 56,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                PanelLabel(rangeTitle)
                if (firstHour != null && lastHour != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${formatHour(firstHour)} to ${formatHour(lastHour + 1)}",
                        style = MeasuredStyle.copy(fontSize = 13.sp),
                        color = Console.Muted,
                    )
                }
            }
        }

        Spacer(Modifier.height(22.dp))

        // 24 ticks; heights carry the hour's share of the busiest hour.
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp),
        ) {
            val count = 24
            val gap = size.width / count
            val barWidth = (gap * 0.42f).coerceAtLeast(2.dp.toPx())
            val radius = CornerRadius(barWidth / 2f, barWidth / 2f)

            for (i in 0 until count) {
                val bucket = hourlyBuckets.getOrNull(i)
                val used = (bucket?.durationMs ?: 0L) > 0L
                val share = if (bucket != null) {
                    (bucket.durationMs.toFloat() / maxHour.toFloat()).coerceIn(0f, 1f)
                } else 0f

                // Empty hours keep a short baseline tick so the day reads as a continuous scale.
                val heightPx = if (used) {
                    (size.height * (0.18f + 0.82f * share)) * fill
                } else {
                    4.dp.toPx()
                }

                val x = gap * i + (gap - barWidth) / 2f
                drawRoundRect(
                    color = if (used) Console.Accent else Console.Rule,
                    topLeft = Offset(x, size.height - heightPx),
                    size = Size(barWidth, heightPx),
                    cornerRadius = radius,
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // Hour axis: only the ends are named, so the label face is not a grid of numbers.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("12 am", style = MaterialTheme.typography.labelSmall, color = Console.Muted)
            Text("6 am", style = MaterialTheme.typography.labelSmall, color = Console.Muted)
            Text("noon", style = MaterialTheme.typography.labelSmall, color = Console.Muted)
            Text("6 pm", style = MaterialTheme.typography.labelSmall, color = Console.Muted)
            Text("12 am", style = MaterialTheme.typography.labelSmall, color = Console.Muted)
        }
    }
}

/**
 * The record's scale legend: which app the amber hours belong to, and that the ticks are
 * hours. Kept separate so the summary screen can place it under the record.
 */
@Composable
fun HourRecordLegend(topApps: List<AppUsageInfo>, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(width = 10.dp, height = 3.dp)
                    .background(Console.Accent),
            )
            Spacer(Modifier.width(6.dp))
            Text("Hour in use", style = MaterialTheme.typography.labelSmall, color = Console.Muted)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(width = 10.dp, height = 3.dp)
                    .background(Console.Rule),
            )
            Spacer(Modifier.width(6.dp))
            Text("No use", style = MaterialTheme.typography.labelSmall, color = Console.Muted)
        }
        if (topApps.isNotEmpty()) {
            Text(
                text = "Most: ${topApps.first().appName}",
                style = MaterialTheme.typography.labelSmall,
                color = Console.Muted,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
            )
        }
    }
}

internal fun formatHoursMinutes(hours: Long, minutes: Long): String =
    if (hours > 0) "$hours h $minutes m" else "$minutes m"

internal fun formatHour(hour: Int): String {
    val h = ((hour % 24) + 24) % 24
    return when {
        h == 0 -> "12 am"
        h < 12 -> "$h am"
        h == 12 -> "noon"
        else -> "${h - 12} pm"
    }
}
