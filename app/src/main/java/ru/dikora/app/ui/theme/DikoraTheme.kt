package ru.dikora.app.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.dikora.app.R

// Preserve the previously released map colors separately from the new UI theme.
internal val LegacyMapLightColors = lightColorScheme(
    primary = DikoraPalette.ForestGreen,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCEAD9),
    onPrimaryContainer = DikoraPalette.ForestGreen,
    secondary = DikoraPalette.LakeBlue,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE6EEDF),
    onSecondaryContainer = Color(0xFF173820),
    tertiary = Color(0xFF924B28),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE1B4),
    onTertiaryContainer = Color(0xFF342000),
    background = DikoraPalette.WarmIvory,
    onBackground = DikoraPalette.DeepInk,
    surface = DikoraPalette.LightSurface,
    onSurface = DikoraPalette.DeepInk,
    surfaceVariant = Color(0xFFE4E9DC),
    onSurfaceVariant = DikoraPalette.MutedGreen,
    outline = Color(0xFF788579),
    outlineVariant = Color(0xFF87968A), // WCAG non-text ≥3:1 vs surface (was #C9BAA1 = 1.86)
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF9F7F1),
    surfaceContainer = Color(0xFFF0EEE6),
    surfaceContainerHigh = Color(0xFFE9E9DF),
    surfaceContainerHighest = Color(0xFFE2E5DA),
    error = Color(0xFF9F332D),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

internal val LegacyMapDarkColors = darkColorScheme(
    primary = Color(0xFFD9C9B0),
    onPrimary = Color(0xFF1F3D2E),
    primaryContainer = Color(0xFF1C3A2A),
    onPrimaryContainer = Color(0xFFD4EED8),
    secondary = Color(0xFF91C5DE),
    onSecondary = Color(0xFF082F45),
    secondaryContainer = Color(0xFF2E4628),
    onSecondaryContainer = Color(0xFFDCECC6),
    tertiary = Color(0xFFF1C58B),
    onTertiary = Color(0xFF432C0A),
    tertiaryContainer = Color(0xFF5C411C),
    onTertiaryContainer = Color(0xFFFFE1B4),
    background = DikoraPalette.DarkBackground,
    onBackground = Color(0xFFF7F5EF),
    surface = DikoraPalette.DarkSurface,
    onSurface = Color(0xFFF7F5EF),
    surfaceVariant = DikoraPalette.DarkSurfaceVariant,
    onSurfaceVariant = Color(0xFFB6C7B9),
    outline = Color(0xFF899D8D),
    outlineVariant = Color(0xFF647A6B), // WCAG non-text ≥3:1 vs surface (was #506859 = 2.40)
    surfaceContainerLowest = Color(0xFF0B120E),
    surfaceContainerLow = DikoraPalette.DarkSurface,
    surfaceContainer = Color(0xFF1B2920),
    surfaceContainerHigh = DikoraPalette.DarkElevatedSurface,
    surfaceContainerHighest = DikoraPalette.DarkSurfaceVariant,
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

// Brand colors for all non-map screens. Teal complements the lavender accent;
// amber and red remain distinct, contrast-tested attention and error colors.
internal val VioletLightColors = lightColorScheme(
    primary = Color(0xFF6850E8),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE7E0FF),
    onPrimaryContainer = Color(0xFF2B1C75),
    secondary = Color(0xFF006B66),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCFF5EF),
    onSecondaryContainer = Color(0xFF004B46),
    tertiary = Color(0xFF805616),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFE9C3),
    onTertiaryContainer = Color(0xFF503300),
    background = Color(0xFFF7F7FC),
    onBackground = Color(0xFF151D30),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF151D30),
    surfaceVariant = Color(0xFFEEF0F8),
    onSurfaceVariant = Color(0xFF49566E),
    outline = Color(0xFF66758E),
    outlineVariant = Color(0xFF6E7C96),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF9F9FF),
    surfaceContainer = Color(0xFFF2F3F9),
    surfaceContainerHigh = Color(0xFFEEF0F8),
    surfaceContainerHighest = Color(0xFFEAECF5),
    surfaceDim = Color(0xFFEAEBF4),
    surfaceBright = Color(0xFFFFFFFF),
    inverseSurface = Color(0xFF253146),
    inverseOnSurface = Color(0xFFF5F6FC),
    inversePrimary = Color(0xFFC2B5FF),
    surfaceTint = Color(0xFF6850E8),
    scrim = Color(0xFF000000),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

