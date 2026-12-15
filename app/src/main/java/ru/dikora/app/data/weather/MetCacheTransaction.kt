package ru.dikora.app.data.weather

/** Pure compare-and-set transform; called within WeatherStorage.update, not a network client. */
internal object MetCacheTransaction {
    fun cached(location: WeatherLocation, forecast: WeatherForecast): MetResponsePolicy.Cached? {
        val meta = forecast.metCache ?: return null
        val key = MetForecastAdapter.coordinateKey(location) ?: return null
        val expiry = forecast.validUntil ?: return null
        if (forecast.locationId != location.id || forecast.sourceName != MetForecastAdapter.SOURCE ||
            meta.latitudeKey != key.latitude || meta.longitudeKey != key.longitude ||
            forecast.fetchedAt <= 0L || expiry <= forecast.fetchedAt || !forecastPayloadUsable(forecast)) return null
        if (meta.lastModified != null && MetForecastAdapter.parseHttpDate(meta.lastModified)
                ?.let { it in 1..forecast.fetchedAt } != true) return null
        return MetResponsePolicy.Cached(forecast, MetForecastAdapter.CacheHeaders(key, expiry, meta.lastModified))
    }

    fun apply(snapshot: WeatherSnapshot, requested: WeatherLocation, expected: WeatherForecast?,
        request: MetForecastAdapter.RequestPlan.Request, now: Long, status: Int, expires: String?,
        lastModified: String?, retryAfter: String?, document: Map<String, Any?>?,
        termsAccepted: Boolean, consentStillGranted: Boolean): WeatherSnapshot {
        val location = snapshot.locations.singleOrNull { it.id == requested.id } ?: error("Место удалено или неоднозначно.")
        require(location.mapPlaceId == requested.mapPlaceId && location.latitude == requested.latitude &&
            location.longitude == requested.longitude) { "Координаты изменились после запроса." }
        val matches = snapshot.forecasts.filter { it.locationId == location.id }
        require(matches.size <= 1 && matches.singleOrNull() == expected) { "Кэш изменился после запроса." }
        val previous = matches.singleOrNull()
        require(previous?.belongsTo(location) != true || !forecastMayServeWithoutRequest(previous, now)) { "Действующий кэш не требует запроса." }
        val outcome = MetResponsePolicy.handle(location, request, now, status, expires, lastModified,
            retryAfter, document, previous?.let { cached(location, it) }, termsAccepted, consentStillGranted)
        val result = when (outcome) {
            is MetResponsePolicy.Outcome.Updated -> outcome.cache
            is MetResponsePolicy.Outcome.Unavailable -> error(outcome.reason)
        }
        val updated = result.forecast.copy(metCache = MetCacheMetadata(result.headers.key.latitude,
            result.headers.key.longitude, result.headers.lastModified))
        require(cached(location, updated) != null && forecastMayServeWithoutRequest(updated, now)) { "Неверная запись MET." }
        if (status == 304) {
            // Only expiry is changed; original receipt timestamp, data and validator must survive intact.
            require(previous != null && updated.copy(validUntil = previous.validUntil) == previous &&
                updated.validUntil!! > previous.validUntil!!) { "Небезопасное продление срока MET." }
        } else {
            forecastReplacementProblem(previous?.takeIf { it.belongsTo(location) }, updated, now)?.let { error(it) }
        }
        return snapshot.copy(forecasts = (snapshot.forecasts.filterNot { it.locationId == location.id } + updated)
            .sortedByDescending(WeatherForecast::fetchedAt))
    }
}
