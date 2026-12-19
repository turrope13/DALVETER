package ru.dikora.app.data.safety

import java.util.UUID
import java.util.concurrent.CancellationException

data class SafetyPlanDraft(
    val id: String? = null,
    val title: String,
    val type: SafetyTripType,
    val place: String = "",
    val returnAt: Long? = null,
    val participants: String = "",
    val trustedContact: String = "",
    val notes: String = ""
)

class SafetyRepository(private val storage: SafetyStorage) {
    fun load(): SafetyLoadResult = storage.load()

    fun savePlan(draft: SafetyPlanDraft, expectedUpdatedAt: Long? = null): Result<SafetyPlan> = mutate { snapshot ->
        val title = draft.title.trim()
        require(title.isNotEmpty()) { "Укажи название поездки." }
        require(draft.returnAt == null || draft.returnAt > 0L) { "Укажи корректное время возвращения." }
        val existing = draft.id?.let { id -> snapshot.plans.singleOrNull { it.id == id } ?: error("План не найден.") }
        require(draft.id == null || draft.id.isNotBlank()) { "ID плана отсутствует." }
        require(expectedUpdatedAt == null || existing?.updatedAt == expectedUpdatedAt) {
            "План изменился. Закрой форму, обнови данные и открой план снова."
        }
        val now = System.currentTimeMillis()
        val normalized = SafetyPlan(
            id = existing?.id ?: draft.id ?: UUID.randomUUID().toString(), title = title, type = draft.type,
            place = draft.place.trim(), returnAt = draft.returnAt,
            participants = draft.participants.trim(), trustedContact = draft.trustedContact.trim(), notes = draft.notes.trim(),
            status = existing?.status ?: SafetyPlanStatus.ACTIVE,
            createdAt = existing?.createdAt ?: now, updatedAt = existing?.updatedAt ?: maxOf(now, 1L)
        )
        // Still commit/read back the snapshot on a no-op, but do not invalidate another editor.
        val plan = if (existing == null || normalized == existing) normalized
            else normalized.copy(updatedAt = nextPlanRevision(existing.updatedAt, now))
        snapshot.copy(plans = if (existing == null) listOf(plan) + snapshot.plans else snapshot.plans.map { if (it.id == plan.id) plan else it }) to plan
    }

    fun setPlanStatus(planId: String, status: SafetyPlanStatus, expected: SafetyPlan? = null): Result<SafetyPlan> = mutate { snapshot ->
        val plan = snapshot.plans.singleOrNull { it.id == planId } ?: error("План не найден.")
        require(planId.isNotBlank() && (expected == null || expected == plan)) { "План изменился. Обнови данные." }
        val changed = if (status == plan.status) plan
            else plan.copy(status = status, updatedAt = nextPlanRevision(plan.updatedAt, System.currentTimeMillis()))
        snapshot.copy(plans = snapshot.plans.map { if (it.id == planId) changed else it }) to changed
    }

    fun deletePlan(planId: String, expected: SafetyPlan? = null): Result<Unit> = mutate { snapshot ->
        require(planId.isNotBlank() && snapshot.plans.count { it.id == planId } == 1) { "План не найден или его ID неоднозначен." }
        require(expected == null || snapshot.plans.single { it.id == planId } == expected) { "План изменился. Обнови данные." }
        snapshot.copy(plans = snapshot.plans.filterNot { it.id == planId }) to Unit
    }

    fun saveContact(id: String? = null, name: String, phone: String, relationship: String = "", expected: SafetyContact? = null): Result<SafetyContact> = mutate { snapshot ->
        val cleanName = name.trim()
        val cleanPhone = phone.trim()
        require(cleanName.isNotEmpty()) { "Укажи имя контакта." }
        require(cleanPhone.isNotEmpty()) { "Укажи номер телефона." }
        val existing = id?.let { value -> snapshot.contacts.singleOrNull { it.id == value } ?: error("Контакт не найден.") }
        require(id == null || id.isNotBlank()) { "ID контакта отсутствует." }
        require(expected == null || existing == expected) { "Контакт изменился. Открой форму заново." }
        val contact = SafetyContact(existing?.id ?: id ?: UUID.randomUUID().toString(), cleanName, cleanPhone, relationship.trim())
        snapshot.copy(contacts = if (existing == null) listOf(contact) + snapshot.contacts else snapshot.contacts.map { if (it.id == contact.id) contact else it }) to contact
    }

    fun deleteContact(id: String, expected: SafetyContact? = null): Result<Unit> = mutate { snapshot ->
        require(id.isNotBlank() && snapshot.contacts.count { it.id == id } == 1) { "Контакт не найден или его ID неоднозначен." }
        require(expected == null || snapshot.contacts.single { it.id == id } == expected) { "Контакт изменился. Обнови данные." }
        snapshot.copy(contacts = snapshot.contacts.filterNot { it.id == id }) to Unit
    }

