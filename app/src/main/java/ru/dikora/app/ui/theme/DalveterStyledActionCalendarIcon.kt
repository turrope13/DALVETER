package ru.dikora.app.ui.theme

import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import ru.dikora.app.R
import ru.dikora.app.data.appearance.AppearanceIconStyle

/** Explicit opt-in for existing non-map date controls. The original source is distinct
 * from the Tabler calendar preset and must remain exact in the default outline style. */
@Composable
internal fun DalveterStyledActionCalendarIcon(
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    tint: Color = LocalContentColor.current,
) {
    if (LocalAppearanceIconStyle.current == AppearanceIconStyle.ROUNDED) {
        DalveterStyledIcon(key = DalveterIconKey.CALENDAR,
            modifier = modifier, contentDescription = contentDescription, tint = tint)
    } else {
        DalveterAssetIcon(R.drawable.dv_action_calendar,
            modifier = modifier, contentDescription = contentDescription, tint = tint)
    }
}
