package ru.dikora.app.data.search

import org.junit.Assert.*
import org.junit.Test

class GlobalSearchInputBoundaryTest {
    @Test fun pastedInputBeyondLimitCannotBecomeAnAcceptedPrefix() {
        val prefix = "Озеро".padEnd(GLOBAL_SEARCH_QUERY_LIMIT, ' ')
        val raw = prefix + "щ"
        val bounded = boundedGlobalSearchInput(raw)
        assertEquals(GLOBAL_SEARCH_QUERY_LIMIT + 1, bounded.length)
        assertTrue(isGlobalSearchInputTooLong(bounded))
    }

    @Test fun anExactLimitAndNormalRussianQueryStayUnchanged() {
        val exact = "Озеро".padEnd(GLOBAL_SEARCH_QUERY_LIMIT, ' ')
        assertEquals(exact, boundedGlobalSearchInput(exact))
        assertFalse(isGlobalSearchInputTooLong(exact))
        assertEquals("Ёрш речной", boundedGlobalSearchInput("Ёрш речной"))
        assertFalse(isGlobalSearchInputTooLong("Ёрш речной"))
    }

    @Test fun hugeWhitespacePrefixStillHasBoundedInvalidState() {
        val bounded = boundedGlobalSearchInput(" ".repeat(10_000) + "раз")
        assertEquals(GLOBAL_SEARCH_QUERY_LIMIT + 1, bounded.length)
        assertTrue(isGlobalSearchInputTooLong(bounded))
    }
}
