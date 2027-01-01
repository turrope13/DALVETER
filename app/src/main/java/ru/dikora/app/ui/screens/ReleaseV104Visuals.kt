package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import ru.dikora.app.data.weather.WeatherConditionClassifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ru.dikora.app.data.knowledge.KnowledgeArticle
import ru.dikora.app.data.weather.MET_SOURCE_NAME
import ru.dikora.app.data.weather.MetRegionCenters
import ru.dikora.app.data.weather.WeatherRegionTimezones
import ru.dikora.app.data.weather.WeatherUiState
import ru.dikora.app.data.weather.GpsWeatherPresentation
import ru.dikora.app.data.weather.forecastPointHasData
import ru.dikora.app.data.weather.gfsCalculatedWindChillC
import ru.dikora.app.ui.theme.DalveterRadius
import ru.dikora.app.ui.theme.DalveterSpacing
import ru.dikora.app.ui.theme.DalveterStroke
import ru.dikora.app.ui.theme.LocalDalveterAppearanceSettings
import ru.dikora.app.ui.theme.DikoraAssetImage
import ru.dikora.app.ui.theme.rememberDalveterSurfaces

internal const val V106_ICON_ASSET_ROOT = "images/dalveter/v106"
private const val V105_HERO_ASSET = "images/dalveter/v105/field-hero.webp"

/** Local original V106 layered-3D outdoor-tech icons (lossless RGBA WebP, zero network calls). */
@Composable
internal fun ReleaseV104RenderedIcon(name: String, modifier: Modifier = Modifier) {
    val path = v144OutdoorIconPath(name, LocalDalveterAppearanceSettings.current.basePalette)
    DikoraAssetImage(
        assetPath = path,
        contentDescription = null,
        modifier = if (name == "preparation") modifier.testTag("v144-art-$path") else modifier,
        shape = RoundedCornerShape(6.dp),
        maxEdge = 192,
    )
}

/**
 * Reference hero: an atmospheric right-side landscape fades into the solid green panel.
 * Text stays on a high-contrast scrim; forecast values still come exclusively from the validated state.
 * Uses a concise empty-state title with the real reason available on demand, while preserving compact height
 * so the first news item remains visible above the fold on 390x844 dp.
 */
