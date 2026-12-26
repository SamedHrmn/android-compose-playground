package com.samedhrmn.mentesebank.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer

private const val SWING_MS = 400
private const val SWING_DEGREES = 50f

/**
 * Panes that turn around the seam between them, like the two leaves of a hinge. The outer edges move
 * away from the viewer, so nothing leaves the screen on the way.
 */
@Stable
class HingeSwing(private val closed: Animatable<Float, *>) {
    /** The leaf left of the seam: its right edge stays put. */
    fun left(): Modifier = leaf(pivot = 1f, direction = -1f)

    /** The leaf right of the seam: its left edge stays put. */
    fun right(): Modifier = leaf(pivot = 0f, direction = 1f)

    private fun leaf(pivot: Float, direction: Float) = Modifier.graphicsLayer {
        transformOrigin = TransformOrigin(pivot, 0.5f)
        rotationY = direction * SWING_DEGREES * closed.value
        cameraDistance = 16f
        alpha = 1f - 0.5f * closed.value
    }
}

/**
 * Plays once whenever the number of panes has changed. The previous number is saved, because a fold
 * may recreate the activity. Follows the system setting that turns animations off.
 */
@Composable
fun rememberHingeSwing(twoPanes: Boolean): HingeSwing {
    var shown by rememberSaveable { mutableStateOf(twoPanes) }
    val closed = remember(twoPanes) { Animatable(if (shown != twoPanes) 1f else 0f) }
    LaunchedEffect(twoPanes) {
        shown = twoPanes
        closed.animateTo(0f, tween(SWING_MS, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)))
    }
    return remember(closed) { HingeSwing(closed) }
}
