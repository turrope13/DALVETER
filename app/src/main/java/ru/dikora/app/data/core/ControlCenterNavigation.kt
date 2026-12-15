package ru.dikora.app.data.core
internal enum class ControlSection(val label: String) {
    ALL("Всё"), OVERVIEW("Личный обзор"), SETTINGS("Настройки"), PRIVACY("Приватность"), DATA("Мои данные"), DIAGNOSTICS("Диагностика"), HELP("Помощь");
    fun includes(section: ControlSection): Boolean = this == ALL || this == section
}
internal fun controlSectionFromKey(key: String?): ControlSection = ControlSection.entries.firstOrNull { it.name == key } ?: ControlSection.ALL
internal enum class PermissionAccess { GRANTED, APPROXIMATE, DENIED, UNKNOWN }
internal fun locationPermissionAccess(fine: Boolean?, coarse: Boolean?): PermissionAccess = when {
    fine == true -> PermissionAccess.GRANTED
    coarse == true -> PermissionAccess.APPROXIMATE
    fine == false && coarse == false -> PermissionAccess.DENIED
    else -> PermissionAccess.UNKNOWN
}
internal fun notificationPermissionAccess(required: Boolean, granted: Boolean?, enabled: Boolean?): PermissionAccess = when {
    enabled == false || required && granted == false -> PermissionAccess.DENIED
    enabled == true && (!required || granted == true) -> PermissionAccess.GRANTED
    else -> PermissionAccess.UNKNOWN
}
