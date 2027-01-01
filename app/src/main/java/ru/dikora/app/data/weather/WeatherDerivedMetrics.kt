package ru.dikora.app.data.weather

import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Local wind chill estimate, never an upstream field or a sensor observation.
 * Environment and Climate Change Canada Celsius formula (wind at 10 m):
 * https://climate.weather.gc.ca/glossary_e.html
 * NWS applicability: T <= 10 C and wind > 3 mph (~4.8 km/h):
 * https://www.weather.gov/safety/cold-faqs
 */
internal fun calculateColdWindChillC(temperatureC: Double?, windMps: Double?): Int? {
    val t = temperatureC ?: return null
    val speed = windMps ?: return null
    if (!t.isFinite() || !speed.isFinite() || t !in -90.0..10.0 || speed <= 3.0 * 0.44704 || speed > 100.0) return null
    val v = (speed * 3.6).pow(0.16)
    val raw = 13.12 + 0.6215*t - 11.37*v + 0.3965*t*v
    // At the applicability edge never report a warming wind chill.
    return raw.takeIf { it.isFinite() && it <= t }?.roundToInt()
}

/** Only an admitted, unchanged GFS model sample can use the derived fallback. */
internal fun gfsCalculatedWindChillC(forecast: WeatherForecast?, point: WeatherForecastPoint?): Int? {
    if (forecast == null || point == null || point.feelsLikeC != null ||
        !forecast.gfsProvenanceValid() || point !in forecast.hourly) return null
    return calculateColdWindChillC(point.temperatureC, point.windSpeedMps)
}
