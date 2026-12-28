package ru.dikora.app.data.weather

import android.net.Uri
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import ru.dikora.app.data.backup.withRestoreDocumentWrite
import java.util.concurrent.CancellationException
import java.io.File
import java.util.Locale
import java.util.UUID

// Deliberately retain only four decimals: MET Norway forbids higher precision, if it is chosen later.
internal fun weatherGpsCoordinate(value: Double): Double = kotlin.math.round(value * 10_000.0) / 10_000.0

internal sealed interface WeatherGpsPlaceWrite {
    val result: WeatherWriteResult

    data class Saved(
        override val result: WeatherWriteResult.Updated,
        val promotedLocationId: String?,
    ) : WeatherGpsPlaceWrite

    data class Rejected(override val result: WeatherWriteResult.Failure) : WeatherGpsPlaceWrite
}

class WeatherRepository(
    private val storage: WeatherStorage,
    private val photoStore: WeatherPhotoStore,
    val forecastProvider: WeatherForecastProvider = NotConfiguredWeatherProvider(),
    private val forecastClock: () -> Long = System::currentTimeMillis
) {
    fun load(): WeatherLoadResult = storage.load()

    /** Shared wall-clock source for cache admission and on-screen display. */
    internal fun forecastTimeNow(): Long = forecastClock()

    fun saveMapPlace(name: String, placeId: String, latitude: Double?, longitude: Double?): WeatherWriteResult {
        require(name.isNotBlank() && placeId.isNotBlank()) { "Место MAP имеет неверные данные." }
        require((latitude == null) == (longitude == null)) { "У места MAP отсутствует пара координат." }
        return storage.update { snapshot ->
            val candidates = snapshot.locations.filter { it.mapPlaceId == placeId }
            require(candidates.size <= 1) { "Связь погодного места с MAP неоднозначна." }
            val existing = candidates.singleOrNull()
            val row = (existing ?: WeatherLocation(name = name.trim(), mapPlaceId = placeId)).copy(
                name = name.trim(), latitude = latitude, longitude = longitude,
                lastUsedAt = nextLocationRecency(snapshot)
            )
            val forecasts = if (existing != null && !sameForecastLocation(existing, row)) {
                snapshot.forecasts.filterNot { it.locationId == existing.id }
            } else {
                snapshot.forecasts
            }
            snapshot.copy(locations = (listOf(row) + snapshot.locations.filterNot { it.id == row.id }).sortedByDescending(WeatherLocation::lastUsedAt), forecasts = forecasts)
        }
    }

    fun saveNamedPlace(name: String): WeatherWriteResult {
        val clean = name.trim()
        require(clean.isNotBlank()) { "Укажи населённый пункт или название места." }
        return storage.update { snapshot ->
            val candidates = snapshot.locations.filter { it.mapPlaceId == null && it.latitude == null && it.longitude == null && it.name.equals(clean, ignoreCase = true) }
            require(candidates.size <= 1) { "Название погодного места неоднозначно." }
            val existing = candidates.singleOrNull()
            val row = (existing ?: WeatherLocation(name = clean)).copy(
                name = clean,
                lastUsedAt = nextLocationRecency(snapshot)
            )
            snapshot.copy(locations = (listOf(row) + snapshot.locations.filterNot { it.id == row.id }).sortedByDescending(WeatherLocation::lastUsedAt))
        }
    }

    fun saveGpsPlace(latitude: Double, longitude: Double): WeatherWriteResult =
        writeGpsPlace(latitude, longitude, requestedAt = null) { true }.result

    /** Retain a fresh one-shot fix without changing startup priority if a newer choice won. */
    internal fun saveGpsFix(
        latitude: Double,
        longitude: Double,
        requestedAt: Long,
        expectedHead: Pair<String, Long>?,
        isCurrentSelection: () -> Boolean,
    ): WeatherGpsPlaceWrite = writeGpsPlace(latitude, longitude, requestedAt) { head ->
        isCurrentSelection() && head?.let { it.id to it.lastUsedAt } == expectedHead
    }

    private fun writeGpsPlace(
        latitude: Double,
        longitude: Double,
        requestedAt: Long?,
        canPromote: (WeatherLocation?) -> Boolean,
    ): WeatherGpsPlaceWrite {
        require(latitude.isFinite() && longitude.isFinite() && latitude in -90.0..90.0 && longitude in -180.0..180.0) { "Координаты устройства указаны неверно." }
        val lat = weatherGpsCoordinate(latitude)
        val lon = weatherGpsCoordinate(longitude)
        var promoted: WeatherLocation? = null
        val write = storage.update { snapshot ->
            promoted = null
            val candidates = snapshot.locations.filter { it.mapPlaceId == null && it.latitude == lat && it.longitude == lon }
            require(candidates.size <= 1) { "GPS-место WEATHER неоднозначно." }
            val existing = candidates.singleOrNull()
            val head = snapshot.locations.firstOrNull()
            if (!canPromote(head)) {
                if (existing != null) return@update snapshot
                // With no head, inserting a stale fix would make it the default on reopening.
                val previous = requireNotNull(head) { "Выбор места изменился. Устаревший GPS-результат не сохранён." }
                val unpromotedAt = checkNotNull(requestedAt).coerceIn(1L, previous.lastUsedAt.coerceAtLeast(2L) - 1L)
                val row = WeatherLocation(name = "Текущая точка", latitude = lat, longitude = lon, lastUsedAt = unpromotedAt)
                return@update snapshot.copy(locations = snapshot.locations + row)
            }
            val row = (existing ?: WeatherLocation(name = "Текущая точка", latitude = lat, longitude = lon)).copy(
                lastUsedAt = nextLocationRecency(snapshot)
            )
            promoted = row
            snapshot.copy(locations = (listOf(row) + snapshot.locations.filterNot { it.id == row.id }).sortedByDescending(WeatherLocation::lastUsedAt))
        }
        return when (write) {
            is WeatherWriteResult.Updated -> WeatherGpsPlaceWrite.Saved(write, promoted?.takeIf { target ->
                write.snapshot.locations.firstOrNull() == target &&
                    write.snapshot.locations.singleOrNull { it.id == target.id } == target
            }?.id)
            is WeatherWriteResult.Failure -> WeatherGpsPlaceWrite.Rejected(write)
        }
    }

    /** Selecting an existing WEATHER record changes only its local recency, never its MAP link or forecast. */
    fun selectSavedLocation(expected: WeatherLocation): WeatherWriteResult =
        selectSavedLocation(expected, allowGpsRecencyAdvance = false)

    internal fun selectSavedLocation(
        expected: WeatherLocation,
        allowGpsRecencyAdvance: Boolean,
    ): WeatherWriteResult = storage.update { snapshot ->
        val target = requireWeatherRecord(
            snapshot.locations, expected.id, expected.takeUnless { allowGpsRecencyAdvance }, WeatherLocation::id
        )
        if (target != expected) {
            // The same GPS fix may have committed just before this deliberate tap.
            require(allowGpsRecencyAdvance && target.lastUsedAt > expected.lastUsedAt &&
                target.copy(lastUsedAt = expected.lastUsedAt) == expected
            ) { "Запись WEATHER изменилась. Обнови данные перед повтором." }
        }
        val timestamp = nextLocationRecency(snapshot)
        snapshot.copy(locations = snapshot.locations.map {
            if (it.id == target.id) target.copy(lastUsedAt = timestamp) else it
        }.sortedByDescending(WeatherLocation::lastUsedAt))
    }

    fun setLocationFavorite(id: String, favorite: Boolean, expected: WeatherLocation? = null): WeatherWriteResult = storage.update { snapshot ->
        requireWeatherRecord(snapshot.locations, id, expected, WeatherLocation::id)
        snapshot.copy(locations = snapshot.locations.map { if (it.id == id) it.copy(isFavorite = favorite) else it })
    }

    fun forgetLocation(id: String, expected: WeatherLocation? = null): WeatherWriteResult = storage.update { snapshot ->
        val target = requireWeatherRecord(snapshot.locations, id, expected, WeatherLocation::id)
        require(snapshot.observations.none { row -> row.mapPlaceId != null && row.mapPlaceId == target.mapPlaceId }) {
            "Это место сохранено в погодных наблюдениях. Удаление ссылки отклонено, чтобы сохранить историю."
        }
        snapshot.copy(locations = snapshot.locations.filterNot { it.id == id }, forecasts = snapshot.forecasts.filterNot { it.locationId == id })
    }

    fun saveObservation(draft: WeatherObservation, expectedUpdatedAt: Long? = null): WeatherWriteResult = photoMutation({ WeatherWriteResult.Failure("Запись временно заблокирована операцией восстановления.") }) {
        var oldPhoto: String? = null
        val result = storage.update { snapshot ->
            val now = System.currentTimeMillis()
            val previousMatches = snapshot.observations.filter { it.id == draft.id }
            require(previousMatches.size <= 1) { "ID погодной записи неоднозначен." }
            val previous = previousMatches.singleOrNull()
            require(expectedUpdatedAt == null || previous?.updatedAt == expectedUpdatedAt) {
                "Наблюдение изменилось или удалено. Открой актуальную запись."
            }
            require(previous?.updatedAt != Long.MAX_VALUE) { "Версия наблюдения исчерпана." }
            val candidate = normalizeWeatherObservationZeros(draft.copy(
                id = previous?.id ?: draft.id.takeIf(String::isNotBlank) ?: UUID.randomUUID().toString(),
                locationName = draft.locationName.trim(),
                comment = draft.comment.trim(),
                createdAt = previous?.createdAt ?: now,
                updatedAt = previous?.updatedAt ?: now,
                isFavorite = previous?.isFavorite ?: draft.isFavorite
            ))
            // Validate only newly attached photos under the same lock as discard and metadata writes.
            // Existing missing attachments remain editable and can be removed explicitly.
            candidate.photoFileName?.takeIf { it != previous?.photoFileName }?.let { name ->
                val target = photoStore.file(name)
                require(target.isFile && target.canRead() && target.length() > 0L) { "Файл фотографии недоступен. Выбери фотографию заново." }
            }
            val missingLocation = candidate.mapPlaceId != null && snapshot.locations.none { it.mapPlaceId == candidate.mapPlaceId }
            // Compare the persisted form before deciding whether another editor's revision is invalidated.
            if (previous != null && candidate == normalizeWeatherObservationZeros(previous) && !missingLocation) return@update snapshot
            oldPhoto = previous?.photoFileName
            val saved = candidate.copy(updatedAt = maxOf(now, (previous?.updatedAt ?: now - 1L) + 1L))
            val updated = if (previous == null) listOf(saved) + snapshot.observations else snapshot.observations.map { if (it.id == saved.id) saved else it }
            val locations = if (missingLocation) {
                listOf(WeatherLocation(name = saved.locationName.ifBlank { "Место MAP" }, mapPlaceId = saved.mapPlaceId, lastUsedAt = now)) + snapshot.locations
            } else snapshot.locations
            snapshot.copy(locations = locations, observations = updated.sortedByDescending(WeatherObservation::observedAt))
        }
        if (result is WeatherWriteResult.Updated) {
            oldPhoto?.takeIf { old -> result.snapshot.observations.none { it.photoFileName == old } }
                ?.let(::discardPhoto)
        }
        result
    }

    fun deleteObservation(id: String, expected: WeatherObservation? = null): WeatherWriteResult = photoMutation({ WeatherWriteResult.Failure("Запись временно заблокирована операцией восстановления.") }) {
        var removedPhoto: String? = null
        val result = storage.update { snapshot ->
            removedPhoto = requireWeatherRecord(snapshot.observations, id, expected, WeatherObservation::id).photoFileName
            snapshot.copy(observations = snapshot.observations.filterNot { it.id == id })
        }
        if (result is WeatherWriteResult.Updated) {
            removedPhoto?.takeIf { old -> result.snapshot.observations.none { it.photoFileName == old } }
                ?.let(::discardPhoto)
        }
        result
    }

    fun setObservationFavorite(id: String, favorite: Boolean, expected: WeatherObservation? = null): WeatherWriteResult = storage.update { snapshot ->
        requireWeatherRecord(snapshot.observations, id, expected, WeatherObservation::id)
        snapshot.copy(observations = snapshot.observations.map { if (it.id == id && it.isFavorite != favorite) it.copy(isFavorite = favorite, updatedAt = nextWeatherVersion(it.updatedAt)) else it })
    }

    fun copyPhoto(uri: Uri): Result<String> = runCatching { photoStore.copyFrom(uri) }
    fun photoFile(name: String): File = photoStore.file(name)
    fun discardPhoto(name: String): Boolean = photoMutation({ false }) {
        val snapshot = storage.load() as? WeatherLoadResult.Success ?: return@photoMutation false
        if (snapshot.observations.any { it.photoFileName == name }) return@photoMutation false
        photoStore.delete(name)
    }

    // Keep actual selection order even after a wall-clock rollback or same-millisecond saves.
    private fun nextLocationRecency(snapshot: WeatherSnapshot): Long =
        nextWeatherVersion(snapshot.locations.maxOfOrNull(WeatherLocation::lastUsedAt))

    private fun nextWeatherVersion(previous: Long?): Long {
        require(previous != Long.MAX_VALUE) { "Версия погодной записи исчерпана." }
        return maxOf(System.currentTimeMillis(), (previous ?: 0L) + 1L)
    }

    // Admission precedes the photo lock and spans metadata, confirmation and cleanup.
    private fun <T> photoMutation(rejected: () -> T, block: () -> T): T =
        withRestoreDocumentWrite(rejected) { synchronized(PHOTO_MUTATION_LOCK) { block() } }

    private companion object {
        // All repository instances serialize metadata changes that can add/remove photo references.
        val PHOTO_MUTATION_LOCK = Any()
    }

    fun cachedForecast(locationId: String): WeatherForecast? =
        (storage.load() as? WeatherLoadResult.Success)?.let { confirmedWeatherForecasts(it, forecastClock()) }
            ?.singleOrNull { it.locationId == locationId }

    fun saveForecast(forecast: WeatherForecast): WeatherWriteResult = saveForecastForLocation(forecast, null)

    private fun saveForecastForLocation(forecast: WeatherForecast, requested: WeatherLocation?,
        before: WeatherLoadResult.Success? = null,
        authorized: () -> Boolean = { true }): WeatherWriteResult = storage.update { snapshot ->
        require(authorized()) { "Запрос больше не разрешён." }
        require(forecast.metCache == null) { "HTTP-метаданные сохраняются только через проверенную транзакцию MET." }
        val location = snapshot.locations.singleOrNull { it.id == forecast.locationId }
            ?: error("Нельзя сохранить прогноз для невыбранного места.")
        require(forecast.belongsTo(location)) { "Источник или место прогноза не подтверждены." }
        require(requested == null || sameForecastLocation(location, requested)) { "Место изменилось во время запроса прогноза." }
        val candidates = snapshot.forecasts.filter { it.locationId == forecast.locationId }
        require(candidates.size <= 1) { "Погодный кэш неоднозначен." }
        val previous = candidates.singleOrNull()
        if (before != null) {
            require(before.sameSelection(snapshot.locations, location.id)) { "Выбор места изменился во время запроса." }
            require(previous == before.forecasts.singleOrNull { it.locationId == location.id }) {
                "Прогноз уже изменился во время запроса."
            }
        }
        forecastReplacementProblem(previous, forecast, forecastClock())?.let { error(it) }
        val updated = snapshot.forecasts.filterNot { it.locationId == forecast.locationId } + forecast
        snapshot.copy(forecasts = updated.sortedByDescending(WeatherForecast::fetchedAt))
    }

    /** Candidate refresh using real storage; no production caller until provider activation gates pass. */
    internal fun refreshMetCandidate(session: MetRequestSession, clock: () -> Long,
        terms: () -> Boolean, consent: () -> Boolean, contact: String?,
        location: WeatherLocation, checkCancellation: () -> Unit = {},
        access: () -> MetForegroundAccess = { MetForegroundAccess() }): WeatherForecastResult =
        MetRefreshPipeline(session, storage::load, storage::updateGuarded)
            .refresh(location, clock, terms, consent, contact, checkCancellation, access)

    /** Offline integration seam. Not called by the disabled network provider. */
    internal fun commitMetResponse(requested: WeatherLocation, expected: WeatherForecast?,
        request: MetForecastAdapter.RequestPlan.Request, status: Int, expires: String?,
        lastModified: String?, retryAfter: String?, document: Map<String, Any?>?,
        termsAccepted: Boolean, consentStillGranted: Boolean): WeatherWriteResult = storage.update { snapshot ->
        MetCacheTransaction.apply(snapshot, requested, expected, request, System.currentTimeMillis(),
            status, expires, lastModified, retryAfter, document, termsAccepted, consentStillGranted)
    }

    private fun sameForecastLocation(left: WeatherLocation, right: WeatherLocation): Boolean =
        left.id == right.id && left.mapPlaceId == right.mapPlaceId &&
            left.latitude == right.latitude && left.longitude == right.longitude &&
            (left.latitude != null || left.name == right.name)

    private fun cachedForRequest(requested: WeatherLocation, before: WeatherLoadResult.Success): WeatherForecast? {
        val snapshot = storage.load() as? WeatherLoadResult.Success ?: return null
        val location = snapshot.locations.singleOrNull { it.id == requested.id } ?: return null
        if (!before.sameSelection(snapshot.locations, requested.id) || !sameForecastLocation(location, requested)) return null
        return snapshot.forecasts.singleOrNull { it.locationId == requested.id }
            ?.takeIf { it.belongsTo(location) && forecastCacheUsable(it, forecastClock()) }
    }

    /** Screen entry and place selection may read the store, but must never call a provider. */
    internal fun readStoredForecast(requested: WeatherLocation): WeatherForecastResult {
        val snapshot = storage.load() as? WeatherLoadResult.Success
            ?: return WeatherForecastResult.Failure("Не удалось прочитать сохранённый прогноз.")
        val current = snapshot.locations.singleOrNull { it.id == requested.id }
            ?: return WeatherForecastResult.Failure("Место прогноза отсутствует или неоднозначно.")
        if (!sameForecastLocation(current, requested)) return WeatherForecastResult.Failure("Место прогноза изменилось.")
        val matches = snapshot.forecasts.filter { it.locationId == current.id }
        if (matches.size > 1) return WeatherForecastResult.Failure("Неоднозначный погодный кэш. Проверь сохранённое место.")
        val cached = matches.singleOrNull()?.takeIf { it.belongsTo(current) && forecastCacheUsable(it, forecastClock()) }
        return when {
            cached != null -> WeatherForecastResult.Available(cached, fromCache = true)
            forecastProvider is NotConfiguredWeatherProvider -> WeatherForecastResult.NotConfigured
            else -> WeatherForecastResult.Unavailable("Сохранённого прогноза для этого места нет. Обнови прогноз вручную.")
        }
    }

    suspend fun fetchForecast(location: WeatherLocation, explicitRecheck: Boolean = false): WeatherForecastResult =
        fetchAuthorizedForecast(location, explicitRecheck) { true }

    internal suspend fun fetchAuthorizedForecast(
        location: WeatherLocation,
        explicitRecheck: Boolean,
        authorized: () -> Boolean,
    ): WeatherForecastResult {
        val context = currentCoroutineContext()
        context.ensureActive()
        val before = storage.load() as? WeatherLoadResult.Success
            ?: return WeatherForecastResult.Failure("Не удалось прочитать WEATHER перед запросом прогноза.")
        val current = before.locations.singleOrNull { it.id == location.id }
            ?: return WeatherForecastResult.Failure("Место запроса отсутствует или неоднозначно.")
        if (!sameForecastLocation(current, location)) return WeatherForecastResult.Failure("Место запроса изменилось.")
        if (current.id.isBlank() || current.name.isBlank()) return WeatherForecastResult.Failure("Не указан идентификатор или название места.")
        val matches = before.forecasts.filter { it.locationId == location.id }
        if (matches.size > 1) return WeatherForecastResult.Failure("Неоднозначный погодный кэш. Проверь сохранённое место.")
        val now = forecastClock()
        val cached = matches.singleOrNull()?.takeIf { it.belongsTo(current) }
        if (!explicitRecheck && cached != null && forecastMayServeWithoutRequest(cached, now)) {
            context.ensureActive()
            return WeatherForecastResult.Available(cached, fromCache = true)
        }

        fun fallback(result: WeatherForecastResult, reason: WeatherForecastFallback): WeatherForecastResult {
            context.ensureActive()
            // Re-read persisted data: the original place may have moved or been deleted during the request.
            val lastGood = cachedForRequest(location, before)
            context.ensureActive()
            return lastGood?.let { WeatherForecastResult.Available(it, fromCache = true, fallback = reason) } ?: result
        }

        return try {
            val denied = WeatherForecastResult.Unavailable("Запрос больше не разрешён.")
            if (!authorized()) return denied
            val result = forecastProvider.fetch(location)
            if (!authorized()) return denied
            context.ensureActive()
            when (result) {
                is WeatherForecastResult.Available -> {
                    if (result.forecast.locationId != location.id) {
                        fallback(WeatherForecastResult.Failure("Источник вернул прогноз для другого места."),
                            WeatherForecastFallback.ERROR)
                    } else {
                        var deniedAtCommit = false
                        val saved = saveForecastForLocation(result.forecast, location, before) {
                            authorized().also { if (!it) deniedAtCommit = true }
                        }
                        if (deniedAtCommit || !authorized()) return denied
                        when (saved) {
                            is WeatherWriteResult.Updated -> result
                            is WeatherWriteResult.Failure -> fallback(
                                WeatherForecastResult.Failure("Прогноз получен, но его локальное сохранение не подтверждено: ${saved.message}"),
                                WeatherForecastFallback.ERROR
                            )
                        }
                    }
                }
                WeatherForecastResult.NotConfigured -> fallback(result, WeatherForecastFallback.NOT_CONFIGURED)
                is WeatherForecastResult.Unavailable -> fallback(result, WeatherForecastFallback.UNAVAILABLE)
                is WeatherForecastResult.Failure -> fallback(result, WeatherForecastFallback.ERROR)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            fallback(WeatherForecastResult.Failure("Не удалось получить прогноз. Проверь подключение к сети."),
                WeatherForecastFallback.ERROR)
        }
    }

    fun observationsForPlace(placeId: String): List<WeatherObservation> =
        (storage.load() as? WeatherLoadResult.Success)?.observations.orEmpty().filter { it.mapPlaceId == placeId }

    fun observationsForOuting(outingId: String): List<WeatherObservation> =
        (storage.load() as? WeatherLoadResult.Success)?.observations.orEmpty().filter { it.outingId == outingId }

    fun observationsForPeriod(placeId: String?, from: Long, until: Long): List<WeatherObservation> =
        (storage.load() as? WeatherLoadResult.Success)?.observations.orEmpty().filter { row ->
            (placeId == null || row.mapPlaceId == placeId) && row.observedAt in from..until
        }

    fun locationForMapPlace(placeId: String): WeatherLocation? =
        (storage.load() as? WeatherLoadResult.Success)?.locations?.singleOrNull { it.mapPlaceId == placeId }

    fun findPlaceById(id: String): WeatherLocation? =
        (storage.load() as? WeatherLoadResult.Success)?.locations?.singleOrNull { it.id == id }
}
