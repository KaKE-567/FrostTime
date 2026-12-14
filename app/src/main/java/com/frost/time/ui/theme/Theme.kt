package com.frost.time.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Console is a graphite instrument: one colourway, no dynamic wallpaper colour, no light
 * mode. Amber means a person and cool blue means an instrument, so neither can be recoloured
 * by the wallpaper without the meanings collapsing.
 */
private val ConsoleScheme = darkColorScheme(
    primary = Console.Accent,
    onPrimary = Console.AccentInk,
    primaryContainer = Console.AccentSoft,
    onPrimaryContainer = Console.Accent,

    secondary = Console.Cool,
    onSecondary = Console.Paper3,
    secondaryContainer = Console.CoolSoft,
    onSecondaryContainer = Console.Cool,

    tertiary = Console.Muted,
    onTertiary = Console.Paper3,

    background = Console.Paper,
    onBackground = Console.Ink,
    surface = Console.Paper,
    onSurface = Console.Ink,
    surfaceVariant = Console.Paper2,
    onSurfaceVariant = Console.Muted,

    surfaceContainerLowest = Console.Paper3,
    surfaceContainer = Console.Paper2,
    surfaceContainerHigh = Console.Paper2,
    surfaceContainerHighest = Console.Paper3,

    outline = Console.Rule2,
    outlineVariant = Console.Rule,
    error = Console.Bad,
    onError = Console.Paper3,
    errorContainer = Console.BadSoft,
    onErrorContainer = Console.Bad,
)

@Composable
fun FrostTimeTheme(
    // Kept in the signature so MainActivity's call site does not change; Console has no
    // dynamic colour, so the flag is ignored rather than removed.
    @Suppress("UNUSED_PARAMETER") dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ConsoleScheme,
        typography = ConsoleType,
        content = content
    )
}

/** Status colours that Material's scheme has no slot for. */
val statusOk: Color get() = Console.Ok
val statusBad: Color get() = Console.Bad

/**
 * The one accent cycle for app identity. Console allows no third signal, so app marks run
 * a blue and amber alternation at low saturation: cool for most, amber for the app in focus.
 */
fun appMarkColor(index: Int): Color =
    if (index % 4 == 0) Console.Accent else Console.Cool
