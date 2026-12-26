package ru.dikora.app.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.data.appearance.AppearanceGlassMode
import ru.dikora.app.data.appearance.AppearanceSettings

/** Seven owner-approved V2 concept motifs. Old palettes and map are never opted in. */
internal enum class DalveterV2Motif { CONTOUR, MARBLE, AURORA, GRAPHITE, WOOD, LAKE, STONE }

internal data class DalveterV2PresentationTokens(
    val motif: DalveterV2Motif,
    val top: Color,
    val center: Color,
    val bottom: Color,
    /** Decorative perimeter only; never use as a functional input/focus/state border. */
    val rim: Color,
    val ornament: Color,
    val strength: Float,
)

/**
 * Static, opaque panel tone. Only V2 appearance choices opt in; no map branch or
 * global theme changes. The caller retains typography, controls, shape and
 * semantics. Motif and photographic art belong to a separate decorative area,
 * never behind a heading, body text, values or state indicator.
 */
internal fun resolveDalveterV2Presentation(
    appearance: AppearanceSettings,
    colors: ColorScheme
): DalveterV2PresentationTokens? {
    val motif = when (appearance.basePalette) {
        AppearanceBasePalette.TAIGA_V2 -> DalveterV2Motif.CONTOUR
        AppearanceBasePalette.MARBLE_V2 -> DalveterV2Motif.MARBLE
        AppearanceBasePalette.AURORA_V2 -> DalveterV2Motif.AURORA
        AppearanceBasePalette.GRAPHITE_V2 -> DalveterV2Motif.GRAPHITE
        AppearanceBasePalette.WOOD_V2 -> DalveterV2Motif.WOOD
        AppearanceBasePalette.LAKE_V2 -> DalveterV2Motif.LAKE
        AppearanceBasePalette.STONE_V2 -> DalveterV2Motif.STONE
        else -> return null
    }
    val requested = if (appearance.glassMode == AppearanceGlassMode.OFF) 0f
        else appearance.glassIntensity.coerceIn(0, 100) / 100f
    val strength = requested * if (appearance.glassMode == AppearanceGlassMode.FROST) 0.65f else 1f
    val center = colors.surface
    fun blend(base: Color, tint: Color, alpha: Float) = tint.copy(alpha = alpha).compositeOver(base)
    fun contrast(a: Color, b: Color): Float {
        val x = a.luminance(); val y = b.luminance()
        return (maxOf(x, y) + 0.05f) / (minOf(x, y) + 0.05f)
    }
    val inks = listOf(colors.onSurface, colors.onSurfaceVariant, colors.primary,
        colors.secondary, colors.tertiary, colors.error)
    // Assess the entire RGB segment conservatively, not just its end points.
    // Relative luminance is monotonic per sRGB channel, so this bounding box
    // encloses the intermediate colors. Reject any segment that can cross an ink.
    fun safeSegment(a: Color, b: Color): Boolean {
        val low = Color(minOf(a.red,b.red), minOf(a.green,b.green), minOf(a.blue,b.blue))
        val high = Color(maxOf(a.red,b.red), maxOf(a.green,b.green), maxOf(a.blue,b.blue))
        val lowL = low.luminance(); val highL = high.luminance()
        return inks.all { ink ->
            val inkL = ink.luminance()
            when {
                inkL < lowL -> contrast(ink, low) >= 4.5f
                inkL > highL -> contrast(ink, high) >= 4.5f
                else -> false
            }
        }
    }
    val proposedTop = blend(center, colors.surfaceContainerHighest, 0.70f * strength)
    val proposedBottom = blend(center, colors.surfaceContainerLow, 0.70f * strength)
    val top = if (strength > 0f && safeSegment(center, proposedTop)) proposedTop else center
    val bottom = if (strength > 0f && safeSegment(center, proposedBottom)) proposedBottom else center
    val rim = blend(center, colors.outlineVariant, 0.30f + 0.18f * strength)
    val ornament = colors.outlineVariant.copy(alpha = 0.14f * strength)
    return DalveterV2PresentationTokens(motif, top, center, bottom, rim, ornament, strength)
}

/** The caller owns clickable/selectable/focus, touch size, padding and clipping.
 * Apply only to existing decorative enclosures, not to functional button borders.
 * Never set text colour from this helper; the active MaterialTheme is authoritative.
 */
internal fun Modifier.dalveterV2PanelChrome(
    tokens: DalveterV2PresentationTokens?,
    shape: Shape
): Modifier {
    if (tokens == null) return this
    val fill = if (tokens.top == tokens.center && tokens.bottom == tokens.center)
        Modifier.background(tokens.center, shape)
    else Modifier.background(Brush.verticalGradient(listOf(tokens.top, tokens.center, tokens.bottom)), shape)
    return this.then(fill).border(1.dp, tokens.rim, shape)
}

