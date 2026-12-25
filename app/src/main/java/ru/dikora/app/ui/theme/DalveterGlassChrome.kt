package ru.dikora.app.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ru.dikora.app.R

/** Small, static depth levels. The map and semantic state surfaces must not use this chrome. */
internal enum class DalveterGlassDepth(val elevation: Dp) { PANEL(2.dp), BADGE(1.dp) }
internal enum class DalveterGlassFinish { OFF, FROST, CLEAR }

internal data class DalveterGlassChromeTokens(
    val top: Color,
    val center: Color,
    val bottom: Color,
    val rimTop: Color,
    val rimCenter: Color,
    val rimBottom: Color,
    val foreground: Color,
    val elevation: Dp,
    val finishApplied: DalveterGlassFinish,
    val effectiveIntensity: Int
) {
    val effectsApplied: Boolean get() = finishApplied != DalveterGlassFinish.OFF
}

private const val GlassTextContrast = 4.5f
private const val GlassTextMargin = 4.55f
private const val GlassBorderContrast = 3f

/**
 * Selective glass-like decoration, not a background blur or real refraction. Text always sits
 * on opaque surfaces; only the decorative rim is translucent. An explicit known backdrop
 * lets a caller use a translucent seed without depending on pixels underneath the surface.
 *
 * OFF, zero intensity, or effectsEnabled=false use the solid, shadow-free fallback.
 * Intensity is clamped to 0..100 and reduced if a requested gradient would compromise contrast.
 * Valid caller foregrounds stay unchanged. A locally invalid opaque pair is repaired to readable
 * black/white and uses the solid fallback; disabled alpha is never made stronger.
 */
internal fun dalveterGlassChromeTokens(
    container: Color,
    foreground: Color,
    outline: Color,
    effectsEnabled: Boolean = true,
    depth: DalveterGlassDepth = DalveterGlassDepth.PANEL,
    backdrop: Color = Color.White,
    glassMode: DalveterGlassFinish = DalveterGlassFinish.OFF,
    intensity: Int = 50
): DalveterGlassChromeTokens {
    val behind = if (backdrop.isSpecified) backdrop.copy(alpha = 1f) else Color.White
    val solid = if (container.isSpecified) container.compositeOver(behind) else behind
    val candidate = if (foreground.isSpecified) foreground else glassReadableInk(solid)
    val disabled = candidate.alpha < 1f
    val invalidOpaque = !disabled && glassContrast(candidate, solid) < GlassTextContrast
    val ink = if (invalidOpaque) glassReadableInk(solid) else candidate
    val outlineSeed = if (outline.isSpecified) outline.compositeOver(solid) else glassReadableInk(solid)
    val strongOutline = if (glassContrast(outlineSeed, solid) >= GlassBorderContrast) outlineSeed else glassReadableInk(solid)
    val solidRim = if (disabled) {
        val rim = if (outline.isSpecified) outline else candidate
        rim.copy(alpha = minOf(rim.alpha, candidate.alpha))
    } else {
        strongOutline
    }

    val requested = intensity.coerceIn(0, 100)
    if (effectsEnabled && glassMode != DalveterGlassFinish.OFF && !disabled && !invalidOpaque) {
        val dark = solid.luminance() < 0.35f
        val clear = glassMode == DalveterGlassFinish.CLEAR
        val highlight = if (clear) { if (dark) 0.16f else 0.18f } else { if (dark) 0.10f else 0.12f }
        val lowlight = if (clear) 0.07f else 0.045f
        for (level in requested downTo 1) {
            val strength = level / 100f
            val top = Color.White.copy(alpha = highlight * strength).compositeOver(solid)
            val bottom = Color.Black.copy(alpha = lowlight * strength).compositeOver(solid)
            if (listOf(top, solid, bottom).all { glassContrast(ink, it) >= GlassTextMargin }) {
                fun rim(alpha: Float): Color = strongOutline.copy(alpha = 1f - (1f - alpha) * strength)
                return DalveterGlassChromeTokens(
                    top, solid, bottom,
                    rim(if (clear) 0.82f else 0.68f),
                    rim(if (clear) 0.22f else 0.46f),
                    rim(if (clear) 0.58f else 0.50f),
                    ink, depth.elevation * strength, glassMode, level
                )
            }
        }
    }
    return DalveterGlassChromeTokens(
        solid, solid, solid, solidRim, solidRim, solidRim, ink, 0.dp, DalveterGlassFinish.OFF, 0
    )
}

