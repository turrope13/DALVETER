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
class V412MchsNewsSourceTest {
    private val now = Instant.parse("2027-01-01T10:00:00Z").toEpochMilli()
    private val federal = "https://mchs.gov.ru/deyatelnost/press-centr/vse-novosti/1234567"
    private val regional = "https://16.mchs.gov.ru/deyatelnost/press-centr/vse-novosti/5887126"
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private fun item(title: String, url: String) =
        "<item><title>$title</title><link>$url</link><pubDate>Fri, 1 Jan 2027 08:00:00 GMT</pubDate></item>"
    private fun rss(items: String) = ("<rss><channel>"+items+"</channel></rss>").toByteArray()

    @Test fun onlyExactSelectedRegionHasVerifiedPublisher() {
        assertEquals(MchsNewsSource.TATARSTAN,MchsNewsSource.forSelectedRegion("RU-TA"))
        listOf(null,"RU-TAM","RU-MOW","ru-ta"," RU-TA","16","Татарстан").forEach {
            assertNull(MchsNewsSource.forSelectedRegion(it))
        }
        assertNull(MchsNewsSource.FEDERAL.regionId)
        assertEquals("RU-TA",MchsNewsSource.TATARSTAN.regionId)
    }

    @Test fun strictPerPublisherUrlValidationNoCrossSourceOrUnverifiedPaths() {
        assertTrue(isMchsNewsArticleUrl(federal))
        assertTrue(isMchsNewsArticleUrl(regional,MchsNewsSource.TATARSTAN))
        assertFalse(isMchsNewsArticleUrl(regional,MchsNewsSource.FEDERAL))
        assertFalse(isMchsNewsArticleUrl(federal,MchsNewsSource.TATARSTAN))
        listOf(regional+"?tracking=x",regional+"#frag",
            regional.replace("https:","http:"),
            regional.replace("16.mchs.gov.ru","16.mchs.gov.ru.evil.example"),
            regional.replace("16.mchs.gov.ru","17.mchs.gov.ru"),
            regional.replace("vse-novosti","novosti"),
            regional.replace("5887126","123456"),
            regional.replace("5887126","58871267")).forEach {
            assertFalse(isMchsNewsArticleUrl(it,MchsNewsSource.TATARSTAN))
        }
    }

    @Test fun sourceParsingDoesNotInferRegionFromTitleAndRejectsCrossOnlyFeed() {
        val mixed=rss(item("Татарстан в федеральной публикации",federal)+item("Федеральная тема в местной публикации",regional))
        val f=MchsRssParser.parse(mixed,now,MchsNewsSource.FEDERAL) as MchsRssParse.Accepted
        val t=MchsRssParser.parse(mixed,now,MchsNewsSource.TATARSTAN) as MchsRssParse.Accepted
        assertEquals(listOf(federal),f.candidates.map { it.url })
        assertEquals(listOf(regional),t.candidates.map { it.url })
        assertEquals(1,f.withheld)
        assertEquals(1,t.withheld)
        assertTrue(MchsRssParser.parse(rss(item("Татарстан",regional)),now,MchsNewsSource.FEDERAL) is MchsRssParse.Rejected)
        assertTrue(MchsRssParser.parse(rss(item("Татарстан",federal)),now,MchsNewsSource.TATARSTAN) is MchsRssParse.Rejected)
    }

    @Test fun productionSourceDefaultsChooseIndependentPersistentCacheAndThrottle() = runBlocking {
        var clock=now
        val fCalls=AtomicInteger()
        val tCalls=AtomicInteger()
        fun federalRepo()=MchsNewsRepository(context,fetch={
            fCalls.incrementAndGet();MchsNewsHttpResult.Ok(rss(item("Федеральная публикация",federal)))
        },now={clock})
        fun regionalRepo()=MchsNewsRepository(context,fetch={
            tCalls.incrementAndGet();MchsNewsHttpResult.Ok(rss(item("Региональная публикация",regional)))
        },now={clock},source=MchsNewsSource.TATARSTAN)
        assertNull(federalRepo().readCached().snapshot)
        assertNull(regionalRepo().readCached().snapshot)
        val f=federalRepo().refreshExplicit { true }
        assertEquals(MchsNewsStatus.UPDATED,f.status)
        assertNull(regionalRepo().readCached().snapshot)
        val t=regionalRepo().refreshExplicit { true }
        assertEquals(MchsNewsStatus.UPDATED,t.status)
        assertEquals(federal,federalRepo().readCached().snapshot!!.candidates.single().url)
        assertEquals(regional,regionalRepo().readCached().snapshot!!.candidates.single().url)
        assertEquals(MchsNewsStatus.WAIT,federalRepo().refreshExplicit { true }.status)
        assertEquals(MchsNewsStatus.WAIT,regionalRepo().refreshExplicit { true }.status)
        assertEquals(1,fCalls.get()); assertEquals(1,tCalls.get())
        // Regional backoff cannot postpone the federal source.
        assertEquals(now+90_000_000L,MchsNewsGate(context,MchsNewsSource.TATARSTAN).defer(now,"90000"))
        clock+=MCHS_NEWS_INTERVAL_MS
        assertEquals(MchsNewsStatus.UPDATED,federalRepo().refreshExplicit { true }.status)
        assertEquals(MchsNewsStatus.WAIT,regionalRepo().refreshExplicit { true }.status)
        assertEquals(2,fCalls.get()); assertEquals(1,tCalls.get())
    }

    @Test fun actualReceiptMetadataReconstructionNotRawRssOrCurrentWarning() {
        // Recreated only from the V410 publisher receipt, not raw network XML or a current-warning claim.
        val title="Внимание! Ночью и утром 2 января местами на территории Республики Татарстан ожидается понижение температуры воздуха до -25..-28º."
        val checked=Instant.parse("2027-01-01T09:10:36Z").toEpochMilli()
        val published=Instant.parse("2027-01-01T08:54:00Z").toEpochMilli()
        val xml=rss("<item><title>"+title+"</title><link>"+regional+"</link><pubDate>Fri, 1 Jan 2027 08:54:00 GMT</pubDate></item>")
        val parsed=MchsRssParser.parse(xml,checked,MchsNewsSource.TATARSTAN) as MchsRssParse.Accepted
        assertEquals(listOf(MchsNewsCandidate(title,regional,published)),parsed.candidates)
        assertTrue(MchsRssParser.parse(xml,checked,MchsNewsSource.FEDERAL) is MchsRssParse.Rejected)
    }

    @Test fun transportSelectsOnlyTheFixedVerifiedUrlWithoutRealConnection() {
        for (source in MchsNewsSource.entries) {
            var captured: String?=null
            try {
                MchsNewsTransport(open={ url -> captured=url.toExternalForm(); throw IOException("synthetic stop") },source=source).get {}
                fail("expected synthetic stop")
            } catch (_: IOException) {}
            assertEquals(source.feedUrl,captured)
        }
        assertEquals("https://16.mchs.gov.ru/deyatelnost/press-centr/vse-novosti/rss",MchsNewsSource.TATARSTAN.feedUrl)
    }
}
