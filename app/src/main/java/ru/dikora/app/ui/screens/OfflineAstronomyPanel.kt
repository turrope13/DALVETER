package ru.dikora.app.ui.screens

import java.time.Duration
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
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

internal enum class AstronomyPanelMode { BOTH, SUN, MOON }

@Composable
internal fun OfflineAstronomyPanel(location: WeatherLocation?, nowProvider: () -> Instant = Instant::now) {
    OfflineAstronomyPanel(location, AstronomyPanelMode.BOTH, nowProvider)
}

@Composable
internal fun OfflineAstronomyPanel(
    location: WeatherLocation?,
    mode: AstronomyPanelMode,
    nowProvider: () -> Instant = Instant::now,
) {
    val showsSun = mode != AstronomyPanelMode.MOON
    val showsMoon = mode != AstronomyPanelMode.SUN
    val now by produceState(nowProvider(), nowProvider) {
        while (true) { value = nowProvider(); delay(60_000L) }
    }
    val lat = location?.latitude
    val lon = location?.longitude
    val zones = remember(mode) {
        listOf("UTC" to (if (mode == AstronomyPanelMode.MOON) "Время UTC" else "Солнечная дата (время UTC)"), "Europe/Kaliningrad" to "Калининград", "Europe/Moscow" to "Москва",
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