@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun ReleaseV104WeatherHero(
    onOpenWeather: (() -> Unit)?,
    weatherUiState: WeatherUiState? = null,
    weatherRegionId: String? = null,
    weatherNowMs: Long = System.currentTimeMillis(),
    gpsWeather: GpsWeatherPresentation? = null,
    gpsLocating: Boolean = false,
) {
    val surfaces = rememberDalveterSurfaces()
    val tokens = surfaces.swiss
    val heroPanel = Color(0xFF0C2318)
    val heroInk = Color(0xFFF9F7F1)
    val heroMuted = Color(0xFFD8E5DC)
    val heroWarning = Color(0xFFFFC5B7)
    val frame = RoundedCornerShape(DalveterRadius.hero)
    val topShape = RoundedCornerShape(topStart = DalveterRadius.hero, topEnd = DalveterRadius.hero)
    val dense = LocalDensity.current.fontScale < 1.5f
    val metadataStyle = if (dense) MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, lineHeight = 13.sp) else MaterialTheme.typography.labelSmall
    // Keep two distinct 48dp actions, but share one row in the standard-width reference card.
    // Narrow layouts, GPS, no-source and stale states keep the original standalone controls.
    val referenceActions = dense && LocalConfiguration.current.screenWidthDp >= 360 &&
        gpsWeather == null && !gpsLocating && onOpenWeather != null &&
        (weatherUiState is WeatherUiState.ValidCache || weatherUiState is WeatherUiState.FreshOnline)
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("release-v2-weather"),
        shape = frame,
        color = heroPanel,
        shadowElevation = 0.dp,
    ) {
        Box(Modifier.fillMaxWidth().testTag("v104-editorial-weather-hero")) {
            Box(Modifier.align(Alignment.TopEnd).fillMaxWidth(0.86f).height(146.dp)) {
                DikoraAssetImage(
                    assetPath = "images/dalveter/v214/weather-hero-reference.webp",
                    contentDescription = null,
                    modifier = Modifier.matchParentSize().testTag("v103-home-outdoor-photo"),
                    shape = topShape,
                    maxEdge = 1024,
                )
                Box(Modifier.matchParentSize().background(
                    Brush.horizontalGradient(0f to heroPanel, 0.45f to heroPanel.copy(alpha = 0.20f), 1f to Color.Transparent),
                ))
                Box(Modifier.matchParentSize().background(
                    Brush.verticalGradient(0f to Color.Transparent, 0.46f to Color.Transparent, 1f to heroPanel),
                ))
            }
            Column(Modifier.fillMaxWidth()) {
            // Zone 2: High-contrast solid surface for readable weather status
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = DalveterSpacing.md, vertical = if (referenceActions) 3.dp else if (dense) 5.dp else 8.dp),
                verticalArrangement = Arrangement.spacedBy(if (referenceActions) 1.dp else if (dense) 2.dp else 3.dp),
            ) {
                val forecast = if (gpsWeather != null) gpsWeather.forecast else when (weatherUiState) {
                    is WeatherUiState.FreshOnline -> weatherUiState.forecast
                    is WeatherUiState.ValidCache -> weatherUiState.forecast
                    is WeatherUiState.StaleOffline -> weatherUiState.forecast
                    is WeatherUiState.PartialForecast -> weatherUiState.forecast
                    else -> null
                }
                val sample = if (gpsWeather != null) gpsWeather.sample else when (weatherUiState) {
                    is WeatherUiState.FreshOnline -> weatherUiState.sample.point
                    is WeatherUiState.ValidCache -> weatherUiState.sample.point
                    // Same historical sample boundary as the verified weather hub:
                    // a stale future step is not the latest past value.
                    is WeatherUiState.StaleOffline -> weatherUiState.forecast.hourly
                        .lastOrNull { it.time <= weatherNowMs && forecastPointHasData(it) }
                    else -> null
                }
                val stale = if (gpsWeather != null) gpsWeather.stale else weatherUiState is WeatherUiState.StaleOffline
                val calculatedWindChill = remember(forecast, sample, stale) {
                    if (stale) null else gfsCalculatedWindChillC(forecast, sample)
                }
                // A missing forecast is not an invented number. Move verbose operational
                // reasons behind one explicit accessible information action on Home.
                val noDataReason = if (forecast == null) when (weatherUiState) {
                    is WeatherUiState.Loading, is WeatherUiState.ClockError -> null
                    is WeatherUiState.ProviderUnavailable -> weatherUiState.detail
                    is WeatherUiState.OfflineWithoutData -> "Нет сети и сохранённого прогноза для выбранного региона."
                    is WeatherUiState.NoConsent -> "Онлайн-прогноз отключён. Разрешение на загрузку можно дать в разделе «Места»."
                    is WeatherUiState.UnknownLocation -> weatherUiState.message
                    is WeatherUiState.DeniedGps -> "Геопозиция не разрешена. Выберите регион в разделе «Места»."
                    is WeatherUiState.ChangedLocationPending -> "Регион изменён. Прежний запрос отменён."
                    is WeatherUiState.RateLimited -> "Источник временно ограничил запросы. Повторите позже."
                    is WeatherUiState.InvalidSchema -> "Ответ источника не прошёл проверку целостности."
                    is WeatherUiState.Cancelled -> "Обновление отменено."
                    WeatherUiState.FirstEmpty -> "Выберите регион в разделе «Места»."
                    else -> "Источник прогноза не подключён."
                } else null
                var showNoDataInfo by rememberSaveable(noDataReason) { mutableStateOf(false) }
                val chip = if (gpsWeather != null) {
                    when { gpsWeather.stale -> "Устарело"; gpsWeather.savedOnly -> "Сохранено"; else -> "GPS" }
                } else when (weatherUiState) {
                    is WeatherUiState.Loading -> "Офлайн"
                    is WeatherUiState.FreshOnline -> "Прогноз"
                    is WeatherUiState.ValidCache -> "Сохранено"
                    is WeatherUiState.StaleOffline -> "Устарело"
                    is WeatherUiState.PartialForecast -> "Частично"
                    is WeatherUiState.ClockError -> "Ошибка часов"
                    else -> "Нет источника"
                }
                val compactSource = dense && forecast != null && sample != null && !stale
                val referencePill = compactSource && gpsWeather == null && !gpsLocating
                if (referencePill) {
                    Surface(shape = RoundedCornerShape(18.dp), color = Color(0xFF315643)) {
                        FlowRow(Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(chip, color = heroInk, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Text("Погода", style = metadataStyle, color = heroMuted)
                            weatherRegionId?.let(MetRegionCenters::find)?.let { center ->
                                Text(center.label, style = metadataStyle, color = heroMuted,
                                    modifier = Modifier.testTag("release-v2-weather-region"))
                            }
                            if (forecast != null && (referenceActions || hasCentralWeatherCredit(forecast))) {
                                val zone = WeatherRegionTimezones.resolve(weatherRegionId)
                                val received = WeatherRegionTimezones.formatFull(forecast.fetchedAt, zone)
                                Text("· $received", style = metadataStyle, color = heroMuted,
                                    modifier = Modifier.then(if (hasCentralWeatherCredit(forecast))
                                        Modifier.testTag("release-v2-weather-receipt") else Modifier)
                                        .clearAndSetSemantics { text = AnnotatedString("Получено $received") })
                            }
                        }
                    }
                } else if (compactSource && forecast != null) {
                    val zone = gpsWeather?.zone ?: WeatherRegionTimezones.resolve(weatherRegionId)
                    val received = WeatherRegionTimezones.formatFull(forecast.fetchedAt, zone)
                    val point = sample?.let { "Точка: ${WeatherRegionTimezones.formatFull(it.time, zone)} · " }.orEmpty()
                    val credit = listOf(forecast.sourceName, forecast.attribution).filter(String::isNotBlank).distinct()
                        .joinToString(" · ")
                    val sourceShort = if (forecast.sourceName == MET_SOURCE_NAME) "MET Norway · CC BY 4.0" else forecast.sourceName
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Column(Modifier.weight(0.9f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Погода", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = heroInk)
                                if (gpsWeather != null) {
                                    Text(gpsWeather.label, style = metadataStyle, color = heroMuted,
                                        modifier = Modifier.testTag("release-v2-weather-gps-location"))
                                } else weatherRegionId?.let(MetRegionCenters::find)?.let { center ->
                                    Text(center.label, style = metadataStyle, color = heroMuted,
                                        modifier = Modifier.testTag("release-v2-weather-region"))
                                }
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(chip, color = heroMuted, style = metadataStyle, fontWeight = FontWeight.Bold)
                            }
                        }
                        if (hasCentralWeatherCredit(forecast)) {
                            Text("Получено $received", style = metadataStyle, color = heroMuted,
                                modifier = Modifier.weight(1.1f).testTag("release-v2-weather-receipt"))
                        } else WeatherSourceDisclosure(
                            summary = "$sourceShort · Получено $received",
                            fullText = "${point}Получено $received (${zone.basis.label}) · $credit",
                            tag = "release-v2-weather-source", foreground = heroMuted,
                            isMet = false, modifier = Modifier.weight(1.1f), summaryStyle = metadataStyle,
                        )
                    }
                } else {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("Погода", style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold, color = heroInk)
                        if (gpsWeather != null) {
                            Text(gpsWeather.label, style = MaterialTheme.typography.labelMedium, color = heroMuted,
                                modifier = Modifier.testTag("release-v2-weather-gps-location"))
                        } else weatherRegionId?.let(MetRegionCenters::find)?.let { center ->
                            Text(center.label, style = MaterialTheme.typography.labelMedium, color = heroMuted,
                                modifier = Modifier.testTag("release-v2-weather-region"))
                        }
                        if (forecast != null || weatherUiState is WeatherUiState.ClockError) Surface(shape = RoundedCornerShape(18.dp), color = Color(0xFF254637),
                            border = BorderStroke(DalveterStroke.hairline, heroMuted.copy(alpha = 0.30f))) {
                            Text(chip, style = MaterialTheme.typography.labelSmall,
                                color = if (stale || weatherUiState is WeatherUiState.ClockError) heroWarning else heroMuted,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                        }
                    }
                }
                if (gpsLocating) Text("Определяем приблизительную геопозицию…",
                    style = MaterialTheme.typography.labelSmall, color = heroMuted,
                    modifier = Modifier.testTag("release-v2-weather-gps-locating"))
                val status = when {
                    sample != null -> {
                        val temperature = sample.temperatureC?.let { "${homeWeatherNumber(it)} °C" }
                            ?: "Температура: нет данных"
                        if (stale) "$temperature · не текущая погода" else temperature
                    }
                    stale -> "Сохранённые данные устарели · не текущая погода"
                    gpsWeather != null -> "Нет ближайшей подтверждённой точки"
                    weatherUiState is WeatherUiState.Loading -> "Загрузка прогноза…"
                    weatherUiState is WeatherUiState.PartialForecast -> weatherUiState.detail
                    weatherUiState is WeatherUiState.ClockError -> weatherUiState.detail
                    weatherUiState is WeatherUiState.NoConsent -> "Разрешите онлайн-прогноз"
                    else -> "Пока нет данных"
                }
                val condition = sample?.let(WeatherConditionClassifier::classify)
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val wide = maxWidth >= 300.dp && LocalDensity.current.fontScale < 1.5f
                    val showCondition = wide && !stale && sample?.temperatureC != null && condition?.confirmedByMetrics == true && condition.label.length <= 22
                    val style = if (sample?.temperatureC != null && !stale && wide)
                        MaterialTheme.typography.displaySmall.copy(fontSize = if (status.length <= 5 && referencePill) 60.sp else if (status.length <= 8 && referencePill) 54.sp else 50.sp, lineHeight = if (status.length <= 5 && referencePill) 64.sp else if (status.length <= 8 && referencePill) 59.sp else 55.sp)
                    else if (sample?.temperatureC != null && !stale) MaterialTheme.typography.displaySmall
                    else MaterialTheme.typography.titleMedium
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(text = status, style = style, fontWeight = FontWeight.Black,
                                color = if (stale || weatherUiState is WeatherUiState.ClockError) heroWarning else heroInk,
                                modifier = Modifier.testTag("release-v2-weather-status"))
                            if (wide && !stale) {
                                sample?.feelsLikeC?.let { Text("Ощущается: ${homeWeatherNumber(it)} °C",
                                    style = if (referenceActions) MaterialTheme.typography.titleSmall else metadataStyle, color = heroMuted) }
                                calculatedWindChill?.let { Text("Ощущается ≈ $it °C",
                                    modifier = Modifier.testTag("weather-calculated-windchill").semantics { contentDescription = "Ощущается примерно $it градусов, локальный расчёт охлаждения ветром" },
                                    style = if (referenceActions) MaterialTheme.typography.titleSmall else metadataStyle, color = heroMuted) }
                                if (referenceActions && sample != null && sample.feelsLikeC == null && calculatedWindChill == null) {
                                    Text("Ощущается —", style = MaterialTheme.typography.titleSmall, color = heroMuted)
                                }
                            }
                        }
                        if (showCondition && condition != null) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.weight(0.72f)) {
                                sample?.let { ReferenceWeatherConditionGlyph(it, Modifier.size(if (referencePill) 53.dp else 42.dp)) }
                                Text(condition.label, modifier = Modifier.weight(1f),
                                    style = if (referencePill) MaterialTheme.typography.titleSmall else MaterialTheme.typography.labelMedium,
                                    fontWeight = if (referencePill) FontWeight.SemiBold else FontWeight.Normal, color = heroInk)
                            }
                        }
                        if (noDataReason != null) {
                            IconButton(onClick = { showNoDataInfo = true }, modifier = Modifier.size(48.dp).testTag("release-v2-weather-status-info")) {
                                Icon(Icons.Rounded.Info, contentDescription = "Почему нет данных", tint = heroMuted)
                            }
                        }
                    }
                }
                if (showNoDataInfo && noDataReason != null) AlertDialog(
                    onDismissRequest = { showNoDataInfo = false },
                    title = { Text("Погода") },
                    text = { Text(noDataReason) },
                    confirmButton = { TextButton(onClick = { showNoDataInfo = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Закрыть") } },
                )
                if (sample != null) {
                    val caption = if (stale) "Последние сохранённые значения (не текущая погода)"
                        else if (gpsWeather?.savedOnly == true) "Сохранённый прогноз по геопозиции (не новый GPS-фикс)"
                        else "Ближайший расчёт прогноза (не датчик)"
                    val captionZone = gpsWeather?.zone ?: WeatherRegionTimezones.resolve(weatherRegionId)
                    val visibleCaption = if (stale || gpsWeather?.savedOnly == true) caption
                        else "Прогноз на ${WeatherRegionTimezones.formatShort(sample.time, captionZone)}"
                    Text(visibleCaption, style = metadataStyle, color = heroMuted,
                        modifier = Modifier.clearAndSetSemantics { text = AnnotatedString(caption) })
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val denseValue = maxWidth >= 300.dp && LocalDensity.current.fontScale < 1.5f && !stale
                        if (!denseValue) {
                            sample.feelsLikeC?.let { Text("Ощущается: ${homeWeatherNumber(it)} °C",
                                style = MaterialTheme.typography.labelMedium, color = heroMuted) }
                            calculatedWindChill?.let { Text("Ощущается ≈ $it °C",
                                modifier = Modifier.testTag("weather-calculated-windchill").semantics { contentDescription = "Ощущается примерно $it градусов, локальный расчёт охлаждения ветром" },
                                style = MaterialTheme.typography.labelMedium, color = heroMuted) }
                        }
                        val inline = maxWidth >= 300.dp && LocalDensity.current.fontScale < 1.5f &&
                            !stale && sample.temperatureC != null && condition?.confirmedByMetrics == true && condition.label.length <= 22
                        if (!inline && condition?.confirmedByMetrics == true)
                            Text(condition.label, style = MaterialTheme.typography.bodyMedium, color = heroMuted)
                    }
                    val metrics = buildList {
                        sample.windSpeedMps?.let { add("ветер ${homeWeatherNumber(it)} м/с") }
                        sample.windDirectionDegrees?.let { add("откуда $it°") }
                        sample.windGustMps?.let { add("порывы ${homeWeatherNumber(it)} м/с") }
                        sample.pressureHpa?.let { add("давление на уровне моря ${homeWeatherNumber(it)} гПа") }
                        sample.humidityPercent?.let { add("влажность $it%") }
                        sample.precipitationMm?.let { add("следующий 1 ч: ${weatherSixHourPrecipitationAmount(it)} мм") }
                        sample.precipitationNext6hMm?.let { add("следующие 6 ч: ${weatherSixHourPrecipitationAmount(it)} мм") }
                    }.joinToString(" · ")
                    if (metrics.isNotEmpty()) {
                        val prominent = buildList<Pair<String, String>> {
                            sample.windSpeedMps?.let { add("Ветер" to "${homeWeatherNumber(it)} м/с") }
                            sample.precipitationMm?.let { add("Осадки за 1 ч" to "${weatherSixHourPrecipitationAmount(it)} мм") }
                            sample.pressureHpa?.let { add("Давление (ур. моря)" to "${homeWeatherNumber(it)} гПа") }
                        }
                        Column(Modifier.fillMaxWidth().testTag("release-v2-weather-metrics")
                            .clearAndSetSemantics { text = AnnotatedString(metrics) },
                            verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            BoxWithConstraints(Modifier.fillMaxWidth()) {
                                val grid = prominent.isNotEmpty() && maxWidth >= 280.dp && LocalDensity.current.fontScale < 1.5f
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    if (grid) {
                                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            prominent.forEachIndexed { index, (label, value) ->
                                                if (index > 0) Box(Modifier.width(1.dp).height(34.dp)
                                                    .background(heroMuted.copy(alpha = 0.28f)))
                                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    val kind = when (label) {
                                                        "Ветер" -> "wind"
                                                        "Осадки за 1 ч" -> "precip"
                                                        else -> "pressure"
                                                    }
                                                    if (referencePill) {
                                                        Row(verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                                            ReferenceWeatherMetricIcon(kind, heroInk, Modifier.size(22.dp))
                                                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                                Text(label, style = metadataStyle, color = heroMuted, minLines = 2)
                                                                Text(value, style = MaterialTheme.typography.titleSmall, color = heroInk, fontWeight = FontWeight.Bold)
                                                            }
                                                        }
                                                    } else {
                                                    Row(verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                        ReferenceWeatherMetricIcon(kind, heroInk, Modifier.size(16.dp))
                                                        Text(label, style = metadataStyle,
                                                            color = heroMuted, minLines = 2)
                                                    }
                                                    Text(value, style = if (dense) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                                                        color = heroInk, fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                            }
                                        }
                                    } else Text(metrics, style = MaterialTheme.typography.bodySmall, color = heroMuted)
                                }
                            }
                        }
                    }
                } else if (weatherUiState is WeatherUiState.Loading) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth().testTag("release-v2-weather-loading"),
                        color = heroInk, trackColor = heroMuted.copy(alpha = 0.22f))
                }
                if (forecast != null) {
                    val zone = gpsWeather?.zone ?: WeatherRegionTimezones.resolve(weatherRegionId)
                    val received = WeatherRegionTimezones.formatFull(forecast.fetchedAt, zone)
                    val point = sample?.let { "Точка: ${WeatherRegionTimezones.formatFull(it.time, zone)} · " }.orEmpty()
                    val credit = listOf(forecast.sourceName, forecast.attribution).filter(String::isNotBlank).distinct()
                        .joinToString(" · ")
                    val sourceShort = if (forecast.sourceName == MET_SOURCE_NAME) "MET Norway · CC BY 4.0" else forecast.sourceName
                    if (hasCentralWeatherCredit(forecast)) {
                        // Full recognized provider attribution is in Settings → Источники и лицензии.
                        if (!referencePill && !compactSource) Text("Получено $received", style = metadataStyle,
                            color = heroMuted, modifier = Modifier.testTag("release-v2-weather-receipt"))
                    } else if (!referenceActions && (referencePill || !compactSource)) WeatherSourceDisclosure(
                        summary = if (referencePill) "$sourceShort · Получено $received"
                            else if (dense && !stale) "Получено $received · $sourceShort" else "${point}Получено $received · $sourceShort",
                        fullText = "${point}Получено $received (${zone.basis.label}) · $credit",
                        tag = "release-v2-weather-source", foreground = heroMuted, isMet = false,
                    )
                    if (hasCentralWeatherCredit(forecast)) Text(
                        text = "Штормовые предупреждения не включены.",
                        style = metadataStyle,
                        color = heroMuted,
                        modifier = Modifier.clearAndSetSemantics {
                            text = AnnotatedString("Штормовые предупреждения этим источником не передаются.")
                        },
                    )
                    if (referenceActions && onOpenWeather != null) {
                        HorizontalDivider(color = heroMuted.copy(alpha = 0.30f), thickness = DalveterStroke.hairline)
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(
                                onClick = onOpenWeather,
                                modifier = Modifier.weight(1.85f).heightIn(min = 48.dp).testTag("v105-open-weather"),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                            ) {
                                Text("Подробный прогноз", fontWeight = FontWeight.SemiBold, color = heroInk,
                                    style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                Surface(shape = CircleShape, color = heroInk, modifier = Modifier.size(26.dp)) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = heroPanel, modifier = Modifier.size(17.dp))
                                    }
                                }
                            }
                            if (hasCentralWeatherCredit(forecast)) Spacer(Modifier.weight(0.70f))
                            else WeatherSourceDisclosure(
                                summary = sourceShort,
                                fullText = "${point}Получено $received (${zone.basis.label}) · $credit",
                                tag = "release-v2-weather-source", foreground = heroMuted, isMet = false,
                                modifier = Modifier.weight(0.70f), summaryStyle = metadataStyle,
                            )
                        }
                    }
                }
            }
            if (!referenceActions) onOpenWeather?.let { open ->
                HorizontalDivider(color = heroMuted.copy(alpha = 0.30f), thickness = DalveterStroke.hairline)
                TextButton(
                    onClick = open,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("v105-open-weather"),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Text("Подробный прогноз", fontWeight = FontWeight.SemiBold, color = heroInk,
                        modifier = Modifier.weight(1f))
                    Surface(shape = CircleShape, color = heroInk, modifier = Modifier.size(34.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = heroPanel, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
            }
        }
    }
}

