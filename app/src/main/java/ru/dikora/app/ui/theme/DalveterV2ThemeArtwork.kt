package ru.dikora.app.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.data.appearance.AppearanceGlassMode
import ru.dikora.app.data.appearance.AppearanceSettings

/** Explicit original illustration mapping, not a location, sensor, species or user photo. */
internal fun dalveterV2ThemeArtworkPath(palette: AppearanceBasePalette): String? {
    val name=when(palette) {
        AppearanceBasePalette.TAIGA_V2 -> "taiga"
        AppearanceBasePalette.MARBLE_V2 -> "marble"
        AppearanceBasePalette.AURORA_V2 -> "aurora"
        AppearanceBasePalette.GRAPHITE_V2 -> "graphite"
        AppearanceBasePalette.WOOD_V2 -> "wood"
        AppearanceBasePalette.LAKE_V2 -> "lake"
        AppearanceBasePalette.STONE_V2 -> "stone"
        else -> return null
    }
    return "images/dalveter/themes-v2/$name.webp"
}

/** No layout allocation or image decode when decorative effects are disabled. */
internal fun resolveDalveterV2ThemeArtwork(appearance:AppearanceSettings,widthDp:Int,heightDp:Int,fontScale:Float):String? {
    if (appearance.glassMode==AppearanceGlassMode.OFF || appearance.glassIntensity<=0 ||
        widthDp<360 || heightDp<640 || !fontScale.isFinite() || fontScale<=0f || fontScale>1.15f) return null
    return dalveterV2ThemeArtworkPath(appearance.basePalette)
}

internal fun dalveterV2ArtworkIconWell(colors:ColorScheme):Pair<Color,Color>? {
    fun readable(surface:Color,ink:Color):Boolean {
        if(surface.alpha!=1f || ink.alpha!=1f) return false
        val a=surface.luminance();val b=ink.luminance()
        return (maxOf(a,b)+0.05f)/(minOf(a,b)+0.05f)>=4.5f
    }
    return when {
        readable(colors.primaryContainer,colors.onPrimaryContainer) -> colors.primaryContainer to colors.onPrimaryContainer
        readable(colors.surface,colors.onSurface) -> colors.surface to colors.onSurface
        else -> null
    }
}

/** Opt in only within an explicitly reserved passive decorative slot.
 * Photo is 88dp, bounded decoder384, no content description. Optional existing
 * styled icon sits in its own opaque well, never over the photo or readable text.
 * Caller owns real content, actions and accessibility and MUST NOT use in map,
 * live weather/sensor/identity displays, warning, control or navigation areas.
 * No global theme or persistence effect. */
@Composable
internal fun DalveterV2ThemeArtwork(
    appearance:AppearanceSettings=LocalDalveterAppearanceSettings.current,
    colors:ColorScheme=MaterialTheme.colorScheme,
    iconKey:DalveterIconKey?=null,
    modifier:Modifier=Modifier
) {
    val config=LocalConfiguration.current
    val font=LocalDensity.current.fontScale
    val path=resolveDalveterV2ThemeArtwork(appearance,config.screenWidthDp,config.screenHeightDp,font) ?: return
    val tokens=resolveDalveterV2Presentation(appearance,colors) ?: return
    if(tokens.strength<=0f) return
    Row(modifier.testTag("dv_v2_theme_artwork"),horizontalArrangement=Arrangement.spacedBy(8.dp),
        verticalAlignment=Alignment.CenterVertically) {
        Column(verticalArrangement=Arrangement.spacedBy(4.dp)) {
            DikoraAssetImage(assetPath=path,contentDescription=null,
                modifier=Modifier.size(88.dp).testTag("dv_v2_theme_photo"),
                shape=RoundedCornerShape(14.dp),maxEdge=384)
            DalveterV2DecorativeMotif(Modifier.width(88.dp).height(12.dp)
                .background(colors.surface).testTag("dv_v2_theme_pattern"),appearance,colors,compact=true)
        }
        val well=dalveterV2ArtworkIconWell(colors)
        if(iconKey!=null && well!=null) {
            val shape=RoundedCornerShape(14.dp)
            Box(Modifier.size(44.dp).background(well.first,shape)
                .border(1.dp,well.second.copy(alpha=0.16f),shape).testTag("dv_v2_theme_icon_well"),
                contentAlignment=Alignment.Center) {
                DalveterStyledIcon(key=iconKey,contentDescription=null,modifier=Modifier.size(24.dp),
                    tint=well.second,style=appearance.iconStyle)
            }
        }
    }
}
