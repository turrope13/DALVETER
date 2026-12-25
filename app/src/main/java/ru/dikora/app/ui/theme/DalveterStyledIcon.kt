package ru.dikora.app.ui.theme

import androidx.annotation.DrawableRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Backpack
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import ru.dikora.app.R
import ru.dikora.app.data.appearance.AppearanceIconStyle

/** Stable semantic keys. Changing artwork never changes a destination or callback. */
internal enum class DalveterIconKey {
    NAV_HOME,
    NAV_MAP,
    NAV_OUTING,
    NAV_TOOLS,
    NAV_MORE,
    BOOK,
    CAMERA,
    WEATHER,
    COMPASS,
    SEARCH,
    PROFILE,
    SETTINGS,
    SAFETY,
    LOCATION,
    CALENDAR,
    RULER,
    DOWNLOAD,
    NOTES,
    OFFLINE,
    BACK,
    ADD,
    REFRESH,
    FAVORITE,
    CLOCK,
    LOCK,
}

/** Only consumers of DalveterStyledIcon participate. Existing map artwork is not intercepted. */
internal val LocalAppearanceIconStyle = staticCompositionLocalOf { AppearanceIconStyle.OUTLINE }

internal sealed interface DalveterIconArtwork {
    data class Outline(@DrawableRes val resource: Int) : DalveterIconArtwork
    data class Rounded(val vector: ImageVector) : DalveterIconArtwork
}

/** The current navigation resources are deliberately the exact default, including aliases. */
@DrawableRes
private fun outlineArtwork(key: DalveterIconKey): Int = when (key) {
    DalveterIconKey.NAV_HOME -> R.drawable.dv_rework_home
    DalveterIconKey.NAV_MAP -> R.drawable.dv_rework_map
    DalveterIconKey.NAV_OUTING -> R.drawable.dv_rework_backpack
    DalveterIconKey.NAV_TOOLS -> R.drawable.dv_rework_tools
    DalveterIconKey.NAV_MORE -> R.drawable.dv_rework_more
    DalveterIconKey.BOOK -> R.drawable.dv_rework_book
    DalveterIconKey.CAMERA -> R.drawable.dv_rework_camera
    DalveterIconKey.WEATHER -> R.drawable.dv_rework_cloud_rain
    DalveterIconKey.COMPASS -> R.drawable.dv_rework_compass
    DalveterIconKey.SEARCH -> R.drawable.dv_tabler_search
    DalveterIconKey.PROFILE -> R.drawable.dv_rework_profile
    DalveterIconKey.SETTINGS -> R.drawable.dv_rework_settings
    DalveterIconKey.SAFETY -> R.drawable.dv_rework_shield
    DalveterIconKey.LOCATION -> R.drawable.dv_tabler_map_pin
    DalveterIconKey.CALENDAR -> R.drawable.dv_tabler_calendar
    DalveterIconKey.RULER -> R.drawable.dv_tabler_ruler
    DalveterIconKey.DOWNLOAD -> R.drawable.dv_tabler_download
    DalveterIconKey.NOTES -> R.drawable.dv_tabler_notebook
    DalveterIconKey.OFFLINE -> R.drawable.dv_action_wifi_off
    DalveterIconKey.BACK -> R.drawable.dv_action_back
    DalveterIconKey.ADD -> R.drawable.dv_action_add
    DalveterIconKey.REFRESH -> R.drawable.dv_action_refresh
    DalveterIconKey.FAVORITE -> R.drawable.dv_action_heart
    DalveterIconKey.CLOCK -> R.drawable.dv_action_clock
    DalveterIconKey.LOCK -> R.drawable.dv_action_lock
}

/** Existing Material icons only. WEATHER denotes its destination, not a meteorological reading. */
private fun roundedArtwork(key: DalveterIconKey): ImageVector = when (key) {
    DalveterIconKey.NAV_HOME -> Icons.Rounded.Home
    DalveterIconKey.NAV_MAP -> Icons.Rounded.Map
    DalveterIconKey.NAV_OUTING -> Icons.Rounded.Backpack
    DalveterIconKey.NAV_TOOLS -> Icons.Rounded.Build
    DalveterIconKey.NAV_MORE -> Icons.Rounded.MoreHoriz
    DalveterIconKey.BOOK -> Icons.AutoMirrored.Rounded.MenuBook
    DalveterIconKey.CAMERA -> Icons.Rounded.PhotoCamera
    DalveterIconKey.WEATHER -> Icons.Rounded.Cloud
    DalveterIconKey.COMPASS -> Icons.Rounded.Explore
    DalveterIconKey.SEARCH -> Icons.Rounded.Search
    DalveterIconKey.PROFILE -> Icons.Rounded.Person
    DalveterIconKey.SETTINGS -> Icons.Rounded.Settings
    DalveterIconKey.SAFETY -> Icons.Rounded.Shield
    DalveterIconKey.LOCATION -> Icons.Rounded.Place
    DalveterIconKey.CALENDAR -> Icons.Rounded.CalendarMonth
    DalveterIconKey.RULER -> Icons.Rounded.Straighten
    DalveterIconKey.DOWNLOAD -> Icons.Rounded.Download
    DalveterIconKey.NOTES -> Icons.Rounded.EditNote
    DalveterIconKey.OFFLINE -> Icons.Rounded.CloudOff
    DalveterIconKey.BACK -> Icons.AutoMirrored.Rounded.ArrowBack
    DalveterIconKey.ADD -> Icons.Rounded.Add
    DalveterIconKey.REFRESH -> Icons.Rounded.Refresh
    DalveterIconKey.FAVORITE -> Icons.Rounded.FavoriteBorder
    DalveterIconKey.CLOCK -> Icons.Rounded.Schedule
    DalveterIconKey.LOCK -> Icons.Rounded.Lock
}

/** Exhaustive by both enums: unsupported styles cannot silently substitute a wrong glyph. */
internal fun resolveDalveterIconArtwork(key: DalveterIconKey, style: AppearanceIconStyle): DalveterIconArtwork = when (style) {
    AppearanceIconStyle.OUTLINE -> DalveterIconArtwork.Outline(outlineArtwork(key))
    AppearanceIconStyle.ROUNDED -> DalveterIconArtwork.Rounded(roundedArtwork(key))
}

@Composable
internal fun DalveterStyledIcon(
    key: DalveterIconKey,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    tint: Color = LocalContentColor.current,
    style: AppearanceIconStyle = LocalAppearanceIconStyle.current,
) {
    when (val artwork = remember(key, style) { resolveDalveterIconArtwork(key, style) }) {
        is DalveterIconArtwork.Outline -> Icon(
            painter = painterResource(artwork.resource),
            contentDescription = contentDescription,
            modifier = modifier,
            tint = tint,
        )
        is DalveterIconArtwork.Rounded -> Icon(
            imageVector = artwork.vector,
            contentDescription = contentDescription,
            modifier = modifier,
            tint = tint,
        )
    }
}
