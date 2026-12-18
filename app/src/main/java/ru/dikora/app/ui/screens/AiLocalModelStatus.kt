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
        is AiModelState.InsufficientStorage -> buildString {
            append("Статус: ✗ Недостаточно места на накопителе. ")
            val size = state.requiredBytes.coerceAtLeast(0L)
            // This field is the model's weight size, not the complete download reservation.
            val fileMb = size / MODEL_STATUS_BYTES_PER_MB + if (size % MODEL_STATUS_BYTES_PER_MB == 0L) 0L else 1L
            append("Размер файла модели: ≈${fileMb} МБ. ")
            val available = state.availableBytes.coerceAtLeast(0L)
            val freeLabel = if (available in 1 until MODEL_STATUS_BYTES_PER_MB) "менее 1 МБ"
                else "${available / MODEL_STATUS_BYTES_PER_MB} МБ"
            append("Свободно: $freeLabel. Для загрузки нужен запас сверх размера файла. ")
            append("Освободите место или выберите более компактную модель.")
        }
        is AiModelState.UnsupportedDevice -> "Статус: ✗ Неподдерживаемое устройство: ${state.reason}"
        else -> "Статус: Проверка..."
    }


private const val MODEL_STATUS_BYTES_PER_MB = 1_000_000L
