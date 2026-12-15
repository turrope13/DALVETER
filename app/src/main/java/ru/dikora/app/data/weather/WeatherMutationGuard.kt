package ru.dikora.app.data.weather

/** Compare the exact record displayed by the caller inside the write transaction. */
internal fun <T> requireWeatherRecord(rows: List<T>, id: String, expected: T?, key: (T) -> String): T {
    require(id.isNotBlank()) { "ID погодной записи отсутствует." }
    val current = rows.singleOrNull { key(it) == id }
        ?: error("Запись WEATHER отсутствует или её ID неоднозначен.")
    require(expected == null || current == expected) { "Запись WEATHER изменилась. Обнови данные перед повтором." }
    return current
}

/** A forecast is tied to a uniquely resolved location, never just a matching cache key. */
internal fun confirmedWeatherForecasts(data: WeatherLoadResult.Success, now: Long): List<WeatherForecast> {
    return inspectWeatherCache(data, now).forecasts
}

internal data class CacheInspection(val forecasts: List<WeatherForecast>, val ambiguous: Int,
    val missingOwner: Int, val invalidPayload: Int) {
    val excluded: Int get() = ambiguous + missingOwner + invalidPayload

    fun review(now: Long): WeatherCacheReview {
        val current = forecasts.count { it.status(now) == WeatherDataStatus.CURRENT }
        return WeatherCacheReview(current, forecasts.size - current, excluded)
    }
}

/** Count each raw row exactly once. Never choose a winner when the owner or the cache key repeats. */
internal fun inspectWeatherCache(data: WeatherLoadResult.Success, now: Long): CacheInspection {
    val owners = data.locations.groupingBy { it.id }.eachCount()
    val named = data.locations.filter { it.id.isNotBlank() && it.name.isNotBlank() }.associateBy { it.id }
    val keys = data.forecasts.groupingBy { it.locationId }.eachCount()
    var ambiguous = 0
    var missing = 0
    var invalid = 0
    val usable = mutableListOf<WeatherForecast>()
    for (row in data.forecasts) {
        val key = row.locationId
        when {
            keys[key] != 1 || (owners[key] ?: 0) > 1 -> ambiguous++
            key !in named -> missing++
            !row.belongsTo(named.getValue(key)) || !forecastCacheUsable(row, now) -> invalid++
            else -> usable += row
        }
    }
    return CacheInspection(usable, ambiguous, missing, invalid)
}

internal data class WeatherCacheReview(val current: Int, val stale: Int, val excluded: Int)
internal fun reviewWeatherCache(data: WeatherLoadResult.Success, now: Long): WeatherCacheReview =
    inspectWeatherCache(data, now).review(now)
