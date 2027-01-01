package ru.dikora.app.data.weather

/** Distinct direct public point API receipt. No network or production call site. */
internal object DynamicalPointDecoder {
    fun decode(regionId: String, expectedQueryId: String, body: String, receivedAt: Long,
        check: () -> Unit = {}): WeatherForecast {
        check()
        throw IllegalArgumentException("Прямой модельный источник пока не подключён")
    }
}
