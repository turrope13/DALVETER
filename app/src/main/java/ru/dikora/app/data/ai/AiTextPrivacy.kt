package ru.dikora.app.data.ai

import ru.dikora.app.data.core.redactSensitiveText

internal fun sanitizeAiText(value: String, limit: Int = 1_500): String =
    redactSensitiveText(value, legacyLabels = true).take(limit)
