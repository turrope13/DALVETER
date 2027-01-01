package ru.dikora.app.data.news

import android.content.Context
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.IOException
import java.time.Instant
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
class V416MchsNewsSourceTest {
    private val now = Instant.parse("2027-01-01T10:00:00Z").toEpochMilli()
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val federal = "https://mchs.gov.ru/deyatelnost/press-centr/vse-novosti/1234567"
    private val tatarstan = "https://16.mchs.gov.ru/deyatelnost/press-centr/vse-novosti/5887126"
    private val moscow = "https://50.mchs.gov.ru/deyatelnost/press-centr/vse-novosti/5885437"

    private fun item(title:String,url:String,date:String="Fri, 1 Jan 2027 08:00:00 GMT") =
        "<item><title>$title</title><link>$url</link><pubDate>$date</pubDate></item>"
    private fun rss(items:String)=("<rss><channel>"+items+"</channel></rss>").toByteArray()

    @Test fun onlyTwoExactRegionalCatalogIdsAreSupportedAndNamesDoNotCollide() {
        assertEquals(MchsNewsSource.TATARSTAN,MchsNewsSource.forSelectedRegion("RU-TA"))
        assertEquals(MchsNewsSource.MOSCOW_OBLAST,MchsNewsSource.forSelectedRegion("RU-MOS"))
        assertEquals("Московская область",MchsNewsSource.MOSCOW_OBLAST.regionDisplayName)
        assertEquals("Татарстан",MchsNewsSource.TATARSTAN.regionDisplayName)
        assertNull(MchsNewsSource.FEDERAL.regionDisplayName)
        listOf(null,"RU-MOW","RU-TVE","RU-VLA","RU-TAM","ru-mos"," RU-MOS","50","Москва").forEach {
            assertNull(MchsNewsSource.forSelectedRegion(it))
        }
        val sources=MchsNewsSource.entries
        assertEquals(3,sources.size)
        assertEquals(3,sources.map{it.host}.toSet().size)
        assertEquals(3,sources.map{it.feedUrl}.toSet().size)
        assertEquals(3,sources.map{it.cacheFileName}.toSet().size)
        assertEquals(3,sources.map{it.gateName}.toSet().size)
        assertEquals("dalveter_mchs_news_gate_v1",MchsNewsSource.FEDERAL.gateName)
        assertEquals("mchs_news_v1.bin",MchsNewsSource.FEDERAL.cacheFileName)
    }

    @Test fun strictMoscowUrlAndMixedSourcesNeverInferRegionFromTitle() {
        val source=MchsNewsSource.MOSCOW_OBLAST
        assertTrue(isMchsNewsArticleUrl(moscow,source))
        assertFalse(isMchsNewsArticleUrl(moscow,MchsNewsSource.FEDERAL))
        assertFalse(isMchsNewsArticleUrl(moscow,MchsNewsSource.TATARSTAN))
        listOf(moscow.replace("https:","http:"),moscow+"?x=1",moscow.replace("50.mchs.gov.ru","50.mchs.gov.ru.example.org"),
            moscow.replace("50.mchs.gov.ru","69.mchs.gov.ru"),moscow.replace("50.mchs.gov.ru","33.mchs.gov.ru"),
            moscow.replace("vse-novosti","novosti"),moscow.replace("5885437","123456")).forEach {
            assertFalse(isMchsNewsArticleUrl(it,source))
        }
        val mixed=rss(item("Московская область",federal)+item("Московская область",tatarstan)+item("Татарстан",moscow))
        val parsed=MchsRssParser.parse(mixed,now,source) as MchsRssParse.Accepted
        assertEquals(listOf(moscow),parsed.candidates.map{it.url})
        assertEquals(2,parsed.withheld)
        assertTrue(MchsRssParser.parse(rss(item("Москва",tatarstan)),now,source) is MchsRssParse.Rejected)
    }

    @Test fun verifiedMoscowMetadataReconstructionNotRawRssOrCurrentWarning() {
        // V415 checked official metadata, reconstructed fixture only (not raw network XML).
        val title="Безопасные каникулы: в Наро-Фоминске школьникам рассказали, как избежать зимних рисков"
        val checked=Instant.parse("2027-01-01T09:19:57Z").toEpochMilli()
        val published=Instant.parse("2027-01-01T06:50:00Z").toEpochMilli()
        val xml=rss(item(title,moscow,"Fri, 1 Jan 2027 06:50:00 GMT"))
        val parsed=MchsRssParser.parse(xml,checked,MchsNewsSource.MOSCOW_OBLAST) as MchsRssParse.Accepted
        assertEquals(listOf(MchsNewsCandidate(title,moscow,published)),parsed.candidates)
        assertTrue(MchsRssParser.parse(xml,checked,MchsNewsSource.TATARSTAN) is MchsRssParse.Rejected)
        assertTrue(MchsRssParser.parse(xml,checked,MchsNewsSource.FEDERAL) is MchsRssParse.Rejected)
    }

    @Test fun allThreeProductionDefaultsPersistIndependentlyAndOnlyMoscowIsDeferred() = runBlocking {
        var clock=now
        val urls=mapOf(MchsNewsSource.FEDERAL to federal,MchsNewsSource.TATARSTAN to tatarstan,
            MchsNewsSource.MOSCOW_OBLAST to moscow)
        val calls=urls.keys.associateWith{AtomicInteger()}
        fun repo(source:MchsNewsSource)=MchsNewsRepository(context,fetch={
            calls.getValue(source).incrementAndGet()
            MchsNewsHttpResult.Ok(rss(item("Синтетическая публикация",urls.getValue(source))))
        },now={clock},source=source)
        urls.keys.forEach{assertNull(repo(it).readCached().snapshot)}
        urls.keys.forEach{assertEquals(MchsNewsStatus.UPDATED,repo(it).refreshExplicit{true}.status)}
        urls.forEach{(source,url)->
            assertEquals(url,repo(source).readCached().snapshot!!.candidates.single().url)
            assertEquals(MchsNewsStatus.WAIT,repo(source).refreshExplicit{true}.status)
            assertEquals(1,calls.getValue(source).get())
        }
        assertEquals(now+90_000_000L,MchsNewsGate(context,MchsNewsSource.MOSCOW_OBLAST).defer(now,"90000"))
        clock+=MCHS_NEWS_INTERVAL_MS
        assertEquals(MchsNewsStatus.UPDATED,repo(MchsNewsSource.FEDERAL).refreshExplicit{true}.status)
        assertEquals(MchsNewsStatus.UPDATED,repo(MchsNewsSource.TATARSTAN).refreshExplicit{true}.status)
        assertEquals(MchsNewsStatus.WAIT,repo(MchsNewsSource.MOSCOW_OBLAST).refreshExplicit{true}.status)
        assertEquals(2,calls.getValue(MchsNewsSource.FEDERAL).get())
        assertEquals(2,calls.getValue(MchsNewsSource.TATARSTAN).get())
        assertEquals(1,calls.getValue(MchsNewsSource.MOSCOW_OBLAST).get())
    }

    @Test fun fixedMoscowEndpointNoConnection() {
        val source=MchsNewsSource.MOSCOW_OBLAST
        var opened:String?=null
        try {
            MchsNewsTransport(open={url -> opened=url.toExternalForm();throw IOException("synthetic stop")},source=source).get{}
            fail("expected synthetic stop")
        } catch (_:IOException) {}
        assertEquals("https://50.mchs.gov.ru/deyatelnost/press-centr/vse-novosti/rss",opened)
    }
}
