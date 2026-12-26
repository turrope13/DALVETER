package ru.dikora.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color

/**
 * Seven distinct V2 style palettes, from the owner-approved visual study.
 * Opposite light/dark pairs are adapted for real legible UI. Semantic roles
 * inherit the verified base. The existing accent resolver fits concept seed
 * colors to all actual surfaces; artwork gradients are separate decorations.
 */
private fun premiumV2Scheme(
    dark: Boolean,
    background: Color,
    surface: Color,
    highest: Color,
    low: Color,
    selected: Color,
    ink: Color,
    muted: Color,
    outline: Color,
    accentSeed: String,
): ColorScheme {
    val reference = if (dark) VioletDarkColors else VioletLightColors
    val base = reference.copy(
        background = background, onBackground = ink,
        surface = surface, onSurface = ink,
        surfaceVariant = highest, onSurfaceVariant = muted,
        surfaceContainerLowest = background,
        surfaceContainerLow = low,
        surfaceContainer = surface,
        surfaceContainerHigh = surface,
        surfaceContainerHighest = highest,
        surfaceDim = if (dark) background else highest,
        surfaceBright = if (dark) highest else surface,
        outline = outline, outlineVariant = outline,
        primaryContainer = selected,
    )
    return appearanceColorScheme(base, accentSeed, dark)
}

internal val TaigaV2LightColors = premiumV2Scheme(
    false, Color(0xFFF1F6F1), Color(0xFFFCFEFB), Color(0xFFE3EEE4), Color(0xFFF5F9F4),
    Color(0xFFE4EEE5), Color(0xFF193329), Color(0xFF4D6256), Color(0xFF5F7265), "#246C52"
)

internal val TaigaV2DarkColors = premiumV2Scheme(
    true, Color(0xFF07110F), Color(0xFF152A23), Color(0xFF253F35), Color(0xFF0E1E19),
    Color(0xFF26483B), Color(0xFFF2F9F5), Color(0xFFA9C6B9), Color(0xFF82BBA4), "#40E4A2"
)

internal val MarbleV2LightColors = premiumV2Scheme(
    false, Color(0xFFF8F5EC), Color(0xFFFFFFFF), Color(0xFFE5E3DC), Color(0xFFF2F0EA),
    Color(0xFFE4E8DE), Color(0xFF24302D), Color(0xFF54625A), Color(0xFF656C60), "#236C59"
)

internal val MarbleV2DarkColors = premiumV2Scheme(
    true, Color(0xFF151C1A), Color(0xFF27312D), Color(0xFF34423A), Color(0xFF1E2823),
    Color(0xFF293831), Color(0xFFF5F2E9), Color(0xFFC7D3C7), Color(0xFFA0B1A3), "#94D9BC"
)

internal val AuroraV2LightColors = premiumV2Scheme(
    false, Color(0xFFEEF1FA), Color(0xFFFCFDFF), Color(0xFFE4E8F4), Color(0xFFF5F6FC),
    Color(0xFFE4E8F4), Color(0xFF232D42), Color(0xFF525F76), Color(0xFF66758E), "#416985"
)

internal val AuroraV2DarkColors = premiumV2Scheme(
    true, Color(0xFF0A0D1D), Color(0xFF1C293E), Color(0xFF293852), Color(0xFF121D31),
    Color(0xFF283A53), Color(0xFFF3F4FF), Color(0xFFCBD4E8), Color(0xFF9297D7), "#9BE9E3"
)

internal val GraphiteV2LightColors = premiumV2Scheme(
    false, Color(0xFFEEF0F3), Color(0xFFFCFDFF), Color(0xFFE6E9EE), Color(0xFFF5F6F8),
    Color(0xFFE5EDF6), Color(0xFF25303B), Color(0xFF535F6C), Color(0xFF66758E), "#355C80"
)

internal val GraphiteV2DarkColors = premiumV2Scheme(
    true, Color(0xFF0D1014), Color(0xFF252B32), Color(0xFF343B43), Color(0xFF1A1F25),
    Color(0xFF343E49), Color(0xFFF2F4F7), Color(0xFFB6BCC6), Color(0xFF9DA9B6), "#B7D7F5"
)

internal val WoodV2LightColors = premiumV2Scheme(
    false, Color(0xFFF7F1E7), Color(0xFFFFFCF5), Color(0xFFEDE5D7), Color(0xFFFAF6EF),
    Color(0xFFEDE5D7), Color(0xFF30281F), Color(0xFF62564B), Color(0xFF786C59), "#48613F"
)

internal val WoodV2DarkColors = premiumV2Scheme(
    true, Color(0xFF22160F), Color(0xFF302820), Color(0xFF4A3C30), Color(0xFF241D17),
    Color(0xFF403A2E), Color(0xFFF8F0DF), Color(0xFFD3C0A2), Color(0xFFB99C73), "#BDD2A4"
)

internal val LakeV2LightColors = premiumV2Scheme(
    false, Color(0xFFEAF5F8), Color(0xFFFBFEFF), Color(0xFFDEEAF0), Color(0xFFF2F9FB),
    Color(0xFFDEEAF0), Color(0xFF19333F), Color(0xFF49616E), Color(0xFF647D7E), "#246D83"
)

internal val LakeV2DarkColors = premiumV2Scheme(
    true, Color(0xFF061A23), Color(0xFF1A3843), Color(0xFF28505B), Color(0xFF102B37),
    Color(0xFF234653), Color(0xFFEFFCFF), Color(0xFFB7DAE1), Color(0xFF85C5D0), "#71D9E5"
)

internal val StoneV2LightColors = premiumV2Scheme(
    false, Color(0xFFEFF2ED), Color(0xFFFCFEFB), Color(0xFFE3E9E1), Color(0xFFF5F8F3),
    Color(0xFFE3E9E1), Color(0xFF26352D), Color(0xFF52645B), Color(0xFF667669), "#685B31"
)

internal val StoneV2DarkColors = premiumV2Scheme(
    true, Color(0xFF15191C), Color(0xFF293632), Color(0xFF404B47), Color(0xFF212A27),
    Color(0xFF374742), Color(0xFFF0F6F1), Color(0xFFC0CDC5), Color(0xFFA6B7AE), "#D9C38C"
)

