package ru.dikora.app.ui.map

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.*
import java.io.File

/** A read-only session over a bounded private copy. Never resolves a URI to a filesystem path. */
internal class MbTilesReader(private val db: SQLiteDatabase) {
    private fun metadata(key: String) = db.rawQuery(RasterSql.META, arrayOf(key)).use {
        if (!it.moveToFirst()) null else {
            require(!it.isNull(0)) { "Некорректное поле MBTiles" }
            val value = it.getString(0)
            require(!it.moveToNext()) { "Повтор поля MBTiles" }
            value
        }
    }

    init {
        check(db.isReadOnly)
        db.rawQuery("SELECT name, type, sql FROM sqlite_master WHERE name IN ('tiles','metadata')", null).use {
            var count = 0
            while (it.moveToNext()) {
                require(it.getString(1) == "table" && it.getString(2).trimStart().startsWith("CREATE TABLE", true))
                count++
            }
            require(count == 2)
        }
        require(metadata("format")?.lowercase() in setOf("png", "jpg", "jpeg", "webp"))
    }

    private val xyz = when (metadata("scheme")?.lowercase()) {
        "xyz" -> true
        null, "tms" -> false
        else -> error("Неизвестная схема MBTiles")
    }
    val credit = metadata("attribution")?.replace(Regex("<[^>]+>"), "")?.takeIf { it.isNotBlank() }
        ?: "MBTiles · автор не указан"
    val levels = db.rawQuery(RasterSql.LEVELS, null).use { cursor ->
        buildList<Int> { while (cursor.moveToNext()) add(cursor.getInt(0)) }
    }
    val initial = db.rawQuery(RasterSql.FIRST, null).use {
        require(it.moveToFirst())
        val z = Math.toIntExact(it.getLong(0))
        val x = Math.toIntExact(it.getLong(1))
        val row = Math.toIntExact(it.getLong(2))
        OnlineTileCoordinates(z, x, mbTilesRow(z, row, xyz))
    }

    suspend fun load(tile: OnlineTileCoordinates): ByteArray = withContext(Dispatchers.IO) {
        val row = mbTilesRow(tile.zoom, tile.y, xyz)
        db.rawQuery(RasterSql.TILE,
            arrayOf(tile.zoom.toString(), tile.x.toString(), row.toString())
        ).use {
            if (!it.moveToFirst()) throw OnlineTileMissingException("За пределами покрытия")
            // RasterSql returns NULL without materializing malformed or oversized blobs.
            if (it.isNull(0)) throw OnlineTileMissingException("Плитка MBTiles повреждена или превышает 1 МБ")
            val bytes = it.getBlob(0)
            require(!it.moveToNext()) { "Повтор координат MBTiles" }
            bytes
        }
    }
}

/** One process owns the session cache. Never remove another active viewer's file. */
internal object RasterSessions {
    private val active = mutableSetOf<File>()
    @Synchronized fun open(cache: File): File {
        val root = File(cache, "dalveter-mbtiles")
        require(!java.nio.file.Files.isSymbolicLink(root.toPath()))
        check(root.isDirectory || root.mkdir())
        root.listFiles()?.forEach { old ->
            if (old !in active && old.name.matches(Regex("dv-raster-[0-9]+[.]mbtiles")) &&
                java.nio.file.Files.isRegularFile(old.toPath(), java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
                old.delete()
            }
        }
        return File.createTempFile("dv-raster-", ".mbtiles", root).also { active.add(it) }
    }
    @Synchronized fun close(file: File) {
        if (active.remove(file)) file.delete()
    }
}

private suspend fun copyMap(context: Context, uri: Uri, target: File) {
    require(uri.scheme == "content")
    val limit = minOf(1024L * 1024 * 1024, target.usableSpace - 128L * 1024 * 1024)
    require(limit > 0)
    requireNotNull(context.contentResolver.openInputStream(uri)).use { source ->
        target.outputStream().use { out ->
            val buffer = ByteArray(65536)
            var total = 0L
            while (true) {
                currentCoroutineContext().ensureActive()
                val count = source.read(buffer)
                if (count < 0) break
                total += count
                require(count > 0 && total <= limit)
                if (total % (4 * 1024 * 1024) < count) require(target.usableSpace > 128L * 1024 * 1024)
                out.write(buffer, 0, count)
            }
        }
    }
    val signature = ByteArray(16)
    target.inputStream().use { java.io.DataInputStream(it).readFully(signature) }
    require(signature.contentEquals("SQLite format 3\u0000".toByteArray()))
}

private data class RasterView(val reader: MbTilesReader, val start: RasterStart)

@Composable
internal fun MbTilesViewer(uri: Uri, request: MapViewRequest, close: () -> Unit, select: (String) -> Unit) {
    val context = LocalContext.current.applicationContext
    var view by remember(uri) { mutableStateOf<RasterView?>(null) }
    var error by remember(uri) { mutableStateOf(false) }
    LaunchedEffect(uri) {
        try {
            withContext(Dispatchers.IO) {
                val file = RasterSessions.open(context.cacheDir)
                try {
                    copyMap(context, uri, file)
                    SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY or
                        SQLiteDatabase.NO_LOCALIZED_COLLATORS, android.database.DatabaseErrorHandler { }).use { db ->
                        val opened = MbTilesReader(db)
                        val viewport = request.cameraCommand?.viewport ?: request.viewport
                        val chosen = request.selectedPlaceId?.let { id ->
                            request.points.singleOrNull { it.placeId == id }?.coordinates
                        } ?: request.cameraCommand?.viewport?.center ?: request.initialCenter ?: viewport?.center
                        val target = chosen?.let { OnlineMapProjection.Location(it.latitude, it.longitude) }
                        val start = requireNotNull(chooseRasterStart(opened.levels, opened.initial, target, viewport?.zoom) { tile ->
                            currentCoroutineContext().ensureActive()
                            try {
                                decodeRasterTile(opened.load(tile)).recycle()
                                true
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: OnlineTileMissingException) {
                                false
                            } catch (_: IllegalArgumentException) {
                                false
                            }
                        })
                        withContext(Dispatchers.Main) { view = RasterView(opened,start) }
                        awaitCancellation()
                    }
                } finally { RasterSessions.close(file) }
            }
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { error = true }
    }
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding()) {
                val session = view
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = close) { Text("Закрыть MBTiles") }
                }
                when {
                    error -> Text("Карта не открыта. Проверьте свободное место и файл MBTiles до 1 ГиБ. Нужны таблица tiles, однозначные записи и растровые плитки 256 × 256.")
                    session == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
                    else -> {
                        val source = session.reader
                        val start = session.start
                        var zoom by remember(source) { mutableIntStateOf(start.zoom) }
                        var center by remember(source) { mutableStateOf(start.center) }
                        var showFallback by remember(source) { mutableStateOf(start.fallback) }
                        if (showFallback) TextButton(onClick = { showFallback = false }) {
                            Text("Для выбранной точки не удалось открыть плитку на проверенных масштабах. Показан другой участок. Скрыть")
                        }
                        TextButton(onClick = { center = start.center; zoom = start.zoom }) {
                            Text("К началу карты · масштаб $zoom")
                        }
                        OnlineRasterSurface(center.latitude, center.longitude, zoom, Modifier.fillMaxSize(),
                            points = request.points, userPosition = request.userPosition, local = source,
                            onZoomChanged = { zoom = it }, onPlaceSelected = select,
                            onCenterChanged = { lat, lon -> center = OnlineMapProjection.Location(lat, lon) })
                    }
                }
            }
        }
    }
}
