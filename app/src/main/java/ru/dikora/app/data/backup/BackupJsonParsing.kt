package ru.dikora.app.data.backup

import org.json.JSONArray
import org.json.JSONObject

/** Guarded backup payload parsing; check syntax before org.json sees the text. */
internal fun parseBackupObject(text: String): JSONObject {
    guardBackupJson(text, '{')
    return JSONObject(text)
}

internal fun parseBackupArray(text: String): JSONArray {
    guardBackupJson(text, '[')
    return JSONArray(text)
}
