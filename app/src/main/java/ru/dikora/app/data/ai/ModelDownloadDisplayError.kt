package ru.dikora.app.data.ai

import java.io.FileNotFoundException

/** This platform exception may contain a file path; keep only a stable error category. */
internal fun modelDownloadDisplayError(error: Throwable?): String = when (error) {
    is FileNotFoundException -> "Не удалось открыть файл модели или временный файл (FileNotFoundException)."
    else -> error?.message ?: "Ошибка загрузки файла модели."
}

internal fun modelDownloadFailureNotice(error: Throwable?): String =
    "Ошибка загрузки: ${modelDownloadDisplayError(error)}"