/** Match the detail's readable tenths; keep full source precision in the stored model. */
private fun homeWeatherNumber(value: Double): String = weatherNumber(value)

/** Clean, symmetrical expedition preparation card with V106 3D backpack icon and unified chevron. */
@Composable
internal fun ReleaseV104TripCard(onClick: () -> Unit) {
    val surfaces = rememberDalveterSurfaces()
    val tokens = surfaces.swiss
    val fontScale = LocalDensity.current.fontScale
    val shape = RoundedCornerShape(DalveterRadius.card)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .testTag("v102-open-preparation"),
        shape = shape,
        color = surfaces.cardElevated,
        shadowElevation = surfaces.cardShadow,
        border = BorderStroke(DalveterStroke.hairline, tokens.hairline),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = DalveterSpacing.md, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(DalveterSpacing.sm),
        ) {
            if (fontScale <= 1.45f) {
                Surface(
                    modifier = Modifier.size(46.dp),
                    shape = RoundedCornerShape(DalveterRadius.iconWell),
                    color = surfaces.cardSubtle,
                    border = BorderStroke(DalveterStroke.hairline, tokens.hairline),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        ReleaseV104RenderedIcon("preparation", Modifier.size(38.dp))
                    }
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Подготовка к выезду",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = tokens.ink,
                )
                Text(
                    text = "Список снаряжения · офлайн чек-лист",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.mutedInk,
                )
            }
            if (fontScale <= 1.45f) {
                ReleaseV103Chevron()
            }
        }
    }
}

