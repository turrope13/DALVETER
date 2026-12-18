package ru.dikora.app.data.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CancellationException

class OfflineSearchTest {
    private data class Place(val name: String, val coordinates: String?)

    @Test
    fun textSearchUsesNormalizedFieldsAndReturnsStablePages() {
        val index = OfflineIndex(
            listOf(Place("Лосиный остров", "55.839, 37.783"), Place("Сосновый бор", "60.0, 30.0"))
        ) { sequenceOf(it.name) }

        assertEquals(listOf("Лосиный остров"), index.search("ЛОСИНЫЙ остров").map(Place::name))
        val page = offlinePage(index.search(""), requested = 1, size = 1)
        assertEquals(2, page.total)
        assertEquals(listOf("Сосновый бор"), page.rows.map(Place::name))
        assertTrue(page.hasPrevious)
        assertFalse(page.hasNext)
    }

    @Test
    fun decimalCoordinateQueriesUseExactPositionsNotTextMatches() {
        val index = OfflineIndex(
            listOf(Place("A", "55.75000, 37.61000"), Place("B", "55.75001, 37.61000")),
            Place::coordinates
        ) { sequenceOf(it.name) }

        assertEquals(listOf("A"), index.search("55.75000, 37.61000").map(Place::name))
        assertEquals(listOf("A"), index.search("55,75 37,61").map(Place::name))
        assertTrue(index.search("91,0 0,0").isEmpty())
    }

    @Test
    fun coordinatePairsAcceptNonBreakingSpacesWithoutLosingSigns() {
        val index = OfflineIndex(
            listOf(
                Place("western", "55,75\u202f−37,61"),
                Place("eastern", "55.75,\u00a037.61"),
                Place("text only 55 75 37 61", null)
            ),
            Place::coordinates
        ) { sequenceOf(it.name) }

        assertEquals(listOf("western"), index.search("55,75\u00a0-37,61").map(Place::name))
        assertEquals(listOf("western"), index.search("55,75\u202f;\u202f−37,61").map(Place::name))
        assertEquals(listOf("eastern"), index.search("55.75, 37.61").map(Place::name))
        assertTrue(index.search("91,0\u00a0-37,61").isEmpty())
    }

    @Test
    fun indexBuildChecksCancellationDuringCopyAndTokenization() {
        val rows = (0 until 130).map { Place("place $it", null) }
        var checks = 0
        try {
            OfflineIndex(rows, checkBuildActive = {
                checks++
                if (checks == 5) throw CancellationException("test cancellation")
            }) { sequenceOf(it.name) }
            throw AssertionError("Expected cancellation during index construction")
        } catch (_: CancellationException) {
            // One initial check, three copy batches, then the first tokenization batch.
        }
        assertEquals(5, checks)
    }

    @Test
    fun indexBuildChecksCancellationBeforeCoordinateAndTextDerivation() {
        val rows = (0 until 130).map { Place("place $it", "55.75, 37.61") }
        var checks = 0
        var textFieldsRead = 0
        try {
            OfflineIndex(rows, Place::coordinates, checkBuildActive = {
                checks++
                if (checks == 5) throw CancellationException("stop before coordinate derivation")
            }) {
                textFieldsRead++
                sequenceOf(it.name)
            }
            throw AssertionError("Expected cancellation before deriving index data")
        } catch (_: CancellationException) {
            // Initial check + three copy batches + first coordinate batch.
        }
        assertEquals(5, checks)
        assertEquals(0, textFieldsRead)
    }

    @Test
    fun antimeridianSignsIndexTheSameMeridian() {
        val index = OfflineIndex(
            listOf(Place("east", "66.0, 180.0"), Place("west", "66.0, -180.0"), Place("other", "66.0, 179.0")),
            Place::coordinates
        ) { sequenceOf(it.name) }
        assertEquals(listOf("east", "west"), index.search("66.0, 180.0").map(Place::name))
        assertEquals(listOf("east", "west"), index.search("66.0, -180.0").map(Place::name))
        assertEquals(listOf("other"), index.search("66.0, 179.0").map(Place::name))
    }

    @Test
    fun emptyIndexStillChecksCancellation() {
        var checks = 0
        try {
            OfflineIndex(emptyList<Int>(), checkBuildActive = {
                checks++
                throw CancellationException("already cancelled")
            }) { sequenceOf(it.toString()) }
            throw AssertionError("Expected cancellation for an empty snapshot")
        } catch (_: CancellationException) {
            assertEquals(1, checks)
        }
    }
}
