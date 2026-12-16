package ru.dikora.app.data.map

import android.content.Context
import ru.dikora.app.data.ConfirmedPreferenceWrite
import ru.dikora.app.data.PreferenceWriteResult

/** Small private viewport record; persisted keys remain compatible. Worker-thread I/O only. */
class MapViewportStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("dikora_map_viewport_v1", Context.MODE_PRIVATE)

    fun load(mapId: String): MapViewport? = try {
        MapViewportRecord.decode(mapId, preferences.all)
    } catch (_: ClassCastException) {
        null
    }

    internal fun save(mapId: String, viewport: MapViewport): PreferenceWriteResult {
        val expected = MapViewportRecord.encode(mapId, viewport) ?: return PreferenceWriteResult.BLOCKED
        return ConfirmedPreferenceWrite.save<Map<String, Any?>>(
            expected,
            commit = {
                val prefix = "viewport.$mapId."
                preferences.edit()
                    .putString(prefix + "lat", viewport.center.latitude.toString())
                    .putString(prefix + "lon", viewport.center.longitude.toString())
                    .putInt(prefix + "zoom", viewport.zoom)
                    .putFloat(prefix + "rotation", viewport.rotationDegrees)
                    .commit()
            },
            read = {
                val actual = preferences.all
                expected.keys.associateWith { actual[it] }
            }
        )
    }
}
