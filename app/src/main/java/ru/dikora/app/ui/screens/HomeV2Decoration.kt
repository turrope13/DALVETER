package ru.dikora.app.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.data.appearance.AppearanceGlassMode
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.ui.theme.DalveterV2DecorativeMotif
import ru.dikora.app.ui.theme.DikoraAssetBitmapCache
import ru.dikora.app.ui.theme.LocalDalveterAppearanceSettings

/** Existing project art only; no selected location, weather reading or user photo. */
private fun homeV2WallpaperAsset(palette: AppearanceBasePalette): String? = when (palette) {
    AppearanceBasePalette.TAIGA_V2, AppearanceBasePalette.LAKE_V2 -> "visual/bg_taiga_lake_sunrise.webp"
    AppearanceBasePalette.MARBLE_V2 -> "visual/bg_spring_birch_forest.webp"
    AppearanceBasePalette.AURORA_V2 -> "visual/bg_mountain_valley_sunset.webp"
    AppearanceBasePalette.GRAPHITE_V2 -> "visual/bg_overcast_mountain_river.webp"
    AppearanceBasePalette.WOOD_V2 -> "visual/bg_autumn_forest_trail.webp"
    AppearanceBasePalette.STONE_V2 -> "visual/bg_alpine_trail.webp"
    else -> null
}

private fun homeV2CardPhotoAsset(tag: String): String? = when (tag) {
    "weather" -> "images/weather_hero.jpg"
    "outing" -> "images/planner_hero.jpg"
    "community" -> "images/community_hero.jpg"
    else -> null
}

private fun homeV2EffectsEnabled(appearance: AppearanceSettings, fontScale: Float): Boolean =
    homeV2WallpaperAsset(appearance.basePalette) != null &&
        appearance.glassMode != AppearanceGlassMode.OFF && appearance.glassIntensity > 0 &&
        fontScale.isFinite() && fontScale < 1.3f

/** Conservative alpha ceiling: black and white bound every unknown RGB photo pixel.
 * Every foreground stays readable over every sampled actual chrome stop. The
 * layer is optional: no valid contrast margin means no image/no decode. */
private fun homeV2SafeDecorAlpha(requested: Float, surfaces: List<Color>, inks: List<Color>): Float {
    if (surfaces.isEmpty() || inks.isEmpty()) return 0f
    fun contrast(a: Color, b: Color): Float {
        val x = a.luminance(); val y = b.luminance()
        return (maxOf(x, y) + 0.05f) / (minOf(x, y) + 0.05f)
    }
    for (step in (requested.coerceIn(0f, 1f) * 100).toInt() downTo 1) {
        val alpha = step / 100f
        val safe = surfaces.all { surface ->
            listOf(Color.Black, Color.White).all { extreme ->
                val composite = extreme.copy(alpha = alpha).compositeOver(surface)
                inks.all { contrast(it, composite) >= 4.55f }
            }
        }
        if (safe) return alpha
    }
    return 0f
}

/** Asynchronous, bounded actual bitmap only. The existing decoder/cache enforces
 * size/allocation limits; absent or undecodable assets render nothing, not a fake
 * scene. The readiness tag exists only after a real decoded Image is mounted. */
@Composable
private fun HomeV2DecorPhoto(
    assetPath: String,
    maxEdge: Int,
    tag: String,
    modifier: Modifier,
    opacity: Float,
    fadeStart: Color? = null,
) {
    if (opacity <= 0f) return
    val cacheKey = DikoraAssetBitmapCache.key(assetPath, maxEdge)
    key(cacheKey) {
        val context = LocalContext.current
        val cached = remember(cacheKey) { DikoraAssetBitmapCache.get(cacheKey) }
        val bitmap by produceState<Bitmap?>(initialValue = cached, key1 = cacheKey) {
            if (cached == null) value = withContext(Dispatchers.IO) {
                DikoraAssetBitmapCache.prefetch(context, assetPath, maxEdge)
            }
        }
        val image = bitmap
        // Keep the keyed composition's normal exit path, matching DikoraAssetImage.
        // No image/scrim/readiness node is emitted until a real bitmap exists.
        if (image != null) {
            // The entire photo and its scrim are one alpha-bounded layer.
            Box(modifier.alpha(opacity)) {
                Image(bitmap = remember(image) { image.asImageBitmap() }, contentDescription = null,
                    modifier = Modifier.fillMaxSize().testTag(tag), contentScale = ContentScale.Crop)
                if (fadeStart != null) {
                    Box(Modifier.matchParentSize().background(Brush.horizontalGradient(
                        0f to fadeStart, 0.42f to fadeStart.copy(alpha = 0.75f), 1f to Color.Transparent
                    )))
                }
            }
        }
    }
}

/** Only the primary Home viewport; cards, header and dock remain opaque above it.
 * No decorative layer when legacy, OFF, zero or accessibility font is selected. */
@Composable
internal fun HomeV2Wallpaper(modifier: Modifier = Modifier) {
    val appearance = LocalDalveterAppearanceSettings.current
    val colors = MaterialTheme.colorScheme
    if (!homeV2EffectsEnabled(appearance, LocalDensity.current.fontScale)) return
    val path = homeV2WallpaperAsset(appearance.basePalette) ?: return
    val strength = appearance.glassIntensity.coerceIn(0, 100) / 100f
    val budget = remember(colors, strength) {
        homeV2SafeDecorAlpha(0.18f * strength, listOf(colors.background),
            listOf(colors.onBackground, colors.onSurface, colors.onSurfaceVariant))
    }
    if (budget <= 0f) return
    Box(modifier) {
        HomeV2DecorPhoto(path, 640, "home-v2-wallpaper", Modifier.matchParentSize(), budget)
        // The shared approved motif is static; the Home header/cards are opaque,
        // so visible wallpaper ornaments remain in the otherwise empty gutters.
        DalveterV2DecorativeMotif(Modifier.matchParentSize().testTag("home-v2-motif-${appearance.basePalette.name}"),
            appearance = appearance, colors = colors)
    }
}

/** A quiet right-hand photo as an underlay, never a new column or action. */
@Composable
internal fun HomeV2HeaderPhoto(tag: String, chrome: HomeDashboardChromeTokens, modifier: Modifier = Modifier) {
    val appearance = LocalDalveterAppearanceSettings.current
    val colors = MaterialTheme.colorScheme
    if (!homeV2EffectsEnabled(appearance, LocalDensity.current.fontScale)) return
    val path = homeV2CardPhotoAsset(tag) ?: return
    val strength = appearance.glassIntensity.coerceIn(0, 100) / 100f
    val budget = remember(chrome, colors, strength) {
        val stops = listOf(chrome.top, chrome.center, chrome.bottom)
        // Include intermediate vertical gradient colors, not just the endpoints.
        val samples = stops.zipWithNext().flatMap { (a, b) ->
            (0..16).map { step -> androidx.compose.ui.graphics.lerp(a, b, step / 16f) }
        }
        homeV2SafeDecorAlpha(0.72f * strength, samples, listOf(colors.onSurface, colors.onSurfaceVariant))
    }
    if (budget <= 0f) return
    Box(modifier) {
        HomeV2DecorPhoto(path, 320, "home-v2-photo-$tag",
            Modifier.align(Alignment.TopEnd).width(160.dp).height(56.dp).clip(RoundedCornerShape(14.dp)),
            budget, fadeStart = chrome.center)
    }
}
