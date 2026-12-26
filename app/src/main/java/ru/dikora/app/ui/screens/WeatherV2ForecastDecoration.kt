package ru.dikora.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ru.dikora.app.data.appearance.AppearanceCardShape
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.ui.theme.DalveterV2DecorativeMotif
import ru.dikora.app.ui.theme.DikoraAssetImage
import ru.dikora.app.ui.theme.LocalDalveterAppearanceSettings
import ru.dikora.app.ui.theme.resolveDalveterV2Presentation

/** Passive bundled illustration only, never a forecast, current condition, place or action. */
@Composable
internal fun WeatherV2ForecastDecoration() {
    val config = LocalConfiguration.current
    val scale = LocalDensity.current.fontScale
    val appearance = LocalDalveterAppearanceSettings.current
    val colors = MaterialTheme.colorScheme
    val tokens = resolveDalveterV2Presentation(appearance, colors)
    val swiss = weatherSwissEditorialTokensOrNull()
    // Canonical opaque Swiss artwork is independent of glass effects. Older
    // palettes retain their original effect gating; compact/accessibility
    // viewports allocate no photo slot.
    if ((swiss == null && (tokens == null || tokens.strength <= 0f)) || config.screenWidthDp < 360 || config.screenHeightDp < 640 ||
        !scale.isFinite() || scale <= 0f || scale > 1.15f
    ) return
    val shape = RoundedCornerShape(if (swiss != null) 0.dp else if (appearance.cardShape == AppearanceCardShape.ROUNDED) 32.dp else 24.dp)
    Card(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp)
            .testTag("dv_weather_v2_forecast_decor"),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = swiss?.panel ?: requireNotNull(tokens).center, contentColor = swiss?.ink ?: colors.onSurface),
        border = if (swiss != null) null else BorderStroke(1.dp, requireNotNull(tokens).rim),
        elevation = CardDefaults.cardElevation(defaultElevation = if (swiss != null) 0.dp else 4.dp),
    ) {
        val background = if (swiss != null) Modifier.background(swiss.panel)
            .testTag("weather-swiss-photo-panel") else requireNotNull(tokens).let { old -> Modifier.background(Brush.verticalGradient(
                0f to old.top, 0.34f to old.center, 1f to old.bottom
            )) }
        Column(Modifier.fillMaxWidth().then(background).padding(if (swiss != null) 0.dp else 10.dp)) {
            DikoraAssetImage(
                assetPath = "images/weather_hero.jpg",
                contentDescription = null,
                modifier = Modifier.fillMaxWidth().height(if (swiss != null) 155.dp else 132.dp).testTag("dv_weather_v2_forecast_photo"),
                shape = RoundedCornerShape(if (swiss != null) 0.dp else 16.dp),
                maxEdge = 640,
            )
            if (swiss != null && appearance.basePalette == AppearanceBasePalette.SWISS) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(swiss.divider)
                    .testTag("weather-swiss-photo-divider"))
            } else {
                DalveterV2DecorativeMotif(Modifier.fillMaxWidth().height(22.dp)
                    .testTag("dv_weather_v2_forecast_motif"), appearance, colors)
            }
            Text("Иллюстрация · не прогноз", modifier = Modifier.fillMaxWidth().padding(start = if (swiss != null) 18.dp else 0.dp, end = if (swiss != null) 18.dp else 0.dp, bottom = if (swiss != null) 8.dp else 4.dp),
                style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium,
                color = swiss?.mutedInk ?: colors.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }
}