internal val VioletDarkColors = darkColorScheme(
    primary = Color(0xFFC2B5FF),
    onPrimary = Color(0xFF25194F),
    primaryContainer = Color(0xFF41337D),
    onPrimaryContainer = Color(0xFFEDE7FF),
    secondary = Color(0xFF75E2D3),
    onSecondary = Color(0xFF003732),
    secondaryContainer = Color(0xFF194D4B),
    onSecondaryContainer = Color(0xFFABF5E9),
    tertiary = Color(0xFFF6C977),
    onTertiary = Color(0xFF3A2400),
    tertiaryContainer = Color(0xFF624213),
    onTertiaryContainer = Color(0xFFFFEBC6),
    background = Color(0xFF10192B),
    onBackground = Color(0xFFF2F5FF),
    surface = Color(0xFF1A2A43),
    onSurface = Color(0xFFF2F5FF),
    surfaceVariant = Color(0xFF263853),
    onSurfaceVariant = Color(0xFFBDC9DC),
    outline = Color(0xFFA0B0C9),
    outlineVariant = Color(0xFF8294AF),
    surfaceContainerLowest = Color(0xFF10192B),
    surfaceContainerLow = Color(0xFF152137),
    surfaceContainer = Color(0xFF1A2A43),
    surfaceContainerHigh = Color(0xFF20334D),
    surfaceContainerHighest = Color(0xFF293D59),
    surfaceDim = Color(0xFF111C2F),
    surfaceBright = Color(0xFF2A3C59),
    inverseSurface = Color(0xFFE3E8F4),
    inverseOnSurface = Color(0xFF253146),
    inversePrimary = Color(0xFF5943C8),
    surfaceTint = Color(0xFFC2B5FF),
    scrim = Color(0xFF000000),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

// Quiet, neutral default for the redesigned non-map interface. Retain the
// original violet brand schemes as a selectable appearance in a later step.
internal val LightColors = VioletLightColors.copy(
    primary = Color(0xFF242424), onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE7E7E8), onPrimaryContainer = Color(0xFF202020),
    background = Color(0xFFF7F7F8), onBackground = Color(0xFF171717),
    surface = Color(0xFFFFFFFF), onSurface = Color(0xFF171717),
    surfaceVariant = Color(0xFFEEEEEF), onSurfaceVariant = Color(0xFF515151),
    outline = Color(0xFF6F6F70), outlineVariant = Color(0xFF777778),
    surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFFCFCFC),
    surfaceContainer = Color(0xFFF4F4F5), surfaceContainerHigh = Color(0xFFF0F0F1),
    surfaceContainerHighest = Color(0xFFE8E8EA), surfaceDim = Color(0xFFE8E8EA),
    surfaceBright = Color(0xFFFFFFFF), inverseSurface = Color(0xFF252526),
    inverseOnSurface = Color(0xFFF5F5F5), inversePrimary = Color(0xFFF1F1F2),
    surfaceTint = Color(0xFF242424)
)
internal val DarkColors = VioletDarkColors.copy(
    primary = Color(0xFFF3F3F3), onPrimary = Color(0xFF242424),
    primaryContainer = Color(0xFF3B3B3D), onPrimaryContainer = Color(0xFFF5F5F5),
    background = Color(0xFF171717), onBackground = Color(0xFFF5F5F5),
    surface = Color(0xFF202020), onSurface = Color(0xFFF5F5F5),
    surfaceVariant = Color(0xFF2D2D2D), onSurfaceVariant = Color(0xFFC4C4C4),
    outline = Color(0xFF9C9C9E), outlineVariant = Color(0xFF88888A),
    surfaceContainerLowest = Color(0xFF171717), surfaceContainerLow = Color(0xFF1C1C1C),
    surfaceContainer = Color(0xFF242424), surfaceContainerHigh = Color(0xFF2D2D2D),
    surfaceContainerHighest = Color(0xFF373737), surfaceDim = Color(0xFF171717),
    surfaceBright = Color(0xFF373737), inverseSurface = Color(0xFFF1F1F1),
    inverseOnSurface = Color(0xFF242424), inversePrimary = Color(0xFF303030),
    surfaceTint = Color(0xFFF3F3F3)
)

// New opt-in paired palettes derived from the approved original concepts.
// Keep the semantic teal/amber/red roles and original NEUTRAL/VIOLET intact.
// Main accent and muted ink are fitted for AA on dense and 20%-tinted action
// surfaces. The selected style never modifies the separate legacy map theme.

