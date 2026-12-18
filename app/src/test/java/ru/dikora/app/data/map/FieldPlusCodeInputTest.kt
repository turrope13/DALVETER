package ru.dikora.app.data.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class FieldPlusCodeInputTest {
    @Test fun overlongPasteIsKeptInvalidAndEmptyPairIsUnset() {
        val overflow = boundedFieldPlusCode("A".repeat(40))
        assertEquals(FIELD_PLUS_CODE_LIMIT + 1, overflow.length)
        val empty = fieldPlusCoordinates("", "")
        assertNull(empty.coordinates)
        assertNull(empty.latitudeIssue)
        val half = fieldPlusCoordinates("55.75", "")
        assertNull(half.coordinates)
        assertEquals(PlusCoordinateIssue.LONGITUDE_REQUIRED, half.longitudeIssue)
        val ok = fieldPlusCoordinates("55.75", "37.62")
        assertNotNull(ok.coordinates)
    }
}
