package ru.dikora.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import kotlin.math.pow
import kotlin.math.roundToInt

private val opaqueAppearanceHex = Regex("#[0-9A-Fa-f]{6}")
private const val ContrastTarget = 4.55 // AA 4.5 plus rounding margin

/**
 * Derives only the accent roles of an opaque sRGB non-map color scheme.
 * Invalid/unset choices leave the exact original object intact. Use the approved
 * modern light or dark scheme as [base]; never call this for the legacy map.
 *
 * The supplied hex is a seed: the displayed accent may be lighter/darker to
 * remain readable. Neutral and semantic colors (including error) stay unchanged.
 */
internal fun appearanceColorScheme(base: ColorScheme, accentHex: String?, dark: Boolean): ColorScheme {
    val rgb = accentHex?.takeIf(opaqueAppearanceHex::matches)?.substring(1)?.toLongOrNull(16)
        ?: return base
    val seed = Color(0xFF000000L or rgb)
    val surfaces = listOf(
        base.background, base.surface, base.surfaceVariant, base.surfaceDim, base.surfaceBright,
        base.surfaceContainerLowest, base.surfaceContainerLow, base.surfaceContainer,
        base.surfaceContainerHigh, base.surfaceContainerHighest
    )
    val unchangedText = listOf(base.onSurface, base.onSurfaceVariant, base.secondary, base.tertiary, base.error)
    // Keep semantic text readable even when used on a selected card. If needed,
    // reduce the tint instead of changing semantic colors.
    val container = (40 downTo 0).asSequence()
        .map { step -> mixAppearanceColor(base.surface, seed, step) }
        .firstOrNull { candidate -> unchangedText.all { appearanceContrast(it, candidate) >= ContrastTarget } }
        ?: return base
    val primary = fitAppearanceContrast(
        seed, surfaces + container, if (dark) Color.White else Color.Black, includeTintedActions = true
    ) ?: return base
    val inversePrimary = fitAppearanceContrast(
        seed, listOf(base.inverseSurface), if (dark) Color.Black else Color.White, includeTintedActions = false
    ) ?: return base
    return base.copy(
        primary = primary,
        onPrimary = bestAppearanceText(primary),
        primaryContainer = container,
        onPrimaryContainer = bestAppearanceText(container),
        inversePrimary = inversePrimary,
        surfaceTint = primary
    )
}

/** First 8-bit blend towards the contrast endpoint that meets every background. */
private fun fitAppearanceContrast(
    seed: Color,
    backgrounds: List<Color>,
    endpoint: Color,
    includeTintedActions: Boolean
): Color? {
    val backgroundLuminance = backgrounds.map(::appearanceLuminance)
    for (step in 0..255) {
        val candidate = mixAppearanceColor(seed, endpoint, step)
        val candidateLuminance = appearanceLuminance(candidate)
        if (backgrounds.indices.all { i ->
                appearanceContrast(candidateLuminance, backgroundLuminance[i]) >= ContrastTarget &&
                    (!includeTintedActions || appearanceContrast(
                        candidateLuminance, appearanceLuminance(mixAppearanceColor(backgrounds[i], candidate, 51))
                    ) >= ContrastTarget)
            }) return candidate
    }
    return null
}

private fun bestAppearanceText(background: Color): Color =
    if (appearanceContrast(Color.Black, background) >= appearanceContrast(Color.White, background)) {
        Color.Black
    } else {
        Color.White
    }

/** Opaque sRGB interpolation with deterministic 8-bit channel rounding. */
private fun mixAppearanceColor(from: Color, to: Color, step: Int): Color {
    fun channel(a: Float, b: Float): Long {
        val start = (a * 255f).roundToInt()
        val end = (b * 255f).roundToInt()
        return ((start * (255 - step) + end * step + 127) / 255).toLong()
    }
    val red = channel(from.red, to.red)
    val green = channel(from.green, to.green)
    val blue = channel(from.blue, to.blue)
    return Color(0xFF000000L or (red shl 16) or (green shl 8) or blue)
}

private fun appearanceContrast(a: Color, b: Color): Double =
    appearanceContrast(appearanceLuminance(a), appearanceLuminance(b))

private fun appearanceContrast(a: Double, b: Double): Double =
    (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)

private fun appearanceLuminance(color: Color): Double {
    fun linear(channel: Float): Double {
        val value = channel.toDouble()
        return if (value <= 0.04045) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)
    }
    return 0.2126 * linear(color.red) + 0.7152 * linear(color.green) + 0.0722 * linear(color.blue)
}