// Alpine Pearl / Midnight Titan — cool pearl, navy, lavender-blue.
internal val PearlLightColors = VioletLightColors.copy(
    primary = Color(0xFF5245B8),
    primaryContainer = Color(0xFFEEEAFE),
    onPrimaryContainer = Color(0xFF5843C6),
    background = Color(0xFFEDF1F8),
    onBackground = Color(0xFF192237),
    onSurface = Color(0xFF192237),
    surfaceVariant = Color(0xFFF1F4FA),
    onSurfaceVariant = Color(0xFF5E6B83),
    surfaceContainerLow = Color(0xFFF8FAFE),
    surfaceContainer = Color(0xFFF5F6FF),
    surfaceContainerHigh = Color(0xFFF1F4FA),
    surfaceContainerHighest = Color(0xFFE8EDF7),
    surfaceDim = Color(0xFFE8EDF7),
    inversePrimary = Color(0xFFA998FB),
    surfaceTint = Color(0xFF5245B8)
)

internal val PearlDarkColors = VioletDarkColors.copy(
    primary = Color(0xFFCDD8FF),
    onPrimary = Color(0xFF101725),
    primaryContainer = Color(0xFF2E4064),
    onPrimaryContainer = Color(0xFFD9E4FF),
    background = Color(0xFF101727),
    onBackground = Color(0xFFF3F6FB),
    surface = Color(0xFF24324D),
    onSurface = Color(0xFFF3F6FB),
    surfaceVariant = Color(0xFF293953),
    onSurfaceVariant = Color(0xFFA9BAD1),
    surfaceContainerLowest = Color(0xFF101727),
    surfaceContainerLow = Color(0xFF19243C),
    surfaceContainer = Color(0xFF1B263C),
    surfaceContainerHigh = Color(0xFF24324D),
    surfaceContainerHighest = Color(0xFF293953),
    surfaceDim = Color(0xFF101727),
    surfaceBright = Color(0xFF293953),
    inversePrimary = Color(0xFF6252DB),
    surfaceTint = Color(0xFFCDD8FF)
)

// Northern Terrain / Forest — soft sage and deep forest.
internal val NatureLightColors = VioletLightColors.copy(
    primary = Color(0xFF21604C),
    primaryContainer = Color(0xFFE4F0E7),
    onPrimaryContainer = Color(0xFF24644E),
    background = Color(0xFFF0F3ED),
    onBackground = Color(0xFF193329),
    surface = Color(0xFFFFFFFB),
    onSurface = Color(0xFF193329),
    surfaceVariant = Color(0xFFEEF3EA),
    onSurfaceVariant = Color(0xFF5C6D61),
    outline = Color(0xFF68796B),
    outlineVariant = Color(0xFF748676),
    surfaceContainerLowest = Color(0xFFFFFFFB),
    surfaceContainerLow = Color(0xFFF5F8F1),
    surfaceContainer = Color(0xFFF1F5EC),
    surfaceContainerHigh = Color(0xFFEEF3EA),
    surfaceContainerHighest = Color(0xFFE4EDE1),
    surfaceDim = Color(0xFFE4EDE1),
    surfaceBright = Color(0xFFFFFFFB),
    inverseSurface = Color(0xFF253C33),
    inverseOnSurface = Color(0xFFF5F9F3),
    inversePrimary = Color(0xFF9CE0B8),
    surfaceTint = Color(0xFF21604C)
)

internal val NatureDarkColors = VioletDarkColors.copy(
    primary = Color(0xFFBBEACE),
    onPrimary = Color(0xFF10291F),
    primaryContainer = Color(0xFF2B493D),
    onPrimaryContainer = Color(0xFFD7F3E2),
    background = Color(0xFF13231D),
    onBackground = Color(0xFFEDF6EF),
    surface = Color(0xFF233C31),
    onSurface = Color(0xFFEDF6EF),
    surfaceVariant = Color(0xFF2B4438),
    onSurfaceVariant = Color(0xFFB2C9B6),
    outline = Color(0xFF9BAC9D),
    outlineVariant = Color(0xFF849B8C),
    surfaceContainerLowest = Color(0xFF13231D),
    surfaceContainerLow = Color(0xFF192D24),
    surfaceContainer = Color(0xFF203629),
    surfaceContainerHigh = Color(0xFF233C31),
    surfaceContainerHighest = Color(0xFF2B4438),
    surfaceDim = Color(0xFF13231D),
    surfaceBright = Color(0xFF2B4438),
    inverseSurface = Color(0xFFE6F3E9),
    inverseOnSurface = Color(0xFF253C33),
    inversePrimary = Color(0xFF28765D),
    surfaceTint = Color(0xFFBBEACE)
)

