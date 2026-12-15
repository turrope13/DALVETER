package ru.dikora.app.data.ai

import ru.dikora.app.data.weather.WeatherLoadResult
import ru.dikora.app.data.weather.confirmedWeatherForecasts
import ru.dikora.app.data.weather.nearbySample
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val forecastTime = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm XXX", Locale.ROOT)

internal fun aiForecastTime(ms: Long): String =
    forecastTime.format(Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()))

/** Project once per read. Never pass stale measurements to the general dialogue or search engine. */
internal fun forecastContext(data: WeatherLoadResult.Success, now: Long): List<AiLocalRecord> {
    val locations = data.locations.associateBy { it.id }
    return confirmedWeatherForecasts(data, now).map { forecast ->
        val location = locations.getValue(forecast.locationId)
        val sample = forecast.nearbySample(now)
        val metrics = buildList {
            sample?.point?.let { p ->
                p.temperatureC?.let { add("$it °C") }
                p.feelsLikeC?.let { add("ощущается как $it °C") }
                p.windSpeedMps?.let { add("ветер $it м/с") }
                p.windGustMps?.let { add("порывы $it м/с") }
                p.windDirectionDegrees?.let { add("направление ветра $it°") }
                p.precipitationMm?.let { add("осадки $it мм") }
                p.precipitationProbabilityPercent?.let { add("вероятность осадков $it%") }
                p.pressureHpa?.let { add("давление $it гПа") }
                p.humidityPercent?.let { add("влажность $it%") }
                p.cloudCoverPercent?.let { add("облачность $it%") }
                p.visibilityKm?.let { add("видимость $it км") }
                p.sunriseAt?.let { add("восход ${aiForecastTime(it)}") }
                p.sunsetAt?.let { add("закат ${aiForecastTime(it)}") }
            }
        }
        val body = if (sample == null) "Нет свежих значений" else {
            val label = if (sample.upcoming) "Почасовой прогноз" else "Расчёт"
            "$label на ${aiForecastTime(sample.point.time)} · ${metrics.joinToString(", ")}"
        }
        AiLocalRecord(AiModule.WEATHER, location.id, location.name, body, "forecast", forecast.fetchedAt,
            mapOf("kind" to "SAVED_PROVIDER_FORECAST", "locationId" to location.id,
                "mapPlaceId" to location.mapPlaceId.orEmpty(), "fetchedAt" to forecast.fetchedAt.toString(),
                "validUntil" to forecast.validUntil?.toString().orEmpty(), "source" to forecast.sourceName,
                "attribution" to forecast.attribution, "forecastStatus" to forecast.status(now).label,
                "sampleAt" to sample?.point?.time?.toString().orEmpty()))
    }
}
