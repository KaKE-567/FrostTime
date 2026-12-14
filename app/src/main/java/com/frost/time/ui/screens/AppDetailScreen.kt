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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.ui.unit.em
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
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Console.Muted)
                }
                // The app's own icon: the fastest way to confirm which app this record is.
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .background(Console.Paper3, MarkShape)
                        .border(1.dp, Console.Rule, MarkShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (heroIcon != null) {
                        Image(heroIcon, contentDescription = null, modifier = Modifier.size(20.dp))
                    } else {
                        Text(
                            text = appInfo.appName.take(1).lowercase(),
                            style = MaterialTheme.typography.labelMedium,
                            color = Console.Cool,
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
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
        // The actions sit on a bar at the foot, so the record owns the screen and the
        // controls never float in the middle of an empty page.
        bottomBar = {
            Column(Modifier.background(Console.Paper)) {
                Hairline()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AccentButton("Open app", Modifier.weight(1f)) { onLaunchApp(appInfo.packageName) }
                    GhostButton(if (appInfo.isSuspended) "Unfreeze" else "Freeze", Modifier.weight(1f)) {
                        onToggleFreeze(appInfo.packageName, !appInfo.isSuspended)
                    }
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
            // The reading is the hero, set at the same scale as the dashboard's total.
            item {
                Column(Modifier.padding(top = 8.dp, bottom = 16.dp)) {
                    PanelLabel("Time in ${appInfo.appName}")
                    Spacer(Modifier.height(4.dp))
                    MeasuredText(
                        value = formatDurationFull(appInfo.durationMs),
                        size = 64,
                        lineHeight = 66,
                        letterSpacing = -0.055f,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StateChip("${(appInfo.percentage * 100).toInt()}% of screen time", Console.Cool)
                        StateChip("${appInfo.launchCount} opens", Console.Muted)
                        if (appInfo.isSuspended) StateChip("frozen", Console.Bad)
                    }
                }
            }

            item { Hairline() }

            // The same band the dashboard draws, for this one app. The chosen hour is amber.
            item {
                ConsolePanel(modifier = Modifier.padding(vertical = 14.dp)) {
                    PanelLabel("Use in each hour")
                    Spacer(Modifier.height(14.dp))
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(112.dp),
                    ) {
                        val gap = size.width / 24
                        val barWidth = (gap * 0.62f).coerceAtLeast(2.dp.toPx())
                        val radius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                        for (hour in 0..23) {
                            val dur = appHourlyUsage[hour]
                            val used = dur > 0
                            val heightPx = if (used) {
                                size.height * (0.20f + 0.80f * (dur.toFloat() / maxAppHourly))
                            } else {
                                3.dp.toPx()
                            }
                            drawRoundRect(
                                color = when {
                                    hour == selectedHour -> Console.Accent
                                    used -> Console.Cool.copy(alpha = 0.8f)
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
                        MeasuredText(
                            value = formatHour(h),
                            size = 11,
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
                            color = if (selected) Console.AccentInk else Console.Ink2,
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

            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun FactColumn(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        PanelLabel(label)
        Spacer(Modifier.height(4.dp))
        MeasuredText(value = value, size = 20)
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
