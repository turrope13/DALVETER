package ru.dikora.app.data.weather

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.URI
import java.net.URL
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.util.Locale
import java.util.concurrent.CancellationException
import javax.net.ssl.HttpsURLConnection

/**
 * Versioned decoder for the DALVETER Weather Gateway (schemaVersion 2, with v1 donor compatibility).
 * Strictly validates envelope fields, coordinate binding, timestamps and MET payload bounds.
 */
internal object WeatherGatewayDecoder {
    private const val DAY_MS = 86_400_000L
    private val v1Fields = setOf("schemaVersion", "regionId", "fetchedAt", "validUntil", "forecast")
    private val v2RequiredFields = setOf(
        "schemaVersion", "regionId", "locationId", "locationLabel",
        "sourceName", "attribution", "receivedAt", "expiresAt", "freshness", "forecast",
    )

    data class DecodedGatewayForecast(
        val regionId: String,
        val locationLabel: String,
        val timezoneId: String?,
        val sourceTimeMs: Long?,
        val forecast: WeatherForecast,
    )

    fun centerFor(regionId: String): MetRegionCenters.Center? =
        regionId.takeIf { it in MetRegionCenters.regionIds() }?.let(MetRegionCenters::find)

    fun decode(
        regionId: String,
        body: String,
        now: Long,
        check: () -> Unit = {},
    ): DecodedGatewayForecast {
        check()
        require(now in 1..Long.MAX_VALUE - 10 * DAY_MS) { "Некорректное системное время" }
        val center = requireNotNull(centerFor(regionId)) { "Регион не поддерживается" }
        val root = try {
            MetJsonDocument.parse(body, check)
        } catch (invalid: IOException) {
            throw IllegalArgumentException("Некорректный ответ шлюза", invalid)
        }
        val version = root["schemaVersion"] as? Long ?: error("Неизвестная версия схемы")

        val fetched: Long
        val expiry: Long
        val sourceTime: Long?
        val tz: String?
        val label: String
        val historical: Boolean

        when (version) {
            1L -> {
                require(root.keys == v1Fields && root["regionId"] == regionId) { "Некорректный конверт v1" }
                fetched = root["fetchedAt"] as? Long ?: error("Некорректное время получения")
                expiry = root["validUntil"] as? Long ?: error("Некорректный срок действия")
                sourceTime = null
                tz = WeatherRegionTimezones.ianaIdFor(regionId)
                label = center.label
                historical = false
            }
            2L -> {
                require(root.keys.containsAll(v2RequiredFields)) { "Неполный конверт v2" }
                require(root["regionId"] == regionId) { "Несовпадение региона" }
                require(root["locationId"] == "met_region_$regionId") { "Несовпадение locationId" }
                historical = when (root["freshness"]) {
                    "CURRENT" -> false
                    "STALE" -> true
                    else -> error("Недопустимый статус свежести от шлюза")
                }
                fetched = root["receivedAt"] as? Long ?: error("Некорректное время получения")
                expiry = root["expiresAt"] as? Long ?: error("Некорректный срок действия")
                require(root["sourceName"] == MetForecastAdapter.SOURCE) { "Неизвестный источник" }
                require(root["locationLabel"] == center.label) { "Несовпадение названия города" }
                tz = WeatherRegionTimezones.ianaIdFor(regionId)
                require(root["timezone"] == tz) { "Несовпадение часового пояса" }
                require(root["attribution"] == MetForecastAdapter.CREDIT) { "Неподтверждённая атрибуция" }
                require(!root.containsKey("fetchedAt") || root["fetchedAt"] == fetched)
                require(!root.containsKey("validUntil") || root["validUntil"] == expiry)
                sourceTime = root["sourceTime"]?.let { it as? Long ?: error("Некорректное время источника") }
                require(sourceTime == null || sourceTime in 1..minOf(now, fetched + 5 * 60_000L))
                label = center.label
            }
            else -> error("Неподдерживаемая версия схемы: $version")
        }

        require(fetched in 1..now && expiry > fetched && expiry <= now + DAY_MS &&
            (if (historical) expiry <= now else expiry > now)) {
            "Временные метки не соответствуют заявленному статусу прогноза"
        }
        require(now - fetched <= DAY_MS) { "Ответ шлюза слишком старый" }

        @Suppress("UNCHECKED_CAST")
        val document = root["forecast"] as? Map<String, Any?> ?: error("Отсутствует тело прогноза")
        val location = center.location()
        val key = requireNotNull(MetForecastAdapter.coordinateKey(location))
        val decoded = MetForecastAdapter.decode(location, fetched, expiry, document).copy(
            metCache = MetCacheMetadata(key.latitude, key.longitude, null),
        )
        require(decoded.belongsTo(location) && (if (historical) {
            forecastCacheUsable(decoded, now) && decoded.status(now) == WeatherDataStatus.STALE
        } else forecastMayServeWithoutRequest(decoded, now))) {
            "Прогноз не прошёл проверку целостности"
        }
        require(decoded.hourly.all { it.time <= now + 10 * DAY_MS }) {
            "Временная точка прогноза за пределами горизонта"
        }
        check()
        return DecodedGatewayForecast(
            regionId = regionId,
            locationLabel = label,
            timezoneId = tz,
            sourceTimeMs = sourceTime,
            forecast = decoded,
        )
    }
}

