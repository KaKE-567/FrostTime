package com.frost.time.ui.components

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.frost.time.ui.theme.ConsoleMotion
import kotlin.math.abs

/** One screen on the stack. The key is its identity while it stays pushed. */
class BackEntry(val key: String, val content: @Composable () -> Unit)

/**
 * A screen stack with predictive back.
 *
 * The gesture is applied to the screen that would leave as it happens: it follows the
 * finger out and springs back if released early, instead of waiting for the system to
 * commit and then playing a fade. The screen underneath is revealed with the gesture —
 * it rises from its parked step-back toward full size as the finger moves — so the
 * reveal and the exit stay locked together and the commit has nothing left to jump.
 *
 * Forward pushes pick their arrival motif from the destination key, so consecutive
 * pushes do not repeat the same move; back is always the same gesture-tracked slide,
 * because motion that follows the finger must be predictable.
 *
 * Back is registered once, here, for the whole stack — screens register no handlers of
 * their own. On one entry the handler is off, so system back exits the app normally.
 */
@Composable
fun PredictiveBackStack(
    entries: List<BackEntry>,
    onPop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val depth = entries.lastIndex
    // 1 is settled on the top entry; 0 is fully back on the entry below it.
    val progress = remember { Animatable(1f) }

    // A tap pushed or popped a screen by list mutation; settle the gesture channel.
    LaunchedEffect(entries.size) {
        if (progress.value < 1f) progress.animateTo(1f, tween(ConsoleMotion.VALUE_MS))
    }

    PredictiveBackHandler(enabled = entries.size > 1) { backEvents ->
        try {
            backEvents.collect { event -> progress.snapTo(1f - event.progress) }
            // Committed: finish the exit from wherever the finger left it. The revealed
            // screen is driven by the same value, so it lands as the top settles.
            progress.animateTo(0f, tween(ConsoleMotion.POP_MS, easing = FastOutSlowInEasing))
            onPop()
            // The popped entry is gone; the revealed entry below is the settled top.
            progress.snapTo(1f)
        } catch (e: Exception) {
            // Released early: spring back onto the screen that was leaving.
            progress.animateTo(1f, spring(stiffness = Spring.StiffnessMediumLow))
        }
    }

    // Only the top two layers can ever be seen; the rest are covered and not composed.
    val firstVisible = (depth - 1).coerceAtLeast(0)
    Box(modifier.fillMaxSize()) {
        for (index in firstVisible..depth) {
            val entry = entries[index]
            val isTop = index == depth

            // How far this layer has receded into the background (1 = a full step back).
            // A covered layer sits back; the live gesture brings it forward again.
            val receded = remember(entry.key) { Animatable(0f) }
            LaunchedEffect(isTop) {
                if (!isTop && receded.value < 1f) {
                    receded.animateTo(1f, tween(ConsoleMotion.SCREEN_MS, easing = FastOutSlowInEasing))
                } else if (isTop && receded.value != 0f) {
                    receded.snapTo(0f)
                }
            }

            // How far this layer has arrived (1 = fully here). Only the top animates in.
            val arrived = remember(entry.key) { Animatable(if (isTop) 0f else 1f) }
            LaunchedEffect(entry.key) {
                if (isTop && arrived.value < 1f) {
                    arrived.animateTo(1f, tween(ConsoleMotion.SCREEN_MS, easing = FastOutSlowInEasing))
                }
            }

            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = progress.value
                        val gestureReveal = (1f - p).coerceIn(0f, 1f)
                        if (isTop) {
                            val motif = motifFor(entry.key)
                            val a = arrived.value
                            // Arrival, by this screen's own motif.
                            when (motif) {
                                Motif.SLIDE -> {
                                    translationX = (1f - a) * size.width * ARRIVE_TRAVEL
                                }
                                Motif.RISE -> {
                                    translationY = (1f - a) * size.height * RISE_TRAVEL
                                }
                                Motif.BLOOM -> {
                                    val s = BLOOM_SCALE + (1f - BLOOM_SCALE) * a
                                    scaleX = s
                                    scaleY = s
                                }
                            }
                            // Leaving, tracked by the gesture (always the same slide).
                            translationX += gestureReveal * size.width * TOP_TRAVEL
                            alpha = minOf(a, (p / SETTLE_AT).coerceIn(0f, 1f))
                        } else {
                            // The revealed screen travels WITH the gesture: it is parked
                            // a step back while covered and returns to full size as the
                            // finger moves, so on commit it is already home and the
                            // promotion to top is invisible instead of a snap.
                            val r = receded.value * (1f - gestureReveal)
                            translationX = -r * size.width * UNDER_TRAVEL
                            val s = 1f - r * (1f - UNDER_SCALE)
                            scaleX = s
                            scaleY = s
                        }
                    },
            ) {
                entry.content()
            }
        }
    }
}

/**
 * Arrival motifs. Seeded by the destination key so the variety is stable per screen —
 * varied across navigations, never a lottery between two taps on the same target.
 */
private enum class Motif { SLIDE, RISE, BLOOM }

private fun motifFor(key: String): Motif = Motif.entries[abs(key.hashCode()) % Motif.entries.size]

/** How far a pushing screen travels in, as a fraction of its width. */
private const val ARRIVE_TRAVEL = 0.12f

/** How far a pushing screen rises in, as a fraction of its height. */
private const val RISE_TRAVEL = 0.05f

/** Scale a pushing screen blooms up from. */
private const val BLOOM_SCALE = 0.96f

/** How far the leaving screen travels, as a fraction of its width, on a full swipe. */
private const val TOP_TRAVEL = 0.35f

/** How far the revealed screen sits back, as a fraction of its width. */
private const val UNDER_TRAVEL = 0.12f

/** Scale of the revealed screen before the top has left. */
private const val UNDER_SCALE = 0.94f

/** The leaving screen stays fully opaque until this share of the swipe. */
private const val SETTLE_AT = 0.35f
