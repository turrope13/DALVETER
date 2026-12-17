package ru.dikora.app.ui.screens

import ru.dikora.app.data.ai.AiModelState

/** Display disk evidence separately from an optional, explicitly observed library status. */
internal fun aiLocalModelStatusText(state: AiModelState, observedNativeLibrary: Boolean? = null): String =
    when (state) {
        AiModelState.FileHeaderMatched -> buildString {
            append("Статус: Файл весов найден; совпадают размер и заголовок GGUF. SHA-256 здесь не проверяется.")
            when (observedNativeLibrary) {
                true -> append(" Нативная библиотека загружена.")
                false -> append(" Нативная библиотека не загружена.")
                null -> append(" Нативная библиотека не проверялась.")
            }
            append(" Генерация не проверялась.")
        }
        AiModelState.NotInstalled -> "Статус: Не установлена (файлы весов отсутствуют)"
        is AiModelState.Error -> "Статус: ✗ Ошибка: ${state.message}"
        is AiModelState.InsufficientStorage -> "Статус: ✗ Недостаточно места на накопителе"
        is AiModelState.UnsupportedDevice -> "Статус: ✗ Неподдерживаемое устройство: ${state.reason}"
        else -> "Статус: Проверка..."
    }
