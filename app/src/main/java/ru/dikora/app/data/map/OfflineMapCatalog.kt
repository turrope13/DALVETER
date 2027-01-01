package ru.dikora.app.data.map

import ru.dikora.app.data.backup.LocalRestoreWriteBarrier
import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.mapsforge.core.model.Tile
import org.mapsforge.core.util.MercatorProjection
import org.mapsforge.map.reader.MapFile
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Properties
import java.util.UUID
import kotlin.coroutines.coroutineContext

sealed interface OfflineMapImportResult {
    data class Imported(val entry: OfflineMapCatalogEntry) : OfflineMapImportResult
    data class Rejected(val reason: String) : OfflineMapImportResult
}

sealed interface OfflineMapVerificationResult {
    data class Opened(val entry: OfflineMapCatalogEntry) : OfflineMapVerificationResult
    data class Failed(val entry: OfflineMapCatalogEntry, val reason: String) : OfflineMapVerificationResult
}

/** SAF-only app-private catalog for candidate Mapsforge `.map` files; listing never scans directories. */
class OfflineMapCatalog(context: Context) {
    private val resolver: ContentResolver = context.applicationContext.contentResolver
    private val root = File(context.applicationContext.filesDir, "offline-map-catalog")
    private val index = File(root, "catalog.properties")
    private val maxImportBytes = 2L * 1024L * 1024L * 1024L

    suspend fun snapshot(): OfflineMapCatalogSnapshot = withContext(Dispatchers.IO) {
        synchronized(indexLock) {
            val data = readIndex()
            val entries = data.entries.map { entry ->
                val file = ownedFile(entry.id)
                when {
                    !file.isFile -> entry.copy(byteCount = 0L, state = OfflineMapState.OPEN_FAILED, stateMessage = "Локальный файл карты отсутствует.")
                    file.length() != entry.byteCount -> entry.copy(byteCount = file.length(), state = OfflineMapState.OPEN_FAILED, stateMessage = "Размер файла изменился. Проверьте карту.")
                    entry.state == OfflineMapState.VERIFYING && !verificationGate.isActive(entry.id) ->
                        entry.copy(state = OfflineMapState.CANDIDATE, stateMessage = "Проверка прервана. Запустите её повторно.")
                    else -> entry
                }
            }.sortedByDescending(OfflineMapCatalogEntry::importedAtEpochMillis)
            val active = data.activeMapId?.takeIf { id ->
                entries.any { it.id == id && (it.state == OfflineMapState.RENDERER_OPENED || it.state == OfflineMapState.RENDER_VERIFIED) }
            }
            OfflineMapCatalogSnapshot(entries, active, entries.sumOf(OfflineMapCatalogEntry::byteCount), data.activeMapId)
        }
    }

    suspend fun fileFor(id: String): File? = withContext(Dispatchers.IO) {
        synchronized(indexLock) {
            val data = readIndex()
            data.entries.firstOrNull { it.id == id && (it.state == OfflineMapState.RENDERER_OPENED || it.state == OfflineMapState.RENDER_VERIFIED) }
                ?.let { entry -> ownedFile(id).takeIf { it.isFile && it.length() == entry.byteCount } }
        }
    }

