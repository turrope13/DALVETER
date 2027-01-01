package ru.dikora.app.data.weather

/** Foreground public region dispatch with durable admission and the provider's backoff. */
internal class DynamicalPointClient(
    private val gate: DynamicalRequestGate,
    private val transport: DynamicalPointTransport,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    fun getGps(cell: WeatherGpsCell, check: () -> Unit): WeatherGatewayHttpResult {
        check()
        require(cell.kind == WeatherGpsCellKind.GFS)
        val started = clock()
        return when (val admission = gate.reserveGps(started, check)) {
            DynamicalAdmission.Allowed -> {
                check()
                val response = transport.getGps(cell, started, check)
                if (response is WeatherGatewayHttpResult.RateLimited)
                    gate.deferGps(clock(), response.retryAfterHeader)
                response
            }
            is DynamicalAdmission.Wait -> WeatherGatewayHttpResult.RateLimited(admission.retryAfterSeconds.toString())
            DynamicalAdmission.Unavailable -> WeatherGatewayHttpResult.Unavailable(503)
        }
    }

    fun get(regionId: String, check: () -> Unit): WeatherGatewayHttpResult {
        check()
        val started = clock()
        return when (val admission = gate.reserve(regionId, started, check)) {
            DynamicalAdmission.Allowed -> {
                check()
                val response = transport.get(regionId, started, check)
                if (response is WeatherGatewayHttpResult.RateLimited)
                    gate.defer(regionId, clock(), response.retryAfterHeader)
                response
            }
            is DynamicalAdmission.Wait -> WeatherGatewayHttpResult.RateLimited(admission.retryAfterSeconds.toString())
            DynamicalAdmission.Unavailable -> WeatherGatewayHttpResult.Unavailable(503)
        }
    }
}
