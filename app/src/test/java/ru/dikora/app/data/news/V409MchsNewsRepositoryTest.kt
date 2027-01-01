package ru.dikora.app.data.news

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException
import java.time.Instant
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
class V409MchsNewsRepositoryTest {
    @get:Rule val folder = TemporaryFolder()
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val start = Instant.parse("2027-01-01T08:45:00Z").toEpochMilli()
    private val url = "https://mchs.gov.ru/deyatelnost/press-centr/vse-novosti/123456"
    private fun rss(items: String) = ("<rss><channel>"+items+"</channel></rss>").toByteArray()
    private fun item(title: String = "Синтетическое сообщение") =
        "<item><title>$title</title><link>$url</link><pubDate>Fri, 1 Jan 2027 08:00:00 GMT</pubDate></item>"

    private inner class Fixture {
        val name = "synthetic_mchs_"+UUID.randomUUID()
        val prefs = context.getSharedPreferences(name,Context.MODE_PRIVATE)
        val file = File(folder.root,name+".bin")
        var time = start
        var calls = AtomicInteger()
        var response: (() -> Unit) -> MchsNewsHttpResult = { MchsNewsHttpResult.Ok(rss(item())) }
        fun gate() = MchsNewsGate(prefs,name)
        fun repo(cache: MchsNewsCache = MchsNewsCache(file)) = MchsNewsRepository(
            context,fetch={ check -> calls.incrementAndGet(); response(check) },now={time},gate=gate(),cache=cache)
    }

    @Test fun cachedReadNeverFetchesAndRefreshPersistsMetadataAndDeadline() = runBlocking {
        val f=Fixture()
        assertEquals(MchsNewsStatus.NOT_CHECKED,f.repo().readCached().status)
        assertEquals(0,f.calls.get())
        val first=f.repo().refreshExplicit { true }
        assertEquals(MchsNewsStatus.UPDATED,first.status)
        assertEquals(start,first.snapshot!!.checkedAtMs)
        assertEquals(url,first.snapshot!!.candidates.single().url)
        assertEquals(start+MCHS_NEWS_INTERVAL_MS,first.nextAllowedAtMs)
        val reloaded=f.repo().readCached()
        assertEquals(MchsNewsStatus.CACHED,reloaded.status)
        assertEquals(first.snapshot,reloaded.snapshot)
        assertEquals(1,f.calls.get())
        f.time+=MCHS_NEWS_INTERVAL_MS-1
        assertEquals(MchsNewsStatus.WAIT,f.repo().refreshExplicit { true }.status)
        assertEquals(1,f.calls.get())
        f.time++
        assertEquals(MchsNewsStatus.UPDATED,f.repo().refreshExplicit { true }.status)
        assertEquals(2,f.calls.get())
    }

    @Test fun failedFirstRequestConsumesIntervalAcrossRepositoryRecreation() = runBlocking {
        val f=Fixture()
        f.response={ throw IOException("synthetic failure") }
        val failed=f.repo().refreshExplicit { true }
        assertEquals(MchsNewsStatus.UNAVAILABLE,failed.status)
        assertNull(failed.snapshot)
        assertEquals(start+MCHS_NEWS_INTERVAL_MS,failed.nextAllowedAtMs)
        assertEquals(MchsNewsStatus.WAIT,f.repo().refreshExplicit { true }.status)
        assertEquals(1,f.calls.get())
    }

    @Test fun providerRetrySecondsAndHttpDatePersistAndNeverShorten() = runBlocking {
        val f=Fixture()
        f.response={ MchsNewsHttpResult.RateLimited("90000") }
        val blocked=f.repo().refreshExplicit { true }
        assertEquals(MchsNewsStatus.WAIT,blocked.status)
        assertEquals(start+90_000_000L,blocked.nextAllowedAtMs)
        assertEquals(start+90_000_000L,f.gate().defer(start,"1"))
        assertEquals(start+90_000_000L,f.gate().defer(start,"bad"))
        f.time+=90_000_000L
        f.response={ MchsNewsHttpResult.RateLimited("Mon, 4 Jan 2027 08:45:00 GMT") }
        val date=f.repo().refreshExplicit { true }
        assertEquals(Instant.parse("2027-01-04T08:45:00Z").toEpochMilli(),date.nextAllowedAtMs)
        assertEquals(MchsNewsStatus.WAIT,f.repo().refreshExplicit { true }.status)
        assertEquals(2,f.calls.get())
    }