    suspend fun verify(id: String): OfflineMapVerificationResult = withContext(Dispatchers.IO) {
        val restoreLease = LocalRestoreWriteBarrier.instance.tryWriter() ?: return@withContext OfflineMapVerificationResult.Failed(OfflineMapCatalogEntry(id, "Карта", 0, "", 0), "Операция временно заблокирована.")
        var claimed = false
        try {
            val entry = synchronized(indexLock) {
                val current = readIndex()
                val found = current.entries.firstOrNull { it.id == id }
                    ?: return@withContext OfflineMapVerificationResult.Failed(
                        OfflineMapCatalogEntry(id, "Карта", 0, "", 0), "Файл больше не найден в каталоге."
                    )
                if (!verificationGate.acquire(id)) return@withContext OfflineMapVerificationResult.Failed(
                    found, "Проверка этой карты уже выполняется.")
                claimed = true
                val verifying = found.copy(state = OfflineMapState.VERIFYING, stateMessage = "Проверяем заголовок Mapsforge…")
                writeIndex(current.copy(entries = current.entries.map { if (it.id == id) verifying else it }))
                verifying
            }
            try {
                val file = ownedFile(id)
                require(file.isFile) { "Файл карты отсутствует в локальном хранилище." }
                require(file.length() == entry.byteCount) { "Размер файла карты изменился после импорта." }
                require(isMapsforgeHeader(file)) {
                    "Файл не содержит сигнатуру Mapsforge binary OSM. Возможно, файл повреждён или не является картой Mapsforge."
                }
                val digest = MessageDigest.getInstance("SHA-256")
                file.inputStream().use { input ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        coroutineContext.ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        require(count > 0) { "Чтение локальной карты остановилось." }
                        digest.update(buffer, 0, count)
                    }
                }
                require(digest.digest().toHex() == entry.sha256) { "Контрольная сумма SHA-256 изменилась после импорта." }
                val mapFile = MapFile(file)
                val metadata = try {
                    val info = mapFile.mapFileInfo
                    require(info.fileSize > 0L) { "Заголовок Mapsforge сообщает нулевой или некорректный размер карты." }
                    require(file.length() >= info.fileSize) {
                        "Файл повреждён или обрезан: размер на диске (${file.length()} Б) меньше размера в заголовке (${info.fileSize} Б)."
                    }
                    require(info.fileVersion in 3..5) {
                        "Версия формата Mapsforge v${info.fileVersion} не поддерживается (поддерживаются v3..v5)."
                    }
                    val box = info.boundingBox
                    require(box != null) {
                        "Заголовок Mapsforge содержит некорректные географические границы покрытия."
                    }
                    val coverage = mapFile.offlineCoverageFromHeaderAndTiles()
                    require(coverage.valid) {
                        "Заголовок Mapsforge содержит некорректные географические границы покрытия."
                    }
                    val probe = mapVerificationProbe(
                        coverage,
                        info.startPosition?.let { ru.dikora.app.data.PlaceCoordinates(it.latitude, it.longitude) },
                        info.startZoomLevel?.toInt(),
                        info.zoomLevelMin.toInt(),
                        info.zoomLevelMax.toInt(),
                    )
                    // A header-guided tile read is diagnostic, not pixel or coverage evidence.
                    val testRead = probe?.let {
                        val zoom = it.zoom.toByte()
                        val tileX = MercatorProjection.longitudeToTileX(it.point.longitude, zoom)
                        val tileY = MercatorProjection.latitudeToTileY(it.point.latitude, zoom)
                        try {
                            mapFile.readMapData(Tile(tileX, tileY, zoom, 256))
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            null
                        }
                    }

                    val verifiedState = mapTileDiagnosticState(testRead)
                    val stateMsg = when {
                        verifiedState == OfflineMapState.RENDER_VERIFIED ->
                            "Mapsforge v${info.fileVersion}: в тестовом блоке найдены данные карты."
                        testRead != null ->
                            "Mapsforge v${info.fileVersion}: заголовок прочитан, тестовый блок пуст."
                        else ->
                            "Mapsforge v${info.fileVersion}: заголовок прочитан, тестовое чтение не вернуло данных."
                    }

                    entry.copy(
                        state = verifiedState,
                        stateMessage = stateMsg,
                        formatVersion = info.fileVersion,
                        coverage = coverage,
                        mapDateEpochMillis = info.mapDate,
                        createdBy = info.createdBy,
                        sourceComment = info.comment
                    )
                } finally {
                    mapFile.close()
                }
                coroutineContext.ensureActive()
                synchronized(indexLock) {
                    val latest = readIndex()
                    check(latest.entries.any { it.id == id && it.state == OfflineMapState.VERIFYING }) { "Карта изменилась во время проверки." }
                    val updatedEntries = latest.entries.map { if (it.id == id) metadata else it }
                    writeIndex(latest.copy(entries = updatedEntries))
                }
                OfflineMapVerificationResult.Opened(metadata)
            } catch (cancelled: CancellationException) {
                synchronized(indexLock) {
                    val latest = readIndex()
                    writeIndex(latest.copy(entries = latest.entries.map {
                        if (it.id == id) entry.copy(state = OfflineMapState.CANDIDATE, stateMessage = "Проверка отменена.") else it
                    })) // Keep the requested selection; a failed check must not enable online fallback.
                }
                throw cancelled
            } catch (failure: Exception) {
                val failed = entry.copy(
                    state = OfflineMapState.OPEN_FAILED,
                    stateMessage = failure.message ?: "Mapsforge не смог открыть карту."
                )
                synchronized(indexLock) {
                    val latest = readIndex()
                    // Retain the requested selection until the user explicitly deactivates or removes it.
                    writeIndex(latest.copy(entries = latest.entries.map { if (it.id == id) failed else it }))
                }
                OfflineMapVerificationResult.Failed(failed, failed.stateMessage ?: "Карта не открыта.")
            }
        } finally {
            if (claimed) synchronized(indexLock) { verificationGate.release(id) }
            restoreLease.close()
        }
    }

    suspend fun activate(id: String): Result<Unit> = withContext(Dispatchers.IO) {
        val restoreLease = LocalRestoreWriteBarrier.instance.tryWriter() ?: return@withContext Result.failure(IllegalStateException("Операция временно заблокирована."))
        try {
            runCatching {
                synchronized(indexLock) {
                    val data = readIndex()
                    val selected = data.entries.firstOrNull { it.id == id }
                        ?: error("Карта больше не найдена в каталоге.")
                    check(selected.state == OfflineMapState.RENDERER_OPENED || selected.state == OfflineMapState.RENDER_VERIFIED) {
                        "Сначала проверьте карту движком Mapsforge."
                    }
                    val file = ownedFile(id)
                    check(file.isFile && file.length() == selected.byteCount) { "Файл карты отсутствует или изменился. Проверьте карту." }
                    writeIndex(data.copy(activeMapId = id))
                }
            }
        } finally {
            restoreLease.close()
        }
    }

    suspend fun deactivate(): Result<Unit> = withContext(Dispatchers.IO) {
        val restoreLease = LocalRestoreWriteBarrier.instance.tryWriter() ?: return@withContext Result.failure(IllegalStateException("Операция временно заблокирована."))
        try {
            runCatching {
                synchronized(indexLock) {
                    val data = readIndex()
                    if (data.activeMapId != null) writeIndex(data.copy(activeMapId = null))
                }
            }
        } finally {
            restoreLease.close()
        }
    }

    suspend fun remove(id: String): Result<Unit> = withContext(Dispatchers.IO) {
        val restoreLease = LocalRestoreWriteBarrier.instance.tryWriter() ?: return@withContext Result.failure(IllegalStateException("Операция временно заблокирована."))
        try {
            runCatching {
                synchronized(indexLock) {
                    require(runCatching { UUID.fromString(id) }.isSuccess) { "Некорректный идентификатор каталога." }
                    val data = readIndex()
                    require(data.entries.any { it.id == id }) { "Карта больше не найдена в локальном каталоге." }
                    check(!verificationGate.isActive(id)) { "Дождитесь окончания проверки карты перед удалением." }
                    val file = ownedFile(id)
                    val unlinkGuard = MapUnlinkGuard(file)
                    val updated = data.copy(entries = data.entries.filterNot { it.id == id }, activeMapId = data.activeMapId.takeUnless { it == id })
                    MapRemovalTransaction.remove(
                        commitIndex = { writeIndex(updated) },
                        deleteFile = unlinkGuard::unlink,
                        rollbackIndex = { writeIndex(data) }
                    )
                }
            }
        } finally {
            restoreLease.close()
        }
    }

    /** User-requested scan; normal catalogue reads never enumerate unindexed files. */
    suspend fun scanRecoveryCandidates(): MapRecoveryScan = withContext(Dispatchers.IO) {
        val ctx = coroutineContext
        synchronized(indexLock) {
            MapOrphanRecovery.scan(root, readIndex().entries.mapTo(hashSetOf()) { it.id }) { ctx.ensureActive() }
        }
    }

    /** Re-index a selected orphan as an unverified candidate. Never activate or delete it. */
    suspend fun recoverCandidate(candidate: MapRecoveryCandidate): OfflineMapCatalogEntry = withContext(Dispatchers.IO) {
        val lease = LocalRestoreWriteBarrier.instance.tryWriter() ?: error("Операция временно заблокирована.")
        try {
            val ctx = coroutineContext
            synchronized(indexLock) {
                val data = readIndex()
                require(data.entries.none { it.id == candidate.id }) { "Карта уже находится в каталоге." }
                require(data.entries.size < 100_000) { "Каталог карт заполнен." }
                val recovered = MapOrphanRecovery.inspect(root, candidate) { ctx.ensureActive() }
                val entry = OfflineMapCatalogEntry(candidate.id, "Восстановленная карта ${candidate.id.take(8)}.map",
                    recovered.byteCount, recovered.sha256, System.currentTimeMillis(),
                    stateMessage = "Восстановлена запись каталога. Исходное имя и источник неизвестны. Проверьте карту движком Mapsforge.")
                ctx.ensureActive()
                writeIndex(data.copy(entries = data.entries + entry))
                entry
            }
        } finally { lease.close() }
    }

    suspend fun import(
        uri: Uri, onProgress: (Long, Long?) -> Unit = { _, _ -> },
    ): OfflineMapImportResult = withContext(Dispatchers.IO) {
        val restoreLease = LocalRestoreWriteBarrier.instance.tryWriter() ?: return@withContext OfflineMapImportResult.Rejected("Операция временно заблокирована.")
        try {
            val displayName = queryDisplayName(uri)
                ?: return@withContext OfflineMapImportResult.Rejected("Не удалось прочитать имя выбранного файла.")
            if (!displayName.endsWith(".map", ignoreCase = true)) {
                return@withContext OfflineMapImportResult.Rejected("Выберите файл .map. MBTiles и PMTiles не подходят для движка Mapsforge.")
            }
            val declaredSize = querySize(uri)
            if (declaredSize != null && declaredSize < MAPSFORGE_PREFIX_BYTES) {
                return@withContext OfflineMapImportResult.Rejected("Файл карты слишком короткий.")
            }
            if (declaredSize != null && declaredSize > maxImportBytes) {
                return@withContext OfflineMapImportResult.Rejected("Файл больше допустимого лимита 2 ГиБ.")
            }
            if (java.nio.file.Files.isSymbolicLink(root.toPath())) {
                return@withContext OfflineMapImportResult.Rejected("Недопустимый каталог карт.")
            }
            if (!root.isDirectory && !root.mkdirs() && !root.isDirectory) {
                return@withContext OfflineMapImportResult.Rejected("Не удалось создать локальный каталог карт.")
            }
            val availableBeforeCopy = root.usableSpace
            if (availableBeforeCopy < MAPSFORGE_PREFIX_BYTES ||
                (declaredSize != null && declaredSize > availableBeforeCopy)) {
                return@withContext OfflineMapImportResult.Rejected("Недостаточно свободного места для импорта.")
            }
            val temp = File(root, ".import-${UUID.randomUUID()}.tmp")
            try {
                val input = resolver.openInputStream(uri)
                    ?: return@withContext OfflineMapImportResult.Rejected("Файл больше недоступен через SAF.")
                val copied = try {
                    input.use { source ->
                        val ctx = coroutineContext
                        FileOutputStream(temp).use { target ->
                            val result = copyMapCandidateWithProgress(source, target, maxImportBytes, availableBeforeCopy,
                                declaredSize, onProgress = { onProgress(it, declaredSize) }) { ctx.ensureActive() }
                            target.fd.sync()
                            result
                        }
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    return@withContext OfflineMapImportResult.Rejected(failure.message ?: "Не удалось скопировать выбранный файл.")
                }
                coroutineContext.ensureActive()
                val id = UUID.randomUUID().toString()
                val file = ownedFile(id)
                val entry = OfflineMapCatalogEntry(id, displayName, copied.bytes, copied.sha256, System.currentTimeMillis())
                val importContext = coroutineContext
                synchronized(indexLock) {
                    val latest = readIndex()
                    require(latest.entries.size < 100_000) { "Каталог карт заполнен." }
                    importContext.ensureActive()
                    check(java.nio.file.Files.notExists(file.toPath(), java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
                        "Локальный файл карты уже существует. Повторите импорт."
                    }
                    commitPromotedMapImport(
                        promote = { promoteAtomically(temp, file) },
                        writeIndex = { writeIndex(latest.copy(entries = latest.entries + entry)) },
                        observeIndex = {
                            val found = readIndex().entries.singleOrNull { it.id == id }
                            when {
                                found == null -> MapImportIndexReceipt.MISSING
                                found == entry && file.isFile && file.length() == entry.byteCount -> MapImportIndexReceipt.PRESENT
                                else -> MapImportIndexReceipt.UNKNOWN
                            }
                        },
                    )
                }
                OfflineMapImportResult.Imported(entry)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                OfflineMapImportResult.Rejected(failure.message ?: "Не удалось импортировать файл.")
            } finally {
                if (temp.exists()) temp.delete()
            }
        } finally {
            restoreLease.close()
        }
    }

    private fun queryDisplayName(uri: Uri): String? = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (!cursor.moveToFirst()) null else cursor.getString(0)?.takeIf(String::isNotBlank)
    }

    private fun querySize(uri: Uri): Long? = resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
        if (!cursor.moveToFirst() || cursor.isNull(0)) null else cursor.getLong(0).takeIf { it >= 0L }
    }

    private fun ownedFile(id: String): File {
        require(runCatching { UUID.fromString(id).toString() }.getOrNull() == id) { "Некорректный идентификатор каталога." }
        val file = File(root, "$id.map")
        check(!java.nio.file.Files.isSymbolicLink(root.toPath()) &&
            !java.nio.file.Files.isSymbolicLink(file.toPath())) { "Недопустимый путь файла карты." }
        return file
    }

    private data class CatalogIndex(
        val entries: List<OfflineMapCatalogEntry> = emptyList(),
        val activeMapId: String? = null
    )

    private fun readIndex(): CatalogIndex {
        check(!java.nio.file.Files.isSymbolicLink(root.toPath()) &&
            !java.nio.file.Files.isSymbolicLink(index.toPath())) { "Недопустимый путь каталога карт." }
        if (!index.exists()) return CatalogIndex()
        check(index.isFile) { "Индекс каталога карт недоступен." }
        check(index.length() <= MAX_MAP_CATALOG_BYTES) { "Индекс каталога карт превышает допустимый размер." }
        val properties = index.inputStream().use { readMapCatalogProperties(it) }
        val count = properties.getProperty("count")?.toIntOrNull()?.takeIf { it in 0..100_000 }
            ?: error("Некорректное количество записей каталога карт.")
        val ids = hashSetOf<String>()
        val entries = (0 until count).map { ordinal ->
            val prefix = "entry.$ordinal."
            fun invalid(): Nothing = error("Повреждена запись каталога карт №${ordinal + 1}.")
            val id = properties.getProperty(prefix + "id") ?: invalid()
            if (runCatching { UUID.fromString(id).toString() }.getOrNull() != id || !ids.add(id)) invalid()
            val name = properties.getProperty(prefix + "name")?.takeIf(String::isNotBlank) ?: invalid()
            val size = properties.getProperty(prefix + "bytes")?.toLongOrNull()?.takeIf { it in 1..maxImportBytes } ?: invalid()
            val hash = properties.getProperty(prefix + "sha256")?.takeIf { it.matches(Regex("[0-9a-f]{64}")) } ?: invalid()
            val imported = properties.getProperty(prefix + "imported")?.toLongOrNull()?.takeIf { it > 0L } ?: invalid()
            val state = properties.getProperty(prefix + "state")?.let {
                runCatching { OfflineMapState.valueOf(it) }.getOrNull() ?: invalid()
            } ?: OfflineMapState.CANDIDATE
            val coverageKeys = listOf("minLat", "minLon", "maxLat", "maxLon")
            val coverageRaw = coverageKeys.map { properties.getProperty(prefix + it) }
            val coverage = if (coverageRaw.all { it == null }) null else {
                val coordinates = coverageRaw.map { it?.toDoubleOrNull()?.takeIf(Double::isFinite) ?: invalid() }
                val (minLat, minLon, maxLat, maxLon) = coordinates
                val parsed = OfflineMapCoverage(minLat, minLon, maxLat, maxLon)
                if (!parsed.valid) invalid()
                parsed
            }
            OfflineMapCatalogEntry(
                id = id,
                displayName = name,
                byteCount = size,
                sha256 = hash,
                importedAtEpochMillis = imported,
                state = state,
                stateMessage = properties.getProperty(prefix + "message"),
                formatVersion = properties.getProperty(prefix + "formatVersion")?.toIntOrNull(),
                coverage = coverage,
                mapDateEpochMillis = properties.getProperty(prefix + "mapDate")?.toLongOrNull(),
                createdBy = properties.getProperty(prefix + "createdBy"),
                sourceComment = properties.getProperty(prefix + "sourceComment"),
                attribution = properties.getProperty(prefix + "attribution")
            )
        }
        // A truncated count must not hide existing rows before the next write.
        check(validMapCatalogOrdinals(properties, count)) { "Индекс содержит записи вне указанного количества." }
        val active = properties.getProperty("activeMapId")
        check(active == null || active in ids) { "Активная карта отсутствует в индексе." }
        return CatalogIndex(entries, active)
    }

    private fun writeIndex(data: CatalogIndex) {
        val properties = Properties()
        properties.setProperty("count", data.entries.size.toString())
        data.activeMapId?.let { properties.setProperty("activeMapId", it) }
        data.entries.forEachIndexed { ordinal, entry ->
            val prefix = "entry.$ordinal."
            properties.setProperty(prefix + "id", entry.id)
            properties.setProperty(prefix + "name", entry.displayName)
            properties.setProperty(prefix + "bytes", entry.byteCount.toString())
            properties.setProperty(prefix + "sha256", entry.sha256)
            properties.setProperty(prefix + "imported", entry.importedAtEpochMillis.toString())
            properties.setProperty(prefix + "state", entry.state.name)
            entry.stateMessage?.let { properties.setProperty(prefix + "message", it) }
            entry.formatVersion?.let { properties.setProperty(prefix + "formatVersion", it.toString()) }
            entry.coverage?.let { coverage ->
                properties.setProperty(prefix + "minLat", coverage.minLatitude.toString())
                properties.setProperty(prefix + "minLon", coverage.minLongitude.toString())
                properties.setProperty(prefix + "maxLat", coverage.maxLatitude.toString())
                properties.setProperty(prefix + "maxLon", coverage.maxLongitude.toString())
            }
            entry.mapDateEpochMillis?.let { properties.setProperty(prefix + "mapDate", it.toString()) }
            entry.createdBy?.let { properties.setProperty(prefix + "createdBy", it) }
            entry.sourceComment?.let { properties.setProperty(prefix + "sourceComment", it) }
            entry.attribution?.let { properties.setProperty(prefix + "attribution", it) }
        }
        val tempIndex = File(root, ".catalog-${UUID.randomUUID()}.tmp")
        try {
            FileOutputStream(tempIndex).use { output ->
                properties.store(output, "Dikora offline map catalog; format is confirmed only by Mapsforge reader open")
                output.fd.sync()
            }
            check(tempIndex.length() <= MAX_MAP_CATALOG_BYTES) { "Индекс каталога карт превышает допустимый размер." }
            promoteAtomically(tempIndex, index)
        } finally {
            if (tempIndex.exists()) tempIndex.delete()
        }
    }

    private fun promoteAtomically(source: File, destination: File) {
        try {
            java.nio.file.Files.move(
                source.toPath(), destination.toPath(),
                java.nio.file.StandardCopyOption.ATOMIC_MOVE,
                java.nio.file.StandardCopyOption.REPLACE_EXISTING
            )
        } catch (failure: Exception) {
            throw IllegalStateException("Не удалось атомарно завершить локальную запись файла.", failure)
        }
    }

    private fun ByteArray.toHex(): String = joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }

    companion object {
        private val indexLock = Any()
        private val verificationGate = MapVerificationGate()

        const val MAPSFORGE_MAGIC_STRING = MAPSFORGE_MAGIC

        /** Validates whether the given file starts with the Mapsforge binary map signature. */
        fun isMapsforgeHeader(file: File): Boolean {
            if (!file.isFile || file.length() < 24) return false
            return try {
                file.inputStream().use { readMapsforgePrefix(it) }
                true
            } catch (_: Exception) {
                false
            }
        }
    }
}
