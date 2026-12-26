package ru.dikora.app.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.data.appearance.AppearanceSettings

/** Explicit scoped grammar, never inferred from an old persisted colour tuple. */
internal enum class DalveterVisualGrammar { LEGACY, SWISS }
internal val LocalDalveterVisualGrammar = staticCompositionLocalOf { DalveterVisualGrammar.LEGACY }

internal data class DalveterSwissTokens(
    val canvas: Color, val panel: Color, val ink: Color, val mutedInk: Color,
    val accent: Color, val accentText: Color, val actionFill: Color, val actionInk: Color,
    val hairline: Color, val divider: Color, val strongRule: Color, val iconInk: Color,
    val selectionFill: Color, val selectionInk: Color,
)

internal fun dalveterSwissContrast(a: Color, b: Color): Float {
    val x = a.luminance()
    val y = b.luminance()
    return (maxOf(x, y) + 0.05f) / (minOf(x, y) + 0.05f)
}

/** The resolved scheme is authoritative, including a custom accent. */
internal fun resolveDalveterSwissPresentation(
    colors: ColorScheme,
    appearance: AppearanceSettings,
    referencePalette: Boolean = appearance.basePalette == AppearanceBasePalette.SWISS,
): DalveterSwissTokens {
    val canvas = colors.background.copy(alpha = 1f)
    val panel = colors.surface.copy(alpha = 1f)
    val dark = canvas.luminance() < 0.5f
    fun readable(request: Color, surfaces: List<Color>, ratio: Float = 4.5f): Color {
        val options = listOf(request, colors.onSurface, colors.onBackground, Color.Black, Color.White).map { it.copy(alpha = 1f) }
        return options.firstOrNull { c -> surfaces.all { dalveterSwissContrast(c, it) >= ratio } }
            ?: options.maxBy { c -> surfaces.minOf { dalveterSwissContrast(c, it) } }
    }
    val surfaces = listOf(canvas, panel)
    val plainReference = referencePalette && appearance.accentHex == null
    val ink = readable(colors.onSurface, surfaces)
    val muted = readable(colors.onSurfaceVariant, surfaces)
    val accent = if (plainReference) Color(0xFFED111C) else colors.primary.copy(alpha = 1f)
    val desiredAccentText = if (plainReference) {
        if (dark) Color(0xFFFF888E) else Color(0xFFE9111C)
    } else accent
    val accentText = readable(desiredAccentText, surfaces)
    // Reference red/white is 4.4701:1; slightly darker functional red meets AA.
    val actionFill = if (plainReference) Color(0xFFE9111C) else accent
    val actionInk = readable(if (plainReference) Color.White else colors.onPrimary, listOf(actionFill))
    val selectionFill = colors.primaryContainer.copy(alpha = 1f)
    val selectionInk = readable(colors.onPrimaryContainer, listOf(selectionFill))
    val hairline = ink.copy(alpha = 0.16f).compositeOver(panel)
    val divider = ink.copy(alpha = 0.24f).compositeOver(canvas)
    val strongRule = readable(colors.outline, surfaces, 3f)
    return DalveterSwissTokens(canvas, panel, ink, muted, accent, accentText, actionFill, actionInk, hairline, divider, strongRule, ink, selectionFill, selectionInk)
}

/** Real CTA shapes mirror RTL and use a rectangle when width or font size require it. */
internal fun dalveterSwissActionShape(widthDp: Float, fontScale: Float): Shape {
    if (!widthDp.isFinite() || widthDp < 280f || !fontScale.isFinite() || fontScale <= 0f || fontScale > 1.15f) return RectangleShape
    return GenericShape { size, direction ->
        val cut = minOf(size.width * 0.12f, size.height * 0.38f)
        if (direction == LayoutDirection.Ltr) {
            moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width - cut, size.height); lineTo(0f, size.height)
        } else {
            moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width, size.height); lineTo(cut, size.height)
        }
        close()
    }
}

/** Passive enclosure; the caller owns interaction/focus semantics and touch targets. */
internal fun Modifier.dalveterSwissPanelChrome(tokens: DalveterSwissTokens): Modifier =
    background(tokens.panel, RectangleShape).border(1.dp, tokens.hairline, RectangleShape)
