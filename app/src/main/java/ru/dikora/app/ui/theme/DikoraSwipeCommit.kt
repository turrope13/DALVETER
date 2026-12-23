package ru.dikora.app.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight

/**
 * Design Lab 5/5 — Swipe Commit (§3.5): gesture confirmation with an
 * accessible button alternative.
 *
 * Contract:
 * - Drag progress is visualized continuously; [onCommit] fires ONLY when the
 *   released progress reaches [threshold] (default 66%) — short drags snap
 *   back (protection against accidental triggering).
 * - [commitButtonLabel] renders a regular button that performs the SAME
 *   action, so the gesture is never the only path (TalkBack, large font,
 *   one-handed use).
 * - Cancel = release below threshold; visual feedback = fill + armed colour.
 *
 * Used for place deletion in PlacesScreen: the swipe path commits directly,
 * the button path opens the confirmation dialog (defence in depth).
 */
@Composable
fun DikoraSwipeCommit(
    label: String,
    onCommit: () -> Unit,
    modifier: Modifier = Modifier,
    commitButtonLabel: String = "Подтвердить",
    hint: String = "Свайпните вправо",
    threshold: Float = 0.66f,
    enabled: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    var trackWidth by remember { mutableFloatStateOf(1f) }
    var progress by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    val armed = progress >= threshold

    Row(
        modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier
                .weight(1f)
                .height(DikoraTokens.touchTarget)
                .clip(DikoraTokens.controlRadius)
                .background(if (armed) colors.errorContainer else colors.surfaceVariant)
                .onSizeChanged { trackWidth = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(enabled, threshold) {
                    if (!enabled) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = { dragging = true },
                        onDragEnd = {
                            dragging = false
                            if (progress >= threshold) {
                                progress = 0f
                                onCommit()
                            } else {
                                progress = 0f
                            }
                        },
                        onDragCancel = {
                            dragging = false
                            progress = 0f
                        },
                    ) { _, dragAmount ->
                        val maxDrag = trackWidth * threshold
                        progress = (progress + dragAmount / maxDrag).coerceIn(0f, 1f)
                    }
                }
                .semantics {
                    contentDescription = "$label. $hint. Отпустите на $threshold для подтверждения"
                }
                .testTag("swipe-commit"),
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(progress.coerceIn(0.02f, 1f))
                    .background(if (armed) colors.error.copy(alpha = 0.35f) else colors.primary.copy(alpha = 0.20f)),
            )
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 8.dp)
                    .offset { IntOffset((progress * (trackWidth - DikoraTokens.touchTarget.toPx())).roundToInt(), 0) }
                    .size(DikoraTokens.touchTarget)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (armed) colors.error else colors.primary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.onPrimary)
            }
            Text(
                if (armed) "Отпустите для подтверждения" else "$label · $hint",
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(start = 52.dp, end = 12.dp),
                style = MaterialTheme.typography.labelMedium,
                color = if (armed) colors.onErrorContainer else colors.onSurfaceVariant,
            )
        }
        // Accessible alternative: a plain button performing the same action.
        TextButton(
            onClick = onCommit,
            enabled = enabled,
            modifier = Modifier.testTag("swipe-commit-button"),
        ) {
            Text(commitButtonLabel)
        }
    }
}
