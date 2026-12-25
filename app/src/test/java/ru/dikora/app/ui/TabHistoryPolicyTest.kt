package ru.dikora.app.ui

import org.junit.Assert.*
import org.junit.Test

class TabHistoryPolicyTest {
    private val tabs = setOf("HOME", "DIARY", "PLACES", "PROFILE", "OUTING", "TOOLS", "MORE")
    private val policy = TabHistoryPolicy(tabs, "HOME")

    @Test fun searchReturnWaitsUntilChildOverlayCloses() {
        assertFalse(shouldReturnToSearchFromRoot(true, true))
        assertTrue(shouldReturnToSearchFromRoot(true, false))
        assertFalse(shouldReturnToSearchFromRoot(false, false))
        assertFalse(shouldReturnToSearchFromRoot(false, true))
    }

    @Test fun returningFromSearchDoesNotAddChildToHistory() {
        val history = policy.select(listOf("HOME"), "DIARY", "PLACES")
        assertEquals(listOf("HOME", "DIARY"), history)
        val returned = policy.returnTo(history, "PLACES", "DIARY")
        assertEquals(listOf("HOME"), returned)
        assertEquals(TabBackStep("HOME", emptyList()), policy.back(returned, "DIARY"))
    }

    @Test fun nestedContextReturnDropsIntermediateDestinations() {
        assertEquals(emptyList<String>(), policy.returnTo(listOf("HOME", "DIARY"), "PLACES", "HOME"))
        assertEquals(listOf("HOME"), policy.returnTo(listOf("HOME"), "DIARY", "PROFILE"))
    }

    @Test fun restoredHistoryRemovesUnknownAndRepeatedTabsAndCurrentTab() {
        assertEquals(listOf("DIARY", "HOME"), policy.normalize(listOf("HOME", "REMOVED", "DIARY", "HOME", "PLACES"), "PLACES"))
        assertEquals(TabBackStep("HOME", emptyList()), policy.back(listOf("REMOVED"), "PLACES"))
    }

    @Test fun hubChildrenAndRootBackKeepStableHistory() {
        var history = policy.select(emptyList(), "HOME", "TOOLS")
        history = policy.select(history, "TOOLS", "PLACES")
        assertEquals(TabBackStep("TOOLS", listOf("HOME")), policy.back(history, "PLACES"))
        history = policy.select(listOf("HOME"), "TOOLS", "OUTING")
        history = policy.select(history, "OUTING", "DIARY")
        assertEquals(TabBackStep("OUTING", listOf("HOME", "TOOLS")), policy.back(history, "DIARY"))
        history = policy.select(listOf("HOME", "TOOLS"), "OUTING", "MORE")
        history = policy.select(history, "MORE", "PROFILE")
        assertEquals(TabBackStep("MORE", listOf("HOME", "TOOLS", "OUTING")), policy.back(history, "PROFILE"))
    }

    @Test fun repeatedSelectionDoesNotPolluteHistory() {
        val history = listOf("HOME", "DIARY")
        assertEquals(history, policy.select(history, "PLACES", "PLACES"))
        assertEquals(listOf("DIARY", "PLACES"), policy.select(history, "PLACES", "HOME"))
        assertEquals(history, policy.returnTo(history, "PLACES", "PLACES"))
    }
}
