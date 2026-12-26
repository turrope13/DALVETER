package ru.dikora.app.data.appearance

import android.content.Context
import android.content.SharedPreferences
import java.util.concurrent.CancellationException
import ru.dikora.app.data.ConfirmedPreferenceWrite
import ru.dikora.app.data.PreferenceWriteResult

/** Separate local-only cosmetic settings; not part of personal or portable documents. */
internal object AppearancePreferences {
    const val PREFERENCES_NAME = "dikora_appearance_preferences"
    // Retain the same single key. The bounded document payload itself is versioned.
    // Version 1 was an unshipped separate key; do not read, overwrite or remove it.
    const val DOCUMENT_KEY = "appearance_v2"

    private fun store(context: Context): AppearancePreferenceStore = AppearancePreferenceStore(
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    )

    fun read(context: Context): AppearanceSettings = try {
        store(context).read()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: RuntimeException) {
        AppearanceSettings()
    }

    /** First app render only: absent document selects Swiss without writing it.
     * Present legacy/custom/malformed values keep the historical read contract. */
    fun readForRoot(context: Context): AppearanceSettings = try {
        store(context).readForRoot()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: RuntimeException) {
        AppearanceSettings()
    }

    /** Worker-thread only. Call for an explicit user action, not previews or composition. */
    fun save(context: Context, settings: AppearanceSettings): PreferenceWriteResult {
        if (!AppearanceCodec.isValid(settings)) {
            return PreferenceWriteResult.BLOCKED
        }
        return try {
            store(context).save(settings)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: RuntimeException) {
            PreferenceWriteResult.UNCERTAIN
        }
    }

    /** Worker-thread only. Reset only this appearance document, using the same confirmation path. */
    fun reset(context: Context): PreferenceWriteResult = save(context, AppearanceSettings())
}

internal class AppearancePreferenceStore(private val preferences: SharedPreferences) {
    private val key = AppearancePreferences.DOCUMENT_KEY

    fun read(): AppearanceSettings = try {
        AppearanceCodec.decode(preferences.getString(key, null))
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: RuntimeException) {
        AppearanceSettings()
    }

    /** Positively absent document only. Never infer absence from malformed or failed reads. */
    fun readForRoot(): AppearanceSettings = try {
        if (!preferences.contains(key)) AppearanceSettings(
            basePalette = AppearanceBasePalette.SWISS,
            density = AppearanceDensity.COMPACT
        ) else read()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: RuntimeException) {
        AppearanceSettings()
    }

    /** Worker-thread only. Exact raw readback, not decoded equality (default is a fallback). */
    fun save(settings: AppearanceSettings): PreferenceWriteResult {
        val raw = AppearanceCodec.encode(settings) ?: return PreferenceWriteResult.BLOCKED
        return ConfirmedPreferenceWrite.save<String?>(
            raw,
            commit = { preferences.edit().putString(key, it).commit() },
            read = { preferences.getString(key, null) }
        )
    }

    fun reset(): PreferenceWriteResult = save(AppearanceSettings())
}
