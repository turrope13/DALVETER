package ru.dikora.app.data.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.data.map.RouteStop
import ru.dikora.app.data.map.SavedRoute

class RouteSearchPolicyTest {
    private fun route(id: String, title: String, stop: String = "Старт") =
        SavedRoute(id, title, listOf(RouteStop(id, stop, PlaceCoordinates(52.0, 21.0))))

    @Test fun blankQueryListsUniqueRoutesAndOverlongQueryIsEmpty() {
        val a = route("a", "Кольцо Байкала")
        val b = route("b", "Линейный путь")
        assertEquals(listOf("a", "b"), filterSavedRoutes(listOf(a, b), "").map { it.id }.sorted())
        assertTrue(filterSavedRoutes(listOf(a, a.copy(title = "Другое")), "").isEmpty())
        assertTrue(filterSavedRoutes(listOf(a), "x".repeat(GLOBAL_SEARCH_QUERY_LIMIT + 1)).isEmpty())
    }

    @Test fun coordinatesAreNotSearchable() {
        val a = route("a", "Обход")
        assertTrue(filterSavedRoutes(listOf(a), "52.0").isEmpty())
        assertEquals(listOf(a), filterSavedRoutes(listOf(a), "Обход"))
        assertNull(resolveSavedRoute(listOf(a, a.copy(title = "x")), "a"))
    }
}
