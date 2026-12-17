package ru.dikora.app.ui.screens

import ru.dikora.app.data.search.GlobalSearchLoad
import ru.dikora.app.data.search.GlobalSearchModule
import ru.dikora.app.data.search.searchResultsLimited
import ru.dikora.app.data.search.searchVisibleDiagnostics

internal data class GlobalSearchEmptyMessage(val title: String, val detail: String)

internal fun globalSearchEmptyMessage(load: GlobalSearchLoad, module: GlobalSearchModule): GlobalSearchEmptyMessage {
    val visibleErrors = searchVisibleDiagnostics(load.errors, module)
    val visibleWarnings = searchVisibleDiagnostics(load.warnings, module)
    val concreteModules = GlobalSearchModule.entries.filter { it != GlobalSearchModule.ALL }
    val anySourceWorked = GlobalSearchModule.ALL !in load.errors && concreteModules.any { it !in load.errors }
    return when {
        load.errors.isNotEmpty() && !anySourceWorked -> GlobalSearchEmptyMessage(
            "Источники недоступны", "Не удалось прочитать локальные данные. Проверьте сообщения выше и повторите поиск.")
        module != GlobalSearchModule.ALL && visibleErrors.isNotEmpty() -> GlobalSearchEmptyMessage(
            "Модуль недоступен", "Не удалось прочитать выбранный модуль. Повторите поиск.")
        visibleWarnings.isNotEmpty() || visibleErrors.isNotEmpty() -> GlobalSearchEmptyMessage(
            "В прочитанных данных совпадений нет", "Некоторые источники или связи недоступны. Повторите поиск после проверки предупреждений.")
        searchResultsLimited(load.limitedModules, module) -> GlobalSearchEmptyMessage(
            "Выдача ограничена", "Уточните запрос или сбросьте фильтры.")
        else -> GlobalSearchEmptyMessage(
            "Совпадений нет", "Попробуйте изменить запрос или фильтры. Совпадения ищутся буквально, без приблизительных догадок.")
    }
}
