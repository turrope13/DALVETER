package ru.dikora.app.data.weather

import java.time.DateTimeException
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Verified IANA timezone directory for all 83 public reference centers in MetRegionCenters.
 * Never borrows a neighbouring region's zone; falls back explicitly to device time if unavailable.
 */
internal object WeatherRegionTimezones {
    private val byRegionId: Map<String, String> = mapOf(
        "RU-AD" to "Europe/Moscow", // Майкоп
        "RU-AL" to "Asia/Barnaul", // Горно-Алтайск
        "RU-ALT" to "Asia/Barnaul", // Барнаул
        "RU-AMU" to "Asia/Yakutsk", // Благовещенск
        "RU-ARK" to "Europe/Moscow", // Архангельск
        "RU-AST" to "Europe/Astrakhan", // Астрахань
        "RU-BA" to "Asia/Yekaterinburg", // Уфа
        "RU-BEL" to "Europe/Moscow", // Белгород
        "RU-BRY" to "Europe/Moscow", // Брянск
        "RU-BU" to "Asia/Irkutsk", // Улан-Удэ
        "RU-CE" to "Europe/Moscow", // Грозный
        "RU-CHE" to "Asia/Yekaterinburg", // Челябинск
        "RU-CHU" to "Asia/Anadyr", // Анадырь
        "RU-CU" to "Europe/Moscow", // Чебоксары
        "RU-DA" to "Europe/Moscow", // Махачкала
        "RU-IN" to "Europe/Moscow", // Назрань
        "RU-IRK" to "Asia/Irkutsk", // Иркутск
        "RU-IVA" to "Europe/Moscow", // Иваново
        "RU-KAM" to "Asia/Kamchatka", // Петропавловск-Камчатский
        "RU-KB" to "Europe/Moscow", // Нальчик
        "RU-KC" to "Europe/Moscow", // Черкесск
        "RU-KDA" to "Europe/Moscow", // Краснодар
        "RU-KEM" to "Asia/Novokuznetsk", // Кемерово
        "RU-KGD" to "Europe/Kaliningrad", // Калининград
        "RU-KGN" to "Asia/Yekaterinburg", // Курган
        "RU-KHA" to "Asia/Vladivostok", // Хабаровск
        "RU-KHM" to "Asia/Yekaterinburg", // Ханты-Мансийск
        "RU-KIR" to "Europe/Kirov", // Киров
        "RU-KK" to "Asia/Krasnoyarsk", // Абакан
        "RU-KL" to "Europe/Moscow", // Элиста
        "RU-KLU" to "Europe/Moscow", // Калуга
        "RU-KO" to "Europe/Moscow", // Сыктывкар
        "RU-KOS" to "Europe/Moscow", // Кострома
        "RU-KR" to "Europe/Moscow", // Петрозаводск
        "RU-KRS" to "Europe/Moscow", // Курск
        "RU-KYA" to "Asia/Krasnoyarsk", // Красноярск
        "RU-LEN" to "Europe/Moscow", // Гатчина
        "RU-LIP" to "Europe/Moscow", // Липецк
        "RU-MAG" to "Asia/Magadan", // Магадан
        "RU-ME" to "Europe/Moscow", // Йошкар-Ола
        "RU-MO" to "Europe/Moscow", // Саранск
        "RU-MOS" to "Europe/Moscow", // Коломна
        "RU-MOW" to "Europe/Moscow", // Москва
        "RU-MUR" to "Europe/Moscow", // Мурманск
        "RU-NEN" to "Europe/Moscow", // Нарьян-Мар
        "RU-NGR" to "Europe/Moscow", // Великий Новгород
        "RU-NIZ" to "Europe/Moscow", // Нижний Новгород
        "RU-NVS" to "Asia/Novosibirsk", // Новосибирск
        "RU-OMS" to "Asia/Omsk", // Омск
        "RU-ORE" to "Asia/Yekaterinburg", // Оренбург
        "RU-ORL" to "Europe/Moscow", // Орёл
        "RU-PER" to "Asia/Yekaterinburg", // Пермь
        "RU-PNZ" to "Europe/Moscow", // Пенза
        "RU-PRI" to "Asia/Vladivostok", // Владивосток
        "RU-PSK" to "Europe/Moscow", // Псков
        "RU-ROS" to "Europe/Moscow", // Ростов-на-Дону
        "RU-RYA" to "Europe/Moscow", // Рязань
        "RU-SA" to "Asia/Yakutsk", // Якутск
        "RU-SAK" to "Asia/Sakhalin", // Южно-Сахалинск
        "RU-SAM" to "Europe/Samara", // Самара
        "RU-SAR" to "Europe/Saratov", // Саратов
        "RU-SE" to "Europe/Moscow", // Владикавказ
        "RU-SMO" to "Europe/Moscow", // Смоленск
        "RU-SPE" to "Europe/Moscow", // Санкт-Петербург
        "RU-STA" to "Europe/Moscow", // Ставрополь
        "RU-SVE" to "Asia/Yekaterinburg", // Екатеринбург
        "RU-TA" to "Europe/Moscow", // Казань
        "RU-TAM" to "Europe/Moscow", // Тамбов
        "RU-TOM" to "Asia/Tomsk", // Томск
        "RU-TUL" to "Europe/Moscow", // Тула
        "RU-TVE" to "Europe/Moscow", // Тверь
        "RU-TY" to "Asia/Krasnoyarsk", // Кызыл
        "RU-TYU" to "Asia/Yekaterinburg", // Тюмень
        "RU-UD" to "Europe/Samara", // Ижевск
        "RU-ULY" to "Europe/Ulyanovsk", // Ульяновск
        "RU-VGG" to "Europe/Volgograd", // Волгоград
        "RU-VLA" to "Europe/Moscow", // Владимир
        "RU-VLG" to "Europe/Moscow", // Вологда
        "RU-VOR" to "Europe/Moscow", // Воронеж
        "RU-YAN" to "Asia/Yekaterinburg", // Салехард
        "RU-YAR" to "Europe/Moscow", // Ярославль
        "RU-YEV" to "Asia/Vladivostok", // Биробиджан
        "RU-ZAB" to "Asia/Chita", // Чита
    )

