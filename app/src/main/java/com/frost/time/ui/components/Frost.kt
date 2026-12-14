package com.frost.time.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.frost.time.ui.theme.Console
import com.frost.time.ui.theme.ConsoleMotion
import com.frost.time.ui.theme.ConsoleShape
import kotlinx.coroutines.delay

/**
 * The cold field a screen sits in: a hazy glass wash — a lifted slate base with three
 * soft auroras and a fine frost grain drifting behind the content — like looking at the
 * app through frosted glass held at half opacity.
 *
 * This is each screen's background, not a shared layer under all of them — a screen has to
 * be opaque for the back gesture's reveal to read as one screen over another rather than
 * two ghosted together.
 *
 * The auroras are radial gradients with wide radii: a gradient is already soft, so it needs
 * no blur pass and no RenderEffect, and the same code draws it on API 26 and API 35. The
 * cycles are 40–70 seconds at low opacity: something to notice after a while, never
 * something moving while you read.
 */
@Composable
fun FrostField(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val drift = rememberInfiniteTransition(label = "frostField")
    val a by drift.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(41_000, easing = LinearEasing), RepeatMode.Reverse),
        label = "driftA",
    )
    val b by drift.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(57_000, easing = LinearEasing), RepeatMode.Reverse),
        label = "driftB",
    )
    val c by drift.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(73_000, easing = LinearEasing), RepeatMode.Reverse),
        label = "driftC",
    )

    Box(modifier.fillMaxSize().background(Console.Paper)) {
        Canvas(Modifier.fillMaxSize()) {
            // Cold light from above: the strongest, and the one that reads as ice.
            val topX = size.width * (0.10f + 0.35f * a)
            val topY = size.height * (0.02f + 0.06f * b)
            val topR = size.width * 1.15f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Console.Accent.copy(alpha = 0.30f), Console.Accent.copy(alpha = 0.10f), Color.Transparent),
                    center = Offset(topX, topY),
                    radius = topR,
                ),
                radius = topR,
                center = Offset(topX, topY),
            )
            // Mint under the ice, from the right, so the field is not one flat hue.
            val mintX = size.width * (1.05f - 0.40f * c)
            val mintY = size.height * (0.30f + 0.25f * a)
            val mintR = size.width * 0.85f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Console.Cool.copy(alpha = 0.18f), Color.Transparent),
                    center = Offset(mintX, mintY),
                    radius = mintR,
                ),
                radius = mintR,
                center = Offset(mintX, mintY),
            )
            // A low steel wash so the foot of a long screen is not flat.
            val footX = size.width * (0.20f + 0.55f * b)
            val footY = size.height * (0.96f - 0.05f * c)
            val footR = size.width * 0.95f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Console.Glaze.copy(alpha = 0.12f), Color.Transparent),
                    center = Offset(footX, footY),
                    radius = footR,
                ),
                radius = footR,
                center = Offset(footX, footY),
            )
        }
        // The frost grain: a static scatter of tiny pale specks, the impurity a real
        // pane of frosted glass has. Drawn per frame but deterministic — a fixed seed,
        // so the pane looks the same every launch and never shimmers.
        Canvas(Modifier.fillMaxSize()) {
            val rnd = java.util.Random(7)   // fixed seed: the same pane every launch
            repeat(140) {
                val x = rnd.nextFloat() * size.width
                val y = rnd.nextFloat() * size.height
                val r = (0.6f + rnd.nextFloat() * 1.1f).dp.toPx()
                drawCircle(
                    color = Console.Glaze.copy(alpha = 0.05f + rnd.nextFloat() * 0.07f),
                    radius = r,
                    center = Offset(x, y),
                )
            }
        }
        content()
    }
}

/**
 * A frosted pane: a translucent slab, a faint sheen along its top edge, a hairline rim.
 * This is the liquid-glass read without the liquid — no backdrop sampling, no per-frame
 * blur of moving content, so it looks the same on API 26 as on API 35.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    tint: Color = Console.Glaze,
    fill: Color = Console.Paper2,
    fillAlpha: Float = 0.55f,
    corner: androidx.compose.ui.graphics.Shape = ConsoleShape.panel,
) {
    Box(
        modifier
            .background(fill.copy(alpha = fillAlpha), corner)
            .drawBehind {
                // Sheen: brightest along the top edge, gone by a third of the way down.
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to tint.copy(alpha = 0.16f),
                        0.30f to Color.Transparent,
                    ),
                )
            },
    )
}

/**
 * A specular sweep that crosses a surface once as it appears — the glint glass catches
 * when it is set down. Runs on first composition only; a loop would be noise.
 */
@Composable
fun GlassGlint(modifier: Modifier = Modifier, delayMs: Int = 0) {
    val sweep = remember { Animatable(-1f) }
    LaunchedEffect(Unit) {
        delay(delayMs.toLong())
        sweep.animateTo(1.6f, tween(ConsoleMotion.GLINT_MS, easing = LinearEasing))
    }
    Canvas(modifier.fillMaxSize()) {
        val x = sweep.value
        if (x < -1f || x > 1.6f) return@Canvas
        val band = size.width * 0.32f
        val start = x * size.width * 1.6f - band
        drawRect(
            brush = Brush.linearGradient(
                0f to Color.Transparent,
                0.5f to Color.White.copy(alpha = 0.07f),
                1f to Color.Transparent,
                start = Offset(start, 0f),
                end = Offset(start + band, size.height),
            ),
        )
    }
}

/** A frosted circle with a cold halo: the badge a reading sits on. */
@Composable
fun GlassRim(size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize()) {
        val r = size.toPx() / 2f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Console.Glaze.copy(alpha = 0.14f), Color.Transparent),
                center = Offset(size.toPx() * 0.35f, size.toPx() * 0.3f),
                radius = r * 1.6f,
            ),
            radius = r,
        )
    }
}