// Taiga — northern mist and cooler spruce/slate.
internal val TaigaLightColors = VioletLightColors.copy(
    primary = Color(0xFF225D5D),
    primaryContainer = Color(0xFFD9EDEB),
    onPrimaryContainer = Color(0xFF245955),
    background = Color(0xFFE7F1F1),
    onBackground = Color(0xFF193336),
    surface = Color(0xFFF8FCFC),
    onSurface = Color(0xFF193336),
    surfaceVariant = Color(0xFFE9F2F1),
    onSurfaceVariant = Color(0xFF526A6C),
    outline = Color(0xFF647D7E),
    outlineVariant = Color(0xFF708587),
    surfaceContainerLow = Color(0xFFF3F9F9),
    surfaceContainer = Color(0xFFEDF5F4),
    surfaceContainerHigh = Color(0xFFE9F2F1),
    surfaceContainerHighest = Color(0xFFDEEAE9),
    surfaceDim = Color(0xFFDEEAE9),
    surfaceBright = Color(0xFFF8FCFC),
    inverseSurface = Color(0xFF263F43),
    inverseOnSurface = Color(0xFFEEF7F7),
    inversePrimary = Color(0xFFA7DEDC),
    surfaceTint = Color(0xFF225D5D)
)

internal val TaigaDarkColors = VioletDarkColors.copy(
    primary = Color(0xFFC7EAE8),
    onPrimary = Color(0xFF0E292A),
    primaryContainer = Color(0xFF294B4D),
    onPrimaryContainer = Color(0xFFDAF5F1),
    background = Color(0xFF102326),
    onBackground = Color(0xFFEEF7F7),
    surface = Color(0xFF1D3438),
    onSurface = Color(0xFFEEF7F7),
    surfaceVariant = Color(0xFF294449),
    onSurfaceVariant = Color(0xFFAAC8C9),
    outline = Color(0xFF8FADAF),
    outlineVariant = Color(0xFF809B9D),
    surfaceContainerLowest = Color(0xFF102326),
    surfaceContainerLow = Color(0xFF172C30),
    surfaceContainer = Color(0xFF20383C),
    surfaceContainerHigh = Color(0xFF233D42),
    surfaceContainerHighest = Color(0xFF294449),
    surfaceDim = Color(0xFF102326),
    surfaceBright = Color(0xFF294449),
    inverseSurface = Color(0xFFE6F3F2),
    inverseOnSurface = Color(0xFF263F43),
    inversePrimary = Color(0xFF276A6A),
    surfaceTint = Color(0xFFC7EAE8)
)

// Marble — cool white/steel/plum, no texture behind text.
internal val MarbleLightColors = VioletLightColors.copy(
    primary = Color(0xFF684974),
    primaryContainer = Color(0xFFEEE4F1),
    onPrimaryContainer = Color(0xFF533661),
    background = Color(0xFFF1F2F5),
    onBackground = Color(0xFF252733),
    surface = Color(0xFFFEFEFF),
    onSurface = Color(0xFF252733),
    surfaceVariant = Color(0xFFEDEEF3),
    onSurfaceVariant = Color(0xFF606373),
    outline = Color(0xFF777A89),
    outlineVariant = Color(0xFF7B7E8E),
    surfaceContainerLow = Color(0xFFF8F9FB),
    surfaceContainer = Color(0xFFF4F5F8),
    surfaceContainerHigh = Color(0xFFEDEEF3),
    surfaceContainerHighest = Color(0xFFE6E7ED),
    surfaceDim = Color(0xFFE6E7ED),
    inverseSurface = Color(0xFF2E303B),
    inverseOnSurface = Color(0xFFF5F5F8),
    inversePrimary = Color(0xFFD0B9DF),
    surfaceTint = Color(0xFF684974)
)

internal val MarbleDarkColors = VioletDarkColors.copy(
    primary = Color(0xFFE3D5EC),
    onPrimary = Color(0xFF27192F),
    primaryContainer = Color(0xFF443D51),
    onPrimaryContainer = Color(0xFFF2E6FA),
    background = Color(0xFF171920),
    onBackground = Color(0xFFF4F4F8),
    surface = Color(0xFF2C2F3A),
    onSurface = Color(0xFFF4F4F8),
    surfaceVariant = Color(0xFF3B3D49),
    onSurfaceVariant = Color(0xFFC3C4D0),
    outline = Color(0xFFA2A5B6),
    outlineVariant = Color(0xFF9093A5),
    surfaceContainerLowest = Color(0xFF171920),
    surfaceContainerLow = Color(0xFF23252F),
    surfaceContainer = Color(0xFF2A2D37),
    surfaceContainerHigh = Color(0xFF333540),
    surfaceContainerHighest = Color(0xFF3B3D49),
    surfaceDim = Color(0xFF171920),
    surfaceBright = Color(0xFF3B3D49),
    inverseSurface = Color(0xFFECECF2),
    inverseOnSurface = Color(0xFF2E303B),
    inversePrimary = Color(0xFF694A75),
    surfaceTint = Color(0xFFE3D5EC)
)

