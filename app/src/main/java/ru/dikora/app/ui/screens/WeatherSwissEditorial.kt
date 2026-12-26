package ru.dikora.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.data.appearance.AppearanceGlassMode
import ru.dikora.app.ui.theme.DalveterSwissTokens
import ru.dikora.app.ui.theme.DalveterVisualGrammar
import ru.dikora.app.ui.theme.LocalDalveterAppearanceSettings
import ru.dikora.app.ui.theme.LocalDalveterVisualGrammar
import ru.dikora.app.ui.theme.resolveDalveterSwissPresentation

/** Root explicitly opts into Swiss grammar. No palette setting is silently rewritten. */
@Composable
internal fun weatherSwissEditorialTokensOrNull(): DalveterSwissTokens? {
    if (LocalDalveterVisualGrammar.current != DalveterVisualGrammar.SWISS) return null
    val appearance = LocalDalveterAppearanceSettings.current
    val config = LocalConfiguration.current
    val font = LocalDensity.current.fontScale
    val canonical = appearance.basePalette == AppearanceBasePalette.SWISS
    if (appearance.basePalette !in setOf(
            AppearanceBasePalette.SWISS, AppearanceBasePalette.TAIGA_V2, AppearanceBasePalette.MARBLE_V2, AppearanceBasePalette.AURORA_V2,
            AppearanceBasePalette.GRAPHITE_V2, AppearanceBasePalette.WOOD_V2, AppearanceBasePalette.LAKE_V2,
            AppearanceBasePalette.STONE_V2
        ) || (!canonical && (appearance.glassMode == AppearanceGlassMode.OFF || appearance.glassIntensity <= 0)) ||
        config.screenWidthDp < 360 || config.screenHeightDp < 640 ||
        !font.isFinite() || font <= 0f || font > 1.15f
    ) return null
    return resolveDalveterSwissPresentation(MaterialTheme.colorScheme, appearance)
}

/** The content and heading semantics stay exact. Accent line is decorative,
 * while contrast-safe accent text carries the unchanged section label. */
@Composable
internal fun WeatherSwissSectionHeading(title: String, subtitle: String, tokens: DalveterSwissTokens) {
    Column(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 10.dp)
        .testTag("weather-swiss-heading")) {
        Text(title, modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp, lineHeight = 19.sp, letterSpacing = 0.6.sp),
            fontWeight = FontWeight.ExtraBold, color = tokens.accentText)
        if (subtitle.isNotBlank()) Text(subtitle, modifier = Modifier.padding(top = 6.dp),
            style = MaterialTheme.typography.bodyMedium, color = tokens.mutedInk)
        Box(Modifier.fillMaxWidth().padding(top = 8.dp).height(1.dp).background(tokens.divider)
            .testTag("weather-swiss-heading-rule"))
    }
}
