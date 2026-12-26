package ru.dikora.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
    val tokens = resolveDalveterV2Presentation(appearance, colors) ?: return
    // Do not allocate a decorative panel or decode an image when off, in an
    // accessibility/compact viewport or outside a selected V2 appearance.
    if (tokens.strength <= 0f || config.screenWidthDp < 360 || config.screenHeightDp < 640 ||
        !scale.isFinite() || scale <= 0f || scale > 1.15f
    ) return
    val shape = RoundedCornerShape(if (appearance.cardShape == AppearanceCardShape.ROUNDED) 32.dp else 24.dp)
    Card(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp)
            .testTag("dv_weather_v2_forecast_decor"),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = tokens.center, contentColor = colors.onSurface),
        border = BorderStroke(1.dp, tokens.rim),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
    ) {
        Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(
            0f to tokens.top, 0.34f to tokens.center, 1f to tokens.bottom
        )).padding(10.dp)) {
            DikoraAssetImage(
                assetPath = "images/weather_hero.jpg",
                contentDescription = null,
                modifier = Modifier.fillMaxWidth().height(132.dp).testTag("dv_weather_v2_forecast_photo"),
                shape = RoundedCornerShape(16.dp),
                maxEdge = 640,
            )
            DalveterV2DecorativeMotif(Modifier.fillMaxWidth().height(22.dp)
                .testTag("dv_weather_v2_forecast_motif"), appearance, colors)
            Text("Иллюстрация · не прогноз", modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium,
                color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }
}