    @Test fun emptyRejectedAndUnavailableResultsPreserveExactPreviousCache() = runBlocking {
        val f=Fixture()
        val prior=f.repo().refreshExplicit { true }.snapshot!!
        val original=f.file.readBytes()
        val cases=listOf(
            MchsNewsHttpResult.Ok(rss("")) to MchsNewsStatus.REJECTED,
            MchsNewsHttpResult.Ok("<html/>".toByteArray()) to MchsNewsStatus.REJECTED,
            MchsNewsHttpResult.Unavailable to MchsNewsStatus.UNAVAILABLE,
        )
        for ((response,status) in cases) {
            f.time+=MCHS_NEWS_INTERVAL_MS
            f.response={ response }
            val result=f.repo().refreshExplicit { true }
            assertEquals(status,result.status)
            assertEquals(prior,result.snapshot)
            assertEquals(prior,f.repo().readCached().snapshot)
            assertArrayEquals(original,f.file.readBytes())
        }
    }

    @Test fun cancellationBeforeReservationDoesNotFetchAndAfterReservationConsumesInterval() = runBlocking {
        val f=Fixture()
        try { f.repo().refreshExplicit { false }; fail("expected cancellation") }
        catch (_: CancellationException) {}
        assertEquals(0,f.calls.get())
        assertNull(f.gate().deadline())
        f.response={ throw CancellationException("synthetic cancelled request") }
        try { f.repo().refreshExplicit { true }; fail("expected cancellation") }
        catch (_: CancellationException) {}
        assertEquals(1,f.calls.get())
        assertFalse(f.file.exists())
        assertEquals(MchsNewsStatus.WAIT,f.repo().refreshExplicit { true }.status)
    }

    @Test fun independentRepositoriesCannotBothDispatchAtSameTime() = runBlocking {
        val f=Fixture()
        val a=async { f.repo().refreshExplicit { true } }
        val b=async { f.repo().refreshExplicit { true } }
        assertEquals(setOf(MchsNewsStatus.UPDATED,MchsNewsStatus.WAIT), setOf(a.await().status,b.await().status))
        assertEquals(1,f.calls.get())
    }

    @Test fun failedDurableReservationPoisonsGateWithoutDispatch() = runBlocking {
        val f=Fixture()
        val badPrefs=object : SharedPreferences by f.prefs {
            override fun edit(): SharedPreferences.Editor {
                val delegate=f.prefs.edit()
                return object : SharedPreferences.Editor by delegate {
                    override fun putLong(key: String?, value: Long): SharedPreferences.Editor {
                        delegate.putLong(key,value)
                        return this
                    }
                    override fun commit()=false
                }
            }
        }
        val gate=MchsNewsGate(badPrefs,f.name)
        val repo=MchsNewsRepository(context,
            fetch={f.calls.incrementAndGet();MchsNewsHttpResult.Unavailable},now={start},gate=gate,cache=MchsNewsCache(f.file))
        assertEquals(MchsNewsStatus.UNAVAILABLE,repo.refreshExplicit { true }.status)
        assertEquals(MchsNewsStatus.UNAVAILABLE,f.repo().refreshExplicit { true }.status)
        assertEquals(0,f.calls.get())
    }

    @Test fun corruptPrivateCacheCannotSupplyMetadataOrNetwork() = runBlocking {
        val f=Fixture()
        f.file.writeBytes(byteArrayOf(1,2,3))
        assertNull(f.repo().readCached().snapshot)
        assertEquals(0,f.calls.get())
    }

    @Test fun articleLinksRemainExactHttpsAllowlist() {
        assertTrue(isMchsNewsArticleUrl(url))
        assertFalse(isMchsNewsArticleUrl(url+"?tracking=x"))
        assertFalse(isMchsNewsArticleUrl(url.replace("https:","http:")))
        assertFalse(isMchsNewsArticleUrl(url.replace("mchs.gov.ru","mchs.gov.ru.evil.example")))
    }
}
