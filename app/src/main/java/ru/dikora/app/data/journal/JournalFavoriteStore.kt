package ru.dikora.app.data.journal

import android.content.Context
import android.content.SharedPreferences
import ru.dikora.app.data.core.preferenceFavoriteIds

/** Local favorite IDs kept separately so JOURNAL Room schema and existing rows stay untouched. */
class JournalFavoriteStore internal constructor(private val preferences: SharedPreferences) {
    constructor(context: Context) : this(context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE))

    private val store = preferenceFavoriteIds(preferences, KEY_FAVORITE_IDS, STORE_LOCK)

    fun load(): Result<Set<String>> = store.load()

    fun setFavorite(outingId: String, favorite: Boolean, expected: Boolean? = null): Result<Set<String>> =
        store.setFavorite(outingId, favorite, expected)

    private companion object {
        const val PREFERENCES_NAME = "dikora_journal_preferences"
        const val KEY_FAVORITE_IDS = "favorite_outing_ids_v1"
        val STORE_LOCK = Any()
    }
}
