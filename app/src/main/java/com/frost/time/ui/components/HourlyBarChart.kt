package com.frost.time.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.frost.time.data.HourlyUsage
import com.frost.time.ui.theme.Console
import com.frost.time.ui.theme.MeasuredStyle
import java.util.concurrent.TimeUnit

/**
 * The day's shape as a row of measured ticks, the peak hour called out. Opens the timeline,
 * so the whole card is the control.
 */
@Composable
fun HourlyBarChart(
    hourlyBuckets: List<HourlyUsage>,
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val peak = hourlyBuckets.maxByOrNull { it.durationMs }
    val peakMinutes = TimeUnit.MILLISECONDS.toMinutes(peak?.durationMs ?: 0L)
    val maxHour = hourlyBuckets.maxOfOrNull { it.durationMs }?.coerceAtLeast(1L) ?: 1L

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Activity timeline",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    color = Console.Ink,
                )
                Icon(
                    Icons.Rounded.ChevronRight,
                    contentDescription = "Open timeline",
                    tint = Console.Muted,
                    modifier = Modifier
                        .padding(start = 2.dp)
                        .size(16.dp),
                )
            }
            if (peakMinutes > 0) {
                Text(
                    text = "Peak ${formatHour(peak?.hour ?: 0)}, $peakMinutes m",
                    style = MeasuredStyle.copy(fontSize = 12.sp),
                    color = Console.Muted,
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
        ) {
            val gap = size.width / 24
            val barWidth = (gap * 0.42f).coerceAtLeast(2.dp.toPx())
            val radius = CornerRadius(barWidth / 2f, barWidth / 2f)

            hourlyBuckets.forEachIndexed { i, bucket ->
                val used = bucket.durationMs > 0
                val isPeak = bucket.hour == peak?.hour && used
                val heightPx = if (used) {
                    size.height * (0.15f + 0.85f * (bucket.durationMs.toFloat() / maxHour))
                } else {
                    3.dp.toPx()
                }
                drawRoundRect(
                    color = when {
                        isPeak -> Console.Accent
                        used -> Console.Cool.copy(alpha = 0.55f)
                        else -> Console.Rule
                    },
                    topLeft = Offset(gap * i + (gap - barWidth) / 2f, size.height - heightPx),
                    size = Size(barWidth, heightPx),
                    cornerRadius = radius,
                )
            }
        }

        Spacer(Modifier.height(8.dp))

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
