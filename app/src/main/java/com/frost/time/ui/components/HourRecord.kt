package com.frost.time.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.frost.time.data.HourlyUsage
import com.frost.time.ui.theme.Console
import java.util.concurrent.TimeUnit

/**
 * The signature: the day as one continuous band divided into 24 hour cells. Each cell rises
 * from a shared hairline floor in proportion to its share of the busiest hour, so a day
 * reads as one shape rather than 24 separate marks. The busiest hour is amber; other used
 * hours are cool blue; unused hours are the floor itself.
 *
 * Replaces the donut: screen time is a record over a day, not a share of a circle.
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
    val peakHour = hourlyBuckets.maxByOrNull { it.durationMs }?.hour ?: -1
    val peakMs = hourlyBuckets.maxByOrNull { it.durationMs }?.durationMs ?: 0L
    // All-zero buckets still return hour 0 from maxByOrNull; that is not a peak.
    val effectivePeakHour = if (peakMs > 0) peakHour else -1
    val activeHours = hourlyBuckets.count { it.durationMs > 0 }

    Column(modifier = modifier.fillMaxWidth()) {
        PanelLabel("Screen time, $rangeTitle".lowercase())

        Spacer(Modifier.height(4.dp))

        // The reading is the page's one loud thing: set huge, tight, on the ground itself.
        MeasuredText(
            value = formatHoursMinutes(hours, minutes),
            size = 76,
            lineHeight = 76,
            letterSpacing = -0.055f,
        )

        Spacer(Modifier.height(16.dp))

        HourBand(
            hourDurations = hourlyBuckets.toHourDurations(),
            highlightHour = effectivePeakHour,
        )

        Spacer(Modifier.height(8.dp))

        HourAxis()

        Spacer(Modifier.height(16.dp))
        Hairline()
        Spacer(Modifier.height(14.dp))

        // The record's three facts, in one row. This is what the duplicate chart used to say.
        Row(modifier = Modifier.fillMaxWidth()) {
            RecordFact(
                label = "Busiest hour",
                value = if (effectivePeakHour >= 0) formatHour(effectivePeakHour) else "none",
                accent = effectivePeakHour >= 0,
                modifier = Modifier.weight(1f),
            )
            RecordFact(
                label = "Peak",
                value = if (peakMs > 0) formatMinutes(peakMs) else "none",
                modifier = Modifier.weight(1f),
            )
            RecordFact(
                label = "Hours in use",
                value = "$activeHours/24",
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun RecordFact(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
) {
    Column(modifier = modifier) {
        PanelLabel(label)
        Spacer(Modifier.height(3.dp))
        MeasuredText(
            value = value,
            size = 13,
            color = if (accent) Console.Accent else Console.Ink2,
        )
    }
}
