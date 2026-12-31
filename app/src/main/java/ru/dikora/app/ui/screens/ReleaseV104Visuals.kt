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
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ru.dikora.app.data.knowledge.KnowledgeArticle
import ru.dikora.app.data.weather.MET_SOURCE_NAME
import ru.dikora.app.data.weather.MetRegionCenters
import ru.dikora.app.data.weather.WeatherRegionTimezones
import ru.dikora.app.data.weather.WeatherUiState
import ru.dikora.app.data.weather.forecastPointHasData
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
 * V106 Weather Hero Card: strict two-zone editorial composition.
 * Readable forecast/status text is NEVER overlaid on top of busy landscape photography.
 * Preserves exact weather contract ("Источник прогноза не подключён") and keeps compact height
 * so the first news item remains visible above the fold on 390x844 dp.
 */
@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun ReleaseV104WeatherHero(
    onOpenWeather: (() -> Unit)?,
    weatherUiState: WeatherUiState? = null,
    weatherRegionId: String? = null,
    weatherNowMs: Long = System.currentTimeMillis(),
) {
    val surfaces = rememberDalveterSurfaces()
    val tokens = surfaces.swiss
    val frame = RoundedCornerShape(DalveterRadius.hero)
    val topShape = RoundedCornerShape(topStart = DalveterRadius.hero, topEnd = DalveterRadius.hero)
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("release-v2-weather"),
        shape = frame,
        color = surfaces.cardElevated,
        shadowElevation = surfaces.raisedShadow,
        border = BorderStroke(DalveterStroke.hairline, tokens.hairline),
    ) {
        Column(Modifier.fillMaxWidth().testTag("v104-editorial-weather-hero")) {
            // Zone 1: Clean atmospheric landscape banner (illustration only, no forecast text on photo)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .background(surfaces.cardSubtle),
            ) {
                DikoraAssetImage(
                    assetPath = V105_HERO_ASSET,
                    contentDescription = null,
                    modifier = Modifier.matchParentSize().testTag("v103-home-outdoor-photo"),
                    shape = topShape,
                    maxEdge = 1024,
                )
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xCC0D141B),
                ) {
                    Text(
                        text = "Иллюстрация · не прогноз",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFF0F4F8),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
            // Zone 2: High-contrast solid surface for readable weather status
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = DalveterSpacing.md, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                val forecast = when (weatherUiState) {
                    is WeatherUiState.FreshOnline -> weatherUiState.forecast
                    is WeatherUiState.ValidCache -> weatherUiState.forecast
                    is WeatherUiState.StaleOffline -> weatherUiState.forecast
                    is WeatherUiState.PartialForecast -> weatherUiState.forecast
                    else -> null
                }
                val sample = when (weatherUiState) {
                    is WeatherUiState.FreshOnline -> weatherUiState.sample.point
                    is WeatherUiState.ValidCache -> weatherUiState.sample.point
                    // Same historical sample boundary as the verified weather hub:
                    // a stale future step is not the latest past value.
                    is WeatherUiState.StaleOffline -> weatherUiState.forecast.hourly
                        .lastOrNull { it.time <= weatherNowMs && forecastPointHasData(it) }
                    else -> null
                }
                val stale = weatherUiState is WeatherUiState.StaleOffline
                val chip = when (weatherUiState) {
                    is WeatherUiState.Loading -> "Офлайн"
                    is WeatherUiState.FreshOnline -> "Прогноз"
                    is WeatherUiState.ValidCache -> "Кэш"
                    is WeatherUiState.StaleOffline -> "Устарело"
                    is WeatherUiState.PartialForecast -> "Частично"
                    is WeatherUiState.ClockError -> "Ошибка часов"
                    else -> "Нет источника"
                }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Погода",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = tokens.ink,
                        modifier = Modifier.weight(1f),
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = surfaces.statusFill,
                        border = BorderStroke(DalveterStroke.hairline, tokens.hairline),
                    ) {
                        Text(
                            text = chip,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (stale || weatherUiState is WeatherUiState.ClockError) MaterialTheme.colorScheme.error
                            else tokens.mutedInk,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
                weatherRegionId?.let(MetRegionCenters::find)?.let { center ->
                    Text(
                        text = center.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.mutedInk,
                        modifier = Modifier.testTag("release-v2-weather-region"),
                    )
                }
                val status = when {
                    sample != null -> {
                        val temperature = sample.temperatureC?.let { "${homeWeatherNumber(it)} °C" }
                            ?: "Температура: нет данных"
                        if (stale) "$temperature · не текущая погода" else temperature
                    }
                    stale -> "Сохранённые данные устарели · не текущая погода"
                    weatherUiState is WeatherUiState.Loading -> "Источник прогноза не подключён"
                    weatherUiState is WeatherUiState.PartialForecast -> weatherUiState.detail
                    weatherUiState is WeatherUiState.ClockError -> weatherUiState.detail
                    weatherUiState is WeatherUiState.UnknownLocation -> weatherUiState.message
                    else -> "Источник прогноза не подключён"
                }
                Text(
                    text = status,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (stale || weatherUiState is WeatherUiState.ClockError) MaterialTheme.colorScheme.error
                    else tokens.ink,
                    modifier = Modifier.testTag("release-v2-weather-status"),
                )
                if (sample != null) {
                    Text(
                        text = if (stale) "Последние сохранённые значения (не текущая погода)"
                        else "Ближайший расчёт прогноза (не датчик)",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.mutedInk,
                    )
                    val metrics = buildList {
                        sample.windSpeedMps?.let { add("ветер ${homeWeatherNumber(it)} м/с") }
                        sample.windDirectionDegrees?.let { add("откуда $it°") }
                        sample.windGustMps?.let { add("порывы ${homeWeatherNumber(it)} м/с") }
                        sample.pressureHpa?.let { add("давление на уровне моря ${homeWeatherNumber(it)} гПа") }
                        sample.humidityPercent?.let { add("влажность $it%") }
                        sample.precipitationMm?.let { add("следующий 1 ч: ${weatherSixHourPrecipitationAmount(it)} мм") }
                        sample.precipitationNext6hMm?.let { add("следующие 6 ч: ${weatherSixHourPrecipitationAmount(it)} мм") }
                    }.joinToString(" · ")
                    if (metrics.isNotEmpty()) Text(
                        text = metrics,
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.mutedInk,
                        modifier = Modifier.testTag("release-v2-weather-metrics"),
                    )
                } else if (weatherUiState is WeatherUiState.Loading) {
                    Text(
                        text = "Чтение сохранённых данных…",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.mutedInk,
                        modifier = Modifier.testTag("release-v2-weather-loading"),
                    )
                } else if (forecast == null) {
                    Text(
                        text = (weatherUiState as? WeatherUiState.ProviderUnavailable)?.detail
                            ?: "Температура, ветер, осадки: нет данных.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.mutedInk,
                    )
                }
                if (forecast != null) {
                    val zone = WeatherRegionTimezones.resolve(weatherRegionId)
                    val received = WeatherRegionTimezones.formatFull(forecast.fetchedAt, zone)
                    val point = sample?.let { "Точка: ${WeatherRegionTimezones.formatFull(it.time, zone)} · " }.orEmpty()
                    val credit = listOf(forecast.sourceName, forecast.attribution).filter(String::isNotBlank).distinct()
                        .joinToString(" · ")
                    Text(
                        text = "${point}Получено $received (${zone.basis.label}) · $credit",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.mutedInk,
                        modifier = Modifier.testTag("release-v2-weather-source"),
                    )
                    if (forecast.sourceName == MET_SOURCE_NAME) Text(
                        text = "Штормовые предупреждения этим источником не передаются.",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.mutedInk,
                    )
                }
            }
            onOpenWeather?.let { open ->
                HorizontalDivider(color = tokens.hairline, thickness = DalveterStroke.hairline)
                TextButton(
                    onClick = open,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("v105-open-weather"),
                ) {
                    Text("Открыть погоду", fontWeight = FontWeight.SemiBold, color = tokens.accentText)
                }
            }
        }
    }
}

private fun homeWeatherNumber(value: Double): String =
    java.math.BigDecimal.valueOf(value).stripTrailingZeros().toPlainString().replace('.', ',')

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
