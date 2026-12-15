package ru.dikora.app.data.knowledge

import android.content.Context
import ru.dikora.app.data.ConfirmedPreferenceWrite
import ru.dikora.app.data.PreferenceWriteResult

/** Local reader-only preferences, deliberately isolated from the catalogue and personal records. */
internal object KnowledgeReaderPreferences {
    const val PREFERENCES_NAME = "dikora_knowledge_preferences"
    const val TEXT_SCALE_KEY = "reader_text_scale_percent"
    const val DEFAULT_TEXT_SCALE_PERCENT = 100
    val supportedTextScales = listOf(90, 100, 115, 130)

    fun readTextScalePercent(context: Context): Int = try {
        val stored = context.applicationContext
            .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
            .getInt(TEXT_SCALE_KEY, DEFAULT_TEXT_SCALE_PERCENT)
        stored.takeIf { it in supportedTextScales } ?: DEFAULT_TEXT_SCALE_PERCENT
    } catch (_: Exception) {
        DEFAULT_TEXT_SCALE_PERCENT
    }

    /** Worker-thread only; unsupported values do not mutate storage. */
    fun saveTextScalePercent(context: Context, percent: Int): PreferenceWriteResult {
        if (percent !in supportedTextScales) return PreferenceWriteResult.BLOCKED
        return try {
            val preferences = context.applicationContext
                .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
            ConfirmedPreferenceWrite.save(
                percent,
                commit = { preferences.edit().putInt(TEXT_SCALE_KEY, it).commit() },
                read = { preferences.getInt(TEXT_SCALE_KEY, -1) }
            )
        } catch (_: RuntimeException) {
            PreferenceWriteResult.UNCERTAIN
        }
    }
}
