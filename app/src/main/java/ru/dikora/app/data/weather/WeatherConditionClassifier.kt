package ru.dikora.app.data.weather

/**
 * Maps strictly confirmed forecast metrics to neutral weather states and general outdoor comfort hints.
 * Rules:
 * - Unknown or missing fields NEVER produce invented sun/rain icons.
 * - No ballistic/shooting calculations, no fishing bite guarantees, no ice/avalanche safety promises.
 */
internal enum class WeatherConditionIcon(val label: String) {
    CLEAR("Ясно"),
    PARTLY_CLOUDY("Переменная облачность"),
    CLOUDY("Облачно"),
    PRECIPITATION("Осадки: тип не указан"),
    RAIN("Осадки"),
    SNOW("Снег"),
    WINDY("Ветрено"),
    UNKNOWN("Уточняется"),
}

internal data class WeatherConditionSummary(
    val icon: WeatherConditionIcon,
    val label: String,
    val confirmedByMetrics: Boolean,
)

internal object WeatherConditionClassifier {
    fun classify(point: WeatherForecastPoint): WeatherConditionSummary {
        val precip1h = point.precipitationMm
        val cloud = point.cloudCoverPercent
        val wind = point.windSpeedMps
        if (precip1h != null && precip1h > 0.0) {
            return WeatherConditionSummary(WeatherConditionIcon.PRECIPITATION, "Осадки за 1 ч · тип не указан", true)
        }
        if (cloud != null) {
            return when {
                cloud <= 20 -> WeatherConditionSummary(WeatherConditionIcon.CLEAR, "Ясно", true)
                cloud <= 65 -> WeatherConditionSummary(WeatherConditionIcon.PARTLY_CLOUDY, "Переменная облачность", true)
                else -> WeatherConditionSummary(WeatherConditionIcon.CLOUDY, "Облачно", true)
            }
        }
        // GFS provides a preceding model interval's average, not instantaneous cloud cover.
        // Keep the basis explicit even when the familiar weather glyph is useful.
        val averageCloud = point.cloudCoverPreviousIntervalPercent
        if (averageCloud != null && averageCloud.isFinite() && averageCloud in 0.0..100.0) {
            return when {
                averageCloud <= 20.0 -> WeatherConditionSummary(WeatherConditionIcon.CLEAR, "Мало облаков в среднем", true)
                averageCloud <= 65.0 -> WeatherConditionSummary(WeatherConditionIcon.PARTLY_CLOUDY, "Переменно в среднем", true)
                else -> WeatherConditionSummary(WeatherConditionIcon.CLOUDY, "Облачно в среднем", true)
            }
        }
        if (wind != null && wind >= 10.0) {
            return WeatherConditionSummary(WeatherConditionIcon.WINDY, "Ветрено", true)
        }
        return WeatherConditionSummary(WeatherConditionIcon.UNKNOWN, "Состояние не указано источником", false)
    }

    /** Neutral general-comfort planning hints only; never guarantees safety or catch/hunt success. */
    fun neutralOutdoorHints(point: WeatherForecastPoint): List<String> = buildList {
        val temp = point.temperatureC
        val wind = point.windSpeedMps
        val precip1h = point.precipitationMm
        val precip6h = point.precipitationNext6hMm

        if (temp != null && temp <= -10.0) {
            add("Морозная погода: предусмотрите тёплые слои и защиту от переохлаждения.")
        } else if (temp != null && temp <= 2.0) {
            add("Прохладно: стоит взять утеплённую верхнюю одежду.")
        }
        if ((precip1h != null && precip1h > 0.0) || (precip6h != null && precip6h > 0.0)) {
            add("Ожидаются осадки: пригодится влагозащитная одежда и чехол для снаряжения.")
        }
        if (wind != null && wind >= 8.0) {
            add("Умеренный или сильный ветер: учитывайте ветрозащиту на открытых участках и воде.")
        }
        add("Официальные штормовые предупреждения не поступают из этого источника — сверяйтесь с МЧС и Гидрометцентром.")
    }
}
