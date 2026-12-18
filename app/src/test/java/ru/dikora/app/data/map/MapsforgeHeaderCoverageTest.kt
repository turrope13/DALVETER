package ru.dikora.app.data.map

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MapsforgeHeaderCoverageTest {
    private fun header(
        minLatE6: Int,
        minLonE6: Int,
        maxLatE6: Int,
        maxLonE6: Int,
        version: Int = 5,
        remaining: Int = 70,
    ): ByteArray {
        val bytes = ByteArray(60)
        MAPSFORGE_MAGIC.toByteArray(Charsets.US_ASCII).copyInto(bytes)
        fun put(offset: Int, value: Int) {
            bytes[offset] = (value ushr 24).toByte()
            bytes[offset + 1] = (value ushr 16).toByte()
            bytes[offset + 2] = (value ushr 8).toByte()
            bytes[offset + 3] = value.toByte()
        }
        put(20, remaining)
        put(24, version)
        put(44, minLatE6)
        put(48, minLonE6)
        put(52, maxLatE6)
        put(56, maxLonE6)
        return bytes
    }

    @Test fun linearPacificHeaderBytesStayLinearWithoutTiles() {
        val coverage = readMapsforgeHeaderCoverage(
            header(64_000_000, -170_000_000, 68_000_000, 170_000_000)
        )!!
        assertFalse(coverage.wrapsDateline)
        assertTrue(coverage.contains(66.0, 0.0))
        assertTrue(coverage.contains(66.0, 170.0))
        assertTrue(coverage.contains(66.0, -170.0))
        assertFalse(coverage.contains(66.0, 175.0))
        assertFalse(coverage.contains(66.0, -175.0))
    }

    @Test fun russiaAndWorldHeadersStayLinear() {
        val russia = readMapsforgeHeaderCoverage(header(50_000_000, 20_000_000, 70_000_000, 180_000_000))!!
        assertFalse(russia.wrapsDateline)
        assertTrue(russia.contains(60.0, 40.0))
        val world = readMapsforgeHeaderCoverage(header(-85_000_000, -180_000_000, 85_000_000, 180_000_000))!!
        assertFalse(world.wrapsDateline)
        assertTrue(world.contains(0.0, 0.0))
    }

    @Test fun invalidMagicVersionAndHeaderSizeAreRejected() {
        assertNull(readMapsforgeHeaderCoverage(ByteArray(60)))
        assertNull(readMapsforgeHeaderCoverage(header(0, 0, 1_000_000, 1_000_000, version = 2)))
        assertNull(readMapsforgeHeaderCoverage(header(0, 0, 1_000_000, 1_000_000, remaining = 69)))
    }

    @Test fun tileReadExceptionIsUnknownOccupancy() {
        assertNull(mapsforgeTilePresent({ error("io") }, 66.0, 0.0, 8))
        assertTrue(mapsforgeTilePresent({ true }, 66.0, 175.0, 8) == true)
    }

    @Test fun occupancyCallbackReceivesMapsforgeTile() {
        var tileX = -1
        var tileY = -1
        val present = mapsforgeTilePresent({ tile ->
            tileX = tile.tileX
            tileY = tile.tileY
            true
        }, 0.0, 0.0, 1)
        assertTrue(present == true)
        assertTrue(tileX >= 0 && tileY >= 0)
    }
}
