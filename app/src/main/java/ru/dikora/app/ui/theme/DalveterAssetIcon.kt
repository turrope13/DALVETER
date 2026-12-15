package ru.dikora.app.ui.theme

import androidx.annotation.DrawableRes
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource

/** Asset geometry is shared; semantic tint follows the actual app theme, not system theme. */
@Composable
internal fun DalveterAssetIcon(@DrawableRes resource: Int, modifier: Modifier = Modifier,
    contentDescription: String? = null, tint: Color = LocalContentColor.current) {
    Icon(painterResource(resource), contentDescription, modifier, tint)
}