/**
 * Symmetrical species catalog card with safe 4:3 photo aspect ratio, honest placeholder,
 * balanced 2-line title rhythm (Pocket Casts NetworkCard pattern), and zero clipped badges.
 * Real species photography stays strictly in the existing verified knowledge pipeline.
 */
@Composable
internal fun ReleaseV104SpeciesPhotoCard(
    article: KnowledgeArticle,
    hasRegionalNotice: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val surfaces = rememberDalveterSurfaces()
    val tokens = surfaces.swiss
    val shape = RoundedCornerShape(DalveterRadius.card)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .testTag("release-v1-species-" + article.id),
        shape = shape,
        color = surfaces.cardElevated,
        shadowElevation = surfaces.cardShadow,
        border = BorderStroke(DalveterStroke.contour, surfaces.cardContour),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .testTag("v107-species-preview-${article.id}")
                    .background(surfaces.cardSubtle),
                contentAlignment = Alignment.Center,
            ) {
                val asset = article.imageAssetPath?.takeIf { it.isNotBlank() }
                if (asset != null) {
                    KnowledgeAssetImage(article.id, asset, Modifier.fillMaxSize(), shape = androidx.compose.ui.graphics.RectangleShape, contentScale = ContentScale.Crop)
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(12.dp),
                    ) {
                        Surface(
                            modifier = Modifier.size(38.dp),
                            shape = CircleShape,
                            color = surfaces.cardElevated,
                            border = BorderStroke(DalveterStroke.hairline, tokens.hairline),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                                    contentDescription = null,
                                    tint = tokens.mutedInk,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        Text(
                            text = "Фото уточняется",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.mutedInk,
                        )
                    }
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = article.title,
                    minLines = 2,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = tokens.ink,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = article.category.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.mutedInk,
                        modifier = Modifier.weight(1f),
                    )
                    ReleaseV103Chevron()
                }
                if (hasRegionalNotice) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = surfaces.accentSoft,
                        border = BorderStroke(DalveterStroke.hairline, surfaces.accentBorder),
                    ) {
                        Text(
                            text = "Региональные сведения",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.accentText,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}
