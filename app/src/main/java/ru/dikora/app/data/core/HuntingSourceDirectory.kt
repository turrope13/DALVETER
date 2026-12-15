package ru.dikora.app.data.core

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale

data class HuntingSource(val id: String, val region: String, val label: String, val url: String)

/** Curated entry points, not cached legal acts or verified permits. */
val huntingSources = listOf(
    HuntingSource("federal-law", "Россия", "Официальное опубликование правовых актов", "https://pravo.gov.ru/"),
    HuntingSource("federal-mnr", "Россия", "Минприроды России", "https://www.mnr.gov.ru/"),
    HuntingSource("federal-gis", "Россия", "Описание ГИС «Охота»", "https://rfi.mnr.gov.ru/projects/245/"),
    HuntingSource("federal-services", "Россия", "Госуслуги", "https://www.gosuslugi.ru/"),
    HuntingSource("federal-rescue", "Россия", "МЧС России", "https://mchs.gov.ru/"),
    HuntingSource("lenobl", "Ленинградская область", "Региональный портал государственных услуг", "https://gu.lenobl.ru/"),
    HuntingSource("tomsk", "Томская область", "Департамент охотничьего и рыбного хозяйства", "https://dor.tomsk.gov.ru/"),
    HuntingSource("tatarstan", "Республика Татарстан", "Госкомитет по биологическим ресурсам", "https://ojm.tatarstan.ru/"),
    HuntingSource("mosreg", "Московская область", "Министерство экологии и природопользования", "https://mep.mosreg.ru/"),
    HuntingSource("irkutsk", "Иркутская область", "Служба по охране и использованию объектов животного мира", "https://irkobl.ru/sites/ozm/"),
    HuntingSource("karelia", "Республика Карелия", "МФЦ: описание государственной услуги", "https://www.mfc-karelia.ru/services/detail/158550/"),
    HuntingSource("novosibirsk", "Новосибирская область", "Государственный геосервис: описание охраняемых территорий", "https://maps.nso.ru/arcgis2/rest/services/OMS/Oopt/MapServer")
)

fun filterHuntingSources(query: String): List<HuntingSource> {
    if (query.length > 100) return emptyList()
    fun normalize(s: String) = s.lowercase(Locale.ROOT).replace('ё', 'е')
    val terms = normalize(query).trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    return huntingSources.filter { source ->
        val searchable = normalize("${source.region} ${source.label}")
        terms.all { it in searchable }
    }
}

enum class DocumentReviewStatus { NOT_RECORDED, INVALID_DATE, REVIEW_TODAY, REVIEW_AGAIN }

/** A reminder about the user's own review, not a legal validity or freshness assertion. */
fun documentReviewStatus(checkedOn: String, today: LocalDate): DocumentReviewStatus {
    if (checkedOn.isBlank()) return DocumentReviewStatus.NOT_RECORDED
    if (!checkedOn.matches(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}"))) return DocumentReviewStatus.INVALID_DATE
    val checked = runCatching { LocalDate.parse(checkedOn) }.getOrNull() ?: return DocumentReviewStatus.INVALID_DATE
    if (checked.year !in 1900..2100 || checked.isAfter(today)) return DocumentReviewStatus.INVALID_DATE
    return if (ChronoUnit.DAYS.between(checked, today) == 0L) DocumentReviewStatus.REVIEW_TODAY else DocumentReviewStatus.REVIEW_AGAIN
}
