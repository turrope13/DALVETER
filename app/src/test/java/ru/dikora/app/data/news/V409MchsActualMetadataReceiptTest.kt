package ru.dikora.app.data.news

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/** V405 metadata-only receipt from official CC BY 4.0 feed on 2027-01-01. Reconstructed
 * test envelope, NOT the original source XML or a bundled current news feed.
 * https://mchs.gov.ru/deyatelnost/press-centr/vse-novosti/rss
 * https://mchs.gov.ru/chek-listy/informaciya-o-sayte/ob-ispolzovanii-informacii-sayta-i-obrabotke-personalnyh-dannyh
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
class V409MchsActualMetadataReceiptTest {
    private val rows = listOf(
        Triple("Неокрепший лед опасен", "https://mchs.gov.ru/deyatelnost/press-centr/vse-novosti/5886328", "2027-01-01T08:00:00Z"),
        Triple("МЧС России поздравляет коллектив телеканала «РЕН ТВ» с 30-летием вещания", "https://mchs.gov.ru/deyatelnost/press-centr/vse-novosti/5884855", "2027-01-01T07:00:00Z"),
        Triple("25 лет со дня образования Байкальского поисково-спасательного отряда МЧС России", "https://mchs.gov.ru/deyatelnost/press-centr/vse-novosti/5885266", "2027-01-01T05:30:00Z"),
        Triple("На контроле МЧС России на 1 января 2027 г.", "https://mchs.gov.ru/deyatelnost/press-centr/vse-novosti/5887033", "2027-01-01T03:55:00Z"),
        Triple("Оперативный ежедневный прогноз ЧС на 1 января 2027 г.", "https://mchs.gov.ru/deyatelnost/press-centr/vse-novosti/5886835", "2026-12-31T12:36:00Z"),
        Triple("1 января 2026 года прогнозируются опасные погодные явления на территории ДФО", "https://mchs.gov.ru/deyatelnost/press-centr/vse-novosti/5886834", "2026-12-31T12:33:00Z"),
        Triple("Поздравление главы МЧС России Александра Куренкова с Новым годом и Рождеством Христовым", "https://mchs.gov.ru/deyatelnost/press-centr/vse-novosti/5885970", "2026-12-31T09:01:00Z"),
        Triple("На контроле МЧС России на 31 декабря 2026 г.", "https://mchs.gov.ru/deyatelnost/press-centr/vse-novosti/5886600", "2026-12-31T05:00:00Z"),
        Triple("Оперативный ежедневный прогноз ЧС на 31 декабря 2026 г.", "https://mchs.gov.ru/deyatelnost/press-centr/vse-novosti/5886417", "2026-12-30T17:00:00Z"),
        Triple("Пожарно-спасательные гарнизоны Курганской и Псковской областей пополнились новой техникой", "https://mchs.gov.ru/deyatelnost/press-centr/vse-novosti/5886325", "2026-12-30T15:00:00Z")
    )
    private fun xml(text: String) = text.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;")
    @Test fun exactVerifiedReceiptMetadataParsedWithoutLegalOrRegionalInference() {
        val records = rows.joinToString("") { (title, url, date) ->
            val stamp = DateTimeFormatter.RFC_1123_DATE_TIME.format(Instant.parse(date).atZone(ZoneOffset.UTC))
            "<item><title>${xml(title)}</title><link>${xml(url)}</link><pubDate>$stamp</pubDate></item>"
        }
        val rss = "<rss version=\"2.0\"><channel><title>Все новости</title>$records</channel></rss>"
        val parsed = MchsRssParser.parse(rss.toByteArray(Charsets.UTF_8), Instant.parse("2027-01-01T09:00:28Z").toEpochMilli()) as MchsRssParse.Accepted
        assertEquals(10, parsed.candidates.size)
        assertEquals(0, parsed.withheld)
        assertEquals(rows.map { it.second }.toSet(), parsed.candidates.map { it.url }.toSet())
        assertEquals("Неокрепший лед опасен", parsed.candidates.first().title)
        assertEquals("https://mchs.gov.ru/deyatelnost/press-centr/vse-novosti/5886328", parsed.candidates.first().url)
    }
}
