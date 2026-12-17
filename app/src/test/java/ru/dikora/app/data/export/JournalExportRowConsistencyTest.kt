package ru.dikora.app.data.export

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.journal.*
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class JournalExportRowConsistencyTest {
    private val outing = OutingEntity(id = "fixture-outing", kind = OutingKind.REST, title = "Синтетическая поездка", startedAt = 1)
    private val event = JournalEventEntity(id = "fixture-note", outingId = outing.id, type = JournalEventType.NOTE,
        title = "Стоянка", occurredAt = 2, comment = "До правки")
    private val photo = JournalPhotoEntity("fixture-photo", outing.id, event.id, "fixture.jpg", "image/jpeg", 3)
    private val before = JournalExportRows(OutingWithEvents(outing, listOf(JournalEventWithPhotos(event, listOf(photo)))), listOf(photo))
    private val after = JournalExportRows(
        OutingWithEvents(outing, listOf(JournalEventWithPhotos(event.copy(comment = "После правки"), emptyList()))), emptyList()
    )

    @Test fun editBetweenSqlReadsCannotProduceOldNoteWithNewAttachmentList() = runBlocking {
        val source = MovingSource(before, after)
        val snapshot = checkNotNull(readJournalExportRows(outing.id, source::readTogether, source::loadOuting, source::loadPhotos))
        val record = journalExportRecord(snapshot.outing, gear = null,
            photoFile = { name -> File("synthetic-not-opened", name) }, allPhotos = snapshot.photos)
        val payload = JSONObject(record.json)
        val note = payload.getJSONArray("events").getJSONObject(0)
        assertEquals("До правки", note.getString("comment"))
        assertEquals("Snapshot capture must not silently drop the photo attached to the old note",
            1, note.getJSONArray("photos").length())
        assertEquals(photo.id, note.getJSONArray("photos").getJSONObject(0).getString("id"))
        assertEquals(1, record.attachments.size)
        assertEquals(0, payload.getJSONArray("unassignedPhotos").length())

        // Reopening after the edit should produce the new coherent record, including genuinely absent media/gear.
        val reopened = checkNotNull(readJournalExportRows(outing.id, source::readTogether, source::loadOuting, source::loadPhotos))
        val updated = JSONObject(journalExportRecord(reopened.outing, gear = null,
            photoFile = { error("Confirmed text-only export must not need media") }, allPhotos = reopened.photos).json)
        assertEquals("После правки", updated.getJSONArray("events").getJSONObject(0).getString("comment"))
        assertEquals(0, updated.getJSONArray("events").getJSONObject(0).getJSONArray("photos").length())
        assertTrue(updated.isNull("gearSnapshot"))
    }

    @Test fun missingOutingDoesNotReadPhotosAndAReadFailureDoesNotBecomeAnEmptyExport() = runBlocking {
        assertNull(readJournalExportRows(outing.id, { it() }, { null }, { error("Photos read after missing outing") }))
        val failure = runCatching {
            readJournalExportRows(outing.id, { it() }, { before.outing }, { error("fixture read failed") })
        }
        assertEquals("fixture read failed", failure.exceptionOrNull()?.message)
    }

    @Test fun productionRoomPathRetainsOrdinaryUnassignedRowsAndPropagatesGearReadFailure() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, JournalDatabase::class.java).build()
        try {
            db.journalDao().insertOuting(outing)
            db.journalDao().insertEvent(event)
            val unassigned = photo.copy(id = "fixture-unassigned", eventId = null, localFileName = "unassigned.jpg")
            db.journalDao().insertPhotos(listOf(photo, unassigned))
            val store = object : JournalPhotoStore {
                override suspend fun copyIntoPrivateStorage(uri: Uri): StoredJournalPhoto = error("No writes in export")
                override fun delete(localFileName: String) = error("No deletes in export")
                override fun file(localFileName: String) = File("synthetic-not-opened", localFileName)
            }
            val repository = JournalRepository(db, store)
            var selection: JournalGearListResult = JournalGearListResult.Success(emptyMap())
            val gear = JournalGearRepository(object : JournalGearStorage {
                override fun load() = selection
                override fun update(transform: (Map<String, JournalGearSelection>) -> Map<String, JournalGearSelection>): JournalGearUpdateResult =
                    error("No gear writes in export")
            })
            val record = prepareJournalExport(outing.id, repository, gear)
            val json = JSONObject(record.json)
            assertEquals(unassigned.id, json.getJSONArray("unassignedPhotos").getJSONObject(0).getString("id"))
            assertEquals(photo.id, json.getJSONArray("events").getJSONObject(0)
                .getJSONArray("photos").getJSONObject(0).getString("id"))
            assertTrue(json.isNull("gearSnapshot"))
            assertEquals(2, record.attachments.size)

            selection = JournalGearListResult.Failure("Gear fixture unavailable")
            val blocked = runCatching { prepareJournalExport(outing.id, repository, gear) }
            assertEquals("Gear fixture unavailable", blocked.exceptionOrNull()?.message)
        } finally {
            db.close()
        }
    }

    /** Models the visibility of two SQL reads in the same Room transaction, not real file IO. */
    private class MovingSource(initial: JournalExportRows, private val edited: JournalExportRows) {
        private var committed = initial
        private var pinned: JournalExportRows? = null

        suspend fun readTogether(read: suspend () -> JournalExportRows?): JournalExportRows? {
            check(pinned == null)
            pinned = committed
            return try { read() } finally { pinned = null }
        }

        fun loadOuting(id: String): OutingWithEvents? {
            val visible = pinned ?: committed
            committed = edited
            return visible.outing.takeIf { it.outing.id == id }
        }

        fun loadPhotos(id: String): List<JournalPhotoEntity> = (pinned ?: committed).photos.filter { it.outingId == id }
    }
}