// Wood — warm cream/walnut/copper, no texture behind text.
internal val WoodLightColors = VioletLightColors.copy(
    primary = Color(0xFF74462D),
    primaryContainer = Color(0xFFF4DFCF),
    onPrimaryContainer = Color(0xFF704126),
    background = Color(0xFFF5EEE4),
    onBackground = Color(0xFF342A22),
    surface = Color(0xFFFFF9EF),
    onSurface = Color(0xFF342A22),
    surfaceVariant = Color(0xFFF2EADF),
    onSurfaceVariant = Color(0xFF6D5B48),
    outline = Color(0xFF837464),
    outlineVariant = Color(0xFF887B6B),
    surfaceContainerLowest = Color(0xFFFFFCF5),
    surfaceContainerLow = Color(0xFFFAF5EB),
    surfaceContainer = Color(0xFFF6EFE4),
    surfaceContainerHigh = Color(0xFFF2EADF),
    surfaceContainerHighest = Color(0xFFEDE4D6),
    surfaceDim = Color(0xFFEDE4D6),
    surfaceBright = Color(0xFFFFF9EF),
    inverseSurface = Color(0xFF49382C),
    inverseOnSurface = Color(0xFFFCF4E9),
    inversePrimary = Color(0xFFE5BB94),
    surfaceTint = Color(0xFF74462D)
)

internal val WoodDarkColors = VioletDarkColors.copy(
    primary = Color(0xFFEDD1B6),
    onPrimary = Color(0xFF321F12),
    primaryContainer = Color(0xFF50392D),
    onPrimaryContainer = Color(0xFFFAE6D1),
    background = Color(0xFF241B16),
    onBackground = Color(0xFFFFF4E7),
    surface = Color(0xFF382B22),
    onSurface = Color(0xFFFFF4E7),
    surfaceVariant = Color(0xFF47372C),
    onSurfaceVariant = Color(0xFFD2BFAE),
    outline = Color(0xFFB4A28D),
    outlineVariant = Color(0xFF9E8C77),
    surfaceContainerLowest = Color(0xFF241B16),
    surfaceContainerLow = Color(0xFF30231C),
    surfaceContainer = Color(0xFF3B2D23),
    surfaceContainerHigh = Color(0xFF403127),
    surfaceContainerHighest = Color(0xFF47372C),
    surfaceDim = Color(0xFF241B16),
    surfaceBright = Color(0xFF47372C),
    inverseSurface = Color(0xFFF4E5D6),
    inverseOnSurface = Color(0xFF49382C),
    inversePrimary = Color(0xFF8C5536),
    surfaceTint = Color(0xFFEDD1B6)
)

// Owner-approved Swiss reference: white, ink black and red. The base Material
// primary is darkened slightly for controls on tinted surfaces; the dedicated
// Swiss presentation uses the reference red for large marks and AA action red.
internal val SwissLightColors = LightColors.copy(
    primary = Color(0xFFA00A14), onPrimary = Color.White,
    primaryContainer = Color(0xFFFFECEC), onPrimaryContainer = Color(0xFF201113),
    background = Color.White, onBackground = Color(0xFF101112),
    surface = Color.White, onSurface = Color(0xFF101112),
    surfaceVariant = Color(0xFFF3F4F4), onSurfaceVariant = Color(0xFF62666A),
    outline = Color(0xFF75787B), outlineVariant = Color(0xFF76787A),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFFCFCFC),
    surfaceContainer = Color(0xFFF6F6F6), surfaceContainerHigh = Color(0xFFF0F1F1),
    surfaceContainerHighest = Color(0xFFE9EAEA), surfaceDim = Color(0xFFE9EAEA),
    surfaceBright = Color.White, inverseSurface = Color(0xFF202123),
    inverseOnSurface = Color(0xFFF6F6F6), inversePrimary = Color(0xFFFF9A9F),
    surfaceTint = Color(0xFFA00A14)
)
internal val SwissDarkColors = DarkColors.copy(
    primary = Color(0xFFFFB8BD), onPrimary = Color(0xFF241012),
    primaryContainer = Color(0xFF45282C), onPrimaryContainer = Color(0xFFFFE6E7),
    background = Color(0xFF101112), onBackground = Color(0xFFF8F8F8),
    surface = Color(0xFF171819), onSurface = Color(0xFFF8F8F8),
    surfaceVariant = Color(0xFF252628), onSurfaceVariant = Color(0xFFC6C8CA),
    outline = Color(0xFF9B9EA1), outlineVariant = Color(0xFF96999C),
    surfaceContainerLowest = Color(0xFF101112), surfaceContainerLow = Color(0xFF151617),
    surfaceContainer = Color(0xFF1F2022), surfaceContainerHigh = Color(0xFF262729),
    surfaceContainerHighest = Color(0xFF2E3032), surfaceDim = Color(0xFF101112),
    surfaceBright = Color(0xFF2E3032), inverseSurface = Color(0xFFF2F2F2),
    inverseOnSurface = Color(0xFF1E2022), inversePrimary = Color(0xFFA00A14),
    surfaceTint = Color(0xFFFFB8BD)
)