internal sealed interface WeatherGatewayHttpResult {
    data class Ok(val body: String) : WeatherGatewayHttpResult
    data class RateLimited(val retryAfterHeader: String?) : WeatherGatewayHttpResult
    data class Unavailable(val statusCode: Int, val retryAfterHeader: String? = null) : WeatherGatewayHttpResult
}

/**
 * HTTPS-only transport to the owner's pinned weather gateway.
 * Rejects direct api.met.no, plain HTTP, redirects, unexpected Content-Encoding, and payloads > 2 MiB.
 */
internal class WeatherGatewayTransport private constructor(
    endpoint: String,
    expectedHost: String,
    private val open: (URL) -> HttpsURLConnection,
    private val maxBytes: Int,
    private val provider: Provider,
) {
    private enum class Provider(val path: String) {
        MET("/v1/weather"), GFS("/v3/weather/gfs")
    }

    constructor(
        endpoint: String,
        expectedHost: String,
        open: (URL) -> HttpsURLConnection = { it.openConnection() as HttpsURLConnection },
        maxBytes: Int = 2 * 1024 * 1024,
    ) : this(endpoint, expectedHost, open, maxBytes, Provider.MET)

    companion object {
        /** Explicit region-only GFS route on the pinned owner's HTTPS gateway. */
        fun forGfs(
            endpoint: String,
            expectedHost: String,
            open: (URL) -> HttpsURLConnection = { it.openConnection() as HttpsURLConnection },
            maxBytes: Int = 2 * 1024 * 1024,
        ): WeatherGatewayTransport = WeatherGatewayTransport(endpoint, expectedHost, open, maxBytes, Provider.GFS)
    }

    private val base = URI(endpoint)

    init {
        require(maxBytes in 1..2 * 1024 * 1024)
        val host = expectedHost.lowercase(Locale.ROOT).trimEnd('.')
        val upstream = host == "api.met.no" ||
            host == "dynamical.org" || host.endsWith(".dynamical.org") ||
            host == "source.coop" || host.endsWith(".source.coop") ||
            (host.startsWith("dynamical-noaa-gfs.") && host.endsWith(".amazonaws.com"))
        require(expectedHost.isNotBlank() && !upstream)
        require(
            base.scheme == "https" &&
                base.host == expectedHost &&
                base.port in setOf(-1, 443) &&
                base.rawPath == provider.path &&
                base.rawQuery == null &&
                base.rawFragment == null &&
                base.rawUserInfo == null
        ) { "Недопустимый адрес погодного шлюза" }
    }

    fun get(regionId: String, check: () -> Unit): WeatherGatewayHttpResult {
        check()
        require(WeatherGatewayDecoder.centerFor(regionId) != null) { "Регион вне allowlist" }
        val target = URI(base.scheme, null, base.host, base.port, base.path, "regionId=$regionId", null)
        return request(target, check)
    }

    /** Separate fixed endpoint on the same verified host. Only canonical coarse cells can reach it. */
    fun getGpsCell(cell: WeatherGpsCell, check: () -> Unit): WeatherGatewayHttpResult {
        check()
        require(provider == Provider.MET && cell.kind == WeatherGpsCellKind.MET) { "MET GPS требует ячейку своего источника" }
        val target = URI(base.scheme, null, base.host, base.port, "/v2/weather/gps",
            "lat=${cell.latitudeKey}&lon=${cell.longitudeKey}", null)
        return request(target, check)
    }

    private fun request(target: URI, check: () -> Unit): WeatherGatewayHttpResult {
        val deadline = System.nanoTime() + 15_000_000_000L
        fun permitted() {
            check()
            if (System.nanoTime() - deadline >= 0L) throw IOException("Превышено время ожидания ответа")
        }
        permitted()
        val conn = open(target.toURL())
        try {
            conn.instanceFollowRedirects = false
            conn.connectTimeout = 5_000
            conn.readTimeout = 8_000
            conn.useCaches = false
            conn.requestMethod = "GET"
            conn.doInput = true
            conn.doOutput = false
            conn.setRequestProperty("Accept", "application/json")
            conn.setRequestProperty("Accept-Encoding", "identity")
            permitted()

            val code = conn.responseCode
            if (code == 429 || code == 503) {
                return WeatherGatewayHttpResult.RateLimited(conn.getHeaderField("Retry-After"))
            }
            if (code != 200) {
                return WeatherGatewayHttpResult.Unavailable(code,
                    if (provider == Provider.GFS && code == 202) conn.getHeaderField("Retry-After") else null)
            }
            permitted()

            val type = conn.getHeaderField("Content-Type")?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT)
            if (type != "application/json") throw IOException("Неверный Content-Type ответа")
            val enc = conn.getHeaderField("Content-Encoding")?.trim()?.lowercase(Locale.ROOT) ?: "identity"
            if (enc != "identity") throw IOException("Неверное кодирование ответа")
            val expectedLen = conn.contentLengthLong
            if (expectedLen == 0L || expectedLen > maxBytes) throw IOException("Недопустимый размер ответа")

            val out = ByteArrayOutputStream(minOf(maxBytes, 8192))
            conn.inputStream.use { input ->
                val buffer = ByteArray(8192)
                while (true) {
                    permitted()
                    val toRead = minOf(buffer.size, maxBytes - out.size() + 1)
                    val n = input.read(buffer, 0, toRead)
                    if (n == -1) break
                    if (n !in 1..toRead || n > maxBytes - out.size()) throw IOException("Превышен лимит размера ответа")
                    out.write(buffer, 0, n)
                }
            }
            permitted()
            if (out.size() == 0 || (expectedLen >= 0 && expectedLen != out.size().toLong())) {
                throw IOException("Неполный ответ шлюза")
            }
            val text = Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(out.toByteArray()))
                .toString()
            return WeatherGatewayHttpResult.Ok(text)
        } finally {
            conn.disconnect()
        }
    }
}

