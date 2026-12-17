package ru.dikora.app.data.weather

import java.io.File
import ru.dikora.app.data.backup.withRestoreDocumentWrite
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.StandardCopyOption

/** Provider-wide cooldown, independent of coordinates or saved weather places.
 * No transport is enabled by this class. Failed/corrupt reads must block network planning. */
internal class MetRetryStore(private val file: File) {
    fun retryUntil(): Long = synchronized(lock) { read() }

    /** Reserve a provider-wide local request window before issuing any network I/O.
     * Single Android process only; no cross-device quota or global provider compliance implied.
     * An interrupted/failed request deliberately consumes its window. */
    fun reserve(now: Long, minimumIntervalMillis: Long): Boolean = withRestoreDocumentWrite({ false }) {
        synchronized(lock) {
            require(now > 0 && minimumIntervalMillis in 60_000L..86_400_000L &&
                now <= Long.MAX_VALUE - minimumIntervalMillis)
            if (read() > now) return@synchronized false
            recordLocked(now, now + minimumIntervalMillis)
            true
        }
    }

    /** Keep the longest known deadline; a late response must not shorten another cooldown. */
    fun record(now: Long, deadline: Long): Long = withRestoreDocumentWrite({ error("Запись временно заблокирована.") }) {
        synchronized(lock) { recordLocked(now, deadline) }
    }

    private fun recordLocked(now: Long, deadline: Long): Long {
        require(now > 0 && deadline > now)
        val next = maxOf(read(), deadline)
        val parent = requireNotNull(file.absoluteFile.parentFile)
        require(!Files.isSymbolicLink(parent.toPath())) { "Недопустимый каталог MET." }
        if (!parent.isDirectory) check(parent.mkdirs() || parent.isDirectory)
        val temp = Files.createTempFile(parent.toPath(), ".met-retry-", ".tmp")
        try {
            FileOutputStream(temp.toFile()).use { it.write("v1:$next\n".toByteArray(Charsets.US_ASCII)); it.fd.sync() }
            Files.move(temp, file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } finally { Files.deleteIfExists(temp) }
        check(read() == next) { "Запись ограничения MET не подтверждена." }
        return next
    }

    private fun read(): Long {
        val path = file.toPath()
        require(!Files.isSymbolicLink(requireNotNull(file.absoluteFile.parentFile).toPath())) { "Недопустимый каталог MET." }
        if (Files.notExists(path, NOFOLLOW_LINKS)) return 0
        require(Files.isRegularFile(path, NOFOLLOW_LINKS) && Files.size(path) in 5..24) { "Ограничение MET повреждено." }
        val raw = Files.newInputStream(path, NOFOLLOW_LINKS).use { input ->
            val bytes = ByteArray(25)
            var size = 0
            while (size < bytes.size) {
                val n = input.read(bytes, size, bytes.size - size)
                if (n < 0) break
                require(n > 0) { "Чтение ограничения MET остановилось." }
                size += n
            }
            require(size < bytes.size) { "Ограничение MET повреждено." }
            String(bytes, 0, size, Charsets.US_ASCII)
        }
        require(raw.matches(Regex("v1:[1-9][0-9]{0,18}\\n"))) { "Ограничение MET повреждено." }
        return requireNotNull(raw.removePrefix("v1:").trimEnd().toLongOrNull())
    }
    private companion object {
        val lock = Any()
    }
}

/** Preparation seam for the future transport. Consent/terms are checked on each plan;
 * cached data may be reused without network. This does not issue HTTP requests. */
internal class MetRequestCoordinator(private val retryStore: MetRetryStore) {
    fun plan(location: WeatherLocation, now: Long, terms: Boolean, consent: Boolean, contact: String?,
             cache: MetForecastAdapter.CacheHeaders? = null): MetForecastAdapter.RequestPlan {
        val plan = MetForecastAdapter.plan(location, now, terms, consent, contact, cache)
        if (plan !is MetForecastAdapter.RequestPlan.Request) return plan
        val deadline = try { retryStore.retryUntil() } catch (_: Exception) {
            return MetForecastAdapter.RequestPlan.Blocked("Не удалось прочитать ограничение повторных запросов MET")
        }
        return if (deadline > now) MetForecastAdapter.RequestPlan.Blocked("Повторный запрос MET временно запрещён") else plan
    }

    /** Unlike plan(), this consumes the conservative non-Nordic window before I/O, even
     * if the network fails or a response cannot be committed. Recompute plan at dispatch time.
     * No per-place identifier is stored.
     * Future transport must use this entry point, run a single worker, and recheck consent
     * at actual I/O. It must not treat a reservation as consent or release the window early. */
    fun reserveRequest(location: WeatherLocation, now: Long, terms: Boolean, consent: Boolean,
                       contact: String?, cache: MetForecastAdapter.CacheHeaders? = null): MetForecastAdapter.RequestPlan {
        val plan = MetForecastAdapter.plan(location, now, terms, consent, contact, cache)
        if (plan !is MetForecastAdapter.RequestPlan.Request) return plan
        val reserved = try { retryStore.reserve(now, minimumForecastIntervalMillis) } catch (_: Exception) {
            return MetForecastAdapter.RequestPlan.Blocked("Не удалось сохранить ограничение запросов MET")
        }
        return if (reserved) plan else MetForecastAdapter.RequestPlan.Blocked("Повторный запрос MET временно запрещён")
    }

    // Locationforecast 2.0 outside the Nordic region: >= 3 hours AND respect Expires.
    // Conservative device-wide window keeps no additional coordinate identifiers.
    // This is a request limit only. It must never extend the forecast's freshness.
    fun recordForecastResponse(now: Long, expires: String?) {
        require(now in 1..Long.MAX_VALUE - minimumForecastIntervalMillis)
        val expiry = expires?.let(MetForecastAdapter::parseHttpDate) ?: 0L
        retryStore.record(now, maxOf(now + minimumForecastIntervalMillis, expiry))
    }

    /** Caller must handle persistence failure by keeping transport disabled. */
    fun recordUnavailable(now: Long, outcome: MetResponsePolicy.Outcome.Unavailable) {
        outcome.retryAt?.let { retryStore.record(now, it) }
    }

    private companion object {
        const val minimumForecastIntervalMillis = 3 * 60 * 60 * 1000L
    }
}