    fun setChecklistChecked(kind: SafetyChecklistKind, itemId: String, checked: Boolean, expected: SafetyChecklistItem? = null): Result<Unit> = mutate { snapshot ->
        val group = snapshot.checklists.singleOrNull { it.kind == kind } ?: error("Чек-лист не найден.")
        require(itemId.isNotBlank() && group.items.count { it.id == itemId } == 1) { "Пункт чек-листа не найден или его ID неоднозначен." }
        require(expected == null || group.items.single { it.id == itemId } == expected) { "Пункт изменился. Обнови данные." }
        val changed = group.copy(items = group.items.map { if (it.id == itemId) it.copy(checked = checked) else it })
        snapshot.copy(checklists = snapshot.checklists.map { if (it.kind == kind) changed else it }) to Unit
    }

    fun addChecklistItem(kind: SafetyChecklistKind, title: String): Result<SafetyChecklistItem> = mutate { snapshot ->
        val clean = title.trim()
        require(clean.isNotEmpty()) { "Укажи название пункта." }
        val group = snapshot.checklists.singleOrNull { it.kind == kind } ?: error("Чек-лист не найден.")
        val item = SafetyChecklistItem(title = clean)
        val changed = group.copy(items = group.items + item)
        snapshot.copy(checklists = snapshot.checklists.map { if (it.kind == kind) changed else it }) to item
    }

    fun updateChecklistItem(kind: SafetyChecklistKind, itemId: String, title: String, expected: SafetyChecklistItem? = null): Result<Unit> = mutate { snapshot ->
        val clean = title.trim()
        require(clean.isNotEmpty()) { "Название пункта не может быть пустым." }
        val group = snapshot.checklists.singleOrNull { it.kind == kind } ?: error("Чек-лист не найден.")
        require(itemId.isNotBlank() && group.items.count { it.id == itemId } == 1) { "Пункт чек-листа не найден или его ID неоднозначен." }
        require(expected == null || group.items.single { it.id == itemId } == expected) { "Пункт изменился. Обнови данные." }
        val changed = group.copy(items = group.items.map { if (it.id == itemId) it.copy(title = clean) else it })
        snapshot.copy(checklists = snapshot.checklists.map { if (it.kind == kind) changed else it }) to Unit
    }

    fun deleteChecklistItem(kind: SafetyChecklistKind, itemId: String, expected: SafetyChecklistItem? = null): Result<Unit> = mutate { snapshot ->
        val group = snapshot.checklists.singleOrNull { it.kind == kind } ?: error("Чек-лист не найден.")
        require(itemId.isNotBlank() && group.items.count { it.id == itemId } == 1) { "Пункт чек-листа не найден или его ID неоднозначен." }
        require(expected == null || group.items.single { it.id == itemId } == expected) { "Пункт изменился. Обнови данные." }
        val changed = group.copy(items = group.items.filterNot { it.id == itemId })
        snapshot.copy(checklists = snapshot.checklists.map { if (it.kind == kind) changed else it }) to Unit
    }

    fun addBackupRouteChecklistItems(expected: List<SafetyChecklistGroup>): Result<Unit> = mutate { snapshot ->
        require(snapshot.checklists == expected) { "Чек-листы изменились. Обнови данные." }
        snapshot.copy(checklists = withBackupRouteChecklistItems(snapshot.checklists)) to Unit
    }

    fun restoreDefaultChecklists(expected: List<SafetyChecklistGroup>? = null): Result<Unit> = mutate { snapshot ->
        require(expected == null || snapshot.checklists == expected) { "Чек-листы изменились. Подтверди сброс заново." }
        snapshot.copy(checklists = defaultSafetyChecklists()) to Unit
    }

    private fun nextPlanRevision(previous: Long, now: Long): Long {
        require(previous != Long.MAX_VALUE) { "Версия плана исчерпана." }
        return maxOf(now, previous + 1L)
    }

    private fun <T> mutate(change: (SafetySnapshot) -> Pair<SafetySnapshot, T>): Result<T> = try {
        var operationResult: T? = null
        when (val updated = storage.update { before ->
            val (snapshot, result) = change(before)
            operationResult = result
            snapshot
        }) {
            is SafetyWriteResult.Success -> {
                val committedResult = operationResult
                if (committedResult == null) Result.failure(IllegalStateException("Операция SAFETY не вернула результат."))
                else Result.success(committedResult)
            }
            is SafetyWriteResult.Failure -> Result.failure(IllegalStateException(updated.message))
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(error)
    }
}
