package ru.dikora.app.data.journal

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class JournalLegacyOpenSlotRuntimeTest {
    @Test
    fun singleLegacyActiveOutingCanPauseAndResumeAfterGuardInstall(): Unit = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val normalName = "journal-normal-slot-${UUID.randomUUID()}.db"
        val legacyName = "journal-legacy-slot-${UUID.randomUUID()}.db"
        val legacy = OutingEntity(
            id = "legacy-pause", kind = OutingKind.REST, title = "Synthetic outing",
            startedAt = 1_000L, note = "Synthetic outing note", updatedAt = 9_000L,
            status = OutingStatus.ACTIVE, openSlot = null,
        )
        val event = JournalEventEntity(
            id = "legacy-note", outingId = legacy.id, type = JournalEventType.NOTE,
            title = "Synthetic event", occurredAt = 1_100L, comment = "Synthetic event note",
        )
        try {
            // Complete the matched control first; its failures must never count as a legacy rejection.
            withDatabase(ctx, normalName) { db ->
                assertEquals(GUARDS, guardNames(db.openHelper.writableDatabase))
                val normal = legacy.copy(id = "normal-pause", openSlot = "OPEN")
                val normalEvent = event.copy(outingId = normal.id)
                val dao = db.journalDao()
                dao.insertOuting(normal)
                dao.insertEvent(normalEvent)
                val repository = JournalRepository(db, InternalJournalPhotoStore(ctx))
                assertOpenAndEvent(dao, normal, normalEvent)
                repository.pauseOuting(normal.id)
                val paused = assertPaused(dao, normal, normalEvent)
                repository.resumeOuting(normal.id)
                assertResumedAndOnlyOpen(dao, repository, paused, normalEvent)
            }

            withDatabase(ctx, legacyName) { db ->
                val sql = db.openHelper.writableDatabase
                assertEquals(GUARDS, guardNames(sql))
                // Model a pre-guard v1 file. These names are fixed test constants.
                GUARDS.forEach { sql.execSQL("DROP TRIGGER $it") }
                assertEquals(emptySet<String>(), guardNames(sql))
                val dao = db.journalDao()
                dao.insertOuting(legacy)
                dao.insertEvent(event)
                assertOpenAndEvent(dao, legacy, event)
            }
            assertTrue(ctx.getDatabasePath(legacyName).isFile)

            val paused = withDatabase(ctx, legacyName) { db ->
                assertEquals(GUARDS, guardNames(db.openHelper.writableDatabase))
                val dao = db.journalDao()
                assertOpenAndEvent(dao, legacy, event)
                val repository = JournalRepository(db, InternalJournalPhotoStore(ctx))
                try {
                    repository.pauseOuting(legacy.id)
                } catch (rejected: SQLiteConstraintException) {
                    if (rejected.message !in SLOT_CONSTRAINT_MESSAGES) throw rejected
                    assertOpenAndEvent(dao, legacy, event)
                    throw LegacyPauseRejected()
                }
                assertPaused(dao, legacy, event)
            }

            withDatabase(ctx, legacyName) { db ->
                val dao = db.journalDao()
                assertEquals(GUARDS, guardNames(db.openHelper.writableDatabase))
                assertOpenAndEvent(dao, paused, event)
                val repository = JournalRepository(db, InternalJournalPhotoStore(ctx))
                repository.resumeOuting(legacy.id)
                assertResumedAndOnlyOpen(dao, repository, paused, event)
            }
        } finally {
            ctx.deleteDatabase(legacyName)
            ctx.deleteDatabase(normalName)
        }
    }

    private suspend fun assertOpenAndEvent(
        dao: JournalDao, expected: OutingEntity, event: JournalEventEntity,
    ) {
        assertEquals(expected, dao.getOuting(expected.id))
        assertEquals(expected, dao.getOpenOuting())
        assertEquals(listOf(event), dao.getEvents(expected.id))
    }

    private suspend fun assertPaused(
        dao: JournalDao, original: OutingEntity, event: JournalEventEntity,
    ): OutingEntity {
        val paused = requireNotNull(dao.getOuting(original.id))
        assertTrue(paused.pausedAt != null)
        assertTrue(paused.updatedAt > original.updatedAt)
        assertOpenAndEvent(
            dao, original.copy(
                status = OutingStatus.PAUSED, openSlot = "OPEN",
                pausedAt = paused.pausedAt, updatedAt = paused.updatedAt,
            ), event,
        )
        return paused
    }

    private suspend fun assertResumedAndOnlyOpen(
        dao: JournalDao, repository: JournalRepository, paused: OutingEntity, event: JournalEventEntity,
    ) {
        val resumed = requireNotNull(dao.getOuting(paused.id))
        assertTrue(resumed.updatedAt > paused.updatedAt)
        assertOpenAndEvent(
            dao, paused.copy(status = OutingStatus.ACTIVE, pausedAt = null, updatedAt = resumed.updatedAt), event,
        )
        val secondId = UUID.fromString("00000000-0000-0000-0000-000000000107")
        val second = runCatching {
            repository.startOuting(OutingKind.REST, "Second synthetic outing", 1_200L, null, null, creationId = secondId)
        }.exceptionOrNull()
        assertTrue(second is IllegalStateException)
        assertEquals("Сначала заверши или приостанови текущий выезд.", second?.message)
        assertNull(dao.getOuting(secondId.toString()))
        assertOpenAndEvent(dao, resumed, event)
    }

    private fun guardNames(db: SupportSQLiteDatabase): Set<String> = db.query(
        "SELECT name FROM sqlite_master WHERE type = 'trigger' AND name GLOB 'dv_journal_*'",
    ).use { cursor ->
        buildSet { while (cursor.moveToNext()) add(cursor.getString(0)) }
    }

    private suspend fun <T> withDatabase(
        ctx: Context, name: String, action: suspend (JournalDatabase) -> T,
    ): T {
        val db = JournalDatabase.create(ctx, name)
        try {
            return action(db)
        } finally {
            db.close()
        }
    }

    private class LegacyPauseRejected : AssertionError("DALVETER_JOURNAL_LEGACY_ACTIVE_PAUSE_REJECTED_V1")

    private companion object {
        val GUARDS = setOf(
            "dv_journal_outing_insert_v1", "dv_journal_outing_update_v1",
            "dv_journal_photo_insert_v1", "dv_journal_photo_update_v1",
            "dv_journal_event_insert_v1", "dv_journal_event_update_v1",
        )
        val SLOT_CONSTRAINT_MESSAGES = setOf(
            "Invalid journal status or open slot",
            "Invalid journal status or open slot (code 1811)",
            "Invalid journal status or open slot (code 1811 SQLITE_CONSTRAINT_TRIGGER)",
        )
    }
}
