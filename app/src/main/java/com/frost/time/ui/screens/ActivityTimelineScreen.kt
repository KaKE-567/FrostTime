package com.frost.time.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.frost.time.data.AppUsageInfo
import com.frost.time.data.HourlyUsage
import com.frost.time.ui.components.*
import com.frost.time.ui.theme.Console
import com.frost.time.ui.theme.ConsoleMotion
import com.frost.time.ui.theme.MeasuredStyle

/**
 * One range, hour by hour. The band is the picker: tapping a column selects its hour, and
 * the panel below says what that hour held. There is no separate row of 24 chips — the
 * band already answers "which hour" faster than a chip strip, and a second picker was the
 * main thing making this screen feel busy.
 *
 * Opening an app is a stack push, not a screen swap inside this one, so back from the app
 * returns here and back again returns to the dashboard, each step tracking the gesture.
 */
@Composable
fun ActivityTimelineScreen(
    rangeLabel: String,
    hourlyBuckets: List<HourlyUsage>,
    isRootActive: Boolean,
    onBack: () -> Unit,
    onSelectApp: (AppUsageInfo) -> Unit = {},
    onLaunchApp: (String) -> Unit = {},
    onToggleFreeze: (String, Boolean) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    val peakBucket = remember(hourlyBuckets) { hourlyBuckets.maxByOrNull { it.durationMs } }
    // maxByOrNull returns hour 0 for an all-zero day; treat that as "no peak".
    val peakHour = if ((peakBucket?.durationMs ?: 0L) > 0) peakBucket!!.hour else -1
    // Keyed on the peak hour, not the bucket list: the list is a fresh object on every
    // 10-second refresh, and re-keying on it would yank the reader back to the peak
    // while they were inspecting another hour.
    var selectedHour by remember(peakHour) { mutableIntStateOf(if (peakHour >= 0) peakHour else 12) }
    val activeBucket = hourlyBuckets.find { it.hour == selectedHour } ?: HourlyUsage(selectedHour, 0L, 0f)

    FrostField(modifier) {
        Scaffold(
        modifier = Modifier.fillMaxSize(),
        // Opaque field behind, so this screen slides over the dashboard instead of
        // ghosting through it during the back gesture.
        containerColor = Color.Transparent,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Console.Muted)
                }
                Column {
                    Text(
                        text = "Hour by hour",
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
                        MeasuredText(
                            value = formatHourRange(peakBucket.hour),
                            size = 13,
                            color = Console.Muted,
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                    }
                }
            }

            item { Hairline() }

            // The band is the picker.
            item {
                ConsolePanel(modifier = Modifier.padding(vertical = 14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PanelLabel("Tap an hour")
                        MeasuredText(
                            value = formatHour(selectedHour),
                            size = 13,
                            color = Console.Accent,
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    HourBand(
                        hourDurations = hourlyBuckets.toHourDurations(),
                        highlightHour = selectedHour,
                        height = 120.dp,
                        onHourClick = { selectedHour = it },
                        highlightNoun = "Selected hour",
                    )
                    Spacer(Modifier.height(8.dp))
                    HourAxis()
                }
            }

            // What the hour held.
            item {
                ConsolePanel(
                    modifier = Modifier
                        .padding(top = 10.dp)
                        .animateContentSize(tween(ConsoleMotion.EXPAND_MS)),
                ) {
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
                        trailing = activeBucket.topApps.size.let {
                            if (it == 1) "1 app" else "$it apps"
                        },
                    )
                    Hairline()
                }
            }

            if (activeBucket.topApps.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            // On a day with nothing recorded at all, "the screen was off"
                            // for whichever hour you tap is true but unhelpful; say the
                            // day is empty once instead.
                            text = if (peakHour < 0) "Nothing measured" else "The screen was off",
                            style = MaterialTheme.typography.titleSmall,
                            color = Console.Ink2,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (peakHour < 0) {
                                "No screen time was recorded for this range. FrostTime reads the record; it does not watch."
                            } else {
                                "No app was in the foreground between ${formatHourRange(selectedHour)}."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Console.Muted,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            } else {
                itemsIndexed(activeBucket.topApps, key = { _, it -> it.packageName }) { index, appItem ->
                    AppUsageRow(
                        item = appItem,
                        index = index,
                        isRootActive = isRootActive,
                        onAppClick = onSelectApp,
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
}
