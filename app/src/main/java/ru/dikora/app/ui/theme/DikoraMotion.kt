package ru.dikora.app.ui.theme

import android.provider.Settings
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import ru.dikora.app.data.appearance.AppearanceMotion

/**
 * DESIGN INTELLIGENCE LAB component: dv-motion (staggered entrance).
 *
 * Own implementation from the general Open UI stagger/fade idea (licence audit:
 * ideas only). Elements fade in and rise 12dp with a 40ms per-index delay;
 * four items settle within ~360ms. Disabled entirely when the system animator
 * duration scale is 0 (user turned animations off) — reduced-motion users get
 * instant visibility with no travel.
 */
fun Modifier.dikoraEntrance(index: Int, enabled: Boolean = true): Modifier = composed {
    if (!enabled || !dikoraAnimationsEnabled()) return@composed this
    // Confirmed non-map appearance now governs the existing decorative entrance.
    // The legacy map sets LocalDalveterAppearanceSettings to its SYSTEM default.
    // Never disable the platform-only helper, which also serves other motion profiles.
    when (LocalDalveterAppearanceSettings.current.motion) {
        AppearanceMotion.OFF -> return@composed this
        AppearanceMotion.REDUCED -> return@composed dalveterEntryFade(AppearanceMotion.REDUCED)
        AppearanceMotion.SYSTEM -> Unit
    }
    var shown by remember { mutableStateOf(false) }
    val delayMillis = (index * 40).coerceAtMost(240)
    val alpha by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(durationMillis = 240, delayMillis = delayMillis),
        label = "dikoraEntranceAlpha",
    )
    val offset by animateFloatAsState(
        targetValue = if (shown) 0f else 1f,
        animationSpec = tween(durationMillis = 240, delayMillis = delayMillis),
        label = "dikoraEntranceOffset",
    )
    LaunchedEffect(Unit) { shown = true }
    graphicsLayer {
        this.alpha = alpha
        this.translationY = offset * 12f * density
    }
}

/** True when the system allows animations (animator duration scale != 0). */
@Composable
fun dikoraAnimationsEnabled(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) != 0f
        } catch (_: Throwable) {
            true
        }
    }
}
