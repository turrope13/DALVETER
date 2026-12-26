package ru.dikora.app.data.journal

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.database.sqlite.SQLiteException
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import ru.dikora.app.data.PlaceLinkChange
import ru.dikora.app.data.PlaceVisitLoadResult
import ru.dikora.app.data.PlaceVisitStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import ru.dikora.app.data.planner.PlannerRepository
import ru.dikora.app.data.planner.SharedPreferencesPlannerStorage
import ru.dikora.app.data.planner.PlannerPlanDraft
import ru.dikora.app.data.planner.PlannerTripType
import ru.dikora.app.data.planner.PlannerStatus
import ru.dikora.app.data.planner.PlannerLoadResult
import java.io.File
import java.io.IOException
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class JournalRepositoryTest {
    private lateinit var context: Context
    private lateinit var database: JournalDatabase
    private lateinit var photoStore: FakePhotoStore
    private lateinit var placeVisitStore: PlaceVisitStore
    private lateinit var repository: JournalRepository
    private lateinit var databaseName: String

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        databaseName = "journal-test-${UUID.randomUUID()}.db"
        photoStore = FakePhotoStore()
        context.getSharedPreferences(PlaceVisitStore.PREFERENCES_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        placeVisitStore = PlaceVisitStore(context)
        database = newDatabase()
        repository = JournalRepository(database, photoStore, placeVisitStore)
    }

    @After
    fun tearDown() {
        if (::database.isInitialized) database.close()
        if (::databaseName.isInitialized) context.deleteDatabase(databaseName)
        context.getSharedPreferences("dikora_local", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences(PlaceVisitStore.PREFERENCES_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun readSnapshotContainsOnlyMatchingRoomRowsAfterDelete() = runBlocking {
        val outing = repository.startOuting(OutingKind.FISHING, "Выезд", 100, null, null)
        val event = repository.addEvent(outing.id, JournalEventDraft(type = JournalEventType.FISHING_RESULT, fishCount = 2))
        val snapshot = repository.loadReadSnapshot()
        assertEquals(listOf(outing.id), snapshot.outings.map { it.id })
        assertEquals(listOf(event.id), snapshot.events.map { it.id })
        assertTrue(snapshot.events.all { row -> snapshot.outings.any { it.id == row.outingId } })
        repository.deleteOuting(outing.id)
        val after = repository.loadReadSnapshot()
        assertTrue(after.outings.isEmpty())
        assertTrue(after.events.isEmpty())
    }

    @Test
    fun observedSnapshotIncludesBothTables() = runBlocking {
        val outing = repository.startOuting(OutingKind.FISHING, "Выезд", 100, null, null)
        val first = repository.observeReadSnapshot().first()
        assertEquals(listOf(outing.id), first.outings.map { it.id })
        assertTrue(first.events.isEmpty())
        val event = repository.addEvent(outing.id, JournalEventDraft(type = JournalEventType.FISHING_RESULT, fishCount = 0))
        val next = repository.observeReadSnapshot().first()
        assertEquals(listOf(event.id), next.events.map { it.id })
        assertTrue(next.events.all { row -> next.outings.any { it.id == row.outingId } })
    }

    @Test
    fun exclusiveAdmissionRejectsJournalMutations() = runBlocking {
        val existing = repository.startOuting(OutingKind.FISHING, "Выезд", 100, null, null)
        requireNotNull(ru.dikora.app.data.backup.LocalRestoreWriteBarrier.instance.tryExclusive()).use {
            assertTrue(runCatching { repository.pauseOuting(existing.id) }.isFailure)
            assertTrue(runCatching { repository.deleteOuting(existing.id) }.isFailure)
            assertEquals(existing, repository.observeOuting(existing.id).first())
        }
        repository.pauseOuting(existing.id)
        assertEquals(OutingStatus.PAUSED, repository.observeOuting(existing.id).first()?.status)
    }

    @Test
    fun retryAfterReopeningKeepsTheOriginalOutingAndPlaceAndCanLinkPlanner() = runBlocking {
        val creationId = UUID.randomUUID()
        val created = repository.startOuting(OutingKind.FISHING, "Выезд", 100, null, null, "lake", creationId)
        database.close()
        database = newDatabase()
        repository = JournalRepository(database, photoStore, PlaceVisitStore(context))

        val restored = repository.startOuting(OutingKind.FISHING, "Повтор", 101, null, null, "other", creationId)
        assertEquals(created, restored)
        assertEquals(listOf(created.id), repository.observeOutings().first().map { it.id })
        assertEquals("lake", placeVisitStore.effectivePlaceId(
            (placeVisitStore.load() as PlaceVisitLoadResult.Success).links, restored.id, restored.updatedAt
        ))

        val planner = PlannerRepository(SharedPreferencesPlannerStorage(context))
        val plan = planner.save(PlannerPlanDraft(
            title = "Рыбалка", type = PlannerTripType.FISHING, startsAt = 100, durationMinutes = 60,
            placeId = "lake", notes = "", goals = "", status = PlannerStatus.DRAFT, gearKitIds = emptySet()
        )).getOrThrow()
        repeat(2) { planner.linkOuting(plan.id, restored.id).getOrThrow() }
        val savedPlan = (planner.load() as PlannerLoadResult.Success).plans.single { it.id == plan.id }
        assertEquals(listOf(created.id), savedPlan.linkedOutingIds)
        assertEquals("lake", savedPlan.placeId)
    }

    @Test
    fun openingAutosaveAndEquivalentPlaceSelectionDoNotWriteAnOutingRow() = runBlocking {
        val original = repository.startOuting(OutingKind.FISHING, "Выезд", 100, null, null, "lake")
        database.openHelper.writableDatabase.execSQL("""
            CREATE TRIGGER reject_unnecessary_outing_update
            BEFORE UPDATE ON journal_outings
            BEGIN SELECT RAISE(ABORT, 'unexpected Room write'); END
        """.trimIndent())
        repository.updateOuting(original.id, original.kind, "  Выезд  ", original.startedAt, "", " ", null)
        repository.updateOuting(original.id, original.kind, original.title, original.startedAt, null, null, null,
            PlaceLinkChange.Set("lake"))
        assertEquals(original, database.journalDao().getOuting(original.id))
        val links = (placeVisitStore.load() as PlaceVisitLoadResult.Success).links
        assertEquals("lake", placeVisitStore.effectivePlaceId(links, original.id, original.updatedAt))
        assertTrue(links.none { it.outingId == original.id && it.pendingUpdatedAt != null })
    }

    @Test
    fun completedOutingRejectsLaterStartWithoutChangingRowOrPlaceLinkButAcceptsEquality() = runBlocking {
        val dao = database.journalDao()
        val open = repository.startOuting(OutingKind.FISHING, "Выезд", 1_000L, null, null, "lake")
        // Pin both boundaries; this gate tests editing, not the clock used to complete an outing.
        val completed = open.copy(
            status = OutingStatus.COMPLETED, completedAt = 2_000L, openSlot = null, updatedAt = 9_000L
        )
        dao.updateOuting(completed)
        assertEquals(ru.dikora.app.data.PlaceVisitMutationResult.Updated,
            placeVisitStore.prepareChange(completed.id, completed.updatedAt, completed.updatedAt + 1, "abandoned"))
        val prefs = context.getSharedPreferences(PlaceVisitStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val beforePrefs = prefs.all.toMap()

        suspend fun editStart(startedAt: Long) = repository.updateOuting(
            completed.id, completed.kind, "Исправленный выезд", startedAt, null, null, null, PlaceLinkChange.Set("river")
        )

        val rejection = runCatching { editStart(2_001L) }.exceptionOrNull()
        assertEquals("Reject the edit without persisting an inverted interval", completed, dao.getOuting(completed.id))
        assertEquals("Validation must precede reconciliation of the pending place link", beforePrefs, prefs.all)
        assertNotNull("The editor needs an explicit validation failure", rejection)
        assertFalse("The validation failure must carry a user-facing reason", rejection?.message.isNullOrBlank())

        editStart(2_000L)
        val corrected = requireNotNull(dao.getOuting(completed.id))
        assertTrue(corrected.updatedAt > completed.updatedAt)
        assertEquals(completed.copy(title = "Исправленный выезд", startedAt = 2_000L,
            updatedAt = corrected.updatedAt), corrected)
        val links = (placeVisitStore.load() as PlaceVisitLoadResult.Success).links
        assertEquals("river", placeVisitStore.effectivePlaceId(links, corrected.id, corrected.updatedAt))
        assertTrue(links.none { it.outingId == corrected.id && it.pendingUpdatedAt != null })
    }

    @Test
    fun pausedOutingRejectsLaterStartWithoutChangingRowOrPlaceLinkButAcceptsEquality() = runBlocking {
        val dao = database.journalDao()
        val open = repository.startOuting(OutingKind.FISHING, "Выезд", 1_000L, null, null, "lake")
        // Pin both boundaries; this gate tests editing, not the clock used to pause an outing.
        val paused = open.copy(
            status = OutingStatus.PAUSED, pausedAt = 2_000L, updatedAt = 9_000L
        )
        dao.updateOuting(paused)
        assertEquals(ru.dikora.app.data.PlaceVisitMutationResult.Updated,
            placeVisitStore.prepareChange(paused.id, paused.updatedAt, paused.updatedAt + 1, "abandoned"))
        val prefs = context.getSharedPreferences(PlaceVisitStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val beforePrefs = prefs.all.toMap()

        suspend fun editStart(startedAt: Long) = repository.updateOuting(
            paused.id, paused.kind, "Исправленный выезд", startedAt, null, null, null, PlaceLinkChange.Set("river")
        )

        val rejection = runCatching { editStart(2_001L) }.exceptionOrNull()
        assertEquals("Reject the edit without persisting an inverted paused interval", paused, dao.getOuting(paused.id))
        assertEquals("Validation must precede reconciliation of the pending place link", beforePrefs, prefs.all)
        assertNotNull("The editor needs an explicit validation failure", rejection)
        assertFalse("The validation failure must carry a user-facing reason", rejection?.message.isNullOrBlank())

        editStart(2_000L)
        val corrected = requireNotNull(dao.getOuting(paused.id))
        assertTrue(corrected.updatedAt > paused.updatedAt)
        assertEquals(paused.copy(title = "Исправленный выезд", startedAt = 2_000L,
            updatedAt = corrected.updatedAt), corrected)
        val links = (placeVisitStore.load() as PlaceVisitLoadResult.Success).links
        assertEquals("river", placeVisitStore.effectivePlaceId(links, corrected.id, corrected.updatedAt))
        assertTrue(links.none { it.outingId == corrected.id && it.pendingUpdatedAt != null })
    }

    @Test
    fun noteOnlyEditDoesNotBlockLegacyCompletedOutingWithInvertedInterval() = runBlocking {
        val dao = database.journalDao()
        val open = repository.startOuting(OutingKind.FISHING, "Старый выезд", 2_001L, null, null)
        val legacy = open.copy(
            status = OutingStatus.COMPLETED, completedAt = 2_000L, openSlot = null, updatedAt = 9_000L
        )
        dao.updateOuting(legacy)

        repository.updateOuting(legacy.id, legacy.kind, legacy.title, legacy.startedAt, null, "Уточнение", null)

        val edited = requireNotNull(dao.getOuting(legacy.id))
        assertTrue(edited.updatedAt > legacy.updatedAt)
        assertEquals(legacy.copy(note = "Уточнение", updatedAt = edited.updatedAt), edited)
    }

    @Test
    fun actualPlaceOnlyChangeAdvancesVersionAndPreservesFields() = runBlocking {
        val original = repository.startOuting(OutingKind.FISHING, "Выезд", 100, null, null, "lake")
        repository.updateOuting(original.id, original.kind, original.title, original.startedAt, null, null, null,
            PlaceLinkChange.Set("river"))
        val changed = requireNotNull(database.journalDao().getOuting(original.id))
        assertTrue(changed.updatedAt > original.updatedAt)
        assertEquals(original, changed.copy(updatedAt = original.updatedAt))
        val links = (placeVisitStore.load() as PlaceVisitLoadResult.Success).links
        assertEquals("river", placeVisitStore.effectivePlaceId(links, changed.id, changed.updatedAt))
    }

    @Test
    fun earlyCompletionPreservesRoomAndPendingPlaceLinkUntilExactStart() = runBlocking {
        var now = 1_999L
        repository = JournalRepository(database, photoStore, placeVisitStore) { now }
        val created = repository.startOuting(OutingKind.FISHING, "Выезд", 2_000L, null, null, "lake")
        val dao = database.journalDao()
        val before = created.copy(updatedAt = 9_000L)
        dao.updateOuting(before)
        // Model a link staged for an uncommitted Room revision. Reconciliation would discard it.
        assertEquals(ru.dikora.app.data.PlaceVisitMutationResult.Updated,
            placeVisitStore.prepareChange(before.id, before.updatedAt, before.updatedAt + 1, "river"))
        val prefs = context.getSharedPreferences(PlaceVisitStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val beforePrefs = prefs.all.toMap()

        val failure = runCatching { repository.completeOuting(before.id, " Итог ") }.exceptionOrNull()
        assertTrue(failure is IllegalStateException)
        assertEquals("Выезд нельзя завершить раньше его начала. Проверь дату начала и часы устройства.", failure?.message)
        assertEquals(before, dao.getOuting(before.id))
        assertEquals(beforePrefs, prefs.all)

        now = before.startedAt
        repository.completeOuting(before.id, " Итог ")
        assertEquals(before.copy(status = OutingStatus.COMPLETED, completedAt = now, finalComment = "Итог",
            updatedAt = 9_001L, openSlot = null), dao.getOuting(before.id))
        val links = (placeVisitStore.load() as PlaceVisitLoadResult.Success).links
        assertTrue(links.none { it.outingId == before.id && it.pendingUpdatedAt != null })
        assertEquals("lake", placeVisitStore.effectivePlaceId(links, before.id, 9_001L))
    }

    @Test
    fun completionUsesWallTimeForManuallyBackdatedOutingNotFutureRevision() = runBlocking {
        val now = 3_000L
        repository = JournalRepository(database, photoStore, placeVisitStore) { now }
        val created = repository.startOuting(OutingKind.FISHING, "Выезд", 1_000L, null, null)
        val dao = database.journalDao()
        val before = created.copy(updatedAt = 8_000L)
        dao.updateOuting(before)
        repository.completeOuting(before.id, null)
        assertEquals(before.copy(status = OutingStatus.COMPLETED, completedAt = now,
            updatedAt = 8_001L, openSlot = null), dao.getOuting(before.id))
    }

    @Test
    fun statusChangesKeepOutingVersionIncreasingAfterClockMovesBack() = runBlocking {
        val created = repository.startOuting(OutingKind.FISHING, "Выезд", 100, null, null)
        val futureVersion = System.currentTimeMillis() + 86_400_000L
        database.journalDao().updateOuting(created.copy(updatedAt = futureVersion))
        repository.pauseOuting(created.id)
        assertEquals(futureVersion + 1, database.journalDao().getOuting(created.id)?.updatedAt)
        repository.resumeOuting(created.id)
        assertEquals(futureVersion + 2, database.journalDao().getOuting(created.id)?.updatedAt)
        repository.completeOuting(created.id, null)
        assertEquals(futureVersion + 3, database.journalDao().getOuting(created.id)?.updatedAt)
    }

    @Test
    fun staleEventDeletionPreservesNewPhotoAndAllowsFreshConfirmation() = runBlocking {
        val outing = repository.startOuting(OutingKind.FISHING, "Выезд", 100, null, null)
        val event = repository.addEvent(outing.id, JournalEventDraft(type = JournalEventType.NOTE, title = "Заметка"),
            listOf(Uri.parse("content://fixture/first")))
        val dao = database.journalDao()
        val expected = JournalEventWithPhotos(event, dao.getEventPhotos(event.id))
        repository.updateEvent(event, listOf(Uri.parse("content://fixture/second")), expectedEvent = event)
        val latest = JournalEventWithPhotos(event, dao.getEventPhotos(event.id))
        assertEquals(2, latest.photos.size)

        val failure = runCatching { repository.deleteEvent(event.id, expected) }.exceptionOrNull()
        assertTrue(failure?.message.orEmpty().contains("Откройте актуальную запись"))
        assertEquals(event, dao.getEvent(event.id))
        assertEquals(latest.photos.toSet(), dao.getEventPhotos(event.id).toSet())
        assertTrue(photoStore.deleted.isEmpty())
        assertEquals(outing, dao.getOuting(outing.id))

        repository.deleteEvent(event.id, latest.copy(photos = latest.photos.reversed()))
        assertNull(dao.getEvent(event.id))
        assertTrue(dao.getEventPhotos(event.id).isEmpty())
        assertEquals(latest.photos.map { it.localFileName }.toSet(), photoStore.deleted)
        assertEquals(outing, dao.getOuting(outing.id))
    }

    @Test
    fun staleDeleteDoesNotDiscardChangedEventFields() = runBlocking {
        val outing = repository.startOuting(OutingKind.FISHING, "Выезд", 100, null, null)
        val event = repository.addEvent(outing.id, JournalEventDraft(type = JournalEventType.NOTE, title = "Исходная"))
        val expected = JournalEventWithPhotos(event, emptyList())
        val changed = event.copy(title = "Изменённая")
        repository.updateEvent(changed, expectedEvent = event)
        assertTrue(runCatching { repository.deleteEvent(event.id, expected) }.isFailure)
        assertEquals(changed, database.journalDao().getEvent(event.id))
        assertTrue(photoStore.deleted.isEmpty())
    }

    @Test
    fun staleEventEditorCannotOverwriteNewerFields() = runBlocking {
        val outing = repository.startOuting(OutingKind.FISHING, "Выезд", 100, null, null)
        val original = JournalEventEntity(outingId = outing.id, type = JournalEventType.FISHING_RESULT, title = "Первичная запись")
        database.journalDao().insertEvent(original)
        val newer = original.copy(title = "Новые данные")
        repository.updateEvent(newer, expectedEvent = original)
        assertTrue(runCatching {
            repository.updateEvent(original.copy(title = "Старый черновик"), expectedEvent = original)
        }.isFailure)
        assertEquals(newer, database.journalDao().getEvent(original.id))
        assertEquals(listOf(newer), repository.observeAllEventsForAnalytics().first())
    }

    @Test
    fun onlyOneOpenOutingCanExist_andPauseResumeIsPersisted() = runBlocking {
        val fishing = repository.startOuting(OutingKind.FISHING, "Утро у реки", 1_700_000_000_000, null, null)
        assertEquals(OutingStatus.ACTIVE, fishing.status)

        val duplicate = runCatching {
            repository.startOuting(OutingKind.HUNTING, "Лес", 1_700_000_000_100, null, null)
        }
        assertTrue("A second open outing must be rejected", duplicate.exceptionOrNull() is IllegalStateException)

        repository.pauseOuting(fishing.id)
        assertEquals(OutingStatus.PAUSED, database.journalDao().getOuting(fishing.id)?.status)
        repository.resumeOuting(fishing.id)
        assertEquals(OutingStatus.ACTIVE, database.journalDao().getOpenOuting()?.status)
    }

    @Test
    fun concurrentStartRequestsCreateOnlyOneOutingAndKeepItsPlaceLink() = runBlocking {
        val results = (1..2).map { request ->
            async {
                runCatching {
                    repository.startOuting(
                        OutingKind.FISHING, "Выезд $request", 1_700_000_000_000,
                        null, null, "place-$request"
                    )
                }
            }
        }.awaitAll()

        assertEquals(1, results.count { it.isSuccess })
        assertEquals(1, results.count { it.isFailure })
        val winner = results.single { it.isSuccess }.getOrThrow()
        assertEquals(winner.id, database.journalDao().getOpenOuting()?.id)
        assertEquals(listOf(winner.id), repository.observeOutings().first().map { it.id })
        val links = (placeVisitStore.load() as PlaceVisitLoadResult.Success).links
        val expectedPlace = "place-${winner.title.substringAfterLast(' ')}"
        assertEquals(expectedPlace, placeVisitStore.effectivePlaceId(links, winner.id, winner.updatedAt))
    }

    @Test
    fun activeOutingSurvivesClosingAndReopeningDatabase() = runBlocking {
        val active = repository.startOuting(OutingKind.FISHING, "Ночная рыбалка", 1_700_000_000_000, "Озеро", "Тихо")
        database.close()

        database = newDatabase()
        repository = JournalRepository(database, photoStore, placeVisitStore)
        val restored = database.journalDao().getOpenOuting()

        assertNotNull(restored)
        assertEquals(active.id, restored?.id)
        assertEquals(OutingStatus.ACTIVE, repository.observeOpenOuting().first()?.status)
    }

    @Test
    fun changingKindCannotHideExistingFishingResult() = runBlocking {
        val outing = repository.startOuting(OutingKind.FISHING, "Синтетическая рыбалка", 100, null, null)
        val event = repository.addEvent(outing.id, JournalEventDraft(JournalEventType.FISHING_RESULT, fishCount = 2),
            listOf(Uri.parse("content://test/photo/classification")))
        val dao = database.journalDao()
        val previous = dao.getOuting(outing.id)
        val photos = dao.getEventPhotos(event.id)
        assertEquals(1, photos.size)

        val rejected = runCatching {
            repository.updateOuting(outing.id, OutingKind.REST, "Другой тип", 100, null, null, null)
        }

        assertEquals("An incompatible kind must leave the outing intact", previous, dao.getOuting(outing.id))
        assertEquals(event, dao.getEvent(event.id))
        assertEquals(photos, dao.getEventPhotos(event.id))
        assertTrue(rejected.exceptionOrNull() is IllegalStateException)
    }

    @Test
    fun kindCanChangeWithOnlyNeutralNotes() = runBlocking {
        val outing = repository.startOuting(OutingKind.FISHING, "Синтетический выезд", 100, null, null)
        val event = repository.addEvent(outing.id, JournalEventDraft(JournalEventType.NOTE, title = "Заметка"))

        repository.updateOuting(outing.id, OutingKind.REST, "Отдых", 100, null, null, null)

        val dao = database.journalDao()
        assertEquals(OutingKind.REST, dao.getOuting(outing.id)?.kind)
        assertEquals(event, dao.getEvent(event.id))
    }

    @Test
    fun legacyMismatchRemainsEditableAndCanBeReclassifiedToMatch() = runBlocking {
        val outing = repository.startOuting(OutingKind.REST, "Строка старого формата", 100, null, null)
        val dao = database.journalDao()
        val oldEvent = JournalEventEntity(outingId = outing.id, type = JournalEventType.FISHING_RESULT, title = "Старый улов", fishCount = 2)
        dao.insertEvent(oldEvent)

        repository.updateOuting(outing.id, OutingKind.REST, "Обычная правка", 100, null, null, null)
        assertEquals("Обычная правка", dao.getOuting(outing.id)?.title)

        repository.updateOuting(outing.id, OutingKind.FISHING, "Поправлен тип", 100, null, null, null)
        assertEquals(OutingKind.FISHING, dao.getOuting(outing.id)?.kind)
        assertEquals(oldEvent, dao.getEvent(oldEvent.id))
    }

    @Test
    fun outingTypesEventsCompletionEditingAndPhotoRelationsWorkOffline() = runBlocking {
        val fishing = repository.startOuting(OutingKind.FISHING, "Спиннинг", 1_700_000_000_000, "Река", null)
        var catchEvent = repository.addEvent(
            fishing.id,
            JournalEventDraft(
                type = JournalEventType.FISHING_RESULT,
                fishSpecies = "Щука",
                fishCount = 2,
                fishWeight = 1.4,
                fishLength = 45.0,
                lure = "Воблер",
                tackle = "Спиннинг",
                comment = "Утренний клёв"
            ),
            listOf(Uri.parse("content://test/photo/one"))
        )
        var detail = repository.observeOutingWithEvents(fishing.id).first()
        assertEquals("Щука", detail?.events?.single()?.event?.fishSpecies)
        assertEquals(1, detail?.events?.single()?.photos?.size)
        val oldPhotoName = detail!!.events.single().photos.single().localFileName

        // Editing event fields and appending no image must keep the existing photo linked.
        catchEvent = catchEvent.copy(title = "Щучий выход")
        repository.updateEvent(catchEvent)
        detail = repository.observeOutingWithEvents(fishing.id).first()
        assertEquals("Щучий выход", detail?.events?.single()?.event?.title)
        assertEquals(oldPhotoName, detail?.events?.single()?.photos?.single()?.localFileName)

        repository.completeOuting(fishing.id, "Хорошее утро")
        repository.updateOuting(fishing.id, OutingKind.FISHING, "Рыбалка на реке", fishing.startedAt, "Большая река", "С берега", "Два улова")
        val completed = database.journalDao().getOuting(fishing.id)
        assertEquals(OutingStatus.COMPLETED, completed?.status)
        assertEquals("Два улова", completed?.finalComment)
        assertEquals("Большая река", completed?.place)

        val hunting = repository.startOuting(OutingKind.HUNTING, "Выезд в лес", 1_700_000_100_000, null, null)
        repository.addEvent(hunting.id, JournalEventDraft(type = JournalEventType.HUNT_OBSERVATION, animalSpecies = "Лось", huntOutcome = HuntOutcome.OBSERVATION))
        assertEquals(OutingKind.HUNTING, database.journalDao().getOuting(hunting.id)?.kind)
        assertEquals(1, repository.observeOutingWithEvents(hunting.id).first()?.events?.size)

        // Deleting the outing cascades the event/photo rows and removes private files.
        repository.deleteOuting(fishing.id)
        assertNull(database.journalDao().getOuting(fishing.id))
        assertTrue(photoStore.deleted.contains(oldPhotoName))
        assertFalse(database.journalDao().getEvents(fishing.id).isNotEmpty())
    }

    @Test
    fun sharedJournalMediaRemainsUntilLastReferenceIsDeleted() = runBlocking {
        val first = repository.startOuting(OutingKind.FISHING, "First", 100, null, null)
        val a = repository.addEvent(first.id, JournalEventDraft(type = JournalEventType.FISHING_RESULT),
            listOf(Uri.parse("content://test/photo/shared")))
        val photo = database.journalDao().getEventPhotos(a.id).single()
        repository.completeOuting(first.id, null)
        val second = repository.startOuting(OutingKind.FISHING, "Second", 200, null, null)
        val b = repository.addEvent(second.id, JournalEventDraft(type = JournalEventType.FISHING_RESULT))
        database.journalDao().insertPhotos(listOf(photo.copy(id = UUID.randomUUID().toString(), outingId = second.id, eventId = b.id)))
        repository.deleteEvent(a.id)
        assertFalse(photo.localFileName in photoStore.deleted)
        assertEquals(photo.localFileName, database.journalDao().getEventPhotos(b.id).single().localFileName)
        repository.deleteOuting(second.id)
        assertTrue(photo.localFileName in photoStore.deleted)
    }


    @Test
    fun cancelledAddAfterCopyRemovesTheOrphanWithoutCreatingAnEvent() = runBlocking {
        val outing = repository.startOuting(OutingKind.FISHING, "Outing", 100, null, null)
        photoStore.afterCopy = {
            currentCoroutineContext().cancel(CancellationException("cancel after copy"))
        }
        val operation = async {
            repository.addEvent(outing.id, JournalEventDraft(JournalEventType.FISHING_RESULT),
                listOf(Uri.parse("content://test/photo/new")))
        }
        assertEquals("cancel after copy", runCatching { operation.await() }.exceptionOrNull()?.message)
        assertTrue(database.journalDao().getEvents(outing.id).isEmpty())
        assertEquals(setOf("test-1.jpg"), photoStore.deleted)
    }

    @Test
    fun cancelledUpdateAfterCopyRemovesOnlyUnreferencedFiles() = runBlocking {
        val outing = repository.startOuting(OutingKind.FISHING, "Outing", 100, null, null)
        val event = repository.addEvent(outing.id, JournalEventDraft(JournalEventType.FISHING_RESULT),
            listOf(Uri.parse("content://test/photo/existing")))
        val originalPhoto = database.journalDao().getEventPhotos(event.id).single()
        photoStore.nextFileName = originalPhoto.localFileName
        photoStore.afterCopy = { photo ->
            if (photo.localFileName != originalPhoto.localFileName) {
                currentCoroutineContext().cancel(CancellationException("cancel after second copy"))
            }
        }

        val operation = async {
            repository.updateEvent(event.copy(title = "Not committed"),
                listOf(Uri.parse("content://test/photo/shared"), Uri.parse("content://test/photo/new")))
        }
        assertEquals("cancel after second copy", runCatching { operation.await() }.exceptionOrNull()?.message)
        assertEquals(event, database.journalDao().getEvent(event.id))
        assertEquals(listOf(originalPhoto), database.journalDao().getEventPhotos(event.id))
        assertEquals(setOf("test-3.jpg"), photoStore.deleted)
    }

    @Test
    fun failedTransactionRemovesOnlyUnreferencedFilesAndKeepsTheOriginalFailure() = runBlocking {
        val outing = repository.startOuting(OutingKind.FISHING, "Outing", 100, null, null)
        val event = repository.addEvent(outing.id, JournalEventDraft(JournalEventType.FISHING_RESULT),
            listOf(Uri.parse("content://test/photo/existing")))
        val originalPhoto = database.journalDao().getEventPhotos(event.id).single()
        photoStore.nextFileName = originalPhoto.localFileName

        val failure = runCatching {
            repository.addEvent("missing-outing", JournalEventDraft(JournalEventType.FISHING_RESULT),
                listOf(Uri.parse("content://test/photo/shared"), Uri.parse("content://test/photo/new")))
        }.exceptionOrNull()

        assertTrue(failure is IllegalArgumentException)
        assertEquals("Выезд не найден.", failure?.message)
        assertEquals(listOf(originalPhoto), database.journalDao().getEventPhotos(event.id))
        assertEquals(setOf("test-3.jpg"), photoStore.deleted)
    }


    @Test
    fun rolledBackPhotoInsertKeepsOriginalErrorAndAttemptsRemainingOrphanDeletes() = runBlocking {
        val outing = repository.startOuting(OutingKind.FISHING, "Outing", 100, null, null)
        val event = repository.addEvent(outing.id, JournalEventDraft(JournalEventType.FISHING_RESULT),
            listOf(Uri.parse("content://test/photo/existing")))
        val originalPhoto = database.journalDao().getEventPhotos(event.id).single()
        database.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER reject_test_journal_photo BEFORE INSERT ON journal_photos " +
                "BEGIN SELECT RAISE(ABORT, 'forced_journal_photo_insert_failure'); END"
        )
        val cleanupError = IOException("forced orphan delete failure")
        photoStore.beforeDelete = { name -> if (name == "test-2.jpg") throw cleanupError }

        val failure = runCatching {
            repository.updateEvent(event.copy(title = "Must roll back"),
                listOf(Uri.parse("content://test/photo/new-one"), Uri.parse("content://test/photo/new-two")))
        }.exceptionOrNull()

        assertTrue("Expected a SQLite write failure but got: $failure", failure is SQLiteException)
        assertTrue(
            "Expected the suppressed cleanup error on $failure; actual: ${failure?.suppressed?.toList()}",
            failure?.suppressed?.any { it is IOException && it.message == cleanupError.message } == true
        )
        assertEquals(event, database.journalDao().getEvent(event.id))
        assertEquals(listOf(originalPhoto), database.journalDao().getEventPhotos(event.id))
        assertEquals(setOf("test-3.jpg"), photoStore.deleted)
    }

    @Test
    fun editingEventCannotMoveItToAnotherOutingOrRecreateDeletedEvent() = runBlocking {
        val first = repository.startOuting(OutingKind.FISHING, "First", 100, null, null)
        val event = repository.addEvent(first.id, JournalEventDraft(type = JournalEventType.FISHING_RESULT),
            listOf(Uri.parse("content://test/photo/one")))
        repository.completeOuting(first.id, null)
        val second = repository.startOuting(OutingKind.FISHING, "Second", 200, null, null)
        assertTrue(runCatching { repository.updateEvent(event.copy(outingId = second.id)) }.isFailure)
        assertEquals(first.id, database.journalDao().getEvents(first.id).single().outingId)
        assertEquals(first.id, database.journalDao().getEventPhotos(event.id).single().outingId)
        assertTrue(database.journalDao().getEvents(second.id).isEmpty())
        repository.deleteEvent(event.id)
        assertTrue(runCatching { repository.updateEvent(event.copy(title = "stale")) }.isFailure)
        assertTrue(database.journalDao().getEvents(first.id).isEmpty())
    }

    @Test
    fun savedPlaceLinksSurviveOutingEditsAndMultipleVisits_butDeletedOutingsLeaveNoHistory() = runBlocking {
        val stablePlaceId = "stable-place-id"
        val first = repository.startOuting(OutingKind.FISHING, "Первый выезд", 1_700_000_000_000, null, null, stablePlaceId)
        repository.completeOuting(first.id, null)
        val second = repository.startOuting(OutingKind.HUNTING, "Второй выезд", 1_700_000_100_000, null, null, stablePlaceId)
        repository.completeOuting(second.id, null)

        val beforeDelete = (placeVisitStore.load() as PlaceVisitLoadResult.Success).links
        assertEquals(stablePlaceId, placeVisitStore.effectivePlaceId(beforeDelete, first.id, database.journalDao().getOuting(first.id)!!.updatedAt))
        assertEquals(stablePlaceId, placeVisitStore.effectivePlaceId(beforeDelete, second.id, database.journalDao().getOuting(second.id)!!.updatedAt))

        repository.deleteOuting(first.id)
        val remaining = (placeVisitStore.load() as PlaceVisitLoadResult.Success).links
        val liveVersions = listOfNotNull(database.journalDao().getOuting(first.id), database.journalDao().getOuting(second.id))
            .associate { it.id to it.updatedAt }
        assertEquals(listOf(second.id), placeVisitStore.linkedOutingIds(remaining, stablePlaceId, setOf(stablePlaceId), liveVersions))

        val legacyOuting = repository.startOuting(OutingKind.FISHING, "Старая запись без связи", 1_700_000_200_000, null, null)
        assertNull(placeVisitStore.effectivePlaceId(remaining, legacyOuting.id, legacyOuting.updatedAt))
    }

    @Test
    fun corruptedVisitStoreRejectsOnlyTheRequestedLinkAndDoesNotCreatePartialOuting() = runBlocking {
        val existing = repository.startOuting(OutingKind.FISHING, "Существующий выезд", 1_699_999_000_000, null, null)
        repository.completeOuting(existing.id, null)
        val prefs = context.getSharedPreferences(PlaceVisitStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val damaged = "not a link document"
        prefs.edit().putString("link_v1:outing:pendingAt", damaged).commit()

        val failure = runCatching {
            repository.startOuting(OutingKind.FISHING, "Не должно сохраниться частично", 1_700_000_000_000, null, null, "place-id")
        }.exceptionOrNull()

        assertNotNull(failure)
        assertNull(database.journalDao().getOpenOuting())
        assertEquals(existing.id, database.journalDao().getOuting(existing.id)?.id)
        assertEquals(damaged, prefs.getString("link_v1:outing:pendingAt", null))
    }

    @Test
    fun journalCreatesAndReadsOutingsWithoutInternetPermission() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).denyPermissions(Manifest.permission.INTERNET)
        assertEquals(PackageManager.PERMISSION_DENIED, app.checkSelfPermission(Manifest.permission.INTERNET))

        val outing = repository.startOuting(OutingKind.REST, "Автономный выезд", 1_700_000_000_000, null, null)
        assertEquals(outing.id, repository.observeOpenOuting().first()?.id)
        repository.completeOuting(outing.id, null)
        assertEquals(OutingStatus.COMPLETED, repository.observeOutings().first().single().status)
    }

    @Test
    fun firstRoomOpenImportsPreviousSharedPreferencesJournalWithoutDeletingIt() = runBlocking {
        val prefs = context.getSharedPreferences("dikora_local", Context.MODE_PRIVATE)
        val oldJson = """[{"id":"legacy-1","title":"Старый выезд","kind":"HUNTING","createdAt":1700000000000}]"""
        prefs.edit().putString("journal_entries", oldJson).commit()

        val imported = database.journalDao().getOuting("legacy-1")
        assertNotNull(imported)
        assertEquals(OutingKind.HUNTING, imported?.kind)
        assertEquals(OutingStatus.COMPLETED, imported?.status)
        assertEquals(oldJson, prefs.getString("journal_entries", null))
    }

    @Test
    fun deletingPlannerPlanPreservesRealJournalOutingAndMapLink() = runBlocking {
        val prefs = context.getSharedPreferences(SharedPreferencesPlannerStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        try {
            val planner = PlannerRepository(SharedPreferencesPlannerStorage(context))
            val plan = planner.save(PlannerPlanDraft(
                title = "План", type = PlannerTripType.FISHING,
                startsAt = 1_700_000_000_000L, durationMinutes = 60,
                placeId = "place-1", notes = "", goals = "",
                status = PlannerStatus.DRAFT, gearKitIds = emptySet()
            )).getOrThrow()
            val outing = repository.startOuting(OutingKind.FISHING, "Выезд", plan.startsAt, null, null, "place-1")
            planner.linkOuting(plan.id, outing.id).getOrThrow()
            planner.linkOuting(plan.id, outing.id).getOrThrow()
            assertEquals(listOf(outing.id), (planner.load() as PlannerLoadResult.Success).plans.single().linkedOutingIds)
            planner.deletePlan(plan.id).getOrThrow()
            assertTrue((planner.load() as PlannerLoadResult.Success).plans.isEmpty())
            val restored = database.journalDao().getOuting(outing.id)
            assertEquals(outing, restored)
            val links = (placeVisitStore.load() as PlaceVisitLoadResult.Success).links
            assertEquals("place-1", placeVisitStore.effectivePlaceId(links, outing.id, outing.updatedAt))
        } finally {
            prefs.edit().clear().commit()
        }
    }

    private fun newDatabase(): JournalDatabase = JournalDatabase.create(context, databaseName)

    private class FakePhotoStore : JournalPhotoStore {
        private var next = 0
        val deleted = mutableSetOf<String>()
        var nextFileName: String? = null
        var beforeDelete: (String) -> Unit = {}
        var afterCopy: suspend (StoredJournalPhoto) -> Unit = {}
        private val directory = File(System.getProperty("java.io.tmpdir"), "dikora-test-photos").apply { mkdirs() }

        override suspend fun copyIntoPrivateStorage(uri: Uri): StoredJournalPhoto {
            next += 1
            val photo = StoredJournalPhoto(nextFileName ?: "test-$next.jpg", "image/jpeg")
            nextFileName = null
            afterCopy(photo)
            return photo
        }

        override fun delete(localFileName: String) {
            beforeDelete(localFileName)
            deleted += localFileName
        }
        override fun file(localFileName: String): File = File(directory, localFileName)
    }
}