/**
 * Coordinates gateway fetch with transactional WeatherStorage.updateGuarded.
 * Enforces:
 * - No network dispatch if cache is still CURRENT within TTL.
 * - Live consent + region selection check before HTTP, after HTTP, and inside the durable commit transaction.
 * - Revocation or region switch A->B->A prevents persistence and never corrupts last-good cache.
 */
internal class WeatherGatewayRepositoryBridge private constructor(
    private val storage: WeatherStorage,
    private val fetch: (regionId: String, check: () -> Unit) -> WeatherGatewayHttpResult,
    private val provider: Provider,
    private val clock: () -> Long,
) {
    private enum class Provider { MET, GFS, DYNAMICAL_POINT }

    constructor(
        storage: WeatherStorage,
        fetch: (regionId: String, check: () -> Unit) -> WeatherGatewayHttpResult,
        clock: () -> Long = System::currentTimeMillis,
    ) : this(storage, fetch, Provider.MET, clock)

    companion object {
        /** Explicit public-source point decoder, sharing the guarded regional cache transaction. */
        fun forDynamicalPoint(
            storage: WeatherStorage,
            fetch: (regionId: String, check: () -> Unit) -> WeatherGatewayHttpResult,
            clock: () -> Long,
        ): WeatherGatewayRepositoryBridge =
            WeatherGatewayRepositoryBridge(storage, fetch, Provider.DYNAMICAL_POINT, clock)

        /** Opt-in GFS decoder; existing MET callers remain strict and unchanged. */
        fun forGfs(
            storage: WeatherStorage,
            fetch: (regionId: String, check: () -> Unit) -> WeatherGatewayHttpResult,
            clock: () -> Long,
        ): WeatherGatewayRepositoryBridge =
            WeatherGatewayRepositoryBridge(storage, fetch, Provider.GFS, clock)
    }
    fun refreshRegion(
        regionId: String,
        isConsentGranted: () -> Boolean,
        isSelectionStillCurrent: () -> Boolean,
        checkCancellation: () -> Unit = {},
    ): WeatherUiState {
        val center = WeatherGatewayDecoder.centerFor(regionId)
            ?: return WeatherUiState.UnknownLocation("Для региона «$regionId» нет опорного города.")

        val location = center.location()
        val nowStart = clock()
        if (nowStart <= 0L) return WeatherUiState.ClockError("Проверьте дату и время на устройстве.")

        val initial = storage.load() as? WeatherLoadResult.Success
        val cached = initial?.forecasts?.singleOrNull { it.belongsTo(location) }

        if (cached != null && cached.fetchedAt > nowStart) {
            return WeatherUiState.ClockError("Время получения кэша находится в будущем. Проверьте часы устройства.")
        }
        if (cached != null && forecastMayServeWithoutRequest(cached, nowStart)) {
            val sample = cached.nearbySample(nowStart)
            return if (sample != null) {
                WeatherUiState.ValidCache(center, cached, sample)
            } else {
                WeatherUiState.PartialForecast(center, cached, "В прогнозе нет точки на ближайшие 2 часа.")
            }
        }

        if (!isConsentGranted()) {
            return if (cached != null && forecastCacheUsable(cached, nowStart)) {
                WeatherUiState.StaleOffline(center, cached, "Онлайн-загрузка отключена. Показаны последние сохранённые данные.")
            } else {
                WeatherUiState.NoConsent(center)
            }
        }

        fun permitted(): Boolean = isConsentGranted() && isSelectionStillCurrent()
        fun checkPermitted() {
            checkCancellation()
            if (!permitted()) throw IllegalStateException("Запрос отменён или согласие отозвано")
        }

        return try {
            checkPermitted()
            val response = fetch(regionId, ::checkPermitted)
            checkPermitted()
            when (response) {
                is WeatherGatewayHttpResult.RateLimited -> {
                    fallbackOrError(
                        center, cached, clock(),
                        WeatherUiState.RateLimited(center, response.retryAfterHeader),
                    )
                }
                is WeatherGatewayHttpResult.Unavailable -> {
                    fallbackOrError(
                        center, cached, clock(),
                        if (provider == Provider.GFS && response.statusCode == 202) WeatherUiState.Loading(center)
                        else WeatherUiState.ProviderUnavailable(center, "Погодный сервис временно недоступен (HTTP ${response.statusCode})."),
                    )
                }
                is WeatherGatewayHttpResult.Ok -> {
                    checkPermitted()
                    val nowAfter = clock()
                    val decoded = when (provider) {
                        Provider.MET -> WeatherGatewayDecoder.decode(regionId, response.body, nowAfter, ::checkPermitted)
                        Provider.GFS, Provider.DYNAMICAL_POINT -> {
                            val forecast = if (provider == Provider.GFS)
                                GfsGatewayDecoder.decode(regionId, response.body, nowAfter, ::checkPermitted)
                            else DynamicalPointDecoder.decode(regionId, DynamicalPointTransport.queryIdFor(regionId),
                                response.body, nowAfter, ::checkPermitted)
                            WeatherGatewayDecoder.DecodedGatewayForecast(
                                regionId = regionId,
                                locationLabel = center.label,
                                timezoneId = WeatherRegionTimezones.ianaIdFor(regionId),
                                sourceTimeMs = forecast.gfsCache?.modelRunAt,
                                forecast = forecast,
                            )
                        }
                    }
                    val write = storage.updateGuarded(beforeCommit = {
                        checkCancellation()
                        permitted()
                    }) { snapshot ->
                        checkCancellation()
                        require(permitted()) { "Согласие отозвано или регион изменён" }
                        val locations = if (snapshot.locations.any { it.id == location.id }) {
                            snapshot.locations
                        } else {
                            snapshot.locations + location
                        }
                        val existing = snapshot.forecasts.singleOrNull { it.locationId == location.id }
                        val previous = existing?.takeIf { it.belongsTo(location) }
                        val incoming = decoded.forecast
                        // A gateway may have received upstream 304. Preserve the original
                        // receipt and every payload/validator field; only a strictly later
                        // expiry is permitted for an otherwise identical MET forecast.
                        val expiryOnlyRevalidation = previous != null &&
                            previous.metCache != null && incoming.metCache != null &&
                            previous.validUntil != null && incoming.validUntil != null &&
                            incoming.validUntil > previous.validUntil &&
                            incoming.copy(validUntil = previous.validUntil) == previous &&
                            forecastMayServeWithoutRequest(incoming, clock())
                        if (!expiryOnlyRevalidation) {
                            forecastReplacementProblem(previous, incoming, clock())?.let { error(it) }
                        }
                        val nextForecasts = (snapshot.forecasts.filterNot { it.locationId == location.id } + decoded.forecast)
                            .sortedByDescending(WeatherForecast::fetchedAt)
                        snapshot.copy(locations = locations, forecasts = nextForecasts)
                    }
                    checkCancellation()
                    if (!permitted()) {
                        return if (!isConsentGranted()) WeatherUiState.NoConsent(center)
                        else WeatherUiState.ChangedLocationPending(center)
                    }
                    if (write !is WeatherWriteResult.Updated) {
                        return fallbackOrError(
                            center, cached, clock(),
                            WeatherUiState.ProviderUnavailable(center, "Не удалось подтвердить локальное сохранение прогноза."),
                        )
                    }
                    val persisted = write.snapshot.forecasts.singleOrNull { it.locationId == location.id }
                        ?: return WeatherUiState.ProviderUnavailable(center, "Сохранённый прогноз не подтверждён.")
                    // An explicitly expired but valid provider receipt is history, never current weather.
                    val presentationNow = clock()
                    if (!forecastMayServeWithoutRequest(persisted, presentationNow)) {
                        if (!forecastCacheUsable(persisted, presentationNow)) {
                            return WeatherUiState.ClockError("Проверьте системное время устройства.")
                        }
                        return WeatherUiState.StaleOffline(center, persisted,
                            "Источник временно не обновляется. Показаны последние сохранённые значения.")
                    }
                    val sample = persisted.nearbySample(presentationNow)
                    if (sample != null) {
                        WeatherUiState.FreshOnline(center, persisted, sample, decoded.sourceTimeMs)
                    } else {
                        WeatherUiState.PartialForecast(center, persisted, "Прогноз получен, но ближайшая точка отсутствует.")
                    }
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: IllegalArgumentException) {
            fallbackOrError(center, cached, clock(), WeatherUiState.InvalidSchema(center))
        } catch (_: IllegalStateException) {
            if (!isConsentGranted()) WeatherUiState.NoConsent(center)
            else if (!isSelectionStillCurrent()) WeatherUiState.ChangedLocationPending(center)
            else fallbackOrError(center, cached, clock(), WeatherUiState.InvalidSchema(center))
        } catch (_: Exception) {
            fallbackOrError(
                center, cached, clock(),
                WeatherUiState.ProviderUnavailable(center, "Не удалось подключиться к погодному сервису."),
            )
        }
    }

    private fun fallbackOrError(
        center: MetRegionCenters.Center,
        cached: WeatherForecast?,
        now: Long,
        primaryError: WeatherUiState,
    ): WeatherUiState {
        if (cached != null && forecastCacheUsable(cached, now)) {
            return WeatherUiState.StaleOffline(
                center = center,
                forecast = cached,
                reason = "Не удалось обновить прогноз. Показаны последние сохранённые данные.",
            )
        }
        return primaryError
    }
}
