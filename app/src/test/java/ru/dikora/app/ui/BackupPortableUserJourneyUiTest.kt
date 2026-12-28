package ru.dikora.app.ui

import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.content.pm.ApplicationInfo
import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.core.app.ActivityOptionsCompat
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.LinkOption
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.zip.ZipFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.PlaceEntry
import ru.dikora.app.data.PlaceLoadResult
import ru.dikora.app.data.PlaceUpdateResult
import ru.dikora.app.data.backup.BackupArchiveManager
import ru.dikora.app.data.backup.BackupRestoreMode
import ru.dikora.app.data.backup.BackupRestoreExecutionStatus
import ru.dikora.app.data.backup.BackupValidationStatus
import ru.dikora.app.data.backup.BackupVerificationStatus
import ru.dikora.app.data.backup.MapPhotoRestorePlan
import ru.dikora.app.ui.screens.BackupCenterScreen
import ru.dikora.app.ui.theme.DikoraTheme

/**
 * Actual public export and read-only validation through simulated Android SAF results.
 * Two fresh, distinct synthetic storage contexts, one real scratch ZIP. No external
 * providers, user records, real device or public restore. The separate photo diagnostic
 * verifies a read-only synthetic MAP media plan, with no restore execution.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w480dp-h1100dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BackupPortableUserJourneyUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun publicExportCanBeReadOnFreshSyntheticInstallationWithoutEnablingRestore() {
        val app = RuntimeEnvironment.getApplication()
        assertTrue(app.javaClass == Application::class.java)
        val sandbox = RuntimeEnvironment.getTempDirectory().basePath.toFile().canonicalFile
        val cache = app.cacheDir.canonicalFile
        assertTrue(cache.toPath().startsWith(sandbox.toPath()) && cache != sandbox)
        assertTrue(Files.isDirectory(cache.toPath(), LinkOption.NOFOLLOW_LINKS))
        val root = Files.createTempDirectory(cache.toPath(), "dalveter-portable-test-").toFile().canonicalFile
        assertTrue(root.parentFile == cache && Files.isDirectory(root.toPath(), LinkOption.NOFOLLOW_LINKS))
        val unique = "backup_portable_" + UUID.randomUUID().toString().replace("-", "") + "_"
        val source = IsolatedContext(app, childDir(root, "source"), unique + "source_")
        val target = IsolatedContext(app, childDir(root, "target"), unique + "target_")
        assertNotEquals(source.filesDir.canonicalFile, target.filesDir.canonicalFile)
        assertNotEquals(source.cacheDir.canonicalFile, target.cacheDir.canonicalFile)
        assertNotEquals(source.getDatabasePath("dikora_journal.db").canonicalFile, target.getDatabasePath("dikora_journal.db").canonicalFile)
        val sourcePlace = PlaceEntry("synthetic-src-place", "Источник", "Синтетическая запись", 1767000000000L)
        val targetPlace = PlaceEntry("synthetic-dst-place", "Приёмник", "Синтетическая контрольная запись", 1767000001000L)
        val archive = File(root, "portable-test.zip")
        val uri = Uri.parse("content://dalveter.synthetic.portable." + unique.replace("_", "") + "/archive")
        val writes = AtomicInteger()
        val reads = AtomicInteger()
        val providerShadow = shadowOf(app.contentResolver)
        providerShadow.registerOutputStreamSupplier(uri) {
            assertTrue(archive.canonicalFile.parentFile == root && !Files.isSymbolicLink(archive.toPath()))
            writes.incrementAndGet()
            FileOutputStream(archive, false)
        }
        providerShadow.registerInputStreamSupplier(uri) {
            assertTrue(archive.isFile && archive.canonicalFile.parentFile == root && !Files.isSymbolicLink(archive.toPath()))
            reads.incrementAndGet()
            FileInputStream(archive)
        }

        var installation by mutableStateOf<IsolatedContext?>(source)
        var mounted = false
        try {
            seed(source, sourcePlace)
            seed(target, targetPlace)
            assertNoJournalOrMedia(source)
            assertNoJournalOrMedia(target)
            val aBefore = source.nonEmptySnapshot()
            val bBefore = target.nonEmptySnapshot()
            assertNotEquals(aBefore, bBefore)
            val registry = SyntheticPicker()
            val owner = object : ActivityResultRegistryOwner { override val activityResultRegistry = registry }
            compose.setContent {
                installation?.let { current ->
                    key(current) {
                        CompositionLocalProvider(LocalContext provides current, LocalActivityResultRegistryOwner provides owner) {
                            DikoraTheme(darkTheme = false) { BackupCenterScreen(onBack = {}) }
                        }
                    }
                }
            }
            mounted = true

            restoreBlocked()
            compose.onNodeWithText("Создать копию").performScrollTo().assertIsEnabled().performClick()
            await("Состав локального архива").assertIsDisplayed()
            compose.onNodeWithText("MAP: исходных 1", substring = true).performScrollTo().assertIsDisplayed()
            assertEquals(0, writes.get()); assertEquals(0, reads.get())
            compose.onNodeWithText("Выбрать место").assertIsDisplayed().assertHasClickAction().performClick()
            compose.runOnIdle {
                assertEquals(1, registry.createLaunches)
                assertEquals(0, registry.verifyLaunches)
                registry.deliver(uri)
            }
            await("Архив проверен до записи, затем подтверждено совпадение всех байтов (SHA-256). Полнота и согласованность данных не гарантированы; восстановление остаётся заблокированным.").performScrollTo().assertIsDisplayed()
            assertEquals(1, writes.get()); assertEquals(1, reads.get())
            assertTrue(archive.isFile && archive.length() in 1..8_000_000L)
            val evidence = inspectArchive(archive, sourcePlace.id, targetPlace.id)
            val archiveHash = digest(archive.readBytes())
            assertSourceAndTarget(source, target, sourcePlace, targetPlace, aBefore, bBefore)
            println("BACKUP_PORTABLE_SOURCE_OK create=1 write=1 readback=1 mapRecord=1 bytesVerified=true sourceUnchanged=true")
            restoreBlocked()

            // New real composition/manager with an independent, previously seeded
            // synthetic store. Only the exact scratch document is carried over.
            compose.runOnIdle { installation = target }
            await("Резервная копия создаётся локально и сохраняется только в выбранное вами место.").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Результат проверки архива").assertDoesNotExist()
            compose.onNodeWithText("Архив проверен до записи", substring = true).assertDoesNotExist()
            assertEquals(1, registry.createLaunches); assertEquals(0, registry.verifyLaunches)
            compose.onNodeWithText("Проверить архив").performScrollTo().assertIsEnabled().performClick()
            compose.runOnIdle {
                assertEquals(1, registry.verifyLaunches)
                registry.deliver(uri)
            }
            await("Результат проверки архива").performScrollTo().assertIsDisplayed()
            await("Есть ограничения").performScrollTo().assertIsDisplayed()
            await("Архив: ${evidence.archiveStatus} · VALID_WITH_WARNINGS").performScrollTo().assertIsDisplayed()
            await("Создан: ${evidence.createdAt}").performScrollTo().assertIsDisplayed()
            await("SHA-256: VALID").performScrollTo().assertIsDisplayed()
            await("Готовность: BLOCKED").performScrollTo().assertIsDisplayed()
            await(evidence.mapRow).performScrollTo().assertIsDisplayed()
            await("Предварительная проверка не изменяет данные устройства.").performScrollTo().assertIsDisplayed()
            restoreBlocked()
            assertEquals(1, writes.get()); assertEquals(2, reads.get())
            assertEquals(archiveHash, digest(archive.readBytes()))
            assertSourceAndTarget(source, target, sourcePlace, targetPlace, aBefore, bBefore)
            assertEquals(1, registry.createLaunches); assertEquals(1, registry.verifyLaunches)
            println("BACKUP_PORTABLE_TARGET_OK verify=1 totalReads=2 totalWrites=1 sameArchive=true sourceUnchanged=true targetUnchanged=true restoreAction=0")
            println("BACKUP_PORTABLE_JOURNEY_OK syntheticContexts=2 actualPublicExport=true actualReadOnlyVerification=true restoreEnabled=false migrationProved=false")
        } finally {
            // Clear only explicitly tracked, unique synthetic namespaces and the
            // owned, canonical temporary directory; never inspect an old singleton.
            if (mounted) {
                compose.runOnIdle { installation = null }
                compose.waitForIdle()
            }
            source.clearOwnPrefs()
            target.clearOwnPrefs()
            assertTrue(root.canonicalFile.parentFile == cache && !Files.isSymbolicLink(root.toPath()))
            assertTrue(root.deleteRecursively())
        }
    }

    @Test fun verifiedMapPhotoPlanBindsArchiveOwnerPositionAndTarget() = runBlocking {
        withContext(Dispatchers.IO) {
            val app = RuntimeEnvironment.getApplication()
            assertTrue(app.javaClass == Application::class.java)
            val sandbox = RuntimeEnvironment.getTempDirectory().basePath.toFile().canonicalFile
            val cache = app.cacheDir.canonicalFile
            assertTrue(cache.toPath().startsWith(sandbox.toPath()) && cache != sandbox)
            assertTrue(Files.isDirectory(cache.toPath(), LinkOption.NOFOLLOW_LINKS))
            val root = Files.createTempDirectory(cache.toPath(), "dalveter-photo-archive-").toFile().canonicalFile
            assertTrue(root.parentFile == cache && Files.isDirectory(root.toPath(), LinkOption.NOFOLLOW_LINKS))
            val prefix = "backup_portable_" + UUID.randomUUID().toString().replace("-", "") + "_"
            val source = IsolatedContext(app, childDir(root, "source"), prefix + "source_")
            val target = IsolatedContext(app, childDir(root, "target"), prefix + "target_")
            val sourceName = "synthetic-source.jpg"
            val targetName = "synthetic-target.jpg"
            // Same minimal JPEG signature fixture as BackupArchiveTest; not a decoder test.
            val sourceBytes = byteArrayOf(0xff.toByte(), 0xd8.toByte(), 0xff.toByte(), 0x00)
            val targetBytes = byteArrayOf(0xff.toByte(), 0xd8.toByte(), 0xff.toByte(), 0x01)
            val sourcePlace = PlaceEntry("synthetic-src-place", "Источник", "Синтетическая запись", 1767000000000L, photoFileNames = listOf(sourceName))
            val targetPlace = PlaceEntry("synthetic-dst-place", "Приёмник", "Синтетическая запись", 1767000001000L, photoFileNames = listOf(targetName))
            fun seedPhoto(ctx: IsolatedContext, name: String, data: ByteArray) {
                val dir = childDir(childDir(ctx.filesDir, "places"), "photos")
                File(dir, name).writeBytes(data)
            }
            fun snapshot(ctx: IsolatedContext): Map<String, String> = ctx.filesDir.walkTopDown().filter { it.isFile }
                .associate { it.relativeTo(ctx.filesDir).invariantSeparatorsPath to digest(it.readBytes()) }
            fun segment(value: String): String = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(value.toByteArray(Charsets.UTF_8))
            try {
                seedPhoto(source, sourceName, sourceBytes)
                seedPhoto(target, targetName, targetBytes)
                assertTrue(LocalStore(source).updatePlaces { listOf(sourcePlace) } is PlaceUpdateResult.Updated)
                assertTrue(LocalStore(target).updatePlaces { listOf(targetPlace) } is PlaceUpdateResult.Updated)
                val a = BackupArchiveManager(source)
                val b = BackupArchiveManager(target)
                val sourceZip = File(root, "source.zip")
                val targetZip = File(root, "target.zip")
                val planA = a.prepare()
                val planB = b.prepare()
                assertEquals(1, planA.preview.photoCount)
                assertEquals(1, planB.preview.photoCount)
                sourceZip.outputStream().use { a.write(it, planA) }
                targetZip.outputStream().use { b.write(it, planB) }
                fun checkedArchive(file: File, manager: BackupArchiveManager, place: PlaceEntry, name: String, bytes: ByteArray): Pair<Map<String, String>, List<Pair<String, ByteArray>>> {
                    val report = file.inputStream().use { manager.validate(it) }
                    assertEquals(report.errors.joinToString(), BackupValidationStatus.VALID_WITH_WARNINGS, report.status)
                    assertEquals(BackupVerificationStatus.VALID, report.sha256Integrity)
                    assertEquals(1, report.photoCount)
                    val (data, media) = file.inputStream().use { manager.extractArchiveEntries(it) }
                    val map = requireNotNull(data["data/map.json"])
                    val rows = JSONArray(JSONObject(map).getJSONObject("stores").getJSONObject("dikora_local").getJSONObject("saved_places").getString("value"))
                    assertEquals(1, rows.length())
                    assertEquals(place.id, rows.getJSONObject(0).getString("id"))
                    assertEquals(name, rows.getJSONObject(0).getJSONArray("photoFileNames").getString(0))
                    val mediaId = "${place.id}#photo-0"
                    val path = "media/photos/map/${segment(place.id)}/${segment(mediaId)}.jpg"
                    assertEquals(1, media.size)
                    assertEquals(path, media.single().first)
                    assertNotEquals(name, path.substringAfterLast('/'))
                    assertArrayEquals(bytes, media.single().second)
                    ZipFile(file).use { zip ->
                        val manifest = JSONObject(zip.getInputStream(requireNotNull(zip.getEntry("manifest.json"))).use { it.readBytes() }.toString(Charsets.UTF_8))
                        val entries = manifest.getJSONArray("files")
                        val item = (0 until entries.length()).map(entries::getJSONObject).single { it.getString("path") == path }
                        assertEquals(place.id, item.getString("ownerRecordId"))
                        assertEquals(mediaId, item.getString("mediaId"))
                        assertEquals("MAP", item.getString("module"))
                        assertEquals("image/jpeg", item.getString("mimeType"))
                        assertEquals(digest(bytes), item.getString("sha256"))
                        val portable = JSONObject(zip.getInputStream(requireNotNull(zip.getEntry("contract/portable-data.json"))).use { it.readBytes() }.toString(Charsets.UTF_8))
                        val records = portable.getJSONArray("records")
                        val record = (0 until records.length()).map(records::getJSONObject).single {
                            it.getString("entityType") == "MAP_PLACE" && it.getString("stableId") == place.id
                        }
                        val reference = record.getJSONArray("mediaReferences").getJSONObject(0)
                        assertEquals(0, reference.getInt("position"))
                        val portableMedia = portable.getJSONArray("mediaManifest")
                        val p = (0 until portableMedia.length()).map(portableMedia::getJSONObject).single { it.getString("mediaId") == reference.getString("mediaId") }
                        assertEquals(path, p.getString("archivePath"))
                        assertEquals(place.id, p.getJSONObject("owner").getString("stableId"))
                        assertEquals("MAP_PLACE", p.getJSONObject("owner").getString("entityType"))
                        assertEquals(digest(bytes), p.getString("sha256"))
                    }
                    return mapOf("data/map.json" to map) to media
                }
                val (incoming, media) = checkedArchive(sourceZip, a, sourcePlace, sourceName, sourceBytes)
                checkedArchive(targetZip, b, targetPlace, targetName, targetBytes)
                val sourceHash = digest(sourceZip.readBytes()); val targetHash = digest(targetZip.readBytes())
                val sourceFiles = snapshot(source); val targetFiles = snapshot(target)
                val sourcePrefs = source.nonEmptySnapshot(); val targetPrefs = target.nonEmptySnapshot()
                for (mode in BackupRestoreMode.values()) {
                    val denied = sourceZip.inputStream().use { b.restore(it, mode) }
                    assertTrue(denied.isFailure)
                    assertTrue(denied.exceptionOrNull()?.message.orEmpty().contains("заблокировано"))
                    assertEquals(targetFiles, snapshot(target)); assertEquals(targetPrefs, target.nonEmptySnapshot())
                }
                println("BACKUP_MAP_PHOTO_ARCHIVE_CONTROL zip=2 hash=2 ownerPosition=2 realMedia=2 publicDenied=2")
                val (manifestBytes, mapBytes, contractBytes) = ZipFile(sourceZip).use { zip ->
                    fun bytes(path: String) = zip.getInputStream(requireNotNull(zip.getEntry(path))).use { it.readBytes() }
                    Triple(bytes("manifest.json"), bytes("data/map.json"), bytes("contract/portable-data.json"))
                }
                val inventory = mapOf(targetName to digest(targetBytes))
                fun plan(m: ByteArray = manifestBytes, c: ByteArray = contractBytes,
                         files: List<Pair<String, ByteArray>> = media,
                         target: Map<String, String> = inventory,
                         raw: ByteArray = mapBytes) = MapPhotoRestorePlan.prepare(m, raw, c, files, target)
                val intent = plan().single()
                assertEquals(sourceName, intent.localName)
                assertEquals(sourcePlace.id, intent.ownerId)
                assertEquals(0, intent.position)
                assertEquals(media.single().first, intent.archivePath)
                assertEquals(digest(sourceBytes), intent.sha256)
                assertEquals(sourceBytes.size, intent.byteCount)
                assertFalse(intent.targetAlreadyMatches)
                assertTrue(plan(target = inventory + (sourceName to digest(sourceBytes))).single().targetAlreadyMatches)
                fun reject(label: String, block: () -> Unit) {
                    var rejected = false
                    try { block() } catch (_: IllegalArgumentException) { rejected = true }
                    catch (_: org.json.JSONException) { rejected = true }
                    catch (_: NoSuchElementException) { rejected = true }
                    assertTrue("MAP_PHOTO_PLAN_ACCEPTED_$label", rejected)
                    println("BACKUP_MAP_PHOTO_PLAN_REJECT case=$label")
                }
                reject("changed-bytes") { plan(files = listOf(media.single().first to targetBytes)) }
                reject("duplicate-path") { plan(files = media + media) }
                reject("existing-collision") { plan(target = inventory + (sourceName to digest(targetBytes))) }
                reject("case-collision") { plan(target = inventory + (sourceName.uppercase(java.util.Locale.ROOT) to digest(sourceBytes))) }
                val badOwner = JSONObject(manifestBytes.toString(Charsets.UTF_8))
                val entries = badOwner.getJSONArray("files")
                (0 until entries.length()).map(entries::getJSONObject).single { it.getString("path") == media.single().first }
                    .put("ownerRecordId", targetPlace.id)
                reject("wrong-owner") { plan(m = badOwner.toString().toByteArray(Charsets.UTF_8)) }
                val badPosition = JSONObject(contractBytes.toString(Charsets.UTF_8))
                val records = badPosition.getJSONArray("records")
                (0 until records.length()).map(records::getJSONObject).single { it.getString("stableId") == sourcePlace.id }
                    .getJSONArray("mediaReferences").getJSONObject(0).put("position", 1)
                val changedContract = badPosition.toString().toByteArray(Charsets.UTF_8)
                fun rebind(path: String, raw: ByteArray): ByteArray {
                    val m = JSONObject(manifestBytes.toString(Charsets.UTF_8))
                    val rows = m.getJSONArray("files")
                    (0 until rows.length()).map(rows::getJSONObject).single { it.getString("path") == path }
                        .put("sha256", digest(raw)).put("size", raw.size)
                    return m.toString().toByteArray(Charsets.UTF_8)
                }
                // Modified in-memory documents are adversarial plan inputs, not validated archives.
                reject("wrong-position") { plan(m = rebind("contract/portable-data.json", changedContract), c = changedContract) }
                val unsafeMap = JSONObject(mapBytes.toString(Charsets.UTF_8))
                val wrapper = unsafeMap.getJSONObject("stores").getJSONObject("dikora_local").getJSONObject("saved_places")
                val rows = JSONArray(wrapper.getString("value"))
                rows.getJSONObject(0).put("photoFileNames", JSONArray().put("../unsafe.jpg"))
                wrapper.put("value", rows.toString())
                val badMap = unsafeMap.toString().toByteArray(Charsets.UTF_8)
                reject("unsafe-name") { plan(m = rebind("data/map.json", badMap), raw = badMap) }
                assertEquals(sourceFiles, snapshot(source)); assertEquals(sourcePrefs, source.nonEmptySnapshot())
                assertEquals(targetFiles, snapshot(target)); assertEquals(targetPrefs, target.nonEmptySnapshot())
                assertEquals(sourceHash, digest(sourceZip.readBytes())); assertEquals(targetHash, digest(targetZip.readBytes()))
                println("BACKUP_MAP_PHOTO_PLAN_OK actualZip=2 positive=2 rejects=7 sourceUnchanged=true targetUnchanged=true restoreEnabled=false")
            } finally {
                source.clearOwnPrefs(); target.clearOwnPrefs()
                assertTrue(root.canonicalFile.parentFile == cache && !Files.isSymbolicLink(root.toPath()))
                assertTrue(root.deleteRecursively())
            }
        }
    }

    private fun restoreBlocked() {
        compose.onNodeWithText("Восстановить из архива (временно отключено)")
            .performScrollTo().assertIsDisplayed().assertIsNotEnabled().assertHasNoClickAction()
    }

    private fun await(text: String): SemanticsNodeInteraction {
        val matcher = hasText(text)
        compose.waitUntil(20_000) { compose.onAllNodes(matcher).fetchSemanticsNodes().size == 1 }
        return compose.onNode(matcher)
    }

    private fun seed(context: Context, place: PlaceEntry) = runBlocking {
        withContext(Dispatchers.IO) {
            assertTrue(LocalStore(context).updatePlaces { listOf(place) } is PlaceUpdateResult.Updated)
        }
    }

    private fun assertSourceAndTarget(
        source: IsolatedContext, target: IsolatedContext, sourcePlace: PlaceEntry, targetPlace: PlaceEntry,
        aBefore: Map<String, Map<String, Any>>, bBefore: Map<String, Map<String, Any>>
    ) {
        // Verify all read namespace documents, excluding merely opened empty stores.
        assertEquals(aBefore, source.nonEmptySnapshot())
        assertEquals(bBefore, target.nonEmptySnapshot())
        assertEquals(listOf(sourcePlace), (LocalStore(source).loadPlaces() as PlaceLoadResult.Success).places)
        assertEquals(listOf(targetPlace), (LocalStore(target).loadPlaces() as PlaceLoadResult.Success).places)
        assertNoJournalOrMedia(source); assertNoJournalOrMedia(target)
    }

    private fun assertNoJournalOrMedia(context: IsolatedContext) {
        for (suffix in listOf("", "-wal", "-shm", "-journal")) {
            assertTrue(Files.notExists(File(context.getDatabasePath("dikora_journal.db").path + suffix).toPath(), LinkOption.NOFOLLOW_LINKS))
        }
        assertTrue(context.filesDir.list().orEmpty().isEmpty())
        assertFalse(context.cacheDir.list().orEmpty().any { it.startsWith("backup-export-") || it.startsWith("restore-staging-") })
    }

    private data class ArchiveEvidence(val createdAt: String, val archiveStatus: String, val mapRow: String)

    private fun inspectArchive(file: File, sourceId: String, targetId: String): ArchiveEvidence {
        ZipFile(file).use { zip ->
            fun bytes(path: String): ByteArray {
                val entry = requireNotNull(zip.getEntry(path))
                assertTrue(!entry.isDirectory && entry.size in 1..1_000_000L)
                return zip.getInputStream(entry).use { it.readBytes() }.also { assertEquals(entry.size, it.size.toLong()) }
            }
            val manifest = JSONObject(bytes("manifest.json").toString(Charsets.UTF_8))
            val mapBytes = bytes("data/map.json")
            val payload = JSONObject(mapBytes.toString(Charsets.UTF_8))
            val raw = payload.getJSONObject("stores").getJSONObject("dikora_local")
                .getJSONObject("saved_places").getString("value")
            val places = JSONArray(raw)
            assertEquals(1, places.length())
            assertEquals(sourceId, places.getJSONObject(0).getString("id"))
            assertFalse(raw.contains(targetId))
            val files = manifest.getJSONArray("files")
            val mapFile = (0 until files.length()).map(files::getJSONObject).single { it.getString("path") == "data/map.json" }
            assertEquals(mapBytes.size.toLong(), mapFile.getLong("size"))
            assertEquals(digest(mapBytes), mapFile.getString("sha256"))
            assertTrue(manifest.getString("backupId").isNotBlank())
            val created = manifest.getString("createdAt")
            assertTrue(created.isNotBlank())
            val modules = manifest.getJSONArray("modules")
            val mapModule = (0 until modules.length()).map(modules::getJSONObject).single { it.getString("id") == "MAP" }
            assertEquals(1, mapModule.getInt("recordCount"))
            val mapRow = "MAP: исходных 1 · portable ${mapModule.getInt("portableRecordCount")} · ${mapModule.getString("exportStatus")} · схема ${mapModule.getInt("schemaVersion")}"
            return ArchiveEvidence(created, manifest.getString("exportStatus"), mapRow)
        }
    }

    private fun digest(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes)
        .joinToString("") { "%02x".format(it.toInt() and 255) }

    private fun childDir(root: File, name: String): File {
        require(name.matches(Regex("[a-z_]+")))
        val dir = File(root, name)
        check(dir.mkdir() && dir.canonicalFile.parentFile == root.canonicalFile)
        check(Files.isDirectory(dir.toPath(), LinkOption.NOFOLLOW_LINKS))
        return dir
    }

    /** All mutable storage paths/names are owned by this test; the real backing
     * Application is generic and already proven inside this Robolectric sandbox. */
    private class IsolatedContext(base: Application, private val root: File, private val prefix: String) : ContextWrapper(base) {
        private val names = ConcurrentHashMap.newKeySet<String>()
        private fun own(name: String): File {
            require(name.matches(Regex("[a-z_]+")))
            val file = File(root, name)
            check(file.mkdir() && file.canonicalFile.parentFile == root.canonicalFile)
            return file
        }
        private val f = own("files")
        private val c = own("cache")
        private val n = own("no_backup")
        private val d = own("databases")

        init { require(prefix.matches(Regex("backup_portable_[0-9a-f]{32}_(source|target)_"))) }

        override fun getApplicationContext(): Context = this
        override fun getApplicationInfo(): ApplicationInfo = ApplicationInfo(super.getApplicationInfo()).apply { dataDir = root.path }
        override fun getDataDir(): File = root
        override fun getFilesDir(): File = f
        override fun getCacheDir(): File = c
        override fun getNoBackupFilesDir(): File = n
        override fun getDatabasePath(name: String): File {
            require(name.matches(Regex("[A-Za-z0-9_.-]+")) && name != "." && name != "..")
            return File(d, name)
        }
        override fun openOrCreateDatabase(name: String, mode: Int, factory: SQLiteDatabase.CursorFactory?): SQLiteDatabase =
            error("Synthetic portable preview must not open a database")
        override fun openOrCreateDatabase(name: String, mode: Int, factory: SQLiteDatabase.CursorFactory?, errorHandler: DatabaseErrorHandler?): SQLiteDatabase =
            error("Synthetic portable preview must not open a database")
        override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
            require(mode == Context.MODE_PRIVATE && name.matches(Regex("[A-Za-z0-9_.-]+")) && name != "." && name != "..")
            names.add(name)
            return super.getSharedPreferences(prefix + name, mode)
        }
        override fun deleteSharedPreferences(name: String): Boolean {
            require(name in names)
            return super.deleteSharedPreferences(prefix + name)
        }
        fun nonEmptySnapshot(): Map<String, Map<String, Any>> = names.toList().sorted().mapNotNull { name ->
            val values = super.getSharedPreferences(prefix + name, Context.MODE_PRIVATE).all
                .mapValues { (_, v) -> requireNotNull(if (v is Set<*>) v.toSet() else v) }
            if (values.isEmpty()) null else name to values
        }.toMap()
        fun clearOwnPrefs() {
            names.toList().forEach { name ->
                check(super.getSharedPreferences(prefix + name, Context.MODE_PRIVATE).edit().clear().commit())
                super.deleteSharedPreferences(prefix + name)
            }
        }
    }

    private class SyntheticPicker : ActivityResultRegistry() {
        var createLaunches = 0
            private set
        var verifyLaunches = 0
            private set
        private var pending: Int? = null

        override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) {
            check(pending == null)
            when (contract) {
                is ActivityResultContracts.CreateDocument -> { check(createLaunches == 0 && verifyLaunches == 0); createLaunches++ }
                is ActivityResultContracts.OpenDocument -> { check(createLaunches == 1 && verifyLaunches == 0); verifyLaunches++ }
                else -> error("Only actual export and verification are admitted")
            }
            pending = requestCode
        }

        fun deliver(uri: Uri) {
            val request = requireNotNull(pending)
            pending = null
            check(dispatchResult(request, uri))
        }
    }
}
