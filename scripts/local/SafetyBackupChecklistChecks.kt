import ru.dikora.app.data.safety.*

private class MemoryStorage(var snapshot: SafetySnapshot) : SafetyStorage {
    var failWrite = false
    override fun load() = SafetyLoadResult.Success(snapshot)
    override fun update(transform: (SafetySnapshot) -> SafetySnapshot): SafetyWriteResult {
        val changed = transform(snapshot)
        if (failWrite) return SafetyWriteResult.Failure("Synthetic write failure")
        snapshot = changed
        return SafetyWriteResult.Success(snapshot)
    }
}

fun main() {
    val added = setOf("departure-backup-route", "departure-backup-contact", "gear-delay-reserve", "gear-offline-route", "return-route-conditions")
    val original = setOf("departure-weather", "departure-route", "departure-health", "departure-charge", "gear-water", "gear-light", "gear-first-aid", "gear-navigation", "gear-communication", "return-person", "return-group", "return-equipment")
    val fresh = defaultSafetyChecklists()
    fun items(groups: List<SafetyChecklistGroup>) = groups.flatMap { it.items }
    fun test(name: String, run: () -> Unit) { run(); println("PASS $name") }
    val old = fresh.map { group -> group.copy(items = group.items.filterNot { it.id in added }.map { it.copy(checked = true) }) }
    val custom = old.mapIndexed { i, group -> if (i == 0) group.copy(items = group.items + SafetyChecklistItem("custom", "Custom", true)) else group }
    test("fresh 17 unique unchecked items") {
        check(items(fresh).size == 17 && items(fresh).map { it.id }.toSet() == original + added)
        check(items(fresh).none { it.checked })
    }
    test("backup items in correct stages") {
        check(fresh.map { group -> group.items.count { it.id in added } } == listOf(2, 2, 1))
    }
    test("additive upgrade preserves custom and checked states") {
        val upgraded = withBackupRouteChecklistItems(custom)
        custom.zip(upgraded).forEach { (before, after) -> check(after.items.take(before.items.size) == before.items) }
        check(items(upgraded).filter { it.id in added }.none { it.checked })
        check(items(upgraded).size == 18)
    }
    test("existing edited reserve item and repeat are preserved") {
        val first = fresh.first()
        val edited = listOf(first.copy(items = first.items.map { if (it.id == "departure-backup-route") it.copy(title = "Edited", checked = true) else it })) + fresh.drop(1)
        check(withBackupRouteChecklistItems(edited) == edited)
    }
    test("ambiguous reserved ID in wrong group rejected") {
        val wrong = old.mapIndexed { i, group -> if (i == 1) group.copy(items = group.items + SafetyChecklistItem("departure-backup-route", "Wrong")) else group }
        check(runCatching { withBackupRouteChecklistItems(wrong) }.isFailure)
    }
    test("missing or duplicate groups and IDs rejected") {
        check(runCatching { withBackupRouteChecklistItems(old.drop(1)) }.isFailure)
        check(runCatching { withBackupRouteChecklistItems(old + old.first()) }.isFailure)
        val duplicate = old.mapIndexed { i, group -> if (i == 1) group.copy(items = group.items + old.first().items.first()) else group }
        check(runCatching { withBackupRouteChecklistItems(duplicate) }.isFailure)
    }
    test("repository add is explicit and persists through storage contract") {
        val storage = MemoryStorage(SafetySnapshot(checklists = custom))
        val repository = SafetyRepository(storage)
        check((repository.load() as SafetyLoadResult.Success).snapshot.checklists == custom)
        repository.addBackupRouteChecklistItems(custom).getOrThrow()
        check((SafetyRepository(storage).load() as SafetyLoadResult.Success).snapshot.checklists == withBackupRouteChecklistItems(custom))
    }
    test("stale edit and failed write preserve current snapshot") {
        val storage = MemoryStorage(SafetySnapshot(checklists = custom))
        val repository = SafetyRepository(storage)
        val before = storage.snapshot
        check(repository.addBackupRouteChecklistItems(old).isFailure && storage.snapshot == before)
        storage.failWrite = true
        check(repository.addBackupRouteChecklistItems(custom).isFailure && storage.snapshot == before)
    }
    test("creating plans never silently resets global checklist") {
        val storage = MemoryStorage(SafetySnapshot(checklists = custom))
        val repository = SafetyRepository(storage)
        repository.savePlan(SafetyPlanDraft(title = "First", type = SafetyTripType.HIKE)).getOrThrow()
        repository.savePlan(SafetyPlanDraft(title = "Second", type = SafetyTripType.HIKE)).getOrThrow()
        check(storage.snapshot.plans.size == 2 && storage.snapshot.checklists == custom)
        repository.restoreDefaultChecklists(custom).getOrThrow()
        check(storage.snapshot.checklists == fresh && storage.snapshot.plans.size == 2)
    }
    println("Safety checklist: 9 scenarios passed")
}
