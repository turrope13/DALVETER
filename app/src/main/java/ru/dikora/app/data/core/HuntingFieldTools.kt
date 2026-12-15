package ru.dikora.app.data.core

import java.util.Locale
import kotlin.math.pow

/** NWS wind-chill equation, converted from Fahrenheit and mph. Not a forecast or safe exposure time. */
fun huntingWindChill(celsius: Double, metersPerSecond: Double): Double? {
    if (!celsius.isFinite() || celsius !in -70.0..10.0 || !metersPerSecond.isFinite() || metersPerSecond !in 0.0..50.0) return null
    val mph = metersPerSecond * 3600.0 / 1609.344
    if (mph <= 3.0) return null
    val f = celsius * 1.8 + 32.0
    val v = mph.pow(0.16)
    return (35.74 + 0.6215 * f - 35.75 * v + 0.4275 * f * v - 32.0) / 1.8
}

enum class PressureDirection { RISING, FALLING, LITTLE_CHANGE }
data class FieldPressureChange(val differenceHpa: Double, val perHourHpa: Double, val direction: PressureDirection)

/** Compare observations of the same pressure type at the same elevation. No weather prediction. */
fun fieldPressureChange(earlierHpa: Double, currentHpa: Double, elapsedMinutes: Int): FieldPressureChange? {
    if (!earlierHpa.isFinite() || !currentHpa.isFinite() || earlierHpa !in 300.0..1100.0 || currentHpa !in 300.0..1100.0 || elapsedMinutes !in 15..1440) return null
    val delta = currentHpa - earlierHpa
    val rate = delta * 60 / elapsedMinutes
    return FieldPressureChange(delta, rate, when {
        delta >= 1.0 -> PressureDirection.RISING
        delta <= -1.0 -> PressureDirection.FALLING
        else -> PressureDirection.LITTLE_CHANGE
    })
}

enum class HuntingPreparationItem(val label: String, val legal: Boolean) {
    REGION("Проверены действующие ограничения региона и сроки", true),
    BOUNDARIES("Проверены границы угодий по официальному источнику", true),
    DOCUMENTS("Проверены необходимые документы и разрешения", true),
    RETURN_PLAN("Близким сообщены маршрут и срок возвращения", false),
    OFFLINE_MAP("Офлайн-карта открывается; точка возвращения сохранена", false),
    NAVIGATION("Есть резервное средство ориентирования", false),
    WEATHER("Проверены прогноз и предупреждения", false),
    POWER("Телефон заряжен; есть резервное питание", false),
    CLOTHING("Есть подходящая одежда, вода, фонарь и аптечка", false),
    CONTACT("Доступны контакты и план связи с группой", false)
}
data class HuntingPreparationReview(val checkedLegal: Int, val totalLegal: Int, val checkedSafety: Int, val totalSafety: Int)

/** Only self-reported checks, never authorization or a safety guarantee. */
fun reviewHuntingPreparation(checked: Set<HuntingPreparationItem>): HuntingPreparationReview {
    val items = HuntingPreparationItem.entries
    return HuntingPreparationReview(checked.count { it.legal }, items.count { it.legal }, checked.count { !it.legal }, items.count { !it.legal })
}

/** Deliberately excludes names, phone numbers and auto-transmission. Manual coordinates only. */
fun fieldRescueBrief(latitude: Double, longitude: Double, ageMinutes: Int?): String? {
    if (!latitude.isFinite() || !longitude.isFinite() || latitude !in -90.0..90.0 || longitude !in -180.0..180.0 || (ageMinutes != null && ageMinutes !in 0..10080)) return null
    val point = String.format(Locale.ROOT, "%.6f, %.6f", latitude, longitude)
    return "Координаты (введены вручную): $point\nВозраст координат: " +
        (ageMinutes?.let { "$it мин (по моим данным)" } ?: "неизвестен") +
        "\nПри обращении в 112 сообщу ориентиры, число людей и состояние здоровья."
}
