package ru.dikora.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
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
    }
    return appearanceColorScheme(base, appearance.accentHex, darkTheme)
}

/** Confirmed cosmetic-only settings consumed by the new visual chrome. */
internal val LocalDalveterAppearanceSettings =
    androidx.compose.runtime.staticCompositionLocalOf { ru.dikora.app.data.appearance.AppearanceSettings() }

/** Appearance is isolated to the non-map app shell; the legacy map theme below is exact. */
@Composable
internal fun DikoraAppearanceTheme(
    darkTheme: Boolean,
    appearance: ru.dikora.app.data.appearance.AppearanceSettings,
    content: @Composable () -> Unit
) {
    val scheme = androidx.compose.runtime.remember(appearance, darkTheme) {
        resolveDalveterAppearanceScheme(appearance, darkTheme)
    }
    androidx.compose.runtime.CompositionLocalProvider(
        LocalAppearanceIconStyle provides appearance.iconStyle,
        LocalDalveterAppearanceSettings provides appearance,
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
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) LegacyMapDarkColors else LegacyMapLightColors,
            typography = LegacyMapTypography,
            shapes = LegacyMapShapes,
            content = content
        )
    }
}
