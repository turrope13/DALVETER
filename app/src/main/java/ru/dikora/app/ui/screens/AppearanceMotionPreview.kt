package ru.dikora.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import ru.dikora.app.data.appearance.AppearanceMotion
import ru.dikora.app.ui.theme.DikoraTokens
import ru.dikora.app.ui.theme.currentDalveterMotionProfile
import ru.dikora.app.ui.theme.dvTestTag

/** Opt-in preview of the existing non-map entry fade; no navigation or preference operation. */
@Composable
internal fun AppearanceMotionPreview(motion: AppearanceMotion, enabled: Boolean, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val profile = currentDalveterMotionProfile(motion)
    // Mode/policy changes and saving dispose the old local scope and animation.
    // A brand new keyed preview is already fully opaque; it never auto-replays.
    key(motion, profile, enabled) {
        val opacity = remember { Animatable(1f) }
        val scope = rememberCoroutineScope()
        var replay by remember { mutableStateOf<Job?>(null) }
        Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.fillMaxWidth().height(64.dp).dvTestTag("appearance-motion-canvas")
                .background(colors.surfaceContainerHigh, DikoraTokens.controlRadius), contentAlignment = Alignment.Center) {
                // Only this decorative shape fades. Its dimensions, text, controls and
                // touch/semantic targets never move or depend on the animation clock.
                Box(Modifier.size(width = 72.dp, height = 32.dp).dvTestTag("appearance-motion-marker")
                    .graphicsLayer { alpha = opacity.value }
                    .background(colors.primary, DikoraTokens.controlRadius))
            }
            Text("Пример мягкого появления. Если анимации отключены, образец остаётся неподвижным.",
                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            OutlinedButton(
                onClick = {
                    replay?.cancel()
                    replay = if (profile.entryMillis == 0) null else scope.launch {
                        opacity.snapTo(profile.entryStartAlpha)
                        opacity.animateTo(1f, animationSpec = tween(profile.entryMillis))
                    }
                },
                enabled = enabled,
                modifier = Modifier.fillMaxWidth().heightIn(min = DikoraTokens.touchTarget)
                    .dvTestTag("appearance-motion-play"),
                shape = DikoraTokens.controlRadius,
            ) { Text("Показать анимацию") }
        }
    }
}
