package ru.dikora.app.data.map

import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import ru.dikora.app.data.PlaceCoordinates

class PersonalTrackFirstCheckpointTest {
    @get:Rule val temp = TemporaryFolder()

    @Test fun rejectedFirstPointLeavesNoRecordAndAValidRetryPublishesExactlyOne() {
        val folder = temp.newFolder()
        val store = PersonalTrackStore(folder)
        val id = UUID.randomUUID().toString()
        assertNull(PersonalTrackSession.startWithFirstFix(store, id, fix(1L), 20_000_000_000L))
        val reopened = PersonalTrackStore(folder)
        assertTrue(reopened.list().isEmpty())
        assertNull(reopened.load(id))

        val point = fix(20_000_000_000L)
        val session = requireNotNull(PersonalTrackSession.startWithFirstFix(reopened, id, point, point.elapsedNanos))
        assertEquals(1, session.status().savedPointCount)
        val recoveredStore = PersonalTrackStore(folder)
        val recovered = requireNotNull(recoveredStore.load(id))
        assertEquals(listOf(listOf(point)), recovered.snapshot.segments)
        assertEquals(1, recovered.snapshot.pointCount)
        assertEquals(0.0, recovered.snapshot.estimatedMeters, 0.0)
        assertFalse(recovered.snapshot.paused)
        assertFalse(recovered.snapshot.full)
        assertEquals(id, recoveredStore.list().single().id)
        session.finish()
        assertTrue(requireNotNull(recoveredStore.load(id)).snapshot.paused)
    }

    @Test fun duplicateFileCannotBeReplacedAndLegacyEmptyTracksRemainReadable() {
        val folder = temp.newFolder()
        val store = PersonalTrackStore(folder)
        val legacyId = UUID.randomUUID().toString()
        PersonalTrackSession.start(store, legacyId)
        val legacy = requireNotNull(store.load(legacyId))
        val point = fix(1L)
        assertTrue(runCatching { PersonalTrackSession.startWithFirstFix(store, legacyId, point, 1L) }.isFailure)
        val reopened = PersonalTrackStore(folder)
        assertEquals(legacy, reopened.load(legacyId))
        assertEquals(legacyId, reopened.list().single().id)
    }

    @Test fun nextForegroundFixAppendsWithoutDuplicatingTheInitialPoint() {
        val folder = temp.newFolder()
        val id = UUID.randomUUID().toString()
        val first = fix(1_000_000_000L)
        val next = fix(6_000_000_000L, 0.011)
        val session = requireNotNull(PersonalTrackSession.startWithFirstFix(PersonalTrackStore(folder), id, first, first.elapsedNanos))
        assertEquals(2, session.observeAndCheckpoint(next, next.elapsedNanos).savedPointCount)
        assertEquals(listOf(listOf(first, next)), requireNotNull(PersonalTrackStore(folder).load(id)).snapshot.segments)
    }

    private fun fix(time: Long, longitude: Double = 0.01) = PersonalTrackFix(PlaceCoordinates(0.01, longitude), time, 5f)
}
