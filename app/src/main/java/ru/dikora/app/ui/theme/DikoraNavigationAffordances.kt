package ru.dikora.app.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import ru.dikora.app.R

/** Shared visual slot; the opposite spacer in a centered label uses this same size. */
internal val DikoraForwardChevronBadgeSize = 30.dp

/** Decorative direction cue. The parent owns the touch target and accessibility semantics. */
@Composable
internal fun DikoraForwardChevron(
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current
) {
    // Derive both layers from the caller's content color, not a hardcoded light/dark palette.
    // This also preserves disabled-content alpha rather than strengthening disabled arrows.
    Box(
        modifier = modifier.size(DikoraForwardChevronBadgeSize)
            .background(tint.copy(alpha = tint.alpha * 0.14f), CircleShape)
            .border(1.dp, tint.copy(alpha = tint.alpha * 0.24f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painterResource(R.drawable.dv_rework_chevron),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = tint
        )
    }
}
