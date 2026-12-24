package ru.dikora.app.ui.screens

import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.data.PlaceCoordinates

class MapMeasureDraftTest {
    private val a = PlaceCoordinates(64.70, 177.50)
    private val b = PlaceCoordinates(64.71, 177.51)
    private val c = PlaceCoordinates(64.72, 177.50)
    private val open = MapMeasureDraft().toggle()

    @Test fun openPathBecomesCopyableAtTwoPointsAndUndoDisablesItAgain() {
        assertFalse(open.canCopy)
        assertFalse(open.add(a).canCopy)
        val line = open.add(a).add(b)
        assertTrue(line.canCopy)
        assertFalse(line.undo().canCopy)
    }

    @Test fun disablingClosedContourLeavesFreshOpenDraftOnReentry() {
        val polygon = open.add(a).add(b).add(c).close()
        assertTrue(polygon.closed)
        assertTrue(polygon.canCopy)
        val disabled = polygon.toggle()
        assertEquals(MapMeasureDraft(), disabled)
        val reopened = disabled.toggle()
        assertTrue(reopened.active)
        assertFalse(reopened.closed)
        assertFalse(reopened.canCopy)
        assertEquals(listOf(a), reopened.pin(a).points)
    }

    @Test fun undoAndClearNeverLeaveAClosedTwoPointOrEmptyContour() {
        val polygon = open.add(a).add(b).add(c).close()
        assertEquals(open.add(a).add(b), polygon.undo())
        assertEquals(open, polygon.clear())
        assertEquals(open, open.undo())
    }

    @Test fun editsPreserveOrderAndOnlyCloseAContourWithEnoughPoints() {
        assertEquals(open.add(a).add(b), open.add(a).add(b).close())
        val polygon = open.add(a).add(b).add(c).close()
        assertEquals(polygon, polygon.pin(a))
        val extended = polygon.add(a)
        assertEquals(listOf(a, b, c, a), extended.points)
        assertFalse(extended.closed)
        assertEquals(open.add(c), extended.pin(c))
    }
}
