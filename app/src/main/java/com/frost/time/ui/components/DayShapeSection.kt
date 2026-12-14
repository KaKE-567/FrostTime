package com.frost.time.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.frost.time.data.WellbeingInsights
import com.frost.time.ui.theme.Console
import com.frost.time.ui.theme.ConsoleMotion
import com.frost.time.ui.theme.ConsoleShape
import com.frost.time.ui.theme.MeasuredStyle
import java.util.concurrent.TimeUnit

/**
 * The part that makes this a wellbeing app rather than a stopwatch.
 *
 * Every line here answers a question a person asks after seeing their total: did I
 * scroll in one long stretch, keep picking the phone up, stay up late, or lose the day
 * to one app? The app does not grade the day — it states the shape of it and trusts the
 * reader. Tone is observation, never scolding.
 */
@Composable
fun DayShapeSection(
    insights: WellbeingInsights,
    modifier: Modifier = Modifier,
) {
    if (insights.sessionCount == 0) return

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(
                text = "The shape of the day",
                style = MaterialTheme.typography.titleMedium,
                color = Console.Ink,
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = "What the record says about how you used the screen, not how much.",
            style = MaterialTheme.typography.bodySmall,
            color = Console.Muted,
        )

        Spacer(Modifier.height(14.dp))

        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            when {
                insights.longestSessionMs >= 45 * 60_000L -> InsightRow(
                    title = "Longest stretch",
                    value = formatSpan(insights.longestSessionMs),
                    note = "The longest you stayed with the screen before putting it down.",
                    bar = (insights.longestSessionMs.toFloat() / (2 * 3_600_000L)).coerceIn(0f, 1f),
                    tint = Console.Accent,
                )
                insights.sessionCount == 1 -> InsightRow(
                    title = "Longest stretch",
                    value = formatSpan(insights.longestSessionMs),
                    note = "One uninterrupted stretch — the whole day was a single sitting.",
                    bar = (insights.longestSessionMs.toFloat() / (2 * 3_600_000L)).coerceIn(0f, 1f),
                    tint = Console.Ok,
                )
                else -> InsightRow(
                    title = "Longest stretch",
                    value = formatSpan(insights.longestSessionMs),
                    note = "You broke your use into short sittings; nothing ran long.",
                    bar = (insights.longestSessionMs.toFloat() / (2 * 3_600_000L)).coerceIn(0f, 1f),
                    tint = Console.Ok,
                )
            }

            // With a single sitting the median is that same sitting, so the row would just
            // repeat the number above it.
            if (insights.sessionCount > 1) {
                InsightRow(
                    title = "Typical sitting",
                    value = formatSpan(insights.typicalSessionMs),
                    note = "The middle of your sessions — half were shorter, half longer.",
                    bar = (insights.typicalSessionMs.toFloat() / (60 * 60_000L)).coerceIn(0f, 1f),
                    tint = Console.Cool,
                )
            }

            // Only worth a row when there is a real gap to report; a stream of back-to-back
            // opens would otherwise read "0s", which says nothing.
            if (insights.typicalGapMs >= 60_000L) {
                InsightRow(
                    title = "Time between",
                    value = formatSpan(insights.typicalGapMs),
                    note = "How long you usually stayed off the screen between sittings.",
                    bar = (insights.typicalGapMs.toFloat() / (2 * 3_600_000L)).coerceIn(0f, 1f),
                    tint = Console.Cool,
                )
            }

            if (insights.lateNightShare > 0.01f) {
                InsightRow(
                    title = "After 10 pm",
                    value = formatSpan(insights.lateNightMs),
                    note = "${(insights.lateNightShare * 100).toInt()}% of today's screen time came after 10 pm.",
                    bar = insights.lateNightShare.coerceIn(0f, 1f),
                    tint = Console.Bad,
                )
            }

            InsightRow(
                title = "One app's share",
                value = "${(insights.topAppShare * 100).toInt()}%",
                note = "The single largest app's portion of your screen time.",
                bar = insights.topAppShare.coerceIn(0f, 1f),
                tint = Console.Accent,
            )
        }
    }
}

/**
 * One line of evidence: a label, the measured value, a thin share rule, and a sentence in
 * plain words. The bar is decorative — the value is the fact — so it is animated but never
 * the only carrier of meaning.
 */
@Composable
private fun InsightRow(
    title: String,
    value: String,
    note: String,
    bar: Float,
    tint: androidx.compose.ui.graphics.Color,
) {
    val progress by animateFloatAsState(
        targetValue = bar,
        animationSpec = tween(ConsoleMotion.CHART_MS),
        label = "insightBar",
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp)
            .semantics { contentDescription = "$title, $value. $note" },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = Console.Ink,
            )
            Text(
                text = value,
                style = MeasuredStyle.copy(fontSize = 15.sp),
                color = tint,
            )
        }
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(Console.Rule),
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(progress.coerceIn(0f, 1f))
                    .background(tint),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = note,
            style = MaterialTheme.typography.bodySmall,
            color = Console.Muted,
            lineHeight = 17.sp,
        )
    }
}

/**
 * A span of time said the way a person says it: "1h 12m", "8m", "40s". Kept local to this
 * file because the shape of a duration here is an observation, not a measured reading.
 */
internal fun formatSpan(ms: Long): String {
    if (ms <= 0) return "—"
    val hours = TimeUnit.MILLISECONDS.toHours(ms)
    val minutes = TimeUnit.MILLISECONDS.toMinutes(ms) % 60
    val seconds = TimeUnit.MILLISECONDS.toSeconds(ms) % 60
    return when {
        hours > 0 -> "${hours}h ${minutes}m"
        minutes > 0 -> "${minutes}m"
        else -> "${seconds}s"
    }
}
