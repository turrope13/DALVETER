package ru.dikora.app.data.knowledge

import java.time.LocalDate

/** Published calendar window only; this deliberately has no legal ALLOWED or FORBIDDEN state. */
enum class HuntingNoticePeriod { NOT_YET, PUBLISHED_WINDOW, HISTORICAL, UNVERIFIED_DATE }

data class HuntingRuleNotice(
    val articleId: String,
    val regionId: String,
    val region: String,
    val resourceName: String,
    val scope: String,
    val startOn: String,
    val endOn: String,
    val publishedOn: String,
    val checkedOn: String,
    val authority: String,
    val sourceUrl: String,
    val limitation: String,
) {
    fun periodStatus(today: LocalDate): HuntingNoticePeriod {
        val start = runCatching { LocalDate.parse(startOn) }.getOrNull()
        val end = runCatching { LocalDate.parse(endOn) }.getOrNull()
        val publication = runCatching { LocalDate.parse(publishedOn) }.getOrNull()
        if (start == null || end == null || publication == null || end < start || today < publication) {
            return HuntingNoticePeriod.UNVERIFIED_DATE
        }
        return when {
            today < start -> HuntingNoticePeriod.NOT_YET
            today > end -> HuntingNoticePeriod.HISTORICAL
            else -> HuntingNoticePeriod.PUBLISHED_WINDOW
        }
    }
}

private const val MOSCOW_NOTICE =
    "https://klh.mosreg.ru/deyatelnost/okhota-i-sokhranenie-okhotnichikh-resursov/spravochnaya-informaciya/s-1-avgusta-nacinaetsia-priem-zaiavlenii-o-vydace-razresitelnyx-dokumentov-na-dobycu-pusnyx-zverei"

const val HUNTING_RULES_PORTAL = "https://pravo.gov.ru/"
const val HUNTING_REQUIREMENTS_URL =
    "https://mosreg.ru/sobytiya/novosti/news-submoscow/okhotnichii-bilet-bez-ocheredei-v-podmoskove-uslugoi-vospolzovalis-bolee-2-tys-raz"
const val HUNTING_REGION_SERVICES_URL = "https://uslugi.mosreg.ru/"
const val HUNTING_RULES_CAUTION =
    "Сведения об опубликованном периоде не подтверждают право на охоту. До выезда проверьте действующие нормы, территорию, разрешение, квоты и временные ограничения."
const val HUNTING_NO_NOTICE =
    "Для этого вида и региона в приложении пока нет подтверждённых сведений о сроках. Это не означает, что охота разрешена или запрещена."

/**
 * Facts transcribed from the regional authority's publicly accessible dated 31.07.2026
 * season notice, checked 29.12.2026 (not a consolidated legal act or current authorization).
 * Region codes are existing HomeRegionCatalog keys. Never infer from range, taxonomy,
 * occurrence records, a neighboring jurisdiction, or an earlier year's calendar.
 */
private fun moscowNotice(
    articleId: String, resourceName: String, start: String,
    end: String = "2027-02-28", limitation: String = ""
) = HuntingRuleNotice(
    articleId = articleId,
    regionId = "RU-MOS",
    region = "Московская область",
    resourceName = resourceName,
    scope = "Общедоступные охотничьи угодья Московской области; необходима проверка конкретной территории.",
    startOn = start,
    endOn = end,
    publishedOn = "2026-07-31",
    checkedOn = "2026-12-29",
    authority = "Комитет лесного хозяйства Московской области",
    sourceUrl = MOSCOW_NOTICE,
    limitation = limitation
)

private val noticeRows = listOf(
    moscowNotice("mammals-wolf", "Волк", "2026-08-01", "2027-03-31"),
    moscowNotice("mammal-red-fox", "Лисица", "2026-09-15"),
    moscowNotice("mammals-raccoon-dog", "Енотовидная собака", "2026-09-15"),
    moscowNotice("mammals-mountain-hare", "Заяц-беляк", "2026-09-15", limitation = "В уведомлении указано: 1 особь. Уточните период и условия применения нормы."),
    moscowNotice("mammals-brown-hare", "Заяц-русак", "2026-09-15", limitation = "В уведомлении указано: 1 особь. Уточните период и условия применения нормы."),
    moscowNotice("mammal-eurasian-beaver", "Бобр", "2026-10-01", limitation = "Вид в уведомлении не уточнён. Квоту нужно указать в заявлении; упоминается дополнительный сбор. Подтвердите применимость именно к выбранному виду."),
    moscowNotice("mammals-squirrel", "Белка обыкновенная", "2026-10-15"),
    moscowNotice("mammals-stoat", "Горностай", "2026-10-15"),
    moscowNotice("mammals-weasel", "Ласка", "2026-10-15"),
    moscowNotice("mammals-pine-marten", "Куница лесная", "2026-10-15", limitation = "Квоту нужно указать в заявлении; упоминается дополнительный сбор."),
    moscowNotice("mammals-mink", "Норка американская", "2026-10-15"),
)

/** Stable species IDs only; no fuzzy matching or fallback from other regions. */
fun huntingRuleNotices(articleId: String, regionId: String? = null): List<HuntingRuleNotice> =
    (noticeRows + regionalHuntingNoticeRows + additionalRegionalHuntingNoticeRows + furtherRegionalHuntingNoticeRows + yamalRegionalHuntingNoticeRows).filter { it.articleId == articleId && (regionId == null || it.regionId == regionId) }
