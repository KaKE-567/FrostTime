/* Hallmark · v2.0.0 · scope: app · genre: modern-minimal
 * theme: Console (dealt 1/3, graphite colourway) · redesign: full · shape: app screen
 * critique: screen time is a measured record, so the app reads as an instrument's notebook:
 *   the value and its unit set large, the trail of apps beneath it in tabular figures,
 *   amber only for the person and the one action, cool blue for what the device measured.
 * floor: 0 FAIL · kept: every screen, action and handler
 */
package com.frost.time.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Typography
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/** Console palette, graphite colourway. oklch converted to sRGB. */
object Console {
    val Paper = Color(0xFF0D1013)
    val Paper2 = Color(0xFF15191C)
    val Paper3 = Color(0xFF06080B)
    val Ink = Color(0xFFECEFF2)
    val Ink2 = Color(0xFFC3C8CC)
    val Muted = Color(0xFF9DA2A8)
    val Rule = Color(0xFF2D3135)
    val Rule2 = Color(0xFF484E54)

    /** A person: the operator, the one primary control, a deviation. */
    val Accent = Color(0xFFF7B83D)
    val AccentInk = Color(0xFF1C0E00)
    val AccentSoft = Color(0xFF38280A)

    /** An instrument: every reading, trace and version the device wrote. */
    val Cool = Color(0xFF6EBCFC)
    val CoolSoft = Color(0xFF142E43)
    val Ok = Color(0xFF61CB7C)
    val OkSoft = Color(0xFF162519)
    val Bad = Color(0xFFF66D67)
    val BadSoft = Color(0xFF2F1A18)
}

/**
 * Used where a value was measured by the system rather than written by a person:
 * monospace, tabular. The theme's loudest element, and never a label or a control.
 */
val MeasuredFamily: FontFamily = FontFamily.Monospace

val ConsoleType = Typography(
    displayLarge = TextStyle(
        fontFamily = MeasuredFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 64.sp,
        lineHeight = 64.sp,
        letterSpacing = (-0.04).em,
    ),
    displayMedium = TextStyle(
        fontFamily = MeasuredFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 40.sp,
        lineHeight = 42.sp,
        letterSpacing = (-0.03).em,
    ),
    headlineSmall = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Medium),
    titleLarge = TextStyle(fontSize = 19.sp, lineHeight = 25.sp, fontWeight = FontWeight.Medium),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium),
    titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 19.sp),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
)

/** Console: 10px panels, 6px controls, 4px chips, hairline rules, no shadow. */
object ConsoleShape {
    val panel = RoundedCornerShape(10.dp)
    val control = RoundedCornerShape(6.dp)
    val chip = RoundedCornerShape(4.dp)
    /** The hero reading's own box: a panel with room, so the number sits in a field. */
    val hero = RoundedCornerShape(14.dp)
}

/**
 * Motion for an instrument: short, damped, and never celebratory.
 *
 * A screen-time record is read, not played. Motion here exists only to explain a state
 * change — that a value updated, that a screen arrived from the right, that a control is
 * pressable — so durations are deliberately short and easing is stiff rather than bouncy.
 */
object ConsoleMotion {
    /** A tap acknowledgement. Above this, a control feels dead; below, it feels twitchy. */
    const val PRESS_MS = 90

    /** A value changing in place, such as a refreshed reading. */
    const val VALUE_MS = 240

    /** A surface expanding or collapsing. */
    const val EXPAND_MS = 260

    /** A whole screen entering or leaving. Long enough to read direction. */
    const val SCREEN_MS = 300

    /** The band drawing itself on first load. */
    const val CHART_MS = 520

    /** The stagger between consecutive list rows settling in. */
    const val ROW_STAGGER_MS = 28
    const val ROW_MAX_STAGGER = 8
}

/** A reading in the measured face: what the device recorded, with its unit. */
val MeasuredStyle = TextStyle(
    fontFamily = MeasuredFamily,
    fontFeatureSettings = "tnum",
)