object DikoraFontFamily {
    val Heading: FontFamily = variableFontFamily(
        R.font.manrope, FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold
    )
    val Body: FontFamily = variableFontFamily(
        R.font.inter, FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold
    )
}

@OptIn(ExperimentalTextApi::class)
private fun variableFontFamily(resourceId: Int, vararg weights: FontWeight): FontFamily =
    FontFamily(weights.map { weight ->
        Font(
            resId = resourceId,
            weight = weight,
            variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight))
        )
    })

private val LegacyMapTypography = Typography().withDalveterFonts()

// Keep the familiar Cyrillic-capable local font families. Increase the smaller
// roles in sp (not dp) without overriding user font scaling.
private val ModernHeadingFont = FontFamily(
    Font(R.font.dalveter_heading_400, FontWeight.Normal),
    Font(R.font.dalveter_heading_500, FontWeight.Medium),
    Font(R.font.dalveter_heading_600, FontWeight.SemiBold),
    Font(R.font.dalveter_heading_700, FontWeight.Bold)
)
private val ModernBodyFont = FontFamily(
    Font(R.font.dalveter_body_400, FontWeight.Normal),
    Font(R.font.dalveter_body_500, FontWeight.Medium),
    Font(R.font.dalveter_body_600, FontWeight.SemiBold),
    Font(R.font.dalveter_body_700, FontWeight.Bold)
)

// Use explicit static weights in the redesigned UI: the variable Manrope file
// defaults to ExtraLight; hosts that ignore variation settings can make
// Semibold titles look unexpectedly thin. The map keeps its exact old fonts.
private val DalveterTypography = LegacyMapTypography.copy(
    displayLarge = LegacyMapTypography.displayLarge.copy(fontSize = 38.sp, lineHeight = 46.sp, fontFamily = ModernHeadingFont),
    displayMedium = LegacyMapTypography.displayMedium.copy(fontFamily = ModernHeadingFont),
    displaySmall = LegacyMapTypography.displaySmall.copy(fontFamily = ModernHeadingFont),
    headlineLarge = LegacyMapTypography.headlineLarge.copy(fontFamily = ModernHeadingFont),
    headlineMedium = LegacyMapTypography.headlineMedium.copy(fontFamily = ModernHeadingFont),
    headlineSmall = LegacyMapTypography.headlineSmall.copy(lineHeight = 30.sp, fontFamily = ModernHeadingFont),
    titleLarge = LegacyMapTypography.titleLarge.copy(fontSize = 22.sp, lineHeight = 28.sp, fontFamily = ModernHeadingFont),
    titleMedium = LegacyMapTypography.titleMedium.copy(fontFamily = ModernHeadingFont),
    titleSmall = LegacyMapTypography.titleSmall.copy(fontSize = 15.sp, lineHeight = 21.sp, fontFamily = ModernHeadingFont),
    bodyLarge = LegacyMapTypography.bodyLarge.copy(fontFamily = ModernBodyFont),
    bodyMedium = LegacyMapTypography.bodyMedium.copy(fontSize = 15.sp, lineHeight = 22.sp, fontFamily = ModernBodyFont),
    bodySmall = LegacyMapTypography.bodySmall.copy(fontSize = 13.sp, lineHeight = 19.sp, fontFamily = ModernBodyFont),
    labelLarge = LegacyMapTypography.labelLarge.copy(fontFamily = ModernBodyFont),
    labelMedium = LegacyMapTypography.labelMedium.copy(fontFamily = ModernBodyFont),
    labelSmall = LegacyMapTypography.labelSmall.copy(fontSize = 12.sp, lineHeight = 16.sp, fontFamily = ModernBodyFont)
)

