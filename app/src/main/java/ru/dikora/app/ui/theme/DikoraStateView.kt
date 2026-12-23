package ru.dikora.app.ui.theme

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * DESIGN INTELLIGENCE LAB component: dv-state-views.
 *
 * One family for empty / loading / error / info states across screens.
 * Own implementation (Open UI licence audit: ideas only, no copied assets).
 * - light + dark themes via [MaterialTheme.colorScheme]
 * - no entrance animation (reduced-motion friendly by construction)
 * - error/loading announce via polite live region; title is a heading
 * - optional single action with a 48dp-min touch target
 */
enum class DikoraStateKind { EMPTY, LOADING, ERROR, INFO }

@Composable
fun DikoraStateView(
    kind: DikoraStateKind,
    title: String,
    detail: String = "",
    icon: ImageVector? = null,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val (background, foreground) = when (kind) {
        DikoraStateKind.ERROR -> colors.errorContainer to colors.onErrorContainer
        DikoraStateKind.EMPTY, DikoraStateKind.INFO -> colors.surfaceVariant to colors.onSurfaceVariant
        DikoraStateKind.LOADING -> colors.surfaceVariant to colors.onSurfaceVariant
    }
    val announce = kind == DikoraStateKind.ERROR || kind == DikoraStateKind.LOADING
    val fontScale = LocalDensity.current.fontScale
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (announce) Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                else Modifier
            ),
        shape = DikoraTokens.cardRadius,
        color = background,
        contentColor = foreground,
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(14.dp)) {
            val stacked = preferStackedStateView(maxWidth.value.toInt(), fontScale)
            val iconSlot: @Composable () -> Unit = {
                if (kind == DikoraStateKind.LOADING) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.dp,
                        color = foreground,
                    )
                } else {
                    Icon(
                        icon ?: Icons.Rounded.Info,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                        tint = foreground,
                    )
                }
            }
            val textSlot: @Composable () -> Unit = {
                Column(
                    Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        title,
                        modifier = Modifier.semantics { heading() },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (detail.isNotBlank()) {
                        Text(detail, style = MaterialTheme.typography.bodySmall)
                    }
                    if (actionText != null && onAction != null) {
                        TextButton(
                            onClick = onAction,
                            modifier = Modifier.align(Alignment.Start),
                        ) {
                            Text(actionText)
                        }
                    }
                }
            }
            if (stacked) {
                Column(
                    Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    iconSlot()
                    textSlot()
                }
            } else {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    iconSlot()
                    textSlot()
                }
            }
        }
    }
}

/** Stack vertically when the container is narrow or the font is enlarged. */
internal fun preferStackedStateView(widthDp: Int, fontScale: Float): Boolean =
    widthDp < 360 || fontScale >= 1.3f
