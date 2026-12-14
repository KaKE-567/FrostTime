package com.frost.time.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.frost.time.ui.theme.Console
import com.frost.time.ui.theme.ConsoleMotion
import com.frost.time.ui.theme.ConsoleShape
import com.frost.time.ui.theme.MeasuredStyle

/**
 * A hairline panel: one surface step up from the ground, a 1px rule, 10px radius, no shadow.
 * Panels that sit together share a seam instead of stacking as floating cards.
 *
 * Panels accept a caller modifier at the root so a screen owns its own spacing, and the
 * padding defaults to 16dp but is overridable without a second wrapper.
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

/**
 * A measured value set in the measured face. Space Grotesk is proportional, so a normal
 * word space already separates number and unit; it is only nudged down a little so a
 * reading like "1h 42m" stays one phrase rather than two floating tokens.
 */
@Composable
fun MeasuredText(
    value: String,
    size: Int,
    modifier: Modifier = Modifier,
    color: Color = Console.Ink,
    lineHeight: Int = (size * 1.04f).toInt(),
    letterSpacing: Float = -0.03f,
    maxLines: Int = 1,
) {
    val base = MeasuredStyle.copy(
        fontSize = size.sp,
        lineHeight = lineHeight.sp,
        letterSpacing = letterSpacing.em,
    )
    Text(
        text = tightenSpaces(value, size),
        modifier = modifier,
        style = base,
        color = color,
        maxLines = maxLines,
    )
}

/**
 * Narrows the one space that sits between a unit and the next number ("59m 34s"),
 * so a reading stays one phrase. Word spaces elsewhere ("3 pm to 4 pm") are left alone.
 */
private fun tightenSpaces(value: String, size: Int): AnnotatedString =
    buildAnnotatedString {
        append(value)
        Regex("(?<=[hms]) (?=\\d)").findAll(value).forEach {
            addStyle(
                SpanStyle(fontSize = (size * 0.42f).sp),
                it.range.first,
                it.range.last + 1,
            )
        }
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
    MeasuredText(
        value = if (unit == null) value else "$value $unit",
        size = size,
        modifier = modifier,
        color = color,
    )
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

/**
 * A selectable chip that carries state. Unlike the passive [StateChip], this one responds
 * to touch: it dips slightly on press and marks itself selected for TalkBack. The 36dp
 * minimum keeps it inside the 40dp-thumb target after the caller's padding.
 */
@Composable
fun SelectableChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Console.Accent,
    used: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = tween(ConsoleMotion.PRESS_MS),
        label = "chipPress",
    )

    Text(
        text = text,
        modifier = modifier
            .heightIn(min = 32.dp)
            .scale(scale)
            .background(
                when {
                    selected -> tint
                    used -> Console.CoolSoft
                    else -> Console.Paper2
                },
                ConsoleShape.chip,
            )
            .border(
                1.dp,
                when {
                    selected -> tint
                    used -> Console.Cool.copy(alpha = 0.4f)
                    else -> Console.Rule
                },
                ConsoleShape.chip,
            )
            .clip(ConsoleShape.chip)
            .selectable(
                selected = selected,
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 10.dp, vertical = 6.dp),
        style = MaterialTheme.typography.labelMedium,
        color = if (selected) Console.AccentInk else Console.Ink2,
        fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
        maxLines = 1,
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
