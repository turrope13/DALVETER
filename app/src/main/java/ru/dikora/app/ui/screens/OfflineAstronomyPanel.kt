package ru.dikora.app.ui.screens

import java.time.Duration
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.data.appearance.AppearanceGlassMode
import ru.dikora.app.ui.theme.DalveterSwissTokens
import ru.dikora.app.ui.theme.DalveterVisualGrammar
import ru.dikora.app.ui.theme.LocalDalveterVisualGrammar
import ru.dikora.app.ui.theme.LocalDalveterAppearanceSettings
import ru.dikora.app.ui.theme.resolveDalveterSwissPresentation
import ru.dikora.app.ui.theme.DikoraAssetImage
import ru.dikora.app.ui.theme.dalveterV2ThemeArtworkPath
import kotlinx.coroutines.delay
import ru.dikora.app.R
import ru.dikora.app.data.weather.DaylightKind
import ru.dikora.app.data.weather.ApproxMoonPhase
import ru.dikora.app.data.weather.WeatherLocation
import ru.dikora.app.data.weather.estimateMoonIlluminatedFraction
import ru.dikora.app.data.weather.estimateMoonPhase
import ru.dikora.app.data.weather.estimateSolarDay
import ru.dikora.app.data.weather.localMeanSolarDate
import ru.dikora.app.ui.theme.DalveterAssetIcon
import androidx.compose.material3.TextButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import ru.dikora.app.data.weather.estimateCivilTwilight
import ru.dikora.app.data.weather.daylightMinutes
import ru.dikora.app.data.weather.solarDateForCivilDay
import java.time.ZoneId
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
private fun SolarCycleScale(
    dayStart: Instant?,
    dayEnd: Instant?,
    civilStart: Instant?,
    civilEnd: Instant?,
    now: Instant,
) {
    if (dayStart == null || dayEnd == null) return
    val start = civilStart ?: dayStart
    val end = civilEnd ?: dayEnd
    val spanMs = (end.toEpochMilli() - start.toEpochMilli()).coerceAtLeast(1L)
    val dayColor = MaterialTheme.colorScheme.primary
    val twilightColor = MaterialTheme.colorScheme.tertiary
    val nightColor = MaterialTheme.colorScheme.surfaceVariant
    val markerColor = MaterialTheme.colorScheme.onSurface
    val nowFraction = ((now.toEpochMilli() - start.toEpochMilli()).toDouble() / spanMs.toDouble()).toFloat()
    val dayFrom = ((dayStart.toEpochMilli() - start.toEpochMilli()).toDouble() / spanMs.toDouble()).toFloat().coerceIn(0f, 1f)
    val dayTo = ((dayEnd.toEpochMilli() - start.toEpochMilli()).toDouble() / spanMs.toDouble()).toFloat().coerceIn(0f, 1f)
    Column {
        Canvas(Modifier.fillMaxWidth().height(20.dp)) {
            drawRect(nightColor)
            if (dayFrom > 0f) drawRect(twilightColor, size = Size(size.width * dayFrom, size.height))
            drawRect(dayColor, topLeft = Offset(size.width * dayFrom, 0f),
                size = Size(size.width * (dayTo - dayFrom).coerceAtLeast(0f), size.height))
            if (dayTo < 1f) drawRect(twilightColor, topLeft = Offset(size.width * dayTo, 0f),
                size = Size(size.width * (1f - dayTo), size.height))
            val markerX = (size.width * nowFraction.coerceIn(0f, 1f))
            drawLine(markerColor, Offset(markerX, 0f), Offset(markerX, size.height), strokeWidth = 3.dp.toPx())
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("сумерки", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("день", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("сумерки", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun formatRemainder(minutes: Long): String {
    val h = minutes / 60
    val m = minutes % 60
    return if (h > 0) "$h ч $m мин" else "$m мин"
}

/** Explicit non-map style. Date/zone/location and calculation functions are unchanged. */
@Composable
internal fun astronomySwissEditorialTokensOrNull(): DalveterSwissTokens? {
    if (LocalDalveterVisualGrammar.current != DalveterVisualGrammar.SWISS) return null
    val appearance = LocalDalveterAppearanceSettings.current
    val config = LocalConfiguration.current
    val font = LocalDensity.current.fontScale
    val canonical = appearance.basePalette == AppearanceBasePalette.SWISS
    if (appearance.basePalette !in setOf(
            AppearanceBasePalette.SWISS, AppearanceBasePalette.TAIGA_V2, AppearanceBasePalette.MARBLE_V2,
            AppearanceBasePalette.AURORA_V2, AppearanceBasePalette.GRAPHITE_V2,
            AppearanceBasePalette.WOOD_V2, AppearanceBasePalette.LAKE_V2, AppearanceBasePalette.STONE_V2
        ) || (!canonical && (appearance.glassMode == AppearanceGlassMode.OFF || appearance.glassIntensity <= 0)) ||
        config.screenWidthDp < 360 || config.screenHeightDp < 640 ||
        !font.isFinite() || font <= 0f || font > 1.15f
    ) return null
    return resolveDalveterSwissPresentation(MaterialTheme.colorScheme, appearance)
}

@Composable
private fun AstronomyPanelContainer(swiss: DalveterSwissTokens?, content: @Composable ColumnScope.() -> Unit) {
    if (swiss == null) OutlinedCard(Modifier.fillMaxWidth().padding(top = 8.dp), content = content)
    else Card(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp).testTag("astronomy-swiss-panel"),
        shape = RoundedCornerShape(0.dp),
        colors = CardDefaults.cardColors(containerColor = swiss.panel, contentColor = swiss.ink),
        border = null,
        content = content,
    )
}

@Composable
private fun AstronomySwissEditorialPhoto(tokens: DalveterSwissTokens) {
    val palette = LocalDalveterAppearanceSettings.current.basePalette
    val asset = if (palette == AppearanceBasePalette.SWISS) "images/dalveter/themes-v2/aurora.webp"
        else requireNotNull(dalveterV2ThemeArtworkPath(palette))
    DikoraAssetImage(asset, contentDescription = null,
        modifier = Modifier.fillMaxWidth().height(182.dp).testTag("astronomy-swiss-photo"),
        shape = RoundedCornerShape(0.dp), maxEdge = 384)
    Text("Иллюстрация · не наблюдение неба", style = MaterialTheme.typography.labelSmall,
        color = tokens.mutedInk)
}

@Composable
private fun AstronomySwissSectionLabel(label: String, tokens: DalveterSwissTokens) {
    Text(label, style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, lineHeight = 19.sp, letterSpacing = 0.6.sp),
        color = tokens.accentText, fontWeight = FontWeight.ExtraBold)
}

/** The bold values are from the same existing estimate and selected zone.
 * Full date/UTC offset remain present; no example times are introduced. */
@Composable
private fun AstronomySwissSunTimes(start: Instant?, end: Instant?, zone: ZoneId, fmt: DateTimeFormatter,
    tokens: DalveterSwissTokens) {
    val shortTime = remember(zone) { DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT).withZone(zone) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.Start) {
            Text("Восход", style = MaterialTheme.typography.bodyMedium, color = tokens.mutedInk)
            Text(start?.let(shortTime::format) ?: "—", modifier = Modifier.testTag("astronomy-swiss-sunrise-time"),
                style = MaterialTheme.typography.headlineLarge.copy(fontSize = 36.sp, lineHeight = 44.sp),
                color = tokens.ink, fontWeight = FontWeight.Black)
            Text("Восход: ${start?.let(fmt::format) ?: "—"}", style = MaterialTheme.typography.bodySmall,
                color = tokens.mutedInk)
        }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
            Text("Закат", style = MaterialTheme.typography.bodyMedium, color = tokens.mutedInk)
            Text(end?.let(shortTime::format) ?: "—", modifier = Modifier.testTag("astronomy-swiss-sunset-time"),
                style = MaterialTheme.typography.headlineLarge.copy(fontSize = 36.sp, lineHeight = 44.sp),
                color = tokens.ink, fontWeight = FontWeight.Black)
            Text("Закат: ${end?.let(fmt::format) ?: "—"}", style = MaterialTheme.typography.bodySmall,
                color = tokens.mutedInk, textAlign = TextAlign.End)
        }
    }
}

/** A stylised timeline, explicitly not solar elevation. Marker is rendered
 * only when actual now lies within the selected computed daylight interval. */
@Composable
private fun AstronomySwissSolarArc(start: Instant?, end: Instant?, now: Instant, tokens: DalveterSwissTokens) {
    if (start == null || end == null || !end.isAfter(start)) return
    val span = Duration.between(start, end).toMillis()
    if (span <= 0L) return
    val fraction = Duration.between(start, now).toMillis().toDouble() / span.toDouble()
    val inDay = fraction.isFinite() && fraction in 0.0..1.0
    Canvas(Modifier.fillMaxWidth().height(92.dp).testTag("astronomy-swiss-solar-arc")) {
        val pad = 8.dp.toPx()
        val rise = size.height - 2f * pad
        val width = size.width - 2f * pad
        if (width <= 0f || rise <= 0f) return@Canvas
        fun point(t: Float) = Offset(pad + width * t, size.height - pad - rise * 4f * t * (1f - t))
        for (i in 0 until 64) {
            val a = i / 64f; val b = (i + 1) / 64f
            if (i % 2 == 0) drawLine(tokens.divider, point(a), point(b), strokeWidth = 1.5.dp.toPx())
            if (inDay && a < fraction) {
                val clipped = minOf(b, fraction.toFloat())
                drawLine(tokens.accent, point(a), point(clipped), strokeWidth = 3.dp.toPx())
            }
        }
        if (inDay) drawCircle(tokens.accent, radius = 8.dp.toPx(), center = point(fraction.toFloat()))
    }
    Text("Схема времени · не высота Солнца", style = MaterialTheme.typography.labelSmall, color = tokens.mutedInk)
}

@Composable
internal fun OfflineAstronomyPanel(location: WeatherLocation?, nowProvider: () -> Instant = Instant::now) {
    val now by produceState(nowProvider(), nowProvider) {
        while (true) { value = nowProvider(); delay(60_000L) }
    }
    val lat = location?.latitude
    val lon = location?.longitude
    val zones = remember {
        listOf("UTC" to "Солнечная дата (время UTC)", "Europe/Kaliningrad" to "Калининград", "Europe/Moscow" to "Москва",
            "Europe/Samara" to "Самара", "Asia/Yekaterinburg" to "Екатеринбург", "Asia/Omsk" to "Омск",
            "Asia/Krasnoyarsk" to "Красноярск", "Asia/Irkutsk" to "Иркутск", "Asia/Yakutsk" to "Якутск",
            "Asia/Vladivostok" to "Владивосток", "Asia/Magadan" to "Магадан",
            "Asia/Kamchatka" to "Камчатка", "Asia/Anadyr" to "Анадырь", "UTC" to "UTC")
    }
    var selected by rememberSaveable(location?.id) { mutableIntStateOf(0) }
    var shift by rememberSaveable(location?.id) { mutableIntStateOf(0) }
    var choosing by remember { mutableStateOf(false) }
    val solarDateMode = selected == 0 // Keep saved indices for existing zones.
    val zone = remember(selected) { ZoneId.of(zones[selected].first) }
    val civilDate = now.atZone(zone).toLocalDate().plusDays(shift.toLong())
    val date = lon?.let { if (solarDateMode) localMeanSolarDate(now, it)?.plusDays(shift.toLong())
        else solarDateForCivilDay(civilDate, it, zone) }
    val twilight = remember(date, lat, lon) {
        if (date != null && lat != null) estimateCivilTwilight(date, lat, lon) else null
    }
    val estimate = remember(date, lat, lon) { if (date != null && lat != null) estimateSolarDay(date, lat, lon) else null }
    val moonInstant = remember(civilDate, zone, shift, now, solarDateMode) {
        when {
            shift == 0 -> now
            solarDateMode -> now.plusSeconds(shift * 86400L)
            else -> civilDate.atTime(12, 0).atZone(zone).toInstant()
        }
    }
    val phase = remember(moonInstant) { estimateMoonPhase(moonInstant) }
    val moonLit = remember(moonInstant) { estimateMoonIlluminatedFraction(moonInstant) }
    val fmt = remember(zone) { DateTimeFormatter.ofPattern("dd.MM HH:mm XXX", Locale.ROOT).withZone(zone) }
    val swiss = astronomySwissEditorialTokensOrNull()
    AstronomyPanelContainer(swiss) {
        Column(Modifier.padding(if (swiss == null) 12.dp else 0.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text("Солнце и Луна · офлайн",
                style = if (swiss == null) MaterialTheme.typography.titleSmall else MaterialTheme.typography.headlineMedium.copy(fontSize = 26.sp, lineHeight = 32.sp),
                fontWeight = if (swiss == null) null else FontWeight.Black,
                color = swiss?.ink ?: MaterialTheme.colorScheme.onSurface)
            if (swiss != null) AstronomySwissEditorialPhoto(swiss)
            androidx.compose.foundation.layout.Box {
                TextButton(onClick = { choosing = true }) { Text("Часовой пояс · " + zones[selected].second) }
                DropdownMenu(expanded = choosing, onDismissRequest = { choosing = false }) {
                    zones.forEachIndexed { index, item ->
                        DropdownMenuItem(text = { Text(item.second) }, onClick = {
                            selected = index
                            choosing = false
                        })
                    }
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                TextButton(enabled = shift > -365, onClick = { shift-- }) { Text("−1 день") }
                TextButton(onClick = { shift = 0 }) { Text("Сегодня") }
                TextButton(enabled = shift < 365, onClick = { shift++ }) { Text("+1 день") }
            }
            Text(if (solarDateMode && date != null) "Солнечная дата · $date" else "Дата · $civilDate",
                style = MaterialTheme.typography.labelMedium)
            if (swiss != null) AstronomySwissSectionLabel("Солнечный цикл", swiss)
            when (estimate?.kind) {
                null -> Text("Для восхода и заката нужны координаты сохранённого места (широта до 89°).", style = MaterialTheme.typography.bodySmall)
                DaylightKind.CONTINUOUS_DAY -> Text("Расчёт: непрерывный день")
                DaylightKind.CONTINUOUS_NIGHT -> Text("Расчёт: непрерывная ночь")
                DaylightKind.NEAR_POLAR_TRANSITION -> Text("Около полярного перехода: время восхода и заката не определяем.")
                DaylightKind.NORMAL -> {
                    if (swiss != null) {
                        AstronomySwissSunTimes(estimate?.sunrise, estimate?.sunset, zone, fmt, swiss)
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DalveterAssetIcon(R.drawable.dv_weather_condition_sunrise, modifier = Modifier.size(20.dp))
                            Text("Восход: ${estimate?.sunrise?.let { fmt.format(it) } ?: "—"}")
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DalveterAssetIcon(R.drawable.dv_weather_condition_sunset, modifier = Modifier.size(20.dp))
                            Text("Закат: ${estimate?.sunset?.let { fmt.format(it) } ?: "—"}")
                        }
                    }
                    val sunsetInstant = estimate?.sunset
                    if (sunsetInstant != null) {
                        val minutesLeft = Duration.between(now, sunsetInstant).toMinutes()
                        Text(
                            if (minutesLeft > 0) "До заката · ${formatRemainder(minutesLeft)}"
                            else "Закат был · ${formatRemainder(-minutesLeft)} назад",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    if (swiss != null) {
                        AstronomySwissSolarArc(estimate?.sunrise, estimate?.sunset, now, swiss)
                    } else {
                        SolarCycleScale(
                            dayStart = estimate?.sunrise,
                            dayEnd = estimate?.sunset,
                            civilStart = twilight?.sunrise,
                            civilEnd = twilight?.sunset,
                            now = now,
                        )
                    }
                }
            }
            estimate?.daylightMinutes()?.let { minutes ->
                Text("Световой день · ${minutes / 60} ч ${minutes % 60} мин")
            }
            when (twilight?.kind) {
                DaylightKind.NORMAL -> {
                    Text("Гражданский рассвет · " + fmt.format(twilight.sunrise))
                    Text("Конец сумерек · " + fmt.format(twilight.sunset))
                }
                DaylightKind.CONTINUOUS_DAY -> Text("Солнце весь день выше −6°. Темнее гражданских сумерек не становится.")
                DaylightKind.CONTINUOUS_NIGHT -> Text("Солнце не поднимается до −6°. Гражданского рассвета нет.")
                DaylightKind.NEAR_POLAR_TRANSITION -> Text("На границе полярных сумерек точное время не определено.")
                null -> Unit
            }
            if (swiss != null) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(swiss.divider))
                AstronomySwissSectionLabel("Луна", swiss)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val icon = when (phase) {
                    ApproxMoonPhase.NEW -> R.drawable.dv_weather_moon_new
                    ApproxMoonPhase.WAXING_CRESCENT -> R.drawable.dv_weather_moon_waxing_crescent
                    ApproxMoonPhase.FIRST_QUARTER -> R.drawable.dv_weather_moon_first_quarter
                    ApproxMoonPhase.WAXING_GIBBOUS -> R.drawable.dv_weather_moon_waxing_gibbous
                    ApproxMoonPhase.FULL -> R.drawable.dv_weather_moon_full
                    ApproxMoonPhase.WANING_GIBBOUS -> R.drawable.dv_weather_moon_waning_gibbous
                    ApproxMoonPhase.LAST_QUARTER -> R.drawable.dv_weather_moon_last_quarter
                    ApproxMoonPhase.WANING_CRESCENT -> R.drawable.dv_weather_moon_waning_crescent
                    null -> null
                }
                icon?.let { DalveterAssetIcon(it, modifier = Modifier.size(if (swiss != null) 56.dp else 24.dp)) }
                Text("Фаза Луны: ${phase?.label ?: "не рассчитана"}",
                    style = if (swiss == null) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleLarge,
                    fontWeight = if (swiss == null) null else FontWeight.Bold,
                    color = swiss?.ink ?: MaterialTheme.colorScheme.onSurface)
            }
            moonLit?.let { lit ->
                Text("Освещённость диска · около ${(lit * 100.0).toInt()} %", style = MaterialTheme.typography.bodySmall)
            }
            var showCalculationNote by rememberSaveable { mutableStateOf(false) }
            androidx.compose.material3.TextButton(
                onClick = { showCalculationNote = !showCalculationNote },
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp, vertical = 2.dp)
            ) {
                Text(
                    if (showCalculationNote) "Скрыть примечание о точности" else "О точности расчёта (NOAA)",
                    style = MaterialTheme.typography.labelMedium
                )
            }
            if (showCalculationNote) {
                Text("Приближённый расчёт (уравнение времени NOAA низкого порядка и среднее синодическое обращение Луны), не эфемерида и не прогноз погоды. Выберите пояс места вручную. Z означает UTC. Рельеф, преломление и облачность не учтены. Не используйте для решений о безопасности, времени возвращения или разрешённых сроках охоты.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Explicit standalone non-map Astronomy destinations; default Weather overload above remains unchanged. */
internal enum class AstronomyPanelMode { BOTH, SUN, MOON }

@Composable
internal fun OfflineAstronomyPanel(
    location: WeatherLocation?,
    mode: AstronomyPanelMode,
    nowProvider: () -> Instant = Instant::now,
) {
    OfflineAstronomyPanel(location, mode, initialZone = null, nowProvider = nowProvider)
}

/** A caller with a resolved weather location may initialize the standalone civil calendar. */
@Composable
internal fun OfflineAstronomyPanel(
    location: WeatherLocation?,
    mode: AstronomyPanelMode,
    initialZone: ZoneId?,
    nowProvider: () -> Instant = Instant::now,
) {
    OfflineAstronomyPanel(location, mode, initialZone, nowProvider, useWeatherCalendar = false)
}

/** The dedicated Weather screen opts in; the separate legacy field tools retain their layout. */
@Composable
internal fun OfflineAstronomyPanel(
    location: WeatherLocation?,
    mode: AstronomyPanelMode,
    initialZone: ZoneId?,
    nowProvider: () -> Instant,
    useWeatherCalendar: Boolean,
) {
    // Preserve the exact existing Round3 combined Weather presentation; standalone modes keep their accepted direct layout.
    if (mode == AstronomyPanelMode.BOTH) {
        OfflineAstronomyPanel(location, nowProvider)
        return
    }
    val showsSun = mode != AstronomyPanelMode.MOON
    val showsMoon = mode != AstronomyPanelMode.SUN
    val now by produceState(nowProvider(), nowProvider) {
        while (true) { value = nowProvider(); delay(60_000L) }
    }
    val lat = location?.latitude
    val lon = location?.longitude
    val zones = remember(mode, initialZone?.id) {
        val standard = listOf("UTC" to (if (mode == AstronomyPanelMode.MOON) "Время UTC" else "Солнечная дата (время UTC)"), "Europe/Kaliningrad" to "Калининград", "Europe/Moscow" to "Москва",
            "Europe/Samara" to "Самара", "Asia/Yekaterinburg" to "Екатеринбург", "Asia/Omsk" to "Омск",
            "Asia/Krasnoyarsk" to "Красноярск", "Asia/Irkutsk" to "Иркутск", "Asia/Yakutsk" to "Якутск",
            "Asia/Vladivostok" to "Владивосток", "Asia/Magadan" to "Магадан",
            "Asia/Kamchatka" to "Камчатка", "Asia/Anadyr" to "Анадырь", "UTC" to "UTC")
        val initialId = initialZone?.id
        if (initialId == null || standard.any { it.first == initialId }) standard
        else standard + (initialId to when (initialId) {
            "Europe/Astrakhan" -> "Астрахань"
            "Europe/Kirov" -> "Киров"
            "Europe/Saratov" -> "Саратов"
            "Europe/Ulyanovsk" -> "Ульяновск"
            "Europe/Volgograd" -> "Волгоград"
            "Asia/Barnaul" -> "Барнаул"
            "Asia/Chita" -> "Чита"
            "Asia/Novokuznetsk" -> "Новокузнецк"
            "Asia/Novosibirsk" -> "Новосибирск"
            "Asia/Sakhalin" -> "Сахалин"
            "Asia/Srednekolymsk" -> "Среднеколымск"
            "Asia/Tomsk" -> "Томск"
            else -> initialId
        })
    }
    var selected by rememberSaveable(location?.id, mode.name, initialZone?.id) {
        mutableIntStateOf(zones.indexOfFirst { it.first == initialZone?.id }.coerceAtLeast(0))
    }
    var shift by rememberSaveable(location?.id, mode.name, initialZone?.id) { mutableIntStateOf(0) }
    var choosing by remember(mode, initialZone?.id) { mutableStateOf(false) }
    // Standalone Moon's first selector means civil UTC, even when a caller supplies a saved longitude.
    // Only the standalone Sun mode may use local mean solar dates.
    val solarDateMode = selected == 0 && showsSun
    val zone = remember(selected, zones) { ZoneId.of(zones[selected].first) }
    val civilDate = now.atZone(zone).toLocalDate().plusDays(shift.toLong())
    val date = if (showsSun) lon?.let { if (solarDateMode) localMeanSolarDate(now, it)?.plusDays(shift.toLong())
        else solarDateForCivilDay(civilDate, it, zone) } else null
    val twilight = remember(date, lat, lon) {
        if (date != null && lat != null && lon != null) estimateCivilTwilight(date, lat, lon) else null
    }
    val estimate = remember(date, lat, lon) { if (date != null && lat != null && lon != null) estimateSolarDay(date, lat, lon) else null }
    val moonInstant = remember(civilDate, zone, shift, now, solarDateMode) {
        when {
            shift == 0 -> now
            solarDateMode -> now.plusSeconds(shift * 86400L)
            else -> civilDate.atTime(12, 0).atZone(zone).toInstant()
        }
    }
    val phase = remember(moonInstant) { estimateMoonPhase(moonInstant) }
    val moonLit = remember(moonInstant) { estimateMoonIlluminatedFraction(moonInstant) }
    val fmt = remember(zone) { DateTimeFormatter.ofPattern("dd.MM HH:mm XXX", Locale.ROOT).withZone(zone) }
    if (mode == AstronomyPanelMode.MOON && useWeatherCalendar) {
        WeatherMoonCalendarPanel(now, zone, civilDate, phase, moonLit, zones, selected,
            onZone = { selected = it },
            onDate = { target ->
                shift = java.time.temporal.ChronoUnit.DAYS.between(now.atZone(zone).toLocalDate(), target).toInt()
            })
        return
    }
    OutlinedCard(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(when (mode) {
                AstronomyPanelMode.BOTH -> "Солнце и Луна · офлайн"
                AstronomyPanelMode.SUN -> "Солнце · офлайн"
                AstronomyPanelMode.MOON -> "Луна · офлайн"
            }, style = MaterialTheme.typography.titleSmall)
            androidx.compose.foundation.layout.Box {
                TextButton(onClick = { choosing = true }) { Text("Часовой пояс · " + zones[selected].second) }
                DropdownMenu(expanded = choosing, onDismissRequest = { choosing = false }) {
                    zones.forEachIndexed { index, item ->
                        DropdownMenuItem(text = { Text(item.second) }, onClick = {
                            selected = index
                            choosing = false
                        })
                    }
                }
            }
            if (mode == AstronomyPanelMode.BOTH) {
                // Preserve the existing Weather panel exactly.
                Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(enabled = shift > -365, onClick = { shift-- }) { Text("−1 день") }
                    TextButton(onClick = { shift = 0 }) { Text("Сегодня") }
                    TextButton(enabled = shift < 365, onClick = { shift++ }) { Text("+1 день") }
                }
            } else {
                // Standalone Swiss panels: equal targets; no horizontal scrolling at large text.
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val font = LocalDensity.current.fontScale
                    val stacked = !font.isFinite() || font >= 1.3f || maxWidth.value < 300f
                    val action: @Composable (String, Boolean, () -> Unit, Modifier) -> Unit = { label, enabled, click, modifier ->
                        OutlinedButton(onClick = click, enabled = enabled,
                            modifier = modifier.heightIn(min = 48.dp), shape = RectangleShape,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)) {
                            Text(label)
                        }
                    }
                    if (stacked) {
                        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            action("−1 день", shift > -365, { shift-- }, Modifier.fillMaxWidth())
                            action("Сегодня", true, { shift = 0 }, Modifier.fillMaxWidth())
                            action("+1 день", shift < 365, { shift++ }, Modifier.fillMaxWidth())
                        }
                    } else {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            action("−1 день", shift > -365, { shift-- }, Modifier.weight(1f))
                            action("Сегодня", true, { shift = 0 }, Modifier.weight(1f))
                            action("+1 день", shift < 365, { shift++ }, Modifier.weight(1f))
                        }
                    }
                }
            }
            Text(if (solarDateMode && date != null) "Солнечная дата · $date" else "Дата · $civilDate",
                style = MaterialTheme.typography.labelMedium)
            if (showsSun) {
                when (estimate?.kind) {
                    null -> Text("Для восхода и заката нужны координаты сохранённого места (широта до 89°).", style = MaterialTheme.typography.bodySmall)
                    DaylightKind.CONTINUOUS_DAY -> Text("Расчёт: непрерывный день")
                    DaylightKind.CONTINUOUS_NIGHT -> Text("Расчёт: непрерывная ночь")
                    DaylightKind.NEAR_POLAR_TRANSITION -> Text("Около полярного перехода: время восхода и заката не определяем.")
                    DaylightKind.NORMAL -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DalveterAssetIcon(R.drawable.dv_weather_condition_sunrise, modifier = Modifier.size(20.dp))
                            Text("Восход: ${estimate?.sunrise?.let { fmt.format(it) } ?: "—"}")
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DalveterAssetIcon(R.drawable.dv_weather_condition_sunset, modifier = Modifier.size(20.dp))
                            Text("Закат: ${estimate?.sunset?.let { fmt.format(it) } ?: "—"}")
                        }
                        val sunsetInstant = estimate?.sunset
                        if (sunsetInstant != null) {
                            val minutesLeft = Duration.between(now, sunsetInstant).toMinutes()
                            Text(
                                if (minutesLeft > 0) "До заката · ${formatRemainder(minutesLeft)}"
                                else "Закат был · ${formatRemainder(-minutesLeft)} назад",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        SolarCycleScale(
                            dayStart = estimate?.sunrise,
                            dayEnd = estimate?.sunset,
                            civilStart = twilight?.sunrise,
                            civilEnd = twilight?.sunset,
                            now = now,
                        )
                    }
                }
                estimate?.daylightMinutes()?.let { minutes ->
                    Text("Световой день · ${minutes / 60} ч ${minutes % 60} мин")
                }
                when (twilight?.kind) {
                    DaylightKind.NORMAL -> {
                        Text("Гражданский рассвет · " + fmt.format(twilight.sunrise))
                        Text("Конец сумерек · " + fmt.format(twilight.sunset))
                    }
                    DaylightKind.CONTINUOUS_DAY -> Text("Солнце весь день выше −6°. Темнее гражданских сумерек не становится.")
                    DaylightKind.CONTINUOUS_NIGHT -> Text("Солнце не поднимается до −6°. Гражданского рассвета нет.")
                    DaylightKind.NEAR_POLAR_TRANSITION -> Text("На границе полярных сумерек точное время не определено.")
                    null -> Unit
                }
            }
            if (showsMoon) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val icon = when (phase) {
                        ApproxMoonPhase.NEW -> R.drawable.dv_weather_moon_new
                        ApproxMoonPhase.WAXING_CRESCENT -> R.drawable.dv_weather_moon_waxing_crescent
                        ApproxMoonPhase.FIRST_QUARTER -> R.drawable.dv_weather_moon_first_quarter
                        ApproxMoonPhase.WAXING_GIBBOUS -> R.drawable.dv_weather_moon_waxing_gibbous
                        ApproxMoonPhase.FULL -> R.drawable.dv_weather_moon_full
                        ApproxMoonPhase.WANING_GIBBOUS -> R.drawable.dv_weather_moon_waning_gibbous
                        ApproxMoonPhase.LAST_QUARTER -> R.drawable.dv_weather_moon_last_quarter
                        ApproxMoonPhase.WANING_CRESCENT -> R.drawable.dv_weather_moon_waning_crescent
                        null -> null
                    }
                    icon?.let { DalveterAssetIcon(it, modifier = Modifier.size(24.dp)) }
                    Text("Фаза Луны: ${phase?.label ?: "не рассчитана"}", style = MaterialTheme.typography.bodyMedium)
                }
                moonLit?.let { lit ->
                    Text("Освещённость диска · около ${(lit * 100.0).toInt()} %", style = MaterialTheme.typography.bodySmall)
                }
            }
            var showCalculationNote by rememberSaveable { mutableStateOf(false) }
            androidx.compose.material3.TextButton(
                onClick = { showCalculationNote = !showCalculationNote },
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp, vertical = 2.dp)
            ) {
                Text(
                    if (showCalculationNote) "Скрыть примечание о точности"
                    else if (mode == AstronomyPanelMode.MOON) "О точности расчёта"
                    else "О точности расчёта (NOAA)",
                    style = MaterialTheme.typography.labelMedium
                )
            }
            if (showCalculationNote) {
                val note = when (mode) {
                    AstronomyPanelMode.BOTH -> "Приближённый расчёт (уравнение времени NOAA низкого порядка и среднее синодическое обращение Луны), не эфемерида и не прогноз погоды. Выберите пояс места вручную. Z означает UTC. Рельеф, преломление и облачность не учтены. Не используйте для решений о безопасности, времени возвращения или разрешённых сроках охоты."
                    AstronomyPanelMode.SUN -> "Приближённый расчёт (уравнение времени NOAA низкого порядка), не эфемерида и не прогноз погоды. Выберите пояс места вручную. Z означает UTC. Рельеф, преломление и облачность не учтены. Не используйте для решений о безопасности и времени возвращения."
                    AstronomyPanelMode.MOON -> "Приближённый расчёт по среднему синодическому обращению Луны, не эфемерида. Не используйте для решений о безопасности."
                }
                Text(note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
