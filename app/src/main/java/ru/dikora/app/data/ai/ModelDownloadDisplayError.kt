package ru.dikora.app.data.ai

internal fun modelDownloadDisplayError(error: Throwable?): String =
    error?.message ?: "Ошибка загрузки файла модели."

internal fun modelDownloadFailureNotice(error: Throwable?): String =
    "Ошибка загрузки: ${modelDownloadDisplayError(error)}"
