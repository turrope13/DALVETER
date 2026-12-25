package ru.dikora.app.ui.theme

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import ru.dikora.app.R

/** A decorative, direction-aware chevron; the parent owns the touch target and semantics. */
@Composable
internal fun DikoraForwardChevron(
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current
) = Icon(
    painterResource(R.drawable.dv_rework_chevron),
    contentDescription = null,
    modifier = modifier.size(20.dp),
    tint = tint
)
