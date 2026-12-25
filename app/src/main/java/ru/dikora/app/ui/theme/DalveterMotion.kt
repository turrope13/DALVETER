package ru.dikora.app.ui.theme

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import ru.dikora.app.data.appearance.AppearanceMotion

/** Nominal durations; platform animation settings may scale the elapsed time. */
internal data class DalveterMotionProfile(
    val pressInMillis: Int,
    val pressOutMillis: Int,
    val entryMillis: Int,
    val pressedOverlayAlpha: Float,
    val entryStartAlpha: Float
) {
    init {
        require(listOf(pressInMillis, pressOutMillis, entryMillis).all { it == 0 || it in 120..250 })
        require(pressedOverlayAlpha in 0f..0.08f && entryStartAlpha in 0.94f..1f)
    }
}

/** Opacity only: no scale, size, offset, travel, gesture interception or repeating animation. */
internal fun resolveDalveterMotionProfile(
    motion: AppearanceMotion,
    systemAnimationsEnabled: Boolean
): DalveterMotionProfile = if (!systemAnimationsEnabled || motion == AppearanceMotion.OFF) {
    // OFF removes animation, not immediate acknowledgment of a physical press.
    DalveterMotionProfile(0, 0, 0, 0.08f, 1f)
} else when (motion) {
    AppearanceMotion.SYSTEM -> DalveterMotionProfile(160, 180, 220, 0.08f, 0.94f)
    AppearanceMotion.REDUCED -> DalveterMotionProfile(120, 120, 120, 0.06f, 0.97f)
    AppearanceMotion.OFF -> DalveterMotionProfile(0, 0, 0, 0.08f, 1f)
}

@Composable
internal fun currentDalveterMotionProfile(motion: AppearanceMotion): DalveterMotionProfile =
    resolveDalveterMotionProfile(motion, dikoraAnimationsEnabled())

private fun finiteMotionSpec(durationMillis: Int): AnimationSpec<Float> =
    if (durationMillis == 0) snap() else tween(durationMillis = durationMillis)

@Composable
internal fun dalveterPressOverlayAlpha(
    pressed: Boolean,
    profile: DalveterMotionProfile,
    enabled: Boolean = true
): Float {
    val target = if (enabled && pressed) profile.pressedOverlayAlpha else 0f
    val duration = when {
        !enabled -> 0
        pressed -> profile.pressInMillis
        else -> profile.pressOutMillis
    }
    val animated by animateFloatAsState(
        targetValue = target,
        animationSpec = finiteMotionSpec(duration),
        label = "dalveterPressAlpha"
    )
    // Return the exact target in snap mode without waiting for another frame.
    return if (duration == 0) target else animated
}

/**
 * Opt-in non-map feedback. Observe the same InteractionSource already owned by
 * the caller's clickable/selectable; do not attach a new gesture or semantics.
 * Apply inside the caller's existing clipped card or decorative surface, using
 * a suitable contrasting tint; preserve its real hit box and indication.
 */
internal fun Modifier.dalveterPressFeedback(
    interactionSource: InteractionSource,
    overlayColor: Color,
    motion: AppearanceMotion,
    enabled: Boolean = true
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val opacity = dalveterPressOverlayAlpha(pressed, currentDalveterMotionProfile(motion), enabled)
    drawWithContent {
        drawContent()
        if (opacity > 0f) drawRect(color = overlayColor, alpha = opacity)
    }
}

@Composable
internal fun dalveterEntryAlpha(
    profile: DalveterMotionProfile,
    enabled: Boolean = true
): Float {
    // This latch belongs to one composition entry and never resets on a
    // palette/motion change, a press, or an unrelated recomposition.
    var entered by remember { mutableStateOf(false) }
    val duration = if (enabled) profile.entryMillis else 0
    val target = if (duration == 0 || entered) 1f else profile.entryStartAlpha
    val animated by animateFloatAsState(
        targetValue = target,
        animationSpec = finiteMotionSpec(duration),
        label = "dalveterEntryAlpha"
    )
    LaunchedEffect(Unit) { entered = true }
    return if (duration == 0) 1f else animated
}

/**
 * Single-entry, shallow alpha fade for bounded non-map visual surfaces only.
 * Do not apply to essential text alone, route state, popups or the map viewport.
 * Never translate/scale a layer or change measured dimensions/touch semantics.
 */
internal fun Modifier.dalveterEntryFade(
    motion: AppearanceMotion,
    enabled: Boolean = true
): Modifier = composed {
    val opacity = dalveterEntryAlpha(currentDalveterMotionProfile(motion), enabled)
    // Keep a stable alpha-only layer throughout the transition. No transforms.
    graphicsLayer { alpha = opacity }
}
