package ru.dikora.app.data.weather

/** Distinct GFS envelope decoder boundary; not connected to production transport. */
internal object GfsGatewayDecoder {
    fun decode(regionId: String, body: String, now: Long, check: () -> Unit = {}): WeatherForecast =
        throw IllegalArgumentException("GFS schema is not implemented")
}