// Explicit legacy values keep the map independent of later non-map shape changes.
private val LegacyMapShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp)
)
private val DikoraShapes = Shapes(
    small = DikoraTokens.controlRadius,
    medium = DikoraTokens.cardRadius,
    large = DikoraTokens.heroRadius
)

private fun Typography.withDalveterFonts() = copy(
    displayLarge = displayLarge.copy(fontSize = 36.sp, lineHeight = 44.sp, fontFamily = DikoraFontFamily.Heading, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    displayMedium = displayMedium.copy(fontSize = 32.sp, lineHeight = 40.sp, fontFamily = DikoraFontFamily.Heading, fontWeight = FontWeight.Bold, letterSpacing = (-0.25).sp),
    displaySmall = displaySmall.copy(fontSize = 28.sp, lineHeight = 36.sp, fontFamily = DikoraFontFamily.Heading, fontWeight = FontWeight.Bold),
    headlineLarge = headlineLarge.copy(fontSize = 26.sp, lineHeight = 34.sp, fontFamily = DikoraFontFamily.Heading, fontWeight = FontWeight.Bold, letterSpacing = (-0.25).sp),
    headlineMedium = headlineMedium.copy(fontSize = 24.sp, lineHeight = 32.sp, fontFamily = DikoraFontFamily.Heading, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
    headlineSmall = headlineSmall.copy(fontSize = 22.sp, lineHeight = 28.sp, fontFamily = DikoraFontFamily.Heading, fontWeight = FontWeight.SemiBold),
    titleLarge = titleLarge.copy(fontSize = 20.sp, lineHeight = 26.sp, fontFamily = DikoraFontFamily.Heading, fontWeight = FontWeight.Bold, letterSpacing = 0.15.sp),
    titleMedium = titleMedium.copy(fontSize = 16.sp, lineHeight = 22.sp, fontFamily = DikoraFontFamily.Heading, fontWeight = FontWeight.SemiBold, letterSpacing = 0.1.sp),
    titleSmall = titleSmall.copy(fontSize = 14.sp, lineHeight = 20.sp, fontFamily = DikoraFontFamily.Heading, fontWeight = FontWeight.SemiBold),
    bodyLarge = bodyLarge.copy(fontSize = 16.sp, lineHeight = 24.sp, fontFamily = DikoraFontFamily.Body, letterSpacing = 0.2.sp),
    bodyMedium = bodyMedium.copy(fontSize = 14.sp, lineHeight = 20.sp, fontFamily = DikoraFontFamily.Body, letterSpacing = 0.2.sp),
    bodySmall = bodySmall.copy(fontSize = 12.sp, lineHeight = 18.sp, fontFamily = DikoraFontFamily.Body, letterSpacing = 0.15.sp),
    labelLarge = labelLarge.copy(fontSize = 14.sp, lineHeight = 20.sp, fontFamily = DikoraFontFamily.Body, fontWeight = FontWeight.SemiBold, letterSpacing = 0.15.sp),
    labelMedium = labelMedium.copy(fontSize = 12.sp, lineHeight = 16.sp, fontFamily = DikoraFontFamily.Body, fontWeight = FontWeight.Medium, letterSpacing = 0.1.sp),
    labelSmall = labelSmall.copy(fontSize = 11.sp, lineHeight = 16.sp, fontFamily = DikoraFontFamily.Body, fontWeight = FontWeight.Medium, letterSpacing = 0.1.sp)
)

@Composable
fun DikoraTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = DalveterTypography,
        shapes = DikoraShapes,
        content = content
    )
}

