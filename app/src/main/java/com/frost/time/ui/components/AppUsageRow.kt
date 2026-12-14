package com.frost.time.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Launch
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.frost.time.data.AppIconCache
import com.frost.time.data.AppUsageInfo
import com.frost.time.ui.theme.Console
import com.frost.time.ui.theme.ConsoleMotion
import com.frost.time.ui.theme.ConsoleShape
import com.frost.time.ui.theme.MeasuredStyle
import java.util.concurrent.TimeUnit

private fun openSystemSettings(context: Context, packageName: String) {
    try {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:$packageName")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(intent)
    } catch (_: Exception) {}
}

private fun appMarkColor(index: Int) =
    if (index % 4 == 0) Console.Accent else Console.Cool

/**
 * One line of the record: the app, what it measured, its share as a hairline rule beneath.
 * Rows inside a [ConsolePanel] share seams, so no card is drawn per app.
 *
 * The whole row is one target; the overflow menu is a second, deliberately smaller one.
 * Pressing dims the row rather than scaling it, because a list that squashes row by row
 * reads as broken rather than responsive.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppUsageRow(
    item: AppUsageInfo,
    index: Int,
    isRootActive: Boolean,
    onAppClick: (AppUsageInfo) -> Unit = {},
    onLaunchApp: (String) -> Unit,
    onToggleFreeze: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier,
    animateBar: Boolean = true,
) {
    val context = LocalContext.current
    var menuExpanded by remember { mutableStateOf(false) }

    // The repository decodes icons on its load thread; the row only falls back to decoding
    // itself when an app appeared after that pass (a newly installed package, say).
    val iconBitmap = remember(item.packageName, item.icon) {
        AppIconCache.get(item.packageName)
            ?: item.icon?.toBitmap(96, 96)?.asImageBitmap()?.also {
                AppIconCache.put(item.packageName, it)
            }
    }

    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressAlpha by animateFloatAsState(
        targetValue = if (pressed) 0.62f else 1f,
        animationSpec = tween(ConsoleMotion.PRESS_MS),
        label = "rowPress",
    )
    val share by animateFloatAsState(
        targetValue = item.percentage.coerceIn(0f, 1f),
        animationSpec = tween(
            durationMillis = ConsoleMotion.CHART_MS,
            delayMillis = (index.coerceAtMost(ConsoleMotion.ROW_MAX_STAGGER)) * ConsoleMotion.ROW_STAGGER_MS,
        ),
        label = "rowShare",
    )

    val minutes = TimeUnit.MILLISECONDS.toMinutes(item.durationMs)
    val durationText = if (minutes >= 60) "${minutes / 60}h ${minutes % 60}m" else formatMinutes(item.durationMs)
    val percentageInt = (item.percentage * 100).toInt()
    // A second of use is not nothing; it is not 0% either.
    val percentageText = if (percentageInt == 0 && item.durationMs > 0) "<1%" else "$percentageInt%"
    val markColor = if (item.isSuspended) Console.Bad else appMarkColor(index)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .alpha(pressAlpha)
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = { onAppClick(item) },
                onLongClick = { menuExpanded = true },
            )
            .semantics {
                contentDescription = buildString {
                    append("${item.appName}. $durationText, $percentageText of screen time.")
                    append(if (item.launchCount > 0) " ${item.launchCount} opens." else "")
                    if (item.isSuspended) append(" Frozen.")
                }
            }
            .padding(vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // The app mark: its icon on the deepest step, a 1px rule, 4px corner.
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(Console.Paper3, MarkShape)
                    .border(1.dp, Console.Rule, MarkShape),
                contentAlignment = Alignment.Center,
            ) {
                if (iconBitmap != null) {
                    Image(
                        bitmap = iconBitmap,
                        contentDescription = null,
                        modifier = Modifier.size(26.dp),
                    )
                } else {
                    Text(
                        text = item.appName.take(1).lowercase(),
                        style = MaterialTheme.typography.titleSmall,
                        color = markColor,
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.appName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    color = Console.Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = item.packageName,
                    style = MeasuredStyle.copy(fontSize = 11.sp),
                    color = Console.Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (item.isSuspended) {
                StateChip("frozen", Console.Bad)
                Spacer(Modifier.width(8.dp))
            }

            // What the device measured: tabular figures, right-aligned so the column reads.
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = durationText,
                    style = MeasuredStyle.copy(fontSize = 15.sp),
                    color = Console.Ink,
                )
                Text(
                    text = percentageText,
                    style = MeasuredStyle.copy(fontSize = 11.sp),
                    color = Console.Muted,
                )
            }

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        Icons.Rounded.MoreVert,
                        contentDescription = "Options for ${item.appName}",
                        tint = Console.Muted,
                        modifier = Modifier.size(18.dp),
                    )
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    modifier = Modifier
                        .background(Console.Paper2)
                        .border(1.dp, Console.Rule, ConsoleShape.chip),
                ) {
                    DropdownMenuItem(
                        text = { Text("Open record") },
                        leadingIcon = {
                            Icon(Icons.Rounded.BarChart, null, tint = Console.Cool, modifier = Modifier.size(18.dp))
                        },
                        onClick = {
                            menuExpanded = false
                            onAppClick(item)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Open app") },
                        leadingIcon = {
                            Icon(
                                Icons.AutoMirrored.Rounded.Launch,
                                null,
                                tint = Console.Cool,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onLaunchApp(item.packageName)
                        },
                    )
                    if (isRootActive) {
                        DropdownMenuItem(
                            text = { Text(if (item.isSuspended) "Unfreeze" else "Freeze") },
                            leadingIcon = {
                                Icon(
                                    if (item.isSuspended) Icons.Rounded.WbSunny else Icons.Rounded.AcUnit,
                                    null,
                                    tint = Console.Accent,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onToggleFreeze(item.packageName, !item.isSuspended)
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("System settings") },
                        leadingIcon = {
                            Icon(Icons.Rounded.Settings, null, tint = Console.Muted, modifier = Modifier.size(18.dp))
                        },
                        onClick = {
                            menuExpanded = false
                            openSystemSettings(context, item.packageName)
                        },
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // The share as a rule, not a chunky bar: a 2px track with the measured part filled.
        Box(
            Modifier
                .fillMaxWidth()
                .padding(start = 48.dp)
                .height(2.dp)
                .background(Console.Rule),
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(share)
                    .background(markColor),
            )
        }
    }
}
