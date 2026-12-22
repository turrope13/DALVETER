package ru.dikora.app.data.map

import java.io.File
import java.io.IOException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Host contract for the opt-in debug road samples; not evidence of pixels, SAF or release assets. */
class BundledMapCacheOwnershipTest {
    @get:Rule val temporary = TemporaryFolder()

    // A module test runs under app/; the standalone host check runs from the project root.
    private val assets: File get() = listOf(File("src/debug/assets"), File("app/src/debug/assets"))
        .map { it.resolve(BundledChukotkaPilot.ASSET_DIRECTORY) }.first { it.isDirectory }

    @Test fun everyBundledRoadFileHasAPinnedSampleAndTheOfflineCredit() {
        val samples = BundledChukotkaPilot.Sample.entries
        val files = requireNotNull(assets.listFiles()).filter { it.extension == "map" }
        assertEquals(samples.map { it.filename }.toSet(), files.map { it.name }.toSet())
        val notice = assets.resolve("ATTRIBUTION.txt").readText()
        assertTrue(notice.contains(BundledChukotkaPilot.ATTRIBUTION))
        assertTrue(notice.contains("https://www.openstreetmap.org/copyright"))
        val cache = temporary.newFolder("pilot-cache")
        for (sample in samples) {
            val asset = assets.resolve(sample.filename)
            val actual = BundledChukotkaPilot.materialize(sample, cache, asset::inputStream)
            assertEquals(cache.resolve(sample.filename), actual)
            assertArrayEquals(asset.readBytes(), actual.readBytes())
        }
        assertEquals(files.map { it.name }.toSet(), requireNotNull(cache.list()).toSet())
    }

    @Test fun sameLengthStaleCacheIsReplacedWithoutTouchingOtherSamples() {
        val first = BundledChukotkaPilot.Sample.ANADYR
        val second = BundledChukotkaPilot.Sample.UELEN
        val cache = temporary.newFolder("pilot-cache")
        val secondAsset = assets.resolve(second.filename)
        val sibling = BundledChukotkaPilot.materialize(second, cache, secondAsset::inputStream)
        val firstAsset = assets.resolve(first.filename)
        val bytes = firstAsset.readBytes()
        val damaged = bytes.clone().also { it[0] = it[0].inc() }
        val target = cache.resolve(first.filename).also { it.writeBytes(damaged) }
        val result = BundledChukotkaPilot.materialize(first, cache, firstAsset::inputStream)
        assertEquals(target, result)
        assertArrayEquals(bytes, result.readBytes())
        assertArrayEquals(secondAsset.readBytes(), sibling.readBytes())
        assertEquals(setOf(first.filename, second.filename), requireNotNull(cache.list()).toSet())
    }

    @Test fun badPackagedReadDoesNotReturnOrReplaceAnOldCacheFile() {
        val sample = BundledChukotkaPilot.Sample.PROVIDENIYA
        val asset = assets.resolve(sample.filename)
        val cache = temporary.newFolder("pilot-cache")
        val target = BundledChukotkaPilot.materialize(sample, cache, asset::inputStream)
        val good = asset.readBytes()
        val damaged = good.clone().also { it[0] = it[0].inc() }
        for (bad in listOf(good.copyOf(good.size - 1), good.copyOf(good.size + 1), damaged)) {
            assertThrows(IOException::class.java) {
                BundledChukotkaPilot.materialize(sample, cache) { bad.inputStream() }
            }
            assertArrayEquals(good, target.readBytes())
            assertEquals(setOf(sample.filename), requireNotNull(cache.list()).toSet())
        }
    }
}
