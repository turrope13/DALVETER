package ru.dikora.app.data.weather

import java.util.concurrent.atomic.AtomicBoolean

/** Candidate single-process dispatch boundary; not wired to Android UI.
 * Call off the main thread, supply live consent and use validated cache transaction.
 * This is not a fleet-wide rate limiter. */
internal class MetRequestSession(
    private val coordinator: MetRequestCoordinator,
    private val transport: MetHttpsTransport,
    private val minimumIntervalMillis: Long = 60_000L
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
                 checkCancellation: () -> Unit = {}): Result {
        checkCancellation()
        if (persistenceFailed.get()) return Result.Blocked("Сетевые запросы MET отключены после ошибки записи ограничения")
        if (!active.compareAndSet(false, true)) return Result.Blocked("Запрос MET уже выполняется")
        try {
            if (persistenceFailed.get()) return Result.Blocked("Сетевые запросы MET отключены после ошибки записи ограничения")
            val plan = coordinator.reserveRequest(location, clock(), terms(), consent(), developerContact,
                cache, minimumIntervalMillis)
            when (plan) {
                is MetForecastAdapter.RequestPlan.Blocked -> return Result.Blocked(plan.reason)
                MetForecastAdapter.RequestPlan.ReuseCache -> return Result.ReuseCache
                is MetForecastAdapter.RequestPlan.Request -> {
                    val response = transport.execute(location, plan, { terms() && consent() }, checkCancellation)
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
                    if (!terms() || !consent()) return Result.Blocked("Согласие отозвано")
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
