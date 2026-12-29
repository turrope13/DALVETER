package ru.dikora.app.data.gear

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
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
import org.robolectric.annotation.Config
import ru.dikora.app.data.planner.PlannerRepository
import ru.dikora.app.data.planner.SharedPreferencesPlannerStorage
import ru.dikora.app.data.planner.PlannerPlanDraft
import ru.dikora.app.data.planner.PlannerTripType
import ru.dikora.app.data.planner.PlannerStatus
import ru.dikora.app.data.planner.PlannerLoadResult
import ru.dikora.app.data.planner.activePlannerGearItems
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GearRepositoryTest {
    private lateinit var context: Context
    private lateinit var storage: MemoryGearStorage
    private lateinit var photos: FakeGearPhotoStorage
    private lateinit var repository: GearRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(SharedPreferencesGearStorage.PREFERENCES_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        storage = MemoryGearStorage()
        photos = FakeGearPhotoStorage()
        repository = GearRepository(storage, photos)
    }

    @After
    fun tearDown() {
        context.getSharedPreferences(SharedPreferencesGearStorage.PREFERENCES_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun sharedPreferencesGearSnapshotSurvivesRepositoryRecreation() = runBlocking {
        val first = GearRepository(SharedPreferencesGearStorage(context), photos)
        val saved = first.saveItem(draft(name = "Палатка", direction = GearDirection.UNIVERSAL, category = GearCategory.CAMPING), emptySet()).getOrThrow().item
        val reopened = GearRepository(SharedPreferencesGearStorage(context), photos)
        val snapshot = (reopened.load() as GearLoadResult.Success).snapshot

        assertEquals(saved.id, snapshot.items.single().id)
        assertEquals("Палатка", snapshot.items.single().name)
        assertEquals(4, snapshot.kits.size)
    }

    @Test
    fun persistedCareSurvivesReopeningAndLegacyEdit() = runBlocking {
        val care = GearCare(850, java.time.LocalDate.parse("2028-03-01"), java.time.LocalDate.parse("2027-01-02"))
        val first = GearRepository(SharedPreferencesGearStorage(context), photos)
        val saved = first.saveItem(draft(name = "Рюкзак").copy(care = care), emptySet()).getOrThrow().item
        val reopened = GearRepository(SharedPreferencesGearStorage(context), photos)
        assertEquals(care, (reopened.load() as GearLoadResult.Success).snapshot.items.single().care)
        val edited = reopened.saveItem(draft(id = saved.id, name = "Рюкзак 2"), emptySet()).getOrThrow().item
        assertEquals(care, edited.care)
        val prefs = context.getSharedPreferences(SharedPreferencesGearStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val root = org.json.JSONObject(prefs.getString("snapshot_v1", null)!!)
        val row = root.getJSONArray("items").getJSONObject(0)
        assertEquals(care, readGearCare(row))
        row.remove("unitGrams"); row.remove("expiresOn"); row.remove("serviceOn")
        assertTrue(prefs.edit().putString("snapshot_v1", root.toString()).commit())
        assertEquals(GearCare(), (reopened.load() as GearLoadResult.Success).snapshot.items.single().care)
        row.put("unitGrams", "bad")
        val bad = root.toString()
        assertTrue(prefs.edit().putString("snapshot_v1", bad).commit())
        assertTrue(reopened.load() is GearLoadResult.Failure)
        assertEquals(bad, prefs.getString("snapshot_v1", null))
    }

    @Test
    fun unknownGearFieldsAreReadableButNeverDiscardedByRewrite() = runBlocking {
        val actual = SharedPreferencesGearStorage(context)
        val repo = GearRepository(actual, photos)
        repo.saveItem(draft(name = "Компас"), emptySet()).getOrThrow()
        val prefs = context.getSharedPreferences(SharedPreferencesGearStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val original = requireNotNull(prefs.getString("snapshot_v1", null))
        for (level in 0..2) {
            val root = org.json.JSONObject(original)
            val target = when (level) {
                0 -> root
                1 -> root.getJSONArray("items").getJSONObject(0)
                else -> root.getJSONArray("kits").getJSONObject(0)
            }
            target.put("futureField", org.json.JSONObject().put("value", 42))
            val raw = root.toString()
            assertTrue(prefs.edit().putString("snapshot_v1", raw).commit())
            assertTrue(actual.load() is GearLoadResult.Success)
            var called = false
            assertTrue(actual.update { called = true; it } is GearUpdateResult.Rejected)
            assertFalse(called)
            assertEquals(raw, prefs.getString("snapshot_v1", null))
        }
    }

    @Test
    fun malformedGearJsonAndCancellationLeavePersistedBytesUntouched() = runBlocking {
        val actual = SharedPreferencesGearStorage(context)
        GearRepository(actual, photos).saveItem(draft(name = "Компас"), emptySet()).getOrThrow()
        val prefs = context.getSharedPreferences(SharedPreferencesGearStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val original = requireNotNull(prefs.getString("snapshot_v1", null))
        for (raw in listOf("{\"items\":[]," + original.drop(1), original + " trailing")) {
            assertTrue(prefs.edit().putString("snapshot_v1", raw).commit())
            assertTrue(actual.load() is GearLoadResult.Failure)
            assertTrue(actual.update { it } is GearUpdateResult.Rejected)
            assertEquals(raw, prefs.getString("snapshot_v1", null))
        }
        assertTrue(prefs.edit().putString("snapshot_v1", original).commit())
        val cancelled = java.util.concurrent.CancellationException("test")
        val failure = runCatching { actual.update { throw cancelled } }.exceptionOrNull()
        assertTrue(failure === cancelled)
        assertEquals(original, prefs.getString("snapshot_v1", null))
    }

    @Test
    fun malformedGearArrayRowsAreNeverSilentlySkipped() = runBlocking {
        val actual = SharedPreferencesGearStorage(context)
        GearRepository(actual, photos).saveItem(draft(name = "Компас"), emptySet()).getOrThrow()
        val prefs = context.getSharedPreferences(SharedPreferencesGearStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val original = requireNotNull(prefs.getString("snapshot_v1", null))
        for (key in listOf("items", "kits")) {
            for (badRow in listOf(org.json.JSONObject.NULL, "invalid", 42, org.json.JSONArray())) {
                val root = org.json.JSONObject(original)
                root.getJSONArray(key).put(badRow)
                val raw = root.toString()
                assertTrue(prefs.edit().putString("snapshot_v1", raw).commit())
                assertTrue(actual.load() is GearLoadResult.Failure)
                var called = false
                assertTrue(actual.update { called = true; it } is GearUpdateResult.Rejected)
                assertFalse(called)
                assertEquals(raw, prefs.getString("snapshot_v1", null))
            }
        }
        assertTrue(prefs.edit().putString("snapshot_v1", original).commit())
        assertTrue(actual.load() is GearLoadResult.Success)
    }

    @Test
    fun staleItemDraftCannotReplaceMoreRecentChangesOrMembership() = runBlocking {
        val original = repository.saveItem(draft(name = "Компас"), emptySet()).getOrThrow().item
        val preset = storage.snapshot.kits.first().id
        val updated = repository.saveItem(draft(id = original.id, name = "Новый компас"), setOf(preset)).getOrThrow().item
        val stale = draft(id = original.id, name = "Старый черновик").copy(expectedUpdatedAt = original.updatedAt)
        assertTrue(repository.saveItem(stale, emptySet(), Uri.parse("content://gear/stale")).isFailure)
        assertEquals(updated, storage.snapshot.items.single())
        assertTrue(original.id in storage.snapshot.kits.first().itemIds)
        assertTrue(photos.files.isEmpty())
    }

    @Test
    fun fullExpectedItemRejectsSameTimestampReplacement() = runBlocking {
        val actual = SharedPreferencesGearStorage(context)
        val repo = GearRepository(actual, photos)
        val original = repo.saveItem(draft(name = "Компас"), emptySet()).getOrThrow().item
        val changed = original.copy(notes = "Изменено восстановлением")
        assertTrue(actual.update { it.copy(items = listOf(changed)) } is GearUpdateResult.Updated)
        val stale = draft(id = original.id, name = "Новый компас").copy(expectedUpdatedAt = original.updatedAt)
        assertTrue(repo.saveItem(stale, emptySet(), expectedItem = original).isFailure)
        assertEquals(changed, (repo.load() as GearLoadResult.Success).snapshot.items.single())
    }

    @Test
    fun itemCrudPreservesStableIdAndCreatedAt() = runBlocking {
        val created = repository.saveItem(draft(name = "Спиннинг"), emptySet()).getOrThrow().item
        val updated = repository.saveItem(
            draft(id = created.id, name = "Спиннинг береговой", category = GearCategory.RODS),
            emptySet()
        ).getOrThrow().item

        assertEquals(created.id, updated.id)
        assertEquals(created.createdAt, updated.createdAt)
        assertTrue(updated.updatedAt >= created.updatedAt)
        assertEquals("Спиннинг береговой", updated.name)
        assertTrue(repository.deleteItem(updated.id).isSuccess)
        assertTrue(repository.load().let { (it as GearLoadResult.Success).snapshot.items.isEmpty() })
    }

    @Test
    fun searchFiltersAcrossNameBrandAndModel_andDirectionCategoryAndSortWork() = runBlocking {
        val rod = repository.saveItem(draft(name = "Береговой", brand = "Nord", model = "R-9"), emptySet()).getOrThrow().item
        val reel = repository.saveItem(draft(name = "Катушка", category = GearCategory.REELS, brand = "Delta"), emptySet()).getOrThrow().item
        val jacket = repository.saveItem(
            draft(name = "Куртка", direction = GearDirection.UNIVERSAL, category = GearCategory.CLOTHING, cost = 400.0), emptySet()
        ).getOrThrow().item

        val all = listOf(rod, reel, jacket)
        assertEquals(listOf(rod.id), filterGear(all, query = "nord").map { it.id })
        assertEquals(listOf(rod.id), filterGear(all, query = "r-9").map { it.id })
        assertEquals(listOf(reel.id), filterGear(all, direction = GearDirection.FISHING, category = GearCategory.REELS).map { it.id })
        assertEquals(jacket.id, filterGear(all, sort = GearSort.COST).first().id)
        assertTrue(GearCategory.WEAPON_GEAR.isAvailableFor(GearDirection.HUNTING))
        assertFalse(GearCategory.WEAPON_GEAR.isAvailableFor(GearDirection.FISHING))
    }

    @Test
    fun oneItemCanBelongToSeveralKits_andRemovingMembershipKeepsInventoryItem() = runBlocking {
        val item = repository.saveItem(
            draft(name = "Фонарь", direction = GearDirection.UNIVERSAL, category = GearCategory.ELECTRONICS),
            setOf("builtin:hike", "builtin:summer-fishing")
        ).getOrThrow().item
        val custom = repository.saveKit(GearKitDraft(null, "Ночной выход", setOf(item.id))).getOrThrow()

        val snapshot = (repository.load() as GearLoadResult.Success).snapshot
        assertEquals(3, snapshot.kits.count { item.id in it.itemIds })
        repository.saveKit(GearKitDraft(custom.id, custom.name, emptySet())).getOrThrow()
        val afterUnlink = (repository.load() as GearLoadResult.Success).snapshot
        assertTrue(afterUnlink.items.any { it.id == item.id })
        assertFalse(afterUnlink.kits.single { it.id == custom.id }.itemIds.contains(item.id))
    }

    @Test
    fun editingItemPreservesItsPositionInExistingKits() = runBlocking {
        val kit = "builtin:hike"
        val first = repository.saveItem(draft(name = "Компас"), setOf(kit)).getOrThrow().item
        val second = repository.saveItem(draft(name = "Фонарь"), setOf(kit)).getOrThrow().item
        val before = storage.snapshot.kits.single { it.id == kit }.itemIds
        assertEquals(listOf(first.id, second.id), before)
        repository.saveItem(draft(id = first.id, name = "Новый компас"), setOf(kit)).getOrThrow()
        assertEquals(before, storage.snapshot.kits.single { it.id == kit }.itemIds)
    }

    @Test
    fun deletingCustomKitLeavesInventoryIntact_andBuiltInKitCannotBeDeleted() = runBlocking {
        val item = repository.saveItem(
            draft(name = "Компас", direction = GearDirection.UNIVERSAL, category = GearCategory.CAMPING),
            setOf("builtin:hike")
        ).getOrThrow().item
        val custom = repository.saveKit(GearKitDraft(null, "Компас и карта", setOf(item.id))).getOrThrow()

        assertTrue(repository.deleteKit("builtin:hike").isFailure)
        repository.deleteKit(custom.id).getOrThrow()
        val snapshot = (repository.load() as GearLoadResult.Success).snapshot
        assertTrue(snapshot.items.any { it.id == item.id })
        assertFalse(snapshot.kits.any { it.id == custom.id })
        assertTrue(snapshot.kits.any { it.id == "builtin:hike" })
    }

    @Test
    fun deletingItemRemovesItFromAllKits_butNotifiesWhichKitsChanged() = runBlocking {
        val item = repository.saveItem(
            draft(name = "Термос", direction = GearDirection.UNIVERSAL, category = GearCategory.CAMPING),
            setOf("builtin:hike", "builtin:winter-fishing")
        ).getOrThrow().item

        val outcome = repository.deleteItem(item.id).getOrThrow()
        val snapshot = (repository.load() as GearLoadResult.Success).snapshot
        assertEquals(setOf("Поход", "Зимняя рыбалка"), outcome.kitsUpdated.toSet())
        assertFalse(snapshot.items.any { it.id == item.id })
        assertTrue(snapshot.kits.none { item.id in it.itemIds })
    }

    @Test
    fun deletingItemDoesNotDeleteSharedPhotoUntilLastReferenceIsRemoved() = runBlocking {
        val first = repository.saveItem(draft(name = "Оптика"), emptySet(), Uri.parse("content://gear/one")).getOrThrow().item
        val shared = first.photoFileName
        val second = repository.saveItem(draft(name = "Дубликат с общей фотографией", photoFileName = shared), emptySet()).getOrThrow().item
        assertNotNull(shared)

        repository.deleteItem(first.id).getOrThrow()
        assertTrue(photos.deleted.isEmpty())
        repository.deleteItem(second.id).getOrThrow()
        assertEquals(setOf(shared), photos.deleted)
    }

    @Test
    fun explicitlyRemovingPhotoDeletesItOnlyAfterMetadataUpdate() = runBlocking {
        val created = repository.saveItem(draft(name = "Катушка"), emptySet(), Uri.parse("content://gear/photo")).getOrThrow().item
        val originalPhoto = created.photoFileName
        repository.saveItem(draft(id = created.id, name = created.name, photoFileName = null), emptySet()).getOrThrow()

        assertNotNull(originalPhoto)
        assertEquals(setOf(originalPhoto), photos.deleted)
        assertNull((repository.load() as GearLoadResult.Success).snapshot.items.single().photoFileName)
    }

    @Test
    fun photoCopyFailureDoesNotCreateAnItem_andUncertainMetadataCommitRetainsCopiedPhoto() = runBlocking {
        photos.failCopy = true
        assertTrue(repository.saveItem(draft(name = "Фото не прочитано"), emptySet(), Uri.parse("content://gear/bad")).isFailure)
        assertTrue((repository.load() as GearLoadResult.Success).snapshot.items.isEmpty())

        photos.failCopy = false
        storage.failWrites = true
        val failure = repository.saveItem(draft(name = "Сохранение с ошибкой"), emptySet(), Uri.parse("content://gear/uncertain"))
        assertTrue(failure.isFailure)
        assertEquals(1, photos.files.size)
        assertTrue(photos.deleted.isEmpty())
    }

    @Test
    fun corruptSharedPreferencesGearDataIsNotOverwrittenAndRejectsMutations() = runBlocking {
        val preferences = context.getSharedPreferences(SharedPreferencesGearStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val damaged = "{broken gear data"
        preferences.edit().putString("snapshot_v1", damaged).commit()
        val actualRepository = GearRepository(SharedPreferencesGearStorage(context), photos)

        assertTrue(actualRepository.load() is GearLoadResult.Failure)
        assertTrue(actualRepository.saveItem(draft(name = "Не перезаписывать"), emptySet()).isFailure)
        assertEquals(damaged, preferences.getString("snapshot_v1", null))
        assertTrue(photos.files.isEmpty())
    }

    @Test
    fun deletingGearItemAndKitPreservesIndependentPlannerRecord() = runBlocking {
        val prefs = context.getSharedPreferences(SharedPreferencesPlannerStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        try {
            val gear = GearRepository(SharedPreferencesGearStorage(context), photos)
            val item = gear.saveItem(draft(name = "Компас"), emptySet()).getOrThrow().item
            val kit = gear.saveKit(GearKitDraft(null, "Комплект", setOf(item.id))).getOrThrow()
            val planner = PlannerRepository(SharedPreferencesPlannerStorage(context))
            val plan = planner.save(PlannerPlanDraft(
                title = "План", type = PlannerTripType.FISHING,
                startsAt = 1_700_000_000_000L, durationMinutes = 60,
                placeId = null, notes = "", goals = "",
                status = PlannerStatus.DRAFT, gearKitIds = setOf(kit.id)
            )).getOrThrow()
            gear.deleteItem(item.id).getOrThrow()
            val snapshot = (gear.load() as GearLoadResult.Success).snapshot
            assertTrue(activePlannerGearItems(kit, snapshot.items).isEmpty())
            assertTrue(snapshot.kits.single { it.id == kit.id }.itemIds.isEmpty())
            gear.deleteKit(kit.id).getOrThrow()
            val reopened = PlannerRepository(SharedPreferencesPlannerStorage(context))
            assertEquals(plan, (reopened.load() as PlannerLoadResult.Success).plans.single())
            assertTrue((gear.load() as GearLoadResult.Success).snapshot.kits.none { it.id == kit.id })
        } finally {
            prefs.edit().clear().commit()
        }
    }

    private fun draft(
        id: String? = null,
        name: String,
        category: GearCategory = GearCategory.RODS,
        direction: GearDirection = GearDirection.FISHING,
        brand: String = "",
        model: String = "",
        cost: Double? = null,
        photoFileName: String? = null
    ) = GearDraft(
        id = id,
        name = name,
        category = category,
        direction = direction,
        photoFileName = photoFileName,
        brand = brand,
        model = model,
        purchasedAt = null,
        condition = GearCondition.GOOD,
        cost = cost,
        quantity = 1,
        description = "",
        notes = ""
    )

    private class MemoryGearStorage : GearStorage {
        var snapshot = GearSnapshot()
        var failWrites = false
        override fun load(): GearLoadResult = GearLoadResult.Success(snapshot)
        override fun update(transform: (GearSnapshot) -> GearSnapshot): GearUpdateResult {
            val updated = try { transform(snapshot) } catch (error: Exception) {
                return GearUpdateResult.Rejected(error.message ?: "Rejected")
            }
            if (failWrites) return GearUpdateResult.WriteFailed("write failed")
            snapshot = updated
            return GearUpdateResult.Updated(updated)
        }
    }

    private class FakeGearPhotoStorage : GearPhotoStorage {
        var failCopy = false
        private var next = 0
        val files = mutableMapOf<String, Long>()
        val deleted = mutableSetOf<String>()
        override suspend fun copyFrom(uri: Uri): String {
            if (failCopy) error("copy failed")
            next++
            val name = "gear-$next.jpg"
            files[name] = 1024L
            return name
        }
        override fun delete(fileName: String): Boolean {
            deleted += fileName
            files.remove(fileName)
            return true
        }
        override fun file(fileName: String): File = File("/private/gear/$fileName")
        override fun totalBytes(): Long = files.values.sum()
    }
    @Test
    fun settingStockToZeroPreservesTheItemAndItsKitAfterReopening() = runBlocking {
        val first = GearRepository(SharedPreferencesGearStorage(context), photos)
        val item = first.saveItem(draft(name = "Компас"), emptySet()).getOrThrow().item
        val kit = first.saveKit(GearKitDraft(null, "Запас", setOf(item.id))).getOrThrow()
        first.saveItem(draft(id = item.id, name = item.name).copy(quantity = 0), setOf(kit.id)).getOrThrow()

        val reopened = GearRepository(SharedPreferencesGearStorage(context), photos)
        val snapshot = (reopened.load() as GearLoadResult.Success).snapshot
        assertEquals(item.id, snapshot.items.single().id)
        assertEquals(0, snapshot.items.single().quantity)
        assertEquals(listOf(item.id), snapshot.kits.single { it.id == kit.id }.itemIds)
        val status = analyzeGearInventory(snapshot).kits.single { it.kitId == kit.id }
        assertEquals(setOf(item.id), status.outOfStockItemIds)
        assertEquals(GearKitStatus.NEEDS_ATTENTION, status.status)
    }

}
