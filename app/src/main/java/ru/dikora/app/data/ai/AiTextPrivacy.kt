package ru.dikora.app.data.ai

import ru.dikora.app.data.core.redactSensitiveText

internal fun sanitizeAiText(value: String, limit: Int = 1_500): String {
    val bounded = redactSensitiveText(value, legacyLabels = true).take(limit)
    // Caps use UTF-16 units. Do not retain half of a supplementary character,
    // including a title already shortened by its caller before reaching storage.
    return if (bounded.lastOrNull()?.isHighSurrogate() == true) bounded.dropLast(1) else bounded
}
