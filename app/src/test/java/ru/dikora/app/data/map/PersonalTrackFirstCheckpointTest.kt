package ru.dikora.app.data.map

import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PersonalTrackFirstCheckpointTest {
    @get:Rule val temp = TemporaryFolder()

    @Test fun interruptionBeforeFirstRecordDoesNotPublishAnEmptyTrack() {
        val folder = temp.newFolder()
        val store = PersonalTrackStore(folder)
        val id = UUID.randomUUID().toString()

        // Exact old start + cancellation boundary before foreground observeAndCheckpoint.
        PersonalTrackSession.start(store, id)

        val reopened = PersonalTrackStore(folder)
        assertEquals("Interruption publishes an empty track in inventory", emptyList<PersonalTrackEntry>(), reopened.list())
        assertNull(reopened.load(id))
    }
}
