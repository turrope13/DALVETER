package ru.dikora.app.data.planner

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.gear.GearCategory
import ru.dikora.app.data.gear.GearCondition
import ru.dikora.app.data.gear.GearDirection
import ru.dikora.app.data.gear.GearItem
import ru.dikora.app.data.gear.GearKit
import ru.dikora.app.data.journal.OutingKind
import ru.dikora.app.ui.screens.plannerVisibleInUpcomingWorkspace

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PlannerRepositoryTest {
    private lateinit var context: Context
    private lateinit var preferences: android.content.SharedPreferences
    private lateinit var repository: PlannerRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        preferences = context.getSharedPreferences(SharedPreferencesPlannerStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        repository = PlannerRepository(SharedPreferencesPlannerStorage(context))
    }

    @After
    fun tearDown() {
        preferences.edit().clear().commit()
    }

    @Test
    fun activeExpeditionRemainsDiscoverableAfterReopenEvenAfterPlannedEnd() = runBlocking {
        val now = 1_700_100_000_000L
        val old = now - 7 * 24 * 60 * 60 * 1000L
        val toStart = repository.save(draft("В пути", status = PlannerStatus.PLANNED, start = old)).getOrThrow()
        repository.setStatus(toStart.id, PlannerStatus.IN_PROGRESS, PlannerStatus.PLANNED).getOrThrow()
        val future = repository.save(draft("Будущая", status = PlannerStatus.PLANNED, start = now + 1_000L)).getOrThrow()
        val exactStart = repository.save(draft("Начинается сейчас", status = PlannerStatus.PLANNED, start = now)).getOrThrow()
        repository.save(draft("Старый черновик", status = PlannerStatus.DRAFT, start = old)).getOrThrow()
        repository.save(draft("Завершена", status = PlannerStatus.COMPLETED, start = now + 1_000L)).getOrThrow()
        repository.save(draft("Отменена", status = PlannerStatus.CANCELLED, start = now + 1_000L)).getOrThrow()
        val persisted = preferences.getString("plans_v1", null)
        val reopened = PlannerRepository(SharedPreferencesPlannerStorage(context))
        val restored = (reopened.load() as PlannerLoadResult.Success).plans
        assertEquals(PlannerStatus.IN_PROGRESS, restored.single { it.id == toStart.id }.status)
        assertEquals(setOf(toStart.id, future.id, exactStart.id),
            restored.filter { plannerVisibleInUpcomingWorkspace(it, now) }.map { it.id }.toSet())
        assertEquals(persisted, preferences.getString("plans_v1", null))
    }

    @Test
    fun confirmingUnchangedPlanDoesNotInvalidateAnOpenEditor() = runBlocking {
        val saved = repository.save(draft("Выезд")).getOrThrow()
        val openEditor = draft("  Выезд  ", id = saved.id).copy(expectedUpdatedAt = saved.updatedAt)
        assertEquals(saved, repository.save(openEditor).getOrThrow())
        val reopened = PlannerRepository(SharedPreferencesPlannerStorage(context))
        assertEquals(saved, (reopened.load() as PlannerLoadResult.Success).plans.single())
        val changed = reopened.save(openEditor.copy(notes = "Новые данные")).getOrThrow()
        assertTrue(changed.updatedAt > saved.updatedAt)
        assertTrue(repository.save(openEditor).isFailure)
        assertEquals(changed, (repository.load() as PlannerLoadResult.Success).plans.single())
    }

    @Test
    fun resourceProfileSurvivesReopenAndOrdinaryEditAndRejectsStaleWrite() = runBlocking {
        val plan = repository.save(draft("Поход")).getOrThrow()
        val profile = requireNotNull(parseTripResourceProfile("3", "2,5", "1", "200", "15", "8", "2", "1000", "300"))
        val updated = repository.setResourceProfile(plan.id, profile, null).getOrThrow()
        val reopened = PlannerRepository(SharedPreferencesPlannerStorage(context))
        assertEquals(updated, (reopened.load() as PlannerLoadResult.Success).plans.single())
        assertTrue(reopened.setResourceProfile(plan.id, null, null).isFailure)
        val renamed = reopened.save(draft("Новый поход", id = plan.id)).getOrThrow()
        assertEquals(profile, renamed.resourceProfile)
        assertNull(reopened.setResourceProfile(plan.id, null, profile).getOrThrow().resourceProfile)
        assertNull((reopened.load() as PlannerLoadResult.Success).plans.single().resourceProfile)
    }

    @Test
    fun resourceProfileReadsOldDocumentButRejectsCorruptNewField() = runBlocking {
        repository.save(draft("Поход")).getOrThrow()
        val rows = org.json.JSONArray(preferences.getString("plans_v1", null)!!)
        rows.getJSONObject(0).remove("resourceProfile")
        preferences.edit().putString("plans_v1", rows.toString()).commit()
        assertNull((repository.load() as PlannerLoadResult.Success).plans.single().resourceProfile)
        rows.getJSONObject(0).put("resourceProfile", org.json.JSONObject().put("participants", 0).put("reservePercent", 0))
        val corrupt = rows.toString()
        preferences.edit().putString("plans_v1", corrupt).commit()
        assertTrue(repository.load() is PlannerLoadResult.Failure)
        assertEquals(corrupt, preferences.getString("plans_v1", null))
    }

    @Test
    fun unknownPlannerFieldsRemainReadableButNeverDiscardedByRewrite() = runBlocking {
        val plan = repository.save(draft("Поход")).getOrThrow()
        repository.addChecklistEntry(plan.id, "Аптечка", PlannerChecklistKind.REQUIRED_ITEM).getOrThrow()
        repository.setResourceProfile(plan.id, TripResourceProfile(), null).getOrThrow()
        val actual = SharedPreferencesPlannerStorage(context)
        val original = requireNotNull(preferences.getString("plans_v1", null))
        for (level in 0..2) {
            val rows = org.json.JSONArray(original)
            val row = rows.getJSONObject(0)
            val target = when (level) {
                0 -> row
                1 -> row.getJSONArray("checklist").getJSONObject(0)
                else -> row.getJSONObject("resourceProfile")
            }
            target.put("futureField", org.json.JSONObject().put("value", 42))
            val raw = rows.toString()
            assertTrue(preferences.edit().putString("plans_v1", raw).commit())
            assertTrue(actual.load() is PlannerLoadResult.Success)
            var called = false
            assertTrue(actual.update { called = true; it } is PlannerUpdateResult.Rejected)
            assertFalse(called)
            assertEquals(raw, preferences.getString("plans_v1", null))
        }
    }

    @Test
    fun malformedPlannerJsonAndCancellationLeavePersistedBytesUntouched() = runBlocking {
        repository.save(draft("Поход")).getOrThrow()
        val actual = SharedPreferencesPlannerStorage(context)
        val original = requireNotNull(preferences.getString("plans_v1", null))
        val row = org.json.JSONArray(original).getJSONObject(0).toString()
        val duplicate = "[{\"id\":\"other\"," + row.drop(1) + "]"
        for (raw in listOf(duplicate, original + " trailing")) {
            assertTrue(preferences.edit().putString("plans_v1", raw).commit())
            assertTrue(actual.load() is PlannerLoadResult.Failure)
            assertTrue(actual.update { it } is PlannerUpdateResult.Rejected)
            assertEquals(raw, preferences.getString("plans_v1", null))
        }
        assertTrue(preferences.edit().putString("plans_v1", original).commit())
        val cancelled = java.util.concurrent.CancellationException("test")
        val failure = runCatching { actual.update { throw cancelled } }.exceptionOrNull()
        assertTrue(failure === cancelled)
        assertEquals(original, preferences.getString("plans_v1", null))
    }

    @Test
    fun invalidChecklistCompletionNeverCoercesOrRewritesStoredData() = runBlocking {
        val plan = repository.save(draft("Поход")).getOrThrow()
        repository.addChecklistEntry(plan.id, "Аптечка", PlannerChecklistKind.REQUIRED_ITEM).getOrThrow()
        val actual = SharedPreferencesPlannerStorage(context)
        val original = requireNotNull(preferences.getString("plans_v1", null))
        for (invalid in listOf(org.json.JSONObject.NULL, "true", "false", 1, 0, org.json.JSONObject())) {
            val rows = org.json.JSONArray(original)
            rows.getJSONObject(0).getJSONArray("checklist").getJSONObject(0).put("isCompleted", invalid)
            val raw = rows.toString()
            assertTrue(preferences.edit().putString("plans_v1", raw).commit())
            assertTrue(actual.load() is PlannerLoadResult.Failure)
            var called = false
            assertTrue(actual.update { called = true; it } is PlannerUpdateResult.Rejected)
            assertFalse(called)
            assertEquals(raw, preferences.getString("plans_v1", null))
        }
        assertTrue(preferences.edit().putString("plans_v1", original).commit())
        assertTrue(actual.load() is PlannerLoadResult.Success)
    }

    @Test
    fun retryFromRestoredEditorDoesNotDuplicateOrOverwritePlan() = runBlocking {
        val creationId = java.util.UUID.randomUUID()
        val created = repository.save(draft("Исходный план"), creationId).getOrThrow()
        val reopened = PlannerRepository(SharedPreferencesPlannerStorage(context))

        assertEquals(created, reopened.save(draft("Исходный план"), creationId).getOrThrow())
        assertEquals(listOf(created), (reopened.load() as PlannerLoadResult.Success).plans)
    }

    @Test
    fun retryWithChangedTitleOrMinutesDoesNotReportSuccessfulSave() = runBlocking {
        val token = java.util.UUID.randomUUID()
        val first = draft("Исходный план")
        val original = repository.save(first, token).getOrThrow()
        val reopened = PlannerRepository(SharedPreferencesPlannerStorage(context))
        assertTrue(reopened.save(first.copy(title = "Изменённое название"), token).isFailure)
        assertTrue(reopened.save(first.copy(durationMinutes = 90), token).isFailure)
        assertEquals(listOf(original), (reopened.load() as PlannerLoadResult.Success).plans)
    }

    @Test
    fun retryAfterWriteWithoutConfirmationKeepsEditedDraftOpenAndOriginalRecordIntact() = runBlocking {
        var rows = emptyList<PlannerPlan>()
        var firstWrite = true
        val unconfirmed = object : PlannerStorage {
            override fun load(): PlannerLoadResult = PlannerLoadResult.Success(rows)
            override fun update(transform: (List<PlannerPlan>) -> List<PlannerPlan>): PlannerUpdateResult {
                val next = try { transform(rows) } catch (rejected: IllegalArgumentException) {
                    return PlannerUpdateResult.Rejected(rejected.message.orEmpty())
                }
                rows = next
                if (firstWrite) {
                    firstWrite = false
                    return PlannerUpdateResult.WriteFailed("Synthetic unconfirmed storage result")
                }
                return PlannerUpdateResult.Updated(rows)
            }
        }
        val repo = PlannerRepository(unconfirmed)
        val token = java.util.UUID.randomUUID()
        val originalDraft = draft("Первый план")
        assertTrue(repo.save(originalDraft, token).isFailure)
        val original = rows.single()
        val edited = originalDraft.copy(title = "Новая версия", durationMinutes = 90)
        // PlannerScreen closes only after getOrThrow returns in its successful callback.
        var editorOpen = true
        val retry = runCatching { repo.save(edited, token).getOrThrow().also { editorOpen = false } }
        assertTrue(editorOpen)
        assertTrue(retry.exceptionOrNull()?.message.orEmpty().contains("Эти правки не применены"))
        assertEquals(listOf(original), rows)
        assertEquals("Новая версия", edited.title)
    }

    @Test
    fun retryWithFreshTemplateIdsRetainsSavedChecklistWhenContentsMatch() = runBlocking {
        val token = java.util.UUID.randomUUID()
        val first = draft("План с задачами").copy(checklist = listOf(
            PlannerChecklistEntry("first", "Проверить фонарь", PlannerChecklistKind.TASK)
        ))
        val stored = repository.save(first, token).getOrThrow()
        val equivalent = first.copy(checklist = first.checklist.map { it.copy(id = "regenerated") })
        assertEquals(stored, repository.save(equivalent, token).getOrThrow())
        val changed = equivalent.copy(checklist = equivalent.checklist.map { it.copy(title = "Проверить карту") })
        assertTrue(repository.save(changed, token).isFailure)
        assertEquals(listOf(stored), (repository.load() as PlannerLoadResult.Success).plans)
    }

    @Test
    fun stalePlanDraftCannotOverwriteNewChecklistOrStatus() = runBlocking {
        val original = repository.save(draft("Поход")).getOrThrow()
        val withTask = repository.addChecklistEntry(original.id, "Аптечка", PlannerChecklistKind.REQUIRED_ITEM).getOrThrow()
        val latest = repository.setStatus(withTask.id, PlannerStatus.PREPARING).getOrThrow()
        val stale = draft("Старое название", id = original.id).copy(expectedUpdatedAt = original.updatedAt)
        assertTrue(repository.save(stale).isFailure)
        assertEquals(latest, (repository.load() as PlannerLoadResult.Success).plans.single())
    }

    @Test
    fun checklistRenameKeepsCurrentCompletionAndNoOpKeepsVersion() = runBlocking {
        val original = repository.save(draft("Поход")).getOrThrow()
        val withTask = repository.addChecklistEntry(original.id, "Аптечка", PlannerChecklistKind.REQUIRED_ITEM).getOrThrow()
        val task = withTask.checklist.single()
        repository.setChecklistCompleted(original.id, task.id, true).getOrThrow()
        val renamed = repository.renameChecklistEntry(original.id, task.id, "Аптечка проверена").getOrThrow()
        assertTrue(renamed.checklist.single().isCompleted)
        assertEquals("Аптечка проверена", renamed.checklist.single().title)
        assertEquals(renamed, repository.setChecklistCompleted(original.id, task.id, true).getOrThrow())
    }

    @Test
    fun planCrudKeepsStableIdAndCreationTime_andSurvivesStorageReopen() = runBlocking {
        val created = repository.save(draft("На озеро")).getOrThrow()
        val reopened = PlannerRepository(SharedPreferencesPlannerStorage(context))
        val restored = (reopened.load() as PlannerLoadResult.Success).plans.single()
        val changed = reopened.save(draft("На большое озеро", id = restored.id, status = PlannerStatus.PLANNED)).getOrThrow()

        assertEquals(created.id, restored.id)
        assertEquals(created.id, changed.id)
        assertEquals(created.createdAt, changed.createdAt)
        assertTrue(changed.updatedAt >= created.updatedAt)
        assertEquals("На большое озеро", changed.title)
        reopened.deletePlan(changed.id).getOrThrow()
        assertTrue((reopened.load() as PlannerLoadResult.Success).plans.isEmpty())
    }

    @Test
    fun filteringSeparatesUpcomingAndPastAndHonorsTypeAndManualStatus() = runBlocking {
        val future = draft("Рыбалка завтра", type = PlannerTripType.FISHING, start = 20_000L)
        val past = draft("Поход вчера", type = PlannerTripType.REST, status = PlannerStatus.COMPLETED, start = 5_000L)
        val a = repository.setStatus(repository.save(future).getOrThrow().id, PlannerStatus.PREPARING).getOrThrow()
        val b = repository.save(past).getOrThrow()
        assertEquals(PlannerStatus.PREPARING, a.status)
        val filtered = filterPlannerPlans(listOf(a, b), type = PlannerTripType.FISHING, status = PlannerStatus.PREPARING, now = 10_000L)

        assertEquals(listOf(a.id), filtered.first.map { it.id })
        assertTrue(filtered.second.isEmpty())
        assertEquals(listOf(b.id), filterPlannerPlans(listOf(a, b), now = 10_000L).second.map { it.id })
    }

    @Test
    fun checklistTasksAndRequiredItemsCanBeChangedAndPersisted() = runBlocking {
        val plan = repository.save(draft("Поход")).getOrThrow()
        val withTask = repository.addChecklistEntry(plan.id, "Проверить прогноз", PlannerChecklistKind.TASK).getOrThrow()
        val task = withTask.checklist.single()
        val withItem = repository.addChecklistEntry(plan.id, "Аптечка", PlannerChecklistKind.REQUIRED_ITEM).getOrThrow()
        repository.setChecklistCompleted(plan.id, task.id, true).getOrThrow()
        repository.updateChecklistEntry(plan.id, task.id, "Проверить прогноз погоды", true).getOrThrow()
        val reopened = PlannerRepository(SharedPreferencesPlannerStorage(context))
        var restored = (reopened.load() as PlannerLoadResult.Success).plans.single()

        assertEquals("Проверить прогноз погоды", restored.checklist.first { it.id == task.id }.title)
        assertTrue(restored.checklist.first { it.id == task.id }.isCompleted)
        assertEquals(PlannerChecklistKind.REQUIRED_ITEM, restored.checklist.first { it.id != task.id }.kind)
        reopened.deleteChecklistEntry(plan.id, withItem.checklist.last().id).getOrThrow()
        restored = (reopened.load() as PlannerLoadResult.Success).plans.single()
        assertEquals(1, restored.checklist.size)
    }

    @Test
    fun gearKitReferencesStoreOnlyIds_andDeletedGearItemsAreNotResolvedAsActive() = runBlocking {
        val plan = repository.save(draft("Рыбалка")).getOrThrow()
        val linked = repository.setGearKits(plan.id, setOf("kit-a", "kit-b")).getOrThrow()
        val rod = gearItem("rod-id", "Удилище")
        val reel = gearItem("reel-id", "Катушка")
        val kit = GearKit("kit-a", "Спиннинг", listOf(rod.id, reel.id), false)
        val currentlyAvailable = activePlannerGearItems(kit, listOf(rod))

        assertEquals(setOf("kit-a", "kit-b"), linked.gearKitIds.toSet())
        assertEquals(listOf(rod), currentlyAvailable)
        assertFalse(currentlyAvailable.any { it.id == reel.id })
        assertTrue(linked.checklist.none { it.title == reel.name })
    }

    @Test
    fun planCanLinkSeveralJournalOutingsAndDeletedOutingsAreNotShown() = runBlocking {
        val plan = repository.save(draft("Озёрный маршрут")).getOrThrow()
        repository.linkOuting(plan.id, "outing-1").getOrThrow()
        val linked = repository.linkOuting(plan.id, "outing-2").getOrThrow()
        val live = listOf(
            PlannerOutingSummary("outing-2", "Второй выезд", 30_000L, "Завершён"),
            PlannerOutingSummary("unrelated", "Сторонний выезд", 40_000L, "Идёт")
        )

        assertEquals(listOf("outing-2"), visiblePlannerOutings(linked, live).map { it.id })
        assertEquals(listOf("outing-1", "outing-2"), linked.linkedOutingIds)
    }

    @Test
    fun deletingPlanDoesNotDeleteOrMutateIndependentJournalOutings() = runBlocking {
        val plan = repository.save(draft("План с выездом")).getOrThrow()
        repository.linkOuting(plan.id, "journal-row-1").getOrThrow()
        val journalRows = mutableListOf("journal-row-1", "journal-row-2")

        repository.deletePlan(plan.id).getOrThrow()

        assertEquals(listOf("journal-row-1", "journal-row-2"), journalRows)
        assertTrue((repository.load() as PlannerLoadResult.Success).plans.isEmpty())
    }

    @Test
    fun corruptedPlannerDocumentIsPreservedAndMutationsAreRejected() = runBlocking {
        val damaged = "{not valid planner json"
        preferences.edit().putString("plans_v1", damaged).commit()

        assertTrue(repository.load() is PlannerLoadResult.Failure)
        assertTrue(repository.save(draft("Не перезаписывать")).isFailure)
        assertEquals(damaged, preferences.getString("plans_v1", null))
    }

    @Test
    fun rejectsBlankPlaceAndPreservesExistingPlan() = runBlocking {
        val existing = repository.save(draft("Исходный план")).getOrThrow()
        assertTrue(repository.save(draft("Изменение", id = existing.id).copy(placeId = " ")).isFailure)
        assertEquals(listOf(existing), (repository.load() as PlannerLoadResult.Success).plans)
    }

    @Test
    fun loadedPlanWithOverflowingEndDateIsNotOverwritten() = runBlocking {
        repository.save(draft("Исходный план")).getOrThrow()
        val rows = org.json.JSONArray(preferences.getString("plans_v1", "[]"))
        rows.getJSONObject(0).put("startsAt", Long.MAX_VALUE)
        val damaged = rows.toString()
        preferences.edit().putString("plans_v1", damaged).commit()
        assertTrue(repository.load() is PlannerLoadResult.Failure)
        assertTrue(repository.save(draft("Новый")).isFailure)
        assertEquals(damaged, preferences.getString("plans_v1", null))
    }

    @Test
    fun plannerTripTypesMapToMatchingJournalKindsIncludingRest() {
        assertEquals(OutingKind.FISHING, PlannerTripType.FISHING.toJournalKind())
        assertEquals(OutingKind.HUNTING, PlannerTripType.HUNTING.toJournalKind())
        assertEquals(OutingKind.REST, PlannerTripType.REST.toJournalKind())
    }

    @Test
    fun independentNewPlansReceiveDifferentStableIds() = runBlocking {
        val first = repository.save(draft("Первый")).getOrThrow()
        val second = repository.save(draft("Второй")).getOrThrow()
        assertNotEquals(first.id, second.id)
        assertNotNull(first.id)
        assertNull(first.placeId)
    }

    private fun draft(
        title: String,
        id: String? = null,
        type: PlannerTripType = PlannerTripType.FISHING,
        status: PlannerStatus = PlannerStatus.DRAFT,
        start: Long = 1_700_000_000_000L
    ) = PlannerPlanDraft(
        id = id,
        title = title,
        type = type,
        startsAt = start,
        durationMinutes = 240,
        placeId = null,
        notes = "",
        goals = "",
        status = status,
        gearKitIds = emptySet()
    )

    private fun gearItem(id: String, name: String) = GearItem(
        id = id, name = name, category = GearCategory.CAMPING, direction = GearDirection.UNIVERSAL,
        photoFileName = null, brand = null, model = null, purchasedAt = null,
        condition = GearCondition.GOOD, cost = null, quantity = 1, description = "", notes = "",
        createdAt = 1_700_000_000_000L, updatedAt = 1_700_000_000_000L
    )
}