/** Cached paths follow the approved original concept motif grammar, no raster
 * textures, new libraries, animation, input interception or accessibility nodes.
 * Caller must assign a bounded blank/photographic decoration slot. A disabled
 * effect keeps that slot's size but draws nothing; never overlay readable text.
 */
@Composable
internal fun DalveterV2DecorativeMotif(
    modifier: Modifier = Modifier,
    appearance: AppearanceSettings = LocalDalveterAppearanceSettings.current,
    colors: ColorScheme = MaterialTheme.colorScheme,
    compact: Boolean = false
) {
    val tokens = remember(appearance, colors) { resolveDalveterV2Presentation(appearance, colors) }
    val decor = if (tokens == null || tokens.strength <= 0f) Modifier else Modifier.drawWithCache {
        val fullPaths = if (size.width > 0f && size.height > 0f && size.width.isFinite() && size.height.isFinite())
            motifPaths(tokens.motif, size.width, size.height) else emptyList()
        // The narrow atlas swatch needs actual negative space. Keep the original
        // geometry and colour, but space apart two representative paths.
        // Wood grain is vertical and already retains its original breathing room.
        val paths = if (!compact || tokens.motif == DalveterV2Motif.WOOD) fullPaths
        else {
            val indices = when (tokens.motif) {
                DalveterV2Motif.CONTOUR, DalveterV2Motif.LAKE, DalveterV2Motif.STONE -> setOf(1, 4)
                DalveterV2Motif.MARBLE, DalveterV2Motif.AURORA -> setOf(1, 3)
                DalveterV2Motif.GRAPHITE -> setOf(1, 6)
                DalveterV2Motif.WOOD -> emptySet()
            }
            fullPaths.filterIndexed { index, _ -> index in indices }
        }
        val lineWidth = 0.8.dp.toPx()
        onDrawBehind {
            clipRect {
                paths.forEach { drawPath(it, color = tokens.ornament,
                    style = Stroke(width = lineWidth, cap = StrokeCap.Round)) }
            }
        }
    }
    Box(modifier.then(decor))
}

/** Geometry is bounded to at most eight paths, one allocation per size change. */
private fun motifPaths(motif: DalveterV2Motif, width: Float, height: Float): List<Path> {
    fun path(lines: Path.() -> Unit) = Path().apply(lines)
    return when (motif) {
        DalveterV2Motif.CONTOUR -> List(6) { i ->
            val y=height*(0.10f+i*0.15f)
            path { moveTo(0f,y); cubicTo(width*0.25f,y-height*0.09f,width*0.35f,y+height*0.15f,width*0.62f,y)
                quadraticTo(width*0.80f,y-height*0.08f,width,y+height*0.03f) }
        }
        DalveterV2Motif.MARBLE -> List(5) { i ->
            val y=height*(0.08f+i*0.20f)
            path { moveTo(0f,y); cubicTo(width*0.20f,y+height*0.17f,width*0.43f,y-height*0.18f,width*0.61f,y+height*0.03f)
                cubicTo(width*0.70f,y+height*0.16f,width*0.91f,y-height*0.10f,width,y) }
        }
        DalveterV2Motif.AURORA -> List(5) { i ->
            val y=height*(0.22f+i*0.17f)
            path { moveTo(0f,y); cubicTo(width*0.30f,y-height*0.56f,width*0.64f,y-height*0.36f,width,y-height*0.13f) }
        }
        DalveterV2Motif.GRAPHITE -> List(8) { i ->
            val y=height*(i+1)/9f
            path { moveTo(0f,y); lineTo(width,y) }
        }
        DalveterV2Motif.WOOD -> List(6) { i ->
            val x=width*(0.06f+i*0.17f)
            path { moveTo(x,0f); cubicTo(x-width*0.08f,height*0.26f,x+width*0.09f,height*0.53f,x,height*0.68f)
                quadraticTo(x-width*0.07f,height*0.85f,x+width*0.035f,height) }
        }
        DalveterV2Motif.LAKE -> List(6) { i ->
            val y=height*(0.08f+i*0.16f)
            path { moveTo(0f,y); cubicTo(width*0.25f,y+height*0.07f,width*0.48f,y-height*0.07f,width*0.69f,y)
                quadraticTo(width*0.84f,y+height*0.04f,width,y) }
        }
        DalveterV2Motif.STONE -> List(7) { i ->
            val y=height*(0.07f+i*0.14f)
            val direction=if (i%2==0) 1f else -1f
            path { moveTo(0f,y); lineTo(width*0.27f,y+height*0.09f*direction)
                lineTo(width*0.51f,y-height*0.06f*direction); lineTo(width*0.78f,y+height*0.02f*direction); lineTo(width,y) }
        }
    }
}
