package ru.dikora.app.data.safety

import org.junit.Assert.*
import org.junit.Test

class SafetyChecklistScopedIdentityTest {
    private val departure = SafetyChecklistKind.BEFORE_DEPARTURE
    private val equipment = SafetyChecklistKind.EQUIPMENT
    private val reservedIds = setOf("departure-backup-route", "departure-backup-contact",
        "gear-delay-reserve", "gear-offline-route", "return-route-conditions")

    private fun legacy(): List<SafetyChecklistGroup> = defaultSafetyChecklists().map { group ->
        group.copy(items = group.items.filterNot { it.id in reservedIds }.map { it.copy(checked = true) })
    }

    private fun List<SafetyChecklistGroup>.add(kind: SafetyChecklistKind, item: SafetyChecklistItem) =
        map { if (it.kind == kind) it.copy(items = it.items + item) else it }

    private fun List<SafetyChecklistGroup>.group(kind: SafetyChecklistKind) = single { it.kind == kind }

    private fun verifyAdditive(before: List<SafetyChecklistGroup>, after: List<SafetyChecklistGroup>, added: Int) {
        assertEquals(before.map { it.kind }, after.map { it.kind })
        val newRows = before.zip(after).flatMap { (old, fresh) ->
            assertEquals("Never replace existing local rows or order in ${old.kind}", old.items,
                fresh.items.take(old.items.size))
            fresh.items.drop(old.items.size).map { old.kind to it }
        }
        assertEquals(added, newRows.size)
        assertTrue("New standard rows must start unchecked", newRows.all { !it.second.checked })
        val defaults = defaultSafetyChecklists().flatMap { group -> group.items.map { group.kind to it } }.toSet()
        assertTrue("Only correct standard group/item pairs are added", newRows.all { it in defaults })
    }

    @Test fun repeatedLegacyIdAcrossDistinctValidGroupsDoesNotBlockAdditiveUpgrade() {
        val departureCustom = SafetyChecklistItem("legacy-id", "Мой пункт перед выходом", true)
        val equipmentCustom = SafetyChecklistItem("legacy-id", "Мой предмет", false)
        val before = legacy().add(departure, departureCustom).add(equipment, equipmentCustom)
        val plan = SafetyPlan(id = "synthetic-plan", title = "Синтетический поход",
            type = SafetyTripType.HIKE, createdAt = 1L, updatedAt = 1L)
        val initial = SafetySnapshot(plans = listOf(plan), checklists = before)
        val storage = MemorySafety(initial)
        val repo = SafetyRepository(storage)

        // Existing SAFETY storage/operations use the composite (kind, itemId) identity.
        val result = repo.addBackupRouteChecklistItems(before)
        assertTrue("A separate group with the same custom item ID is not a duplicate: $result", result.isSuccess)
        val after = storage.snapshot
        verifyAdditive(before, after.checklists, 5)
        assertEquals(initial.plans, after.plans)
        assertEquals(initial.contacts, after.contacts)

        // Editing exactly one scoped row must not modify the other row with the same item ID.
        repo.setChecklistChecked(equipment, equipmentCustom.id, true, equipmentCustom).getOrThrow()
        assertEquals(departureCustom, storage.snapshot.checklists.group(departure).items.single { it.id == departureCustom.id })
        assertEquals(equipmentCustom.copy(checked = true),
            storage.snapshot.checklists.group(equipment).items.single { it.id == equipmentCustom.id })
        val confirmed = storage.snapshot
        repo.addBackupRouteChecklistItems(confirmed.checklists).getOrThrow()
        assertEquals(confirmed, storage.snapshot)
    }

    @Test fun reservedIdInAnotherGroupDoesNotStandInForMissingStandardRow() {
        val unrelated = SafetyChecklistItem("departure-backup-route", "Мой отдельный пункт снаряжения", true)
        val before = legacy().add(equipment, unrelated)
        val attempt = runCatching { withBackupRouteChecklistItems(before) }
        assertTrue("An unrelated scoped item must not block adding the missing standard row: $attempt", attempt.isSuccess)
        val after = attempt.getOrThrow()
        verifyAdditive(before, after, 5)
        assertEquals(unrelated, after.group(equipment).items.single { it.id == unrelated.id })
        val correctlyScoped = after.group(departure).items.single { it.id == unrelated.id }
        assertEquals(defaultSafetyChecklists().group(departure).items.single { it.id == unrelated.id }, correctlyScoped)
        assertFalse("Do not inherit checked status from another group", correctlyScoped.checked)
        assertEquals(after, withBackupRouteChecklistItems(after))
    }

    @Test fun anExistingCorrectlyScopedStandardIdRetainsPersonalTextAndCheck() {
        val owned = SafetyChecklistItem("departure-backup-route", "Мой собственный вариант пункта", true)
        val before = legacy().add(departure, owned)
        val after = withBackupRouteChecklistItems(before)
        verifyAdditive(before, after, 4)
        assertEquals(owned, after.group(departure).items.single { it.id == owned.id })
        assertEquals(after, withBackupRouteChecklistItems(after))
    }

    @Test fun duplicateInsideOneGroupRemainsRejectedWithoutReplacingData() {
        val invalid = legacy()
            .add(departure, SafetyChecklistItem("same-group-id", "Первый", true))
            .add(departure, SafetyChecklistItem("same-group-id", "Второй", false))
        val before = SafetySnapshot(checklists = invalid)
        val store = MemorySafety(before)
        val repo = SafetyRepository(store)
        assertTrue(repo.addBackupRouteChecklistItems(invalid).isFailure)
        assertEquals(before, store.snapshot)
        assertEquals(0, store.confirmedWrites)
    }

    @Test fun emptyIdentityOrMissingOrDuplicateGroupsRemainRejected() {
        val values = listOf(
            legacy().add(equipment, SafetyChecklistItem(" ", "Некорректный ID")),
            legacy().add(equipment, SafetyChecklistItem("valid-id", " ")),
            legacy().dropLast(1),
            legacy().dropLast(1) + legacy().first(),
        )
        values.forEach { bad -> assertTrue(runCatching { withBackupRouteChecklistItems(bad) }.isFailure) }
    }

    @Test fun staleUpgradeExpectationPreservesNewerChecklist() {
        val before = legacy()
        val store = MemorySafety(SafetySnapshot(checklists = before))
        val repo = SafetyRepository(store)
        repo.addChecklistItem(equipment, "Моя новая вещь").getOrThrow()
        val newer = store.snapshot
        assertTrue(repo.addBackupRouteChecklistItems(before).isFailure)
        assertEquals(newer, store.snapshot)
    }

    /** Pure storage interface fixture; no Android preferences, calls, location or alarms. */
    private class MemorySafety(var snapshot: SafetySnapshot) : SafetyStorage {
        var confirmedWrites: Int = 0
            private set
        override fun load() = SafetyLoadResult.Success(snapshot)
        override fun update(transform: (SafetySnapshot) -> SafetySnapshot): SafetyWriteResult {
            val changed = transform(snapshot)
            snapshot = changed
            confirmedWrites++
            return SafetyWriteResult.Success(snapshot)
        }
    }
}