private fun glassContrast(a: Color, b: Color): Float {
    val x = a.luminance()
    val y = b.luminance()
    return (maxOf(x, y) + 0.05f) / (minOf(x, y) + 0.05f)
}

private fun glassReadableInk(background: Color): Color =
    if (glassContrast(Color.Black, background) >= glassContrast(Color.White, background)) Color.Black else Color.White

/**
 * Static chrome only. It creates no click, focus, role, content description, or motion.
 * A caller owns the original accessible action and provides the text/icon content.
 */
@Composable
internal fun DalveterGlassChrome(
    modifier: Modifier = Modifier,
    shape: Shape = DikoraTokens.controlRadius,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    outlineColor: Color = MaterialTheme.colorScheme.outlineVariant,
    effectsEnabled: Boolean = true,
    depth: DalveterGlassDepth = DalveterGlassDepth.PANEL,
    backdropColor: Color = MaterialTheme.colorScheme.surface,
    glassMode: DalveterGlassFinish = DalveterGlassFinish.OFF,
    intensity: Int = 50,
    // Opt in only on a decorative enclosure/rim, never on a functional input border.
    softDecorativeRim: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val tokens = remember(containerColor, contentColor, outlineColor, effectsEnabled, depth, backdropColor, glassMode, intensity) {
        dalveterGlassChromeTokens(containerColor, contentColor, outlineColor, effectsEnabled, depth, backdropColor, glassMode, intensity)
    }
    // The soft edge is purely decorative: it is not the selected, enabled, or focus cue.
    // Text contrast remains protected by the same measured chrome tokens above.
    val darkSurface = tokens.center.luminance() < 0.5f
    val softTop = Color.White.copy(alpha = if (darkSurface) 0.20f else 0.78f)
    val softBottom = Color.White.copy(alpha = if (darkSurface) 0.05f else 0.32f)
    val softBrush = Brush.verticalGradient(listOf(softTop, softBottom))
    val surface = if (tokens.effectsApplied) {
        val depthElevation = if (softDecorativeRim && depth == DalveterGlassDepth.PANEL)
            maxOf(3.dp, tokens.elevation) else tokens.elevation
        Modifier.shadow(depthElevation, shape, clip = false).clip(shape)
            .background(Brush.verticalGradient(listOf(tokens.top, tokens.center, tokens.bottom)))
    } else {
        Modifier.clip(shape).background(tokens.center)
    }
    val rim = if (softDecorativeRim && tokens.foreground.alpha >= 1f) {
        Modifier.border(1.dp, softBrush, shape)
    } else if (tokens.effectsApplied) {
        Modifier.border(1.dp, Brush.verticalGradient(listOf(tokens.rimTop, tokens.rimCenter, tokens.rimBottom)), shape)
    } else {
        Modifier.border(1.dp, tokens.rimCenter, shape)
    }
    val chrome = surface.then(rim)
    CompositionLocalProvider(LocalContentColor provides tokens.foreground) {
        Box(modifier.then(chrome), content = content)
    }
}

/** Same original 30dp round slot and 18dp vector; the surrounding card/button owns the action. */
@Composable
internal fun DalveterGlassForwardChevron(
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
    backdropColor: Color = MaterialTheme.colorScheme.surface,
    effectsEnabled: Boolean = true,
    glassMode: DalveterGlassFinish = DalveterGlassFinish.OFF,
    intensity: Int = 50,
    softDecorativeRim: Boolean = false,
) {
    val glyph = if (tint.isSpecified) tint else MaterialTheme.colorScheme.onSurfaceVariant
    DalveterGlassChrome(
        modifier = modifier.size(DikoraForwardChevronBadgeSize),
        shape = CircleShape,
        containerColor = glyph.copy(alpha = glyph.alpha * 0.14f),
        contentColor = glyph,
        outlineColor = glyph.copy(alpha = glyph.alpha * 0.24f),
        effectsEnabled = effectsEnabled,
        depth = DalveterGlassDepth.BADGE,
        backdropColor = backdropColor,
        glassMode = glassMode,
        intensity = intensity,
        softDecorativeRim = softDecorativeRim,
    ) {
        Icon(
            painterResource(R.drawable.dv_rework_chevron),
            contentDescription = null,
            modifier = Modifier.align(Alignment.Center).size(18.dp),
            tint = LocalContentColor.current
        )
    }
}
