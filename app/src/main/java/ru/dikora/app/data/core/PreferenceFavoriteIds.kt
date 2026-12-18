package ru.dikora.app.data.core

import android.content.SharedPreferences
import org.json.JSONArray
import ru.dikora.app.data.backup.guardBackupJson

/** Adapter preserves the existing JSON array keys, encoding and synchronization domains. */
internal fun preferenceFavoriteIds(preferences: SharedPreferences, key: String, lock: Any): FavoriteIdStore =
    FavoriteIdStore(lock, read = {
        val raw = preferences.getString(key, null)
        if (raw == null) emptyList() else {
            guardBackupJson(raw, '[', maxDepth = 1)
            JSONArray(raw).let { array -> List(array.length()) { array.opt(it) } }
        }
    }, commit = { ids ->
        val encoded = JSONArray().apply { ids.forEach { put(it) } }.toString()
        guardBackupJson(encoded, '[', maxDepth = 1)
        preferences.edit().putString(key, encoded).commit()
    })
