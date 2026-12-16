package ru.dikora.app.data.safety

import java.util.UUID

enum class SafetyTripType(val label: String) {
    FISHING("Рыбалка"), HUNTING("Охота"), HIKE("Отдых / поход")
}

enum class SafetyPlanStatus(val label: String) {
    ACTIVE("Активен"), RETURNED("Возвращение подтверждено"), CANCELLED("Отменён")
}

enum class SafetyChecklistKind(val label: String) {
    BEFORE_DEPARTURE("Перед выходом"), EQUIPMENT("Снаряжение и необходимые вещи"), BEFORE_RETURN("Проверка перед возвращением")
}

data class SafetyPlan(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val type: SafetyTripType,
    val place: String = "",
    val returnAt: Long? = null,
    val participants: String = "",
    val trustedContact: String = "",
    val notes: String = "",
    val status: SafetyPlanStatus = SafetyPlanStatus.ACTIVE,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = createdAt
)

data class SafetyContact(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val phone: String,
    val relationship: String = ""
)

data class SafetyChecklistItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val checked: Boolean = false
)

data class SafetyChecklistGroup(val kind: SafetyChecklistKind, val items: List<SafetyChecklistItem>)

data class SafetySnapshot(
    val plans: List<SafetyPlan> = emptyList(),
    val contacts: List<SafetyContact> = emptyList(),
    val checklists: List<SafetyChecklistGroup> = defaultSafetyChecklists()
)

sealed interface SafetyLoadResult {
    data class Success(val snapshot: SafetySnapshot) : SafetyLoadResult
    data class Failure(val message: String) : SafetyLoadResult
}

sealed interface SafetyWriteResult {
    data class Success(val snapshot: SafetySnapshot) : SafetyWriteResult
    data class Failure(val message: String) : SafetyWriteResult
}

private val backupRouteChecklistItems = mapOf(
    SafetyChecklistKind.BEFORE_DEPARTURE to listOf(
        SafetyChecklistItem("departure-backup-route", "Выбрать запасной маршрут и место встречи"),
        SafetyChecklistItem("departure-backup-contact", "Согласовать контрольный срок и действия при отсутствии связи")
    ),
    SafetyChecklistKind.EQUIPMENT to listOf(
        SafetyChecklistItem("gear-delay-reserve", "Взять запас воды и еды на случай задержки"),
        SafetyChecklistItem("gear-offline-route", "Сохранить основной и запасной маршруты без интернета")
    ),
    SafetyChecklistKind.BEFORE_RETURN to listOf(
        SafetyChecklistItem("return-route-conditions", "Проверить погоду, видимость и доступность обратного маршрута")
    )
)

/** Explicit additive update: preserve custom items, order and existing checked states. */
fun withBackupRouteChecklistItems(groups: List<SafetyChecklistGroup>): List<SafetyChecklistGroup> {
    require(groups.size == SafetyChecklistKind.entries.size &&
        groups.map { it.kind }.toSet() == SafetyChecklistKind.entries.toSet()) {
        "Список чек-листов неполный или содержит дубликаты."
    }
    val allItems = groups.flatMap { it.items }
    require(allItems.all { it.id.isNotBlank() && it.title.isNotBlank() }) {
        "Пункт чек-листа должен иметь ID и название."
    }
    require(allItems.map { it.id }.distinct().size == allItems.size) {
        "ID пунктов чек-листа неоднозначны."
    }
    val owners = groups.flatMap { group -> group.items.map { it.id to group.kind } }.toMap()
    return groups.map { group ->
        val additions = backupRouteChecklistItems.getValue(group.kind)
        require(additions.all { owners[it.id] == null || owners[it.id] == group.kind }) {
            "ID резервного пункта уже используется в другом чек-листе."
        }
        group.copy(items = group.items + additions.filterNot { it.id in owners })
    }
}

fun defaultSafetyChecklists(): List<SafetyChecklistGroup> = withBackupRouteChecklistItems(listOf(
    SafetyChecklistGroup(SafetyChecklistKind.BEFORE_DEPARTURE, listOf(
        SafetyChecklistItem("departure-weather", "Проверить прогноз и предупреждения"),
        SafetyChecklistItem("departure-route", "Сообщить доверенному лицу место и план возвращения"),
        SafetyChecklistItem("departure-health", "Оценить самочувствие и условия поездки"),
        SafetyChecklistItem("departure-charge", "Зарядить телефон и взять резервное питание")
    )),
    SafetyChecklistGroup(SafetyChecklistKind.EQUIPMENT, listOf(
        SafetyChecklistItem("gear-water", "Вода и подходящая одежда"),
        SafetyChecklistItem("gear-light", "Фонарь и запас питания"),
        SafetyChecklistItem("gear-first-aid", "Индивидуально необходимая аптечка"),
        SafetyChecklistItem("gear-navigation", "Карта или другое средство навигации"),
        SafetyChecklistItem("gear-communication", "Средство связи и контакты на случай ЧС")
    )),
    SafetyChecklistGroup(SafetyChecklistKind.BEFORE_RETURN, listOf(
        SafetyChecklistItem("return-person", "Сообщить доверенному лицу, что возвращение началось"),
        SafetyChecklistItem("return-group", "Проверить, что все участники вместе и в безопасности"),
        SafetyChecklistItem("return-equipment", "Проверить людей, снаряжение и транспорт")
    ))
))

enum class SafetyReminderState(val label: String) {
    SCHEDULED_INEXACTLY("Напоминания запланированы; доставка зависит от Android и настроек устройства."),
    PERMISSION_REQUIRED("Разреши уведомления DALVETER в Android; проверь разрешение и настройки канала."),
    NO_ACTIVE_DEADLINE("Для этого плана нет активного времени возвращения."),
    SYSTEM_UNAVAILABLE("Android не подтвердил планирование напоминания.")
}

/** Storage contract is independent of Android; the implementation serializes updates. */
interface SafetyStorage {
    fun load(): SafetyLoadResult
    fun update(transform: (SafetySnapshot) -> SafetySnapshot): SafetyWriteResult
}
