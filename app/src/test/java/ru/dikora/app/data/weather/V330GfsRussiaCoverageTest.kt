package ru.dikora.app.data.weather

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.security.MessageDigest
import java.util.Base64

/** Public reference points only, never actual device coordinates or network. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=Application::class)
class V330GfsRussiaCoverageTest {
    private val context get()=ApplicationProvider.getApplicationContext<Context>()
    private fun sourceBytes(): ByteArray = context.assets.open("weather/ru_gfs_polygon_v1.b64")
        .bufferedReader(Charsets.US_ASCII).use { Base64.getDecoder().decode(it.readText().trim()) }

    @Test fun exactPublicAssetSupportsInteriorAndRejectsForeignExamples() {
        val bytes=sourceBytes()
        assertEquals(60020,bytes.size)
        val sha=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it.toInt() and 255) }
        assertEquals("6b67e6b0f4637f33b2620e0bc218f4baabc4240e02302d26fa90cc470d18b9ec",sha)
        val loaded=GfsRussiaCoverage.load(context)
        assertNotNull("Verified public coverage must load",loaded)
        val coverage=loaded!!
        assertTrue(coverage.contains(55.7558,37.6176))
        assertTrue(coverage.contains(58.590123,49.669987))
        assertTrue(coverage.contains(43.1155,131.8855))
        assertFalse(coverage.contains(52.2297,21.0122))
        assertFalse(coverage.contains(39.9042,116.4074))
        assertFalse(coverage.contains(35.6762,139.6503))
    }

    @Test fun exactReferenceCenterAuditKeepsCoastalFallbackHonest() {
        val coverage=GfsRussiaCoverage.load(context)
        assertNotNull(coverage)
        val ids=MetRegionCenters.regionIds()
        assertEquals(83,ids.size)
        val outside=ids.mapNotNull(MetRegionCenters::find)
            .filter { !coverage!!.contains(it.latitude,it.longitude) }.map { it.regionId }.sorted()
        assertEquals(listOf("RU-CHU"),outside)
    }

    @Test fun datelineCanonicalAndInvalidCoordinateFailClosed() {
        val coverage=GfsRussiaCoverage.load(context)
        assertNotNull(coverage)
        val c=coverage!!
        assertTrue(c.contains(66.0,180.0))
        assertEquals(c.contains(66.0,180.0),c.contains(66.0,-180.0))
        assertFalse(c.contains(Double.NaN,37.0))
        assertFalse(c.contains(55.0,Double.POSITIVE_INFINITY))
        assertFalse(c.contains(91.0,37.0))
        assertFalse(c.contains(55.0,181.0))
    }

    @Test fun alteredOrTruncatedAssetNeverLoads() {
        val bytes=sourceBytes()
        val altered=bytes.copyOf()
        altered[altered.size-13]=(altered[altered.size-13].toInt() xor 1).toByte()
        assertNull(GfsRussiaCoverage.fromVerifiedBytes(altered))
        assertNull(GfsRussiaCoverage.fromVerifiedBytes(bytes.copyOf(bytes.size-1)))
        assertNull(GfsRussiaCoverage.fromVerifiedBytes(ByteArray(0)))
    }
}
