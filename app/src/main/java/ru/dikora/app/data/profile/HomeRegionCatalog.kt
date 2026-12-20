package ru.dikora.app.data.profile

import java.text.Collator
import java.util.Locale

data class HomeRegion(val id: String, val name: String)

/** Names in the Article 65 register (https://minjust.gov.ru/ru/documents/8011/).
 * This is a settings selector, not a map or assertion of internationally recognized borders.
 * APP-* IDs are local lookup keys. Never reuse IDs. */
object HomeRegionCatalog {
    private val rows = """
RU-AD|Республика Адыгея
RU-AL|Республика Алтай
RU-BA|Республика Башкортостан
RU-BU|Республика Бурятия
RU-DA|Республика Дагестан
APP-DONETSK|Донецкая Народная Республика
RU-IN|Республика Ингушетия
RU-KB|Кабардино-Балкарская Республика
RU-KL|Республика Калмыкия
RU-KC|Карачаево-Черкесская Республика
RU-KR|Республика Карелия
RU-KO|Республика Коми
APP-CRIMEA|Республика Крым
APP-LUHANSK|Луганская Народная Республика
RU-ME|Республика Марий Эл
RU-MO|Республика Мордовия
RU-SA|Республика Саха (Якутия)
RU-SE|Республика Северная Осетия — Алания
RU-TA|Республика Татарстан
RU-TY|Республика Тыва
RU-UD|Удмуртская Республика
RU-KK|Республика Хакасия
RU-CE|Чеченская Республика
RU-CU|Чувашская Республика — Чувашия
RU-ALT|Алтайский край
RU-ZAB|Забайкальский край
RU-KAM|Камчатский край
RU-KDA|Краснодарский край
RU-KYA|Красноярский край
RU-PER|Пермский край
RU-PRI|Приморский край
RU-STA|Ставропольский край
RU-KHA|Хабаровский край
RU-AMU|Амурская область
RU-ARK|Архангельская область
RU-AST|Астраханская область
RU-BEL|Белгородская область
RU-BRY|Брянская область
RU-VLA|Владимирская область
RU-VGG|Волгоградская область
RU-VLG|Вологодская область
RU-VOR|Воронежская область
APP-ZAPORIZHZHIA|Запорожская область
RU-IVA|Ивановская область
RU-IRK|Иркутская область
RU-KGD|Калининградская область
RU-KLU|Калужская область
RU-KEM|Кемеровская область — Кузбасс
RU-KIR|Кировская область
RU-KOS|Костромская область
RU-KGN|Курганская область
RU-KRS|Курская область
RU-LEN|Ленинградская область
RU-LIP|Липецкая область
RU-MAG|Магаданская область
RU-MOS|Московская область
RU-MUR|Мурманская область
RU-NIZ|Нижегородская область
RU-NGR|Новгородская область
RU-NVS|Новосибирская область
RU-OMS|Омская область
RU-ORE|Оренбургская область
RU-ORL|Орловская область
RU-PNZ|Пензенская область
RU-PSK|Псковская область
RU-ROS|Ростовская область
RU-RYA|Рязанская область
RU-SAM|Самарская область
RU-SAR|Саратовская область
RU-SAK|Сахалинская область
RU-SVE|Свердловская область
RU-SMO|Смоленская область
RU-TAM|Тамбовская область
RU-TVE|Тверская область
RU-TOM|Томская область
RU-TUL|Тульская область
RU-TYU|Тюменская область
RU-ULY|Ульяновская область
APP-KHERSON|Херсонская область
RU-CHE|Челябинская область
RU-YAR|Ярославская область
RU-MOW|Москва
RU-SPE|Санкт-Петербург
APP-SEVASTOPOL|Севастополь
RU-YEV|Еврейская автономная область
RU-NEN|Ненецкий автономный округ
RU-KHM|Ханты-Мансийский автономный округ — Югра
RU-CHU|Чукотский автономный округ
RU-YAN|Ямало-Ненецкий автономный округ
""".trim().lineSequence().map { row -> HomeRegion(row.substringBefore('|'), row.substringAfter('|')) }.toList()
    private val byId = rows.associateBy(HomeRegion::id)
    private val sorted = run {
        val collator = Collator.getInstance(Locale.forLanguageTag("ru"))
        rows.sortedWith { a, b -> collator.compare(a.name, b.name) }
    }

    fun find(id: String?): HomeRegion? = id?.let(byId::get)

    fun search(query: String): List<HomeRegion> {
        fun normalize(text: String) = text.trim().lowercase(Locale.ROOT).replace('ё', 'е')
        val needle = normalize(query)
        return if (needle.isEmpty()) sorted else sorted.filter { normalize(it.name).contains(needle) }
    }
}
