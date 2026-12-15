package ru.dikora.app.data.gear

import android.content.Context
import android.content.SharedPreferences
import ru.dikora.app.data.core.preferenceFavoriteIds

/** Sidecar favorites preserve the existing snapshot_v1 representation and every stable item ID. */
class GearFavoriteStore internal constructor(private val preferences: SharedPreferences) {
    constructor(context: Context) : this(context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE))

    private val store = preferenceFavoriteIds(preferences, KEY_FAVORITE_IDS, STORE_LOCK)

    fun load(): Result<Set<String>> = store.load()

    fun setFavorite(itemId: String, favorite: Boolean, expected: Boolean? = null): Result<Set<String>> =
        store.setFavorite(itemId, favorite, expected)

    private companion object {
        const val PREFERENCES_NAME = "dikora_gear"
        const val KEY_FAVORITE_IDS = "favorite_item_ids_v1"
        val STORE_LOCK = Any()
    }
}
