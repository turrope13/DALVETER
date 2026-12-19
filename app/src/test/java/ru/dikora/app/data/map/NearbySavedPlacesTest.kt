package ru.dikora.app.data.map

import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.PlaceEntry
import ru.dikora.app.data.PlaceCategory

class NearbySavedPlacesTest {
    private val origin = PlaceCoordinates(0.0, 0.0)
    private fun place(id: String, lat: Double?, lon: Double?) =
        PlaceEntry(id, id, "", 1L, latitude = lat, longitude = lon)
    @Test fun ranksByDistanceAndRespectsRadius() {
        val a = place("a", 0.0, 0.1)
        val b = place("b", 0.0, 0.2)
        val c = place("c", 1.0, 1.0)
        val report = nearbySavedPlaces(origin, listOf(c, b, a), radiusKm = 30.0)!!
        assertEquals(listOf("a", "b"), report.matches.map { it.place.id })
    }
    @Test fun conflictingIdentityAndMissingCoordinatesExcluded() {
        val a = place("a", 0.0, 0.1)
        val report = nearbySavedPlaces(origin, listOf(a, a.copy(name = "other"), place("b", null, null)))!!
        assertEquals(2, report.excluded)
        assertTrue(report.matches.isEmpty())
    }
    @Test fun identicalCopiesCollapseAndFiltersApply() {
        val a = place("a", 0.0, 0.1).copy(isFavorite = true, category = PlaceCategory.CAMP)
        val report = nearbySavedPlaces(origin, listOf(a, a, place("b", 0.0, 0.1)), PlaceCategory.CAMP, true)!!
        assertEquals(listOf("a"), report.matches.map { it.place.id })
    }
    @Test fun boundedSelectionPreservesTieOrderAndCounts() {
        val rows = (100 downTo 1).map { place(it.toString().padStart(3, '0'), 0.0, 0.1) }
        val report = nearbySavedPlaces(origin, rows, limit = 3)!!
        assertEquals(100, report.totalMatches)
        assertEquals(listOf("001", "002", "003"), report.matches.map { it.place.id })
    }

    @Test fun conflictRemainsExcludedAfterRepeatedOriginal() {
        val row = place("a", 0.0, 0.1)
        val report = nearbySavedPlaces(origin, listOf(row, row.copy(name = "other"), row))!!
        assertEquals(1, report.excluded)
        assertEquals(0, report.totalMatches)
    }

    @Test fun cancellationInterruptsLibraryScan() {
        val rows = (1..100).map { place(it.toString(), 0.0, 0.1) }
        var checks = 0
        assertThrows(java.util.concurrent.CancellationException::class.java) {
            nearbySavedPlaces(origin, rows, checkCancellation = {
                if (++checks == 10) throw java.util.concurrent.CancellationException()
            })
        }
    }

    @Test fun totalIsPreservedBeforeLimitAndInvalidOriginRejected() {
        val rows = (1..5).map { place(it.toString(), 0.0, 0.01 * it) }
        val report = nearbySavedPlaces(origin, rows, limit = 2)!!
        assertEquals(5, report.totalMatches)
        assertEquals(2, report.matches.size)
        assertNull(nearbySavedPlaces(PlaceCoordinates(Double.NaN, 0.0), rows))
    }
    @Test fun datelinePairIsAShortPacificLegNotAWorldCrossing() {
        val origin = PlaceCoordinates(66.0, 179.4)
        val west = place("provideniya", 64.4, -173.2)
        val moscow = place("moscow", 55.75, 37.62)
        val report = nearbySavedPlaces(origin, listOf(west, moscow), radiusKm = 800.0)!!
        assertEquals(listOf("provideniya"), report.matches.map { it.place.id })
        assertTrue(report.matches.single().leg.meters < 500_000.0)
    }

    @Test fun nameQueryCombinesWithCategoryAndFavorites() {
        val a = place("a", 0.0, 0.1).copy(name = "Берёзовая стоянка", category = PlaceCategory.CAMP, isFavorite = true)
        val b = place("b", 0.0, 0.2).copy(name = "Березовый берег", category = PlaceCategory.FISHING)
        val report = nearbySavedPlaces(origin, listOf(a,b), PlaceCategory.CAMP, true, query = " БЕРЕЗ ")!!
        assertEquals(listOf("a"), report.matches.map { it.place.id })
        assertEquals(2, nearbySavedPlaces(origin, listOf(a,b), query = "берез")!!.totalMatches)
    }

    @Test fun multiTermSearchDoesNotCarryMatchesBetweenPlaces() {
        val birch = place("birch", 0.0, 0.1).copy(name = "Берёза")
        val river = place("river", 0.0, 0.1).copy(name = "Река")
        val both = place("both", 0.0, 0.1).copy(name = "Берёза", note = "Река")
        val result = nearbySavedPlaces(origin, listOf(birch, river, both), limit = 1, query = "БЕРЕЗ река")!!
        assertEquals(1, result.totalMatches)
        assertEquals(listOf(both), result.matches.map { it.place })
    }
}
