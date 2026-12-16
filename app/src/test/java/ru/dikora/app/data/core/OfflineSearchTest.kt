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
    fun indexBuildChecksCancellationDuringCopyAndTokenization() {
        val rows = (0 until 130).map { Place("place $it", null) }
        var checks = 0
        try {
            OfflineIndex(rows, checkBuildActive = {
                checks++
                if (checks == 4) throw CancellationException("test cancellation")
            }) { sequenceOf(it.name) }
            throw AssertionError("Expected cancellation during index construction")
        } catch (_: CancellationException) {
            // Three checks occur while copying 130 rows; the fourth is the first tokenization batch.
        }
        assertEquals(4, checks)
    }
}
