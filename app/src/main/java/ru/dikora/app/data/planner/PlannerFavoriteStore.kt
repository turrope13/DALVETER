package ru.dikora.app.data.planner

import android.content.Context
import android.content.SharedPreferences
import ru.dikora.app.data.core.preferenceFavoriteIds

/** Local sidecar for user-curated plan IDs; the persisted plans_v1 document stays unchanged. */
class PlannerFavoriteStore internal constructor(private val preferences: SharedPreferences) {
    constructor(context: Context) : this(context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE))

    private val store = preferenceFavoriteIds(preferences, KEY_PLAN_IDS, STORE_LOCK)

    fun load(): Result<Set<String>> = store.load()

    fun setFavorite(planId: String, favorite: Boolean, expected: Boolean? = null): Result<Set<String>> =
        store.setFavorite(planId, favorite, expected)

    private companion object {
        const val PREFERENCES_NAME = "dikora_planner_favorites"
        const val KEY_PLAN_IDS = "favorite_plan_ids_v1"
        val STORE_LOCK = Any()
    }
}