    data class ResolvedZone(
        val zoneId: ZoneId,
        val basis: WeatherDisplayTimeBasis,
    )

    fun ianaIdFor(regionId: String?): String? = regionId?.let(byRegionId::get)

    fun resolve(
        regionId: String?,
        deviceZone: ZoneId = ZoneId.systemDefault(),
        loader: (String) -> ZoneId = ZoneId::of,
    ): ResolvedZone {
        val expected = ianaIdFor(regionId)
        val verified = expected?.let { id ->
            try {
                loader(id).takeIf { it.id == id }
            } catch (_: DateTimeException) {
                null
            }
        }
        return if (verified != null) {
            ResolvedZone(verified, WeatherDisplayTimeBasis.VERIFIED_PILOT_CITY)
        } else {
            ResolvedZone(deviceZone, WeatherDisplayTimeBasis.DEVICE_TIME_STRICT_FALLBACK)
        }
    }

    private val shortTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale("ru"))
    private val fullTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy · HH:mm", Locale("ru"))
    private val offsetFormatter = DateTimeFormatter.ofPattern("xxx", Locale.ROOT)

    fun formatShort(epochMs: Long, resolved: ResolvedZone): String {
        val zdt = Instant.ofEpochMilli(epochMs).atZone(resolved.zoneId)
        val base = shortTimeFormatter.format(zdt)
        return if (resolved.zoneId.rules.getValidOffsets(zdt.toLocalDateTime()).size > 1) {
            "$base UTC${offsetFormatter.format(zdt)}"
        } else base
    }

    fun formatFull(epochMs: Long, resolved: ResolvedZone): String {
        val zdt = Instant.ofEpochMilli(epochMs).atZone(resolved.zoneId)
        val base = fullTimeFormatter.format(zdt)
        return if (resolved.zoneId.rules.getValidOffsets(zdt.toLocalDateTime()).size > 1) {
            "$base UTC${offsetFormatter.format(zdt)}"
        } else base
    }
}
