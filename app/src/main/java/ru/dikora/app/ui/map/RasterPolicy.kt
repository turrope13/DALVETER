package ru.dikora.app.ui.map

import kotlin.math.abs
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** SQLite binds rawQuery arguments as strings. Convert bindings, never coerce stored coordinates. */
internal object RasterSql {
    const val META = "SELECT CASE WHEN typeof(value)='text' AND instr(value,char(0))=0 THEN CASE WHEN name='attribution' THEN substr(value,1,512) WHEN length(CAST(value AS BLOB))<=512 THEN value END END FROM metadata WHERE name=? LIMIT 2"
    const val LEVELS = "SELECT DISTINCT zoom_level FROM tiles WHERE typeof(zoom_level)='integer' AND zoom_level BETWEEN 0 AND 19 AND typeof(tile_column)='integer' AND typeof(tile_row)='integer' AND tile_column BETWEEN 0 AND (1 << zoom_level)-1 AND tile_row BETWEEN 0 AND (1 << zoom_level)-1 AND typeof(tile_data)='blob' AND length(tile_data) BETWEEN 1 AND 1048576 ORDER BY zoom_level LIMIT 20"
    const val FIRST = "SELECT zoom_level,tile_column,tile_row FROM tiles WHERE typeof(zoom_level)='integer' AND zoom_level BETWEEN 0 AND 19 AND typeof(tile_column)='integer' AND typeof(tile_row)='integer' AND tile_column BETWEEN 0 AND (1 << zoom_level)-1 AND tile_row BETWEEN 0 AND (1 << zoom_level)-1 AND typeof(tile_data)='blob' AND length(tile_data) BETWEEN 1 AND 1048576 ORDER BY zoom_level LIMIT 1"
    const val TILE = "SELECT CASE WHEN typeof(tile_data)='blob' AND length(tile_data) BETWEEN 1 AND 1048576 THEN tile_data END FROM tiles WHERE zoom_level=CAST(? AS INTEGER) AND tile_column=CAST(? AS INTEGER) AND tile_row=CAST(? AS INTEGER) AND typeof(zoom_level)='integer' AND typeof(tile_column)='integer' AND typeof(tile_row)='integer' LIMIT 2"
}

internal fun nextRasterLevel(current: Int, closer: Boolean, levels: List<Int>?): Int {
    if (levels == null) return (current + if (closer) 1 else -1).coerceIn(0, 19)
    return levels.asSequence().filter { it in 0..19 && (if (closer) it > current else it < current) }
        .minByOrNull { abs(it - current) } ?: current
}

internal data class RasterStart(val zoom: Int, val center: OnlineMapProjection.Location, val fallback: Boolean)

internal suspend fun chooseRasterStart(
    levels: List<Int>, initial: OnlineTileCoordinates, target: OnlineMapProjection.Location?,
    preferredZoom: Int?, available: suspend (OnlineTileCoordinates) -> Boolean
): RasterStart? {
    val operation = currentCoroutineContext()
    operation.ensureActive()
    // A tile probe can finish synchronous I/O after cancellation. Do not
    // publish a camera start or query a fallback tile from that stale result.
    suspend fun checkedAvailable(tile: OnlineTileCoordinates): Boolean {
        operation.ensureActive()
        val present = available(tile)
        operation.ensureActive()
        return present
    }
    val tried = hashSetOf<OnlineTileCoordinates>()
    if (target != null && target.latitude in -85.05112878..85.05112878 && target.longitude in -180.0..180.0) {
        val wanted = (preferredZoom ?: 12).coerceIn(0,19)
        // Bounded probes for sparse files without an index.
        val near = levels.filter { it in 0..19 }.distinct()
            .sortedWith(compareBy<Int> { abs(it - wanted) }.thenBy { it }).take(3)
        for (z in near) {
            val tile = OnlineTileCoordinates.fromLocation(target.latitude,target.longitude,z)
            tried.add(tile)
            if (checkedAvailable(tile)) return RasterStart(z,target,false)
        }
    }
    if (initial in tried || !checkedAvailable(initial)) return null
    val center = OnlineMapProjection.unproject(
        OnlineMapProjection.Pixel((initial.x + 0.5)*256,(initial.y + 0.5)*256),initial.zoom)
    operation.ensureActive()
    return RasterStart(initial.zoom,center,target != null)
}

/** Preserve the location under the pinch centroid, including wrapped world coordinates. */
internal fun rasterZoomCenter(
    center: OnlineMapProjection.Pixel, zoom: Int, next: Int, dx: Double, dy: Double
): OnlineMapProjection.Location {
    require(zoom in 0..19 && next in 0..19)
    require(center.x.isFinite() && center.y.isFinite() && dx.isFinite() && dy.isFinite())
    val oldWorld = OnlineMapProjection.worldSize(zoom)
    val newWorld = OnlineMapProjection.worldSize(next)
    val scale = newWorld / oldWorld
    // Moving by an old world width changes the result by a whole number of new worlds.
    val x = (center.x % oldWorld) * scale + (dx % oldWorld) * (scale - 1.0)
    val y = (center.y.coerceIn(0.0, oldWorld) * scale + dy * (scale - 1.0)).coerceIn(0.0, newWorld)
    return OnlineMapProjection.unproject(OnlineMapProjection.Pixel(x,y),next)
}

internal fun rasterFailureLabel(offline: Boolean, zoom: Int, failures: Int, missing: Int): String {
    if (failures <= 0) return ""
    if (!offline) return "Часть онлайн-карты недоступна. Сохранённые точки доступны."
    val absent = missing.coerceIn(0,failures)
    val issues = buildList {
        if (absent > 0) add("нет в файле — $absent")
        if (failures > absent) add("не удалось прочитать — ${failures-absent}")
    }
    return "Масштаб $zoom. Участки карты: " + issues.joinToString(", ")
}
