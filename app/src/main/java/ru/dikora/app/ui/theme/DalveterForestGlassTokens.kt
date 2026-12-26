package ru.dikora.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color

/**
 * Unified "DALVETER Forest Glass" palette tokens derived from the 2026-12-25 visual concept.
 * Bridges the neutral glass Home screen and deep-forest internal modules into one coherent theme.
 */
object DalveterForestGlassTokens {
    val DeepTaigaBackground: Color = Color(0xFF0D1915)
    val FrostedForestSurface: Color = Color(0xFF1C342C)
    val FrostedForestSurfaceElevated: Color = Color(0xFF213D33)
    val GlassBorderStroke: Color = Color(0x33E8F2ED)
    val AuroraMintAccent: Color = Color(0xFF2BE595)
    val OnAuroraMint: Color = Color(0xFF062116)
    val SolarHorizonGold: Color = Color(0xFFE8B85A)
    val MistWhiteText: Color = Color(0xFFE8F2ED)
    val MistSecondaryText: Color = Color(0xFFA6BEB3)

    val DarkColorScheme: ColorScheme = darkColorScheme(
        primary = AuroraMintAccent,
        onPrimary = OnAuroraMint,
        primaryContainer = FrostedForestSurfaceElevated,
        onPrimaryContainer = MistWhiteText,
        secondary = SolarHorizonGold,
        onSecondary = OnAuroraMint,
        background = DeepTaigaBackground,
        onBackground = MistWhiteText,
        surface = FrostedForestSurface,
        onSurface = MistWhiteText,
        surfaceVariant = FrostedForestSurfaceElevated,
        onSurfaceVariant = MistSecondaryText,
        outline = GlassBorderStroke,
    )
}
