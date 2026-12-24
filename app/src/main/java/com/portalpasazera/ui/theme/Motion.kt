package com.portalpasazera.ui.theme

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.Color

/**
 * Shared motion tokens: short, snappy transitions (160-220 ms) with a gentle
 * fast-out-slow-in curve. Specs are created once, never per composition.
 */
object PortalMotion {
    const val FAST_MS = 160
    const val STANDARD_MS = 200
    const val SLOW_MS = 220

    val easing: Easing = FastOutSlowInEasing

    val colorSpec: AnimationSpec<Color> = tween(SLOW_MS, easing = easing)
    val fastColorSpec: AnimationSpec<Color> = tween(FAST_MS, easing = easing)
    val alphaSpec: AnimationSpec<Float> = tween(STANDARD_MS, easing = easing)
}
