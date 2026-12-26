package ru.dikora.app.data.weather

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Warn only about a structurally valid MET cache for the requested coordinates. */
internal object MetCacheWarning {
    private val formatter = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", Locale.ROOT)
        .withZone(ZoneId.of("Europe/Moscow"))

    fun describe(fetchedAt: Long, validUntil: Long?, now: Long): String? {
        if (now <= 0L || fetchedAt <= 0L || validUntil == null || validUntil <= fetchedAt) return null
        if (now < fetchedAt) return "Время получения сохранённого прогноза находится в будущем. " +
            "Проверьте часы устройства. Актуальность прогноза не подтверждена."
        if (now < validUntil) return null
        val received = formatter.format(Instant.ofEpochMilli(fetchedAt))
        val ageMinutes = (now - fetchedAt) / 60_000L
        return "Сохранённый прогноз устарел. Получен $received МСК. Возраст данных — $ageMinutes мин. " +
            "Не используйте его как актуальный прогноз."
    }
}