internal fun resolveDalveterAppearanceScheme(
    appearance: ru.dikora.app.data.appearance.AppearanceSettings,
    darkTheme: Boolean
): androidx.compose.material3.ColorScheme {
    val base = when (appearance.basePalette) {
        ru.dikora.app.data.appearance.AppearanceBasePalette.NEUTRAL -> if (darkTheme) DarkColors else LightColors
        ru.dikora.app.data.appearance.AppearanceBasePalette.VIOLET -> if (darkTheme) VioletDarkColors else VioletLightColors
        ru.dikora.app.data.appearance.AppearanceBasePalette.PEARL -> if (darkTheme) PearlDarkColors else PearlLightColors
        ru.dikora.app.data.appearance.AppearanceBasePalette.NATURE -> if (darkTheme) NatureDarkColors else NatureLightColors
        ru.dikora.app.data.appearance.AppearanceBasePalette.TAIGA -> if (darkTheme) TaigaDarkColors else TaigaLightColors
        ru.dikora.app.data.appearance.AppearanceBasePalette.MARBLE -> if (darkTheme) MarbleDarkColors else MarbleLightColors
        ru.dikora.app.data.appearance.AppearanceBasePalette.WOOD -> if (darkTheme) WoodDarkColors else WoodLightColors
        ru.dikora.app.data.appearance.AppearanceBasePalette.TAIGA_V2 -> if (darkTheme) TaigaV2DarkColors else TaigaV2LightColors
        ru.dikora.app.data.appearance.AppearanceBasePalette.MARBLE_V2 -> if (darkTheme) MarbleV2DarkColors else MarbleV2LightColors
        ru.dikora.app.data.appearance.AppearanceBasePalette.AURORA_V2 -> if (darkTheme) AuroraV2DarkColors else AuroraV2LightColors
        ru.dikora.app.data.appearance.AppearanceBasePalette.GRAPHITE_V2 -> if (darkTheme) GraphiteV2DarkColors else GraphiteV2LightColors
        ru.dikora.app.data.appearance.AppearanceBasePalette.WOOD_V2 -> if (darkTheme) WoodV2DarkColors else WoodV2LightColors
        ru.dikora.app.data.appearance.AppearanceBasePalette.LAKE_V2 -> if (darkTheme) LakeV2DarkColors else LakeV2LightColors
        ru.dikora.app.data.appearance.AppearanceBasePalette.STONE_V2 -> if (darkTheme) StoneV2DarkColors else StoneV2LightColors
        ru.dikora.app.data.appearance.AppearanceBasePalette.SWISS -> if (darkTheme) SwissDarkColors else SwissLightColors
    }
    return appearanceColorScheme(base, appearance.accentHex, darkTheme)
}

/** Confirmed cosmetic-only settings consumed by the new visual chrome. */
internal val LocalDalveterAppearanceSettings =
    androidx.compose.runtime.staticCompositionLocalOf { ru.dikora.app.data.appearance.AppearanceSettings() }

private tailrec fun Context.appearanceActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> if (baseContext === this) null else baseContext.appearanceActivity()
    else -> null
}

/** Apply icon contrast only to the current app window, independent of OS theme. */
@Composable
private fun AppearanceSystemBars(darkTheme: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return
    val activity = view.context.appearanceActivity() ?: return
    DisposableEffect(activity, view, darkTheme) {
        val insets = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
        val oldStatus = insets.isAppearanceLightStatusBars
        val oldNavigation = insets.isAppearanceLightNavigationBars
        insets.isAppearanceLightStatusBars = !darkTheme
        insets.isAppearanceLightNavigationBars = !darkTheme
        onDispose {
            insets.isAppearanceLightStatusBars = oldStatus
            insets.isAppearanceLightNavigationBars = oldNavigation
        }
    }
}

/** Appearance is isolated to the non-map app shell; the legacy map theme below is exact. */
@Composable
internal fun DikoraAppearanceTheme(
    darkTheme: Boolean,
    appearance: ru.dikora.app.data.appearance.AppearanceSettings,
    content: @Composable () -> Unit
) {
    AppearanceSystemBars(darkTheme)
    val scheme = androidx.compose.runtime.remember(appearance, darkTheme) {
        resolveDalveterAppearanceScheme(appearance, darkTheme)
    }
    androidx.compose.runtime.CompositionLocalProvider(
        LocalAppearanceIconStyle provides appearance.iconStyle,
        LocalDalveterAppearanceSettings provides appearance,
        LocalDalveterVisualGrammar provides
            if (appearance.basePalette == ru.dikora.app.data.appearance.AppearanceBasePalette.SWISS)
                DalveterVisualGrammar.SWISS else LocalDalveterVisualGrammar.current,
    ) {
        MaterialTheme(colorScheme = scheme, typography = DalveterTypography, shapes = DikoraShapes, content = content)
    }
}

/**
 * Keep the approved map presentation exactly on its original color/typography/shape
 * scheme while the rest of the app uses the modern design system.
 */
@Composable
fun DikoraLegacyMapTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    androidx.compose.runtime.CompositionLocalProvider(
        LocalDalveterAppearanceSettings provides ru.dikora.app.data.appearance.AppearanceSettings(),
        LocalDalveterVisualGrammar provides DalveterVisualGrammar.LEGACY,
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) LegacyMapDarkColors else LegacyMapLightColors,
            typography = LegacyMapTypography,
            shapes = LegacyMapShapes,
            content = content
        )
    }
}
