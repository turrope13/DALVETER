package ru.dikora.app.data.weather

import java.util.concurrent.atomic.AtomicBoolean

/** Provided live by a future consent owner; unknown or incomplete access denies dispatch. */
internal data class MetForegroundAccess(
    val inUse: Boolean = false,
    val online: Boolean = false,
    val locationPermissionGranted: Boolean = false,
    val publicCityConsent: Boolean = false,
) {
    fun allowsDispatch(location: WeatherLocation): Boolean = inUse && online &&
        (locationPermissionGranted || publicCityConsent && MetPilotCity.contains(location))
}

/** Candidate single-process dispatch boundary; not wired to Android UI.
 * Call off the main thread, supply live consent and use validated cache transaction.
 * This is not a fleet-wide rate limiter. */
internal class MetRequestSession(
    private val coordinator: MetRequestCoordinator,
    private val transport: MetHttpsTransport
) {
    sealed interface Result {
        data class Blocked(val reason: String) : Result
        data object ReuseCache : Result
        data class Received(val request: MetForecastAdapter.RequestPlan.Request,
                            val response: MetHttpsTransport.Response, val receivedAt: Long) : Result
    }

    fun dispatch(location: WeatherLocation, clock: () -> Long, terms: () -> Boolean,
                 consent: () -> Boolean, developerContact: String?,
                 cache: MetForecastAdapter.CacheHeaders? = null,
                 checkCancellation: () -> Unit = {},
                 access: () -> MetForegroundAccess = { MetForegroundAccess() }): Result {
        checkCancellation()
        fun authorized() = terms() && consent() && access().allowsDispatch(location)
        if (!authorized()) return Result.Blocked("Передача координат MET не разрешена или сеть недоступна")
        if (persistenceFailed.get()) return Result.Blocked("Сетевые запросы MET отключены после ошибки записи ограничения")
        if (!active.compareAndSet(false, true)) return Result.Blocked("Запрос MET уже выполняется")
        try {
            if (persistenceFailed.get()) return Result.Blocked("Сетевые запросы MET отключены после ошибки записи ограничения")
            if (!authorized()) return Result.Blocked("Передача координат MET больше не разрешена")
            val plan = coordinator.reserveRequest(location, clock(), terms(), consent(), developerContact, cache)
            when (plan) {
                is MetForecastAdapter.RequestPlan.Blocked -> return Result.Blocked(plan.reason)
                MetForecastAdapter.RequestPlan.ReuseCache -> return Result.ReuseCache
                is MetForecastAdapter.RequestPlan.Request -> {
                    val response = transport.execute(location, plan, ::authorized, checkCancellation)
                    val receivedAt = clock()
                    if (response.status == 200 || response.status == 304) {
                        try {
                            coordinator.recordForecastResponse(receivedAt, response.expires)
                        } catch (_: Exception) {
                            persistenceFailed.set(true)
                            return Result.Blocked("Не удалось сохранить срок повторного запроса MET")
                        }
                    } else if (response.status == 429 || response.status == 503) {
                        val outcome = MetResponsePolicy.handle(location, plan, receivedAt, response.status,
                            response.expires, response.lastModified, response.retryAfter, null, null, true, true)
                        try {
                            check(outcome is MetResponsePolicy.Outcome.Unavailable && outcome.retryAt != null) {
                                "Не удалось определить ограничение MET"
                            }
                            coordinator.recordUnavailable(receivedAt, outcome)
                        } catch (_: Exception) {
                            // Even after the local window expires, do not resume in this process.
                            // A durable crash/restart recovery marker is still required for activation.
                            persistenceFailed.set(true)
                            return Result.Blocked("Не удалось подтвердить ограничение MET; сеть отключена")
                        }
                    }
                    checkCancellation()
                    if (!authorized()) return Result.Blocked("Передача координат MET больше не разрешена")
                    return Result.Received(plan, response, receivedAt)
                }
            }
        } finally { active.set(false) }
    }
    private companion object {
        val active = AtomicBoolean(false)
        val persistenceFailed = AtomicBoolean(false)
    }
}
