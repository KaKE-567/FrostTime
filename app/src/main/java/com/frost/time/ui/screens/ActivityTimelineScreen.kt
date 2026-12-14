package com.frost.time.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.frost.time.data.AppUsageInfo
import com.frost.time.data.HourlyUsage
import com.frost.time.ui.components.*
import com.frost.time.ui.theme.Console
import com.frost.time.ui.theme.ConsoleShape
import com.frost.time.ui.theme.MeasuredStyle
import java.util.concurrent.TimeUnit

@Composable
fun ActivityTimelineScreen(
    rangeLabel: String,
    hourlyBuckets: List<HourlyUsage>,
    isRootActive: Boolean,
    onBack: () -> Unit,
    onLaunchApp: (String) -> Unit = {},
    onToggleFreeze: (String, Boolean) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    BackHandler { onBack() }

    var selectedAppForDetail by remember { mutableStateOf<AppUsageInfo?>(null) }

    if (selectedAppForDetail != null) {
        AppDetailScreen(
            appInfo = selectedAppForDetail!!,
            rangeLabel = rangeLabel,
            hourlyBuckets = hourlyBuckets,
            onBack = { selectedAppForDetail = null },
            onLaunchApp = onLaunchApp,
            onToggleFreeze = { pkg, freeze ->
                onToggleFreeze(pkg, freeze)
                selectedAppForDetail = selectedAppForDetail?.copy(isSuspended = freeze)
            },
        )
        return
    }

    val peakBucket = remember(hourlyBuckets) { hourlyBuckets.maxByOrNull { it.durationMs } }
    var selectedHour by remember(hourlyBuckets) { mutableIntStateOf(peakBucket?.hour ?: 12) }
    val activeBucket = hourlyBuckets.find { it.hour == selectedHour } ?: HourlyUsage(selectedHour, 0L, 0f)
    val maxDuration = hourlyBuckets.maxOfOrNull { it.durationMs }?.coerceAtLeast(1L) ?: 1L

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Console.Paper,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Console.Muted)
                }
                Column {
                    Text(
                        text = "Activity timeline",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        color = Console.Ink,
                    )
                    Text(
                        text = rangeLabel,
                        style = MeasuredStyle.copy(fontSize = 12.sp),
                        color = Console.Muted,
                    )
                }
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp),
        ) {
            // The peak, stated as a reading rather than a highlighted card.
            item {
                Row(
                    modifier = Modifier.padding(top = 8.dp, bottom = 16.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Column {
                        PanelLabel("Busiest hour")
                        Spacer(Modifier.height(6.dp))
                        if ((peakBucket?.durationMs ?: 0L) > 0) {
                            Reading(value = formatMinutes(peakBucket?.durationMs ?: 0L), size = 34)
                        } else {
                            Text("No activity", style = MaterialTheme.typography.bodyMedium, color = Console.Muted)
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    if (peakBucket != null && peakBucket.durationMs > 0) {
                        Text(
                            text = formatHourRange(peakBucket.hour),
                            style = MeasuredStyle.copy(fontSize = 13.sp),
                            color = Console.Muted,
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                    }
                }
            }

            item { Hairline() }

            // The same tick record, now a picker.
            item {
                ConsolePanel(modifier = Modifier.padding(vertical = 14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PanelLabel("Tap an hour")
                        Text(
                            text = formatHour(selectedHour),
                            style = MeasuredStyle.copy(fontSize = 13.sp),
                            color = Console.Accent,
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp),
                    ) {
                        val gap = size.width / 24
                        val barWidth = (gap * 0.5f).coerceAtLeast(2.dp.toPx())
                        val radius = CornerRadius(barWidth / 2f, barWidth / 2f)
                        hourlyBuckets.forEachIndexed { i, bucket ->
                            val used = bucket.durationMs > 0
                            val isSelected = bucket.hour == selectedHour
                            val heightPx = if (used) {
                                size.height * (0.12f + 0.88f * (bucket.durationMs.toFloat() / maxDuration))
                            } else {
                                3.dp.toPx()
                            }
                            drawRoundRect(
                                color = when {
                                    isSelected -> Console.Accent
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
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("12 am", style = MaterialTheme.typography.labelSmall, color = Console.Muted)
                        Text("6 am", style = MaterialTheme.typography.labelSmall, color = Console.Muted)
                        Text("noon", style = MaterialTheme.typography.labelSmall, color = Console.Muted)
                        Text("6 pm", style = MaterialTheme.typography.labelSmall, color = Console.Muted)
                        Text("12 am", style = MaterialTheme.typography.labelSmall, color = Console.Muted)
                    }
                }
            }

            // Hour chips, the chosen one on amber.
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    hourlyBuckets.forEach { b ->
                        val selected = b.hour == selectedHour
                        val used = b.durationMs > 0
                        Text(
                            text = formatHour(b.hour),
                            modifier = Modifier
                                .background(
                                    when {
                                        selected -> Console.Accent
                                        used -> Console.CoolSoft
                                        else -> Console.Paper2
                                    },
                                    ConsoleShape.chip,
                                )
                                .clickable { selectedHour = b.hour }
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            style = MeasuredStyle.copy(fontSize = 11.sp),
                            color = if (selected) Console.AccentInk else Console.Ink2,
                            maxLines = 1,
                        )
                    }
                }
            }

            // What the hour held.
            item {
                ConsolePanel {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            PanelLabel("Screen time, ${formatHourRange(selectedHour)}")
                            Spacer(Modifier.height(6.dp))
                            Reading(value = formatExactTime(activeBucket.durationMs), size = 26)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            PanelLabel("Unlocks")
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "${activeBucket.unlockCount}",
                                style = MeasuredStyle.copy(fontSize = 26.sp),
                                color = Console.Ink,
                            )
                        }
                    }
                }
            }

            item {
                Column(Modifier.padding(top = 18.dp)) {
                    SectionHead(
                        title = "Apps at ${formatHour(selectedHour)}",
                        trailing = "${activeBucket.topApps.size} apps",
                    )
                    Hairline()
                }
            }

            if (activeBucket.topApps.isEmpty()) {
                item {
                    Text(
                        text = "No use in this hour. The screen was off.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Console.Muted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                    )
                }
            } else {
                itemsIndexed(activeBucket.topApps, key = { _, it -> it.packageName }) { index, appItem ->
                    AppUsageRow(
                        item = appItem,
                        index = index,
                        isRootActive = isRootActive,
                        onAppClick = { selectedAppForDetail = it },
                        onLaunchApp = onLaunchApp,
                        onToggleFreeze = onToggleFreeze,
                    )
                    if (index != activeBucket.topApps.lastIndex) Hairline()
                }
            }

            item { Spacer(Modifier.height(32.dp)) }
        }
    }
}

private fun formatHourRange(hour: Int): String {
    val next = (hour + 1) % 24
    return "${formatHour(hour)} to ${formatHour(next)}"
}

private fun formatMinutes(durationMs: Long): String {
    val mins = TimeUnit.MILLISECONDS.toMinutes(durationMs)
    return if (mins > 0) "${mins}m" else "< 1m"
}

private fun formatExactTime(durationMs: Long): String {
    val mins = TimeUnit.MILLISECONDS.toMinutes(durationMs)
    val secs = TimeUnit.MILLISECONDS.toSeconds(durationMs) % 60
    return when {
        mins > 0 -> "${mins}m ${secs}s"
        secs > 0 -> "${secs}s"
        else -> "0s"
    }
}
