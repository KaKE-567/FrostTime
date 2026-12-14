package com.frost.time.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Launch
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.frost.time.data.AppUsageInfo
import com.frost.time.data.HourlyUsage
import com.frost.time.ui.components.*
import com.frost.time.ui.theme.Console
import com.frost.time.ui.theme.ConsoleShape
import com.frost.time.ui.theme.MeasuredStyle
import java.util.concurrent.TimeUnit

@Composable
fun AppDetailScreen(
    appInfo: AppUsageInfo,
    rangeLabel: String,
    hourlyBuckets: List<HourlyUsage>,
    onBack: () -> Unit,
    onLaunchApp: (String) -> Unit,
    onToggleFreeze: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val heroIcon = remember(appInfo.packageName, appInfo.icon) {
        appInfo.icon?.toBitmap(144, 144)?.asImageBitmap()
    }

    val appHourlyUsage = remember(appInfo.packageName, hourlyBuckets) {
        (0..23).map { hour ->
            hourlyBuckets.find { it.hour == hour }
                ?.topApps?.find { it.packageName == appInfo.packageName }?.durationMs ?: 0L
        }
    }
    val maxAppHourly = remember(appHourlyUsage) {
        appHourlyUsage.maxOrNull()?.coerceAtLeast(1L) ?: 1L
    }
    val peakHour = remember(appHourlyUsage) {
        val maxVal = appHourlyUsage.maxOrNull() ?: 0L
        if (maxVal > 0) appHourlyUsage.indexOf(maxVal) else -1
    }
    val initialHour = if (peakHour >= 0) peakHour else 12
    var selectedHour by remember { mutableIntStateOf(initialHour) }
    val selectedHourDuration = appHourlyUsage.getOrElse(selectedHour) { 0L }
    val activeHours = remember(appHourlyUsage) { appHourlyUsage.count { it > 0 } }
    val avgPerActiveHour = remember(appInfo.durationMs, activeHours) {
        if (activeHours > 0) appInfo.durationMs / activeHours else 0L
    }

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
                Column(Modifier.weight(1f)) {
                    Text(
                        text = appInfo.appName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        color = Console.Ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = rangeLabel,
                        style = MeasuredStyle.copy(fontSize = 12.sp),
                        color = Console.Muted,
                    )
                }
                IconButton(onClick = { onLaunchApp(appInfo.packageName) }) {
                    Icon(Icons.AutoMirrored.Rounded.Launch, contentDescription = "Open app", tint = Console.Muted)
                }
                IconButton(onClick = { openSystemSettings(context, appInfo.packageName) }) {
                    Icon(Icons.Rounded.Settings, contentDescription = "System settings", tint = Console.Muted)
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
            // The reading first: what this app took, and its share.
            item {
                Row(
                    modifier = Modifier.padding(top = 8.dp, bottom = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .background(Console.Paper3, MarkShape)
                            .border(1.dp, Console.Rule, MarkShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (heroIcon != null) {
                            Image(heroIcon, contentDescription = appInfo.appName, modifier = Modifier.size(32.dp))
                        } else {
                            Text(
                                text = appInfo.appName.take(1).lowercase(),
                                style = MaterialTheme.typography.titleLarge,
                                color = Console.Cool,
                            )
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Reading(value = formatDurationFull(appInfo.durationMs), size = 36)
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StateChip("${(appInfo.percentage * 100).toInt()}% of screen time", Console.Cool)
                            if (appInfo.isSuspended) StateChip("frozen", Console.Bad)
                        }
                    }
                }
            }

            item { Hairline() }

            // The same tick record, for this one app.
            item {
                ConsolePanel(modifier = Modifier.padding(vertical = 14.dp)) {
                    PanelLabel("Use in each hour")
                    Spacer(Modifier.height(12.dp))
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                    ) {
                        val gap = size.width / 24
                        val barWidth = (gap * 0.42f).coerceAtLeast(2.dp.toPx())
                        val radius = CornerRadius(barWidth / 2f, barWidth / 2f)
                        for (hour in 0..23) {
                            val dur = appHourlyUsage[hour]
                            val used = dur > 0
                            val heightPx = if (used) {
                                size.height * (0.15f + 0.85f * (dur.toFloat() / maxAppHourly))
                            } else {
                                3.dp.toPx()
                            }
                            drawRoundRect(
                                color = when {
                                    hour == selectedHour -> Console.Accent
                                    used -> Console.Cool.copy(alpha = 0.55f)
                                    else -> Console.Rule
                                },
                                topLeft = Offset(gap * hour + (gap - barWidth) / 2f, size.height - heightPx),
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

            // Hour picker: the chosen one on amber, hours with use on the cool tint.
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    (0..23).forEach { h ->
                        val used = appHourlyUsage[h] > 0
                        val selected = h == selectedHour
                        Text(
                            text = formatHour(h),
                            modifier = Modifier
                                .background(
                                    when {
                                        selected -> Console.Accent
                                        used -> Console.CoolSoft
                                        else -> Console.Paper2
                                    },
                                    ConsoleShape.chip,
                                )
                                .border(
                                    1.dp,
                                    when {
                                        selected -> Console.Accent
                                        used -> Console.Cool.copy(alpha = 0.4f)
                                        else -> Console.Rule
                                    },
                                    ConsoleShape.chip,
                                )
                                .clickable { selectedHour = h }
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            style = MeasuredStyle.copy(fontSize = 11.sp),
                            color = if (selected) Console.AccentInk else Console.Ink2,
                            maxLines = 1,
                        )
                    }
                }
            }

            item {
                ConsolePanel {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            PanelLabel(formatHourRange(selectedHour))
                            Spacer(Modifier.height(6.dp))
                            if (selectedHourDuration > 0) {
                                Reading(value = formatExactTime(selectedHourDuration), size = 26)
                            } else {
                                Text(
                                    text = "No use",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Console.Muted,
                                )
                            }
                        }
                        if (selectedHourDuration > 0) {
                            val share = (selectedHourDuration * 100 / 3_600_000L).coerceAtMost(100)
                            StateChip("$share% of the hour", Console.Cool)
                        }
                    }
                }
            }

            // Three facts the device recorded.
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                ) {
                    FactColumn("Opened", "${appInfo.launchCount}×", Modifier.weight(1f))
                    FactColumn("Peak hour", if (peakHour >= 0) formatHour(peakHour) else "none", Modifier.weight(1f))
                    FactColumn("Avg per active hour", formatMinutes(avgPerActiveHour), Modifier.weight(1f))
                }
            }

            item { Hairline() }

            // Open is the primary action; freeze the secondary.
            item {
                Row(
                    modifier = Modifier.padding(top = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AccentButton("Open app") { onLaunchApp(appInfo.packageName) }
                    GhostButton(if (appInfo.isSuspended) "Unfreeze" else "Freeze") {
                        onToggleFreeze(appInfo.packageName, !appInfo.isSuspended)
                    }
                }
            }

            item { Spacer(Modifier.height(32.dp)) }
        }
    }
}

@Composable
private fun FactColumn(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        PanelLabel(label)
        Spacer(Modifier.height(4.dp))
        Text(
            text = value,
            style = MeasuredStyle.copy(fontSize = 20.sp),
            color = Console.Ink,
            maxLines = 1,
        )
    }
}

private fun openSystemSettings(context: Context, packageName: String) {
    try {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:$packageName")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(intent)
    } catch (_: Exception) {}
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

private fun formatDurationFull(durationMs: Long): String {
    val hours = TimeUnit.MILLISECONDS.toHours(durationMs)
    val mins = TimeUnit.MILLISECONDS.toMinutes(durationMs) % 60
    val secs = TimeUnit.MILLISECONDS.toSeconds(durationMs) % 60
    return when {
        hours > 0 -> "${hours}h ${mins}m"
        mins > 0 -> "${mins}m ${secs}s"
        secs > 0 -> "${secs}s"
        else -> "0s"
    }
}
