package ru.dikora.app.data.news

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
class V402MchsRssParserTest {
    private val now=Instant.parse("2027-01-01T08:45:00Z").toEpochMilli()
    private val link="https://mchs.gov.ru/deyatelnost/press-centr/aktualno/123456"
    private val date="Fri, 1 Jan 2027 08:00:00 GMT"
    private fun item(title:String="Синтетическое сообщение",url:String=link,published:String=date)=
        "<item><title>$title</title><link>$url</link><pubDate>$published</pubDate><description>Не копировать этот текст</description></item>"
    private fun rss(items:String)=("<rss version=\"2.0\"><channel><title>Синтетическая лента</title>"+items+"</channel></rss>").toByteArray(Charsets.UTF_8)
    private fun parse(items:String)=MchsRssParser.parse(rss(items),now)
    @Test fun exactPublicMetadataOnlyAndStableOrder() {
        val two="https://mchs.gov.ru/deyatelnost/press-centr/novosti/123457"
        val p=parse(item("Первое",link,"Fri, 1 Jan 2027 07:00:00 GMT")+item("Второе",two)) as MchsRssParse.Accepted
        assertEquals(listOf(two,link),p.candidates.map{it.url})
        assertEquals("Второе",p.candidates.first().title)
        assertEquals(Instant.parse("2027-01-01T08:00:00Z").toEpochMilli(),p.candidates.first().publishedAtMs)
        assertEquals(0,p.withheld)
        assertFalse(p.toString().contains("Не копировать"))
    }
    @Test fun emptyChannelDoesNotPretendThereAreNoExternalChanges() {
        val p=parse("") as MchsRssParse.Accepted
        assertTrue(p.candidates.isEmpty())
        assertEquals(0,p.withheld)
    }
    @Test fun invalidForeignOrInsecureOrUnexpectedLinkIsWithheld() {
        val p=parse(item()+item(url="http://mchs.gov.ru/deyatelnost/press-centr/aktualno/123456")+
            item(url="https://mchs.gov.ru.evil.example/deyatelnost/press-centr/aktualno/123456")+
            item(url="https://mchs.gov.ru@evil.example/deyatelnost/press-centr/aktualno/123456")+
            item(url="https://mchs.gov.ru/other/123456")) as MchsRssParse.Accepted
        assertEquals(listOf(link),p.candidates.map{it.url});assertEquals(4,p.withheld)
    }
    @Test fun invalidAndFutureDatesNeverBecomeNews() {
        assertTrue(parse(item(published="Fri, 1 Jan 2027 10:00:00 GMT")) is MchsRssParse.Rejected)
        assertTrue(parse(item(published="not a date")) is MchsRssParse.Rejected)
    }
    @Test fun duplicateIdenticalCanBeDedupedConflictingCannotReplace() {
        val p=parse(item()+item()) as MchsRssParse.Accepted
        assertEquals(1,p.candidates.size);assertEquals(1,p.withheld)
        assertTrue(parse(item()+item(title="Иной заголовок")) is MchsRssParse.Rejected)
    }
    @Test fun malformedOversizedWrongRootOrExternalEntityFailsClosed() {
        assertTrue(MchsRssParser.parse(ByteArray(1_048_577),now) is MchsRssParse.Rejected)
        assertTrue(MchsRssParser.parse("<html/>".toByteArray(),now) is MchsRssParse.Rejected)
        assertTrue(MchsRssParser.parse("<!DOCTYPE rss [<!ENTITY x SYSTEM 'file:///system/build.prop'>]><rss><channel>&x;</channel></rss>".toByteArray(),now) is MchsRssParse.Rejected)
        assertTrue(MchsRssParser.parse("<rss><channel>".toByteArray(),now) is MchsRssParse.Rejected)
    }
    @Test fun malformedUtf8RejectedAndBidiMetadataNotAdmitted() {
        assertTrue(MchsRssParser.parse(byteArrayOf(0xc3.toByte(),0x28),now) is MchsRssParse.Rejected)
        assertTrue(parse(item(title="Текст\u202e")) is MchsRssParse.Rejected)
    }
}
