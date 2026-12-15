package ru.dikora.app.ui.screens

import org.json.JSONArray
import org.json.JSONObject
import ru.dikora.app.data.connect.*

internal fun readTraccarRows(bytes: ByteArray, deviceId: Long, decoder: TraccarDecoder): List<TraccarFix> {
    return readTraccarRows(bytes, setOf(deviceId), decoder)
}

internal fun readTraccarRows(bytes: ByteArray, deviceIds: Set<Long>, decoder: TraccarDecoder): List<TraccarFix> {
    val data = JSONArray(bytes.toString(Charsets.UTF_8)); require(data.length() <= 10000)
    fun JSONObject.fields(vararg keys: String): Map<String, Any?> = keys.associateWith { key -> opt(key).takeUnless { it == JSONObject.NULL } }
    return (0 until data.length()).mapNotNull { i ->
        val row = data.optJSONObject(i) ?: return@mapNotNull null
        if (row.opt("deviceId").exactLong() !in deviceIds) return@mapNotNull null
        val fields = row.fields("deviceId", "valid", "outdated", "latitude", "longitude", "fixTime", "accuracy") +
            ("attributes" to row.optJSONObject("attributes")?.fields("batteryLevel"))
        decoder.decode(fields)
    }
}
