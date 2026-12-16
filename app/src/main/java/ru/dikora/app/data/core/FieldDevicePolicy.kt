package ru.dikora.app.data.core

private const val FULL_CHARGE_PERCENT = 100
private const val MIN_DISCHARGE_MINUTES = 30
private const val MAX_DISCHARGE_MINUTES = 1440
private const val MIN_OBSERVED_DROP = 2
private const val MINUTES_PER_HOUR = 60.0
private const val DISPLAY_ROUNDING_ALLOWANCE = 1

private fun validCharge(value: Int): Boolean = value in 0..FULL_CHARGE_PERCENT
private fun validInterval(minutes: Int): Boolean =
    minutes in MIN_DISCHARGE_MINUTES..MAX_DISCHARGE_MINUTES

data class FieldBatteryReading(val percent: Int, val plugged: Boolean?)

/** Invalid or absent Android extras remain unknown. */
fun fieldBatteryReading(level: Int, scale: Int, plugged: Int?): FieldBatteryReading? {
    if (scale <= 0 || level !in 0..scale) return null
    return FieldBatteryReading((level.toLong() * FULL_CHARGE_PERCENT / scale).toInt(), plugged?.takeIf { it >= 0 }?.let { it != 0 })
}

data class FieldBatteryEstimate(val drainPercentPerHour: Double, val minutesToReserve: Long, val alreadyAtReserve: Boolean)

/** Manual discharge sample. Includes one percentage-point allowance for integer display rounding.
 * This is a conservative arithmetic projection, not a measured runtime or guaranteed reserve. */
fun estimateFieldBatteryRuntime(earlier: Int, current: Int, minutes: Int, reserve: Int,
    uninterruptedDischarge: Boolean): FieldBatteryEstimate? {
    val valid = uninterruptedDischarge && validCharge(earlier) &&
        validCharge(current) && validCharge(reserve) && validInterval(minutes)
    return if (!valid || earlier - current < MIN_OBSERVED_DROP) {
        null
    } else {
        val conservativeDrop = earlier - current + DISPLAY_ROUNDING_ALLOWANCE
        val drain = conservativeDrop * MINUTES_PER_HOUR / minutes
        val available = (current - reserve - DISPLAY_ROUNDING_ALLOWANCE).coerceAtLeast(0)
        // Bounded positive integer operands: exact floor with no floating-point rounding.
        val remaining = available.toLong() * minutes / conservativeDrop
        FieldBatteryEstimate(drain, remaining, current <= reserve)
    }
}

sealed class FieldBatteryForecast {
    data class Available(val estimate: FieldBatteryEstimate) : FieldBatteryForecast()
    data class Unavailable(val reason: FieldBatteryForecastIssue) : FieldBatteryForecast()
}

enum class FieldBatteryForecastIssue(val message: String) {
    MISSING_READING("Нет данных о заряде. Нужны два показания."),
    INVALID_CHARGE("Заряд должен быть от 0 до 100 %."),
    INVALID_RESERVE("Резерв должен быть от 0 до 100 %."),
    INVALID_INTERVAL("Интервал между замерами должен быть от 30 до 1440 минут."),
    EXTERNAL_POWER("При одном из замеров было подключено питание. Повторите замеры без зарядки."),
    UNKNOWN_POWER("Неизвестно, было ли подключено питание. Оценка недоступна."),
    INTERRUPTED_DISCHARGE("Нужен непрерывный период без подключения к питанию."),
    CHARGE_INCREASED("Заряд вырос. Повторите замеры без подключения к питанию."),
    INSUFFICIENT_DROP("Для оценки дождитесь снижения заряда хотя бы на 2 процентных пункта.")
}

/** Both endpoint readings and confirmation for the entire interval are required.
 * The result projects the observed discharge rate; it does not guarantee runtime. */
fun fieldBatteryForecast(
    earlier: FieldBatteryReading?,
    current: FieldBatteryReading?,
    minutes: Int,
    reserve: Int,
    uninterruptedDischarge: Boolean
): FieldBatteryForecast {
    fun unavailable(reason: FieldBatteryForecastIssue) = FieldBatteryForecast.Unavailable(reason)
    if (earlier == null || current == null) return unavailable(FieldBatteryForecastIssue.MISSING_READING)
    val issue = when {
        !validCharge(earlier.percent) || !validCharge(current.percent) -> FieldBatteryForecastIssue.INVALID_CHARGE
        !validCharge(reserve) -> FieldBatteryForecastIssue.INVALID_RESERVE
        !validInterval(minutes) -> FieldBatteryForecastIssue.INVALID_INTERVAL
        earlier.plugged == true || current.plugged == true -> FieldBatteryForecastIssue.EXTERNAL_POWER
        earlier.plugged == null || current.plugged == null -> FieldBatteryForecastIssue.UNKNOWN_POWER
        !uninterruptedDischarge -> FieldBatteryForecastIssue.INTERRUPTED_DISCHARGE
        current.percent > earlier.percent -> FieldBatteryForecastIssue.CHARGE_INCREASED
        earlier.percent - current.percent < MIN_OBSERVED_DROP -> FieldBatteryForecastIssue.INSUFFICIENT_DROP
        else -> null
    }
    if (issue != null) return unavailable(issue)
    val estimate = estimateFieldBatteryRuntime(
        earlier.percent, current.percent, minutes, reserve, uninterruptedDischarge
    ) ?: return unavailable(FieldBatteryForecastIssue.INSUFFICIENT_DROP)
    return FieldBatteryForecast.Available(estimate)
}

/** Manual entry relies on the user's explicit confirmation, not sensor measurements.
 * Unconfirmed manual endpoints are not presented as measured power states. */
fun fieldManualBatteryForecast(earlier: Int?, current: Int?, minutes: Int, reserve: Int,
    uninterruptedDischarge: Boolean): FieldBatteryForecast {
    val result = fieldBatteryForecast(
        earlier?.let { FieldBatteryReading(it, if (uninterruptedDischarge) false else null) },
        current?.let { FieldBatteryReading(it, if (uninterruptedDischarge) false else null) },
        minutes, reserve, uninterruptedDischarge
    )
    return if (result == FieldBatteryForecast.Unavailable(FieldBatteryForecastIssue.UNKNOWN_POWER)) {
        FieldBatteryForecast.Unavailable(FieldBatteryForecastIssue.INTERRUPTED_DISCHARGE)
    } else result
}
