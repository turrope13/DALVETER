package ru.dikora.app.data.weather

import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Cold, lifecycle-scoped. The caller cancels the pending explicit request on exit or consent change. */
internal fun ConnectivityManager.weatherConnectivity(): Flow<Boolean> = callbackFlow {
    fun publish(caps: NetworkCapabilities?) {
        trySend(caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED))
    }
    val observer = object : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) = publish(caps)
        override fun onLost(network: Network) = publish(null)
    }
    registerDefaultNetworkCallback(observer)
    try {
        publish(getNetworkCapabilities(activeNetwork))
        awaitClose()
    } finally {
        unregisterNetworkCallback(observer)
    }
}

/** At most one attempt per explicit request. No durable consent, background polling or automatic retry loop. */
internal suspend fun WeatherRepository.refreshWhenOnline(
    place: WeatherLocation,
    connectivity: Flow<Boolean>,
    authorized: () -> Boolean,
): WeatherForecastResult = withContext(Dispatchers.IO) {
    val initial = load() as? WeatherLoadResult.Success
        ?: return@withContext WeatherForecastResult.Failure("Не удалось прочитать погодные данные.")
    val stored = readStoredForecast(place)
    if (stored is WeatherForecastResult.Failure || stored is WeatherForecastResult.NotConfigured ||
        stored is WeatherForecastResult.Available && forecastMayServeWithoutRequest(stored.forecast, forecastTimeNow())
    ) return@withContext stored
    fun stillSelected(): Boolean {
        val places = (load() as? WeatherLoadResult.Success)?.locations ?: return false
        return initial.sameSelection(places, place.id) &&
            places.maxByOrNull { it.lastUsedAt }?.id == place.id && authorized()
    }
    val cancelled = WeatherForecastResult.Unavailable("Место изменилось или запрос больше не разрешён.")
    if (!stillSelected()) return@withContext cancelled
    val online = try {
        withTimeoutOrNull(30_000L) { connectivity.first { it } } == true
    } catch (e: java.util.concurrent.CancellationException) {
        throw e
    } catch (_: Exception) {
        false
    }
    currentCoroutineContext().ensureActive()
    if (!stillSelected()) return@withContext cancelled
    val result = if (online) fetchAuthorizedForecast(place, false, ::stillSelected) else {
        val latest = readStoredForecast(place)
        if (latest is WeatherForecastResult.Available) latest.copy(fallback = WeatherForecastFallback.UNAVAILABLE)
        else WeatherForecastResult.Unavailable("Сеть недоступна.")
    }
    if (stillSelected()) result else cancelled
}
