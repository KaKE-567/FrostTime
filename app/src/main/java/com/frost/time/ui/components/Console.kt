package com.frost.time.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.frost.time.ui.theme.Console
import com.frost.time.ui.theme.ConsoleShape
import com.frost.time.ui.theme.MeasuredStyle

/**
 * A hairline panel: one surface step up from the ground, a 1px rule, 10px radius, no shadow.
 * Panels that sit together share a seam instead of stacking as floating cards.
 */
@Composable
fun ConsolePanel(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .background(Console.Paper2, ConsoleShape.panel)
            .border(1.dp, Console.Rule, ConsoleShape.panel)
            .padding(padding),
        content = content,
    )
}

/** A label: body face, a step smaller, sentence case, never tracked capitals. */
@Composable
fun PanelLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.labelMedium,
        color = Console.Muted,
    )
}

/** What the device measured: mono, tabular, with its unit. */
@Composable
fun Reading(
    value: String,
    modifier: Modifier = Modifier,
    unit: String? = null,
    size: Int = 40,
    color: Color = Console.Ink,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.Bottom) {
        Text(
            text = value,
            style = MeasuredStyle.copy(
                fontSize = size.sp,
                lineHeight = size.sp,
                letterSpacing = (-0.03).em,
            ),
            color = color,
        )
        if (unit != null) {
            Text(
                text = unit,
                style = MeasuredStyle.copy(fontSize = (size * 0.36f).sp),
                color = Console.Muted,
                modifier = Modifier.padding(start = 3.dp, bottom = (size * 0.06f).dp),
            )
        }
    }
}

/** A state chip: a rule at 4px radius, tinted by meaning, carrying state only. */
@Composable
fun StateChip(text: String, tint: Color, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier
            .background(tint.copy(alpha = 0.14f), ConsoleShape.chip)
            .border(1.dp, tint.copy(alpha = 0.35f), ConsoleShape.chip)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        style = MaterialTheme.typography.labelSmall,
        color = tint,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Section head: the label face over the reading, a hairline beneath. */
@Composable
fun SectionHead(title: String, trailing: String? = null, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Medium,
            color = Console.Ink,
        )
        if (trailing != null) {
            Text(
                trailing,
                style = MeasuredStyle.copy(fontSize = 12.sp),
                color = Console.Muted,
            )
        }
    }
}

/** Hairline divider used between rows inside a shared panel. */
@Composable
fun Hairline(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(Console.Rule),
    )
}

/** 4px corner for app marks; kept here so rows line up with the panel grid. */
val MarkShape = RoundedCornerShape(4.dp)
