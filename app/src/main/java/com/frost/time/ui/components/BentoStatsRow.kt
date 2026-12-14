package com.frost.time.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.frost.time.ui.theme.Console
import com.frost.time.ui.theme.MeasuredStyle

/**
 * Two figures the device counted, side by side on one panel, and the engine's status as a
 * line of text rather than a badge. A stat is its figure and its label; no icon tile.
 */
@Composable
fun BentoStatsRow(
    unlockCount: Int,
    sessionCount: Int,
    isRootActive: Boolean = true,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth()) {
            CountColumn(
                value = "$unlockCount",
                label = "Unlocks",
                modifier = Modifier.weight(1f),
            )
            Box(
                Modifier
                    .width(1.dp)
                    .height(52.dp)
                    .background(Console.Rule),
            )
            CountColumn(
                value = "$sessionCount",
                label = "Pickups",
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 16.dp),
            )
        }

        Spacer(Modifier.height(12.dp))

        Text(
            text = if (isRootActive) {
                "Root on. Usage access granted silently, and apps can be frozen."
            } else {
                "No root. Reads usage access and shows everything except freezing."
            },
            style = MaterialTheme.typography.labelSmall,
            color = Console.Muted,
            lineHeight = 16.sp,
        )
    }
}

@Composable
private fun CountColumn(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = value,
            style = MeasuredStyle.copy(fontSize = 28.sp, lineHeight = 30.sp),
            color = Console.Ink,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Console.Muted,
        )
    }
}
