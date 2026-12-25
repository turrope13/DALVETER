package ru.dikora.app.ui

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.sqlite.db.SupportSQLiteDatabase
import java.io.File
import java.lang.reflect.Field
import java.lang.reflect.Modifier
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.StandardOpenOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runners.model.Statement
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.DikoraApp
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.PreferenceWriteResult
import ru.dikora.app.data.appearance.AppearanceCodec
import ru.dikora.app.ui.screens.dalveterReadyAppearanceSettings
import ru.dikora.app.data.appearance.AppearancePreferences
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.data.journal.JournalDatabase

/** Actual app-root OfflineCenter/BackupCenter initial viewports, synthetic empty guest only.
 * Offline opens production read-only local summaries (synthetic host metrics, not device data).
 * Backup opens the initial no-archive UI. No other action is activated, including refresh,
 * download, file chooser, archive create/validate/restore, permissions, account or network. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DalveterOfflineBackupPremiumCaptureTest {
    private val compose = createAndroidComposeRule<ComponentActivity>()
    private var ownedJournal: FreshJournalFixture? = null

    // The outer rule runs its finally only AFTER the inner Compose/ActivityScenario
    // rule has disposed the actual root. Closing a live root's Room database would
    // be unsafe. Prior singleton is an opaque reference only, as in BackupArchiveTest.
    @get:Rule val rules: RuleChain = RuleChain.outerRule(TestRule { statement, _ ->
        object : Statement() {
            override fun evaluate() {
                var primary: Throwable? = null
                try {
                    statement.evaluate()
                } catch (failure: Throwable) {
                    primary = failure
                    throw failure
                } finally {
                    try {
                        releaseOwnedJournal()
                    } catch (cleanupFailure: Throwable) {
                        val first = primary
                        if (first == null) throw cleanupFailure
                        if (first !== cleanupFailure) first.addSuppressed(cleanupFailure)
                    }
                }
            }
        }
    }).around(compose)

    @Test fun pearlOfflineCenterFirstFoldLight() = renderRecipe("pearl", false, "pearl-light", true)
    @Test fun forestOfflineCenterFirstFoldDark() = renderRecipe("forest", true, "forest-dark", true)
    @Test fun pearlBackupCenterFirstFoldLight() = renderRecipe("pearl", false, "pearl-light", false)
    @Test fun forestBackupCenterFirstFoldDark() = renderRecipe("forest", true, "forest-dark", false)

    private fun renderRecipe(key: String, dark: Boolean, suffix: String, offline: Boolean) {
        val desired = dalveterReadyAppearanceSettings().toMap().getValue(key)
        // Preserve the actual core recipe identity in bounded diagnostics.
        val caseBits = when (key) {
            "pearl" -> "0000"
            "forest" -> "0001"
            else -> error("Unknown synthetic stage2 recipe")
        }
        val raw = requireNotNull(AppearanceCodec.encode(desired))
        assertEquals(desired, AppearanceCodec.decode(raw))
        render(dark, desired, raw, suffix, offline, caseBits)
    }

    private fun render(dark: Boolean, desired: AppearanceSettings, raw: String, suffix: String, offline: Boolean, caseBits: String) {
        val context = compose.activity.applicationContext
        val store = LocalStore(context)
        val prefs = context.getSharedPreferences(AppearancePreferences.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val key = AppearancePreferences.DOCUMENT_KEY
        val oldRaw = prefs.getString(key, null)
        val oldAppearancePresent = prefs.contains(key)
        val localPrefs = context.getSharedPreferences("dikora_local", Context.MODE_PRIVATE)
        val oldWelcome = if (localPrefs.contains("welcome_complete")) localPrefs.getBoolean("welcome_complete", false) else null
        val oldDark = if (localPrefs.contains("dark_theme")) localPrefs.getBoolean("dark_theme", false) else null
        val legacy = localPrefs.getString("journal_entries", null)
        val legacyPresent = localPrefs.contains("journal_entries")
        val savedPlaces = localPrefs.getString("saved_places", null)
        val placesPresent = localPrefs.contains("saved_places")
        val mapNetwork = context.getSharedPreferences("map_network", Context.MODE_PRIVATE)
        val mapConsentPresent = mapNetwork.contains("enabled")
        // Fail closed before entering root. No raw trip, place or region value in errors.
        assertTrue("Only absent or empty synthetic legacy input", legacy == null || legacy == "[]")
        assertTrue("Only absent or empty synthetic saved places", savedPlaces == null || savedPlaces == "[]")
        assertTrue("Only a synthetic guest without a home region",
            store.homeRegionId == null && localPrefs.getString("home_region_id_v1", null) == null &&
                !localPrefs.contains("home_region_id_v1"))
        assertFalse("No map network consent", mapNetwork.getBoolean("enabled", false))
        // Presence-only guards in the isolated Robolectric sandbox; do not copy private
        // document values, log contents or clear stores in order to make a capture eligible.
        assertPrivateDocumentsAbsent(context)
        // The exact core V2 helper proves current Application, sandbox, absence and
        // canonical DB ownership before creating synthetic schema; no prior handle is opened.
        val journal = prepareFreshJournal(context, caseBits, dark)
        assertEmptyJournal(context, journal, JournalGuardPhase.BEFORE_ROOT, rootReadWitness = false)
        var rootReadWitness = false
        fun assertPrivateFixtureUnchanged() {
            assertTrue("Home region must remain absent",
                store.homeRegionId == null && localPrefs.getString("home_region_id_v1", null) == null &&
                    !localPrefs.contains("home_region_id_v1"))
            assertFalse("Map consent remains false", mapNetwork.getBoolean("enabled", false))
            assertTrue("Map consent presence unchanged", mapNetwork.contains("enabled") == mapConsentPresent)
            assertTrue("Legacy journal raw and presence unchanged",
                localPrefs.getString("journal_entries", null) == legacy && localPrefs.contains("journal_entries") == legacyPresent)
            assertTrue("Saved places raw and presence unchanged",
                localPrefs.getString("saved_places", null) == savedPlaces && localPrefs.contains("saved_places") == placesPresent)
        }
        var primaryFailure: Throwable? = null
        try {
            // No content fixture is loaded. Synthetic sandbox preferences are the only changes.
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveWelcome(true))
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveDarkTheme(dark))
            assertEquals(PreferenceWriteResult.CONFIRMED, AppearancePreferences.save(context, desired))
            assertEquals(raw, prefs.getString(key, null))
            assertEquals(desired, AppearancePreferences.read(context))
            compose.activityRule.scenario.onActivity { it.enableEdgeToEdge() }
            var width = 0
            var height = 0
            var density = 0f
            var font = 0f
            var rootContextMatches = false
            compose.setContent {
                val configuration = LocalConfiguration.current
                val localDensity = LocalDensity.current
                val rootContext = LocalContext.current.applicationContext
                SideEffect {
                    width = configuration.screenWidthDp
                    height = configuration.screenHeightDp
                    density = localDensity.density
                    font = localDensity.fontScale
                    rootContextMatches = rootContext === context
                }
                DikoraApp()
            }
            await(tab("Главная")).assertIsDisplayed().assertIsSelected()
            compose.runOnIdle {
                assertEquals(390, width)
                assertEquals(844, height)
                assertEquals(1f, density, 0f)
                assertEquals(1f, font, 0f)
                assertTrue("Actual root uses the isolated Application", rootContextMatches)
                assertEquals(dark, store.isDarkTheme)
            }
            // Confirm the real stored selection and actual relief children below. The
            // old root appearance-route/confirmation/save/reopen tests remain unchanged.
            assertEquals(desired, AppearancePreferences.read(context))
            // Await genuine empty-store load states. No scrolling the Home list is allowed:
            // all three cards and their actions must fit in the captured first viewport.
            compose.waitUntil(20_000) {
                compose.onAllNodesWithTag("home-journal-CREATE").fetchSemanticsNodes().size == 1 &&
                    compose.onAllNodesWithText("Нет сохранённых данных").fetchSemanticsNodes().size == 1 &&
                    compose.onAllNodesWithText("Нет локальных черновиков").fetchSemanticsNodes().size == 1 &&
                    compose.onAllNodesWithTag("home-cta-outing").fetchSemanticsNodes().size == 1
            }
            compose.waitForIdle()
            // Witness the real Home loaded CREATE state and visible ready markers before
            // accessing the already-open canonical Room singleton, never on a loading UI.
            await(tab("Главная")).assertIsDisplayed().assertIsSelected()
            compose.onNodeWithTag("home-journal-CREATE").assertIsDisplayed()
            compose.onNodeWithTag("home-cta-outing").assertIsDisplayed().assertIsEnabled()
            compose.onNodeWithText("Нет сохранённых данных").assertIsDisplayed()
            compose.onNodeWithText("Нет локальных черновиков").assertIsDisplayed()
            rootReadWitness = true
            assertEmptyJournal(context, journal, JournalGuardPhase.ROOT_READY, rootReadWitness)
            await(tab("Ещё")).assertIsDisplayed().performClick()
            val moreHub = hasTestTag("dalveter-hub-more")
            val label = if (offline) "Офлайн-центр" else "Резервное копирование"
            val entry = hasText(label) and hasClickAction() and hasAnyAncestor(moreHub)
            await(moreHub).performScrollToNode(entry)
            await(entry).performScrollTo().assertIsDisplayed().assertIsEnabled().performClick()
            val heading = hasText(label) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)
            await(heading).assertIsDisplayed()
            // Overlay hides the main dock. Never mistake the More tile for screen content.
            compose.onNode(tab("Главная")).assertDoesNotExist()
            compose.onNode(tab("Ещё")).assertDoesNotExist()
            await(hasContentDescription("Назад") and hasClickAction()).assertIsDisplayed()
            if (offline) {
                // The initial loading card must be replaced by the real aggregate result.
                // MAP/weather are intentionally only partial/not configured; no fake coverage.
                compose.waitUntil(20_000) {
                    compose.onAllNodesWithText("Часть функций ограничена").fetchSemanticsNodes().size == 1 &&
                        compose.onAllNodesWithText("Проверяем локальные хранилища…").fetchSemanticsNodes().isEmpty() &&
                        compose.onAllNodesWithText("Доступно на разделе приложения:", substring = true).fetchSemanticsNodes().size == 1
                }
                compose.onNodeWithText("Часть функций ограничена").assertIsDisplayed().assertHasNoClickAction()
                val refresh = compose.onNodeWithText("Обновить локальные данные").assertIsDisplayed().assertIsEnabled().assertHasClickAction()
                assertUnclipped(refresh, "Offline local refresh reached without click")
                compose.onNodeWithText("Память и локальные ресурсы").assertIsDisplayed()
                compose.onNodeWithText("Есть ошибки чтения локальных данных").assertDoesNotExist()
            } else {
                compose.onNodeWithText("Перенос данных и резервная копия").assertIsDisplayed()
                compose.onNodeWithText("Личные GPS‑треки в этот архив не входят. Экспортируйте точки нужных треков в GPX и проверьте файлы.")
                    .assertIsDisplayed().assertHasNoClickAction()
                val create = compose.onNodeWithText("Создать копию").assertIsDisplayed().assertIsEnabled().assertHasClickAction()
                val verify = compose.onNodeWithText("Проверить архив").assertIsDisplayed().assertIsEnabled().assertHasClickAction()
                assertUnclipped(create, "Archive-create target, not activated")
                assertUnclipped(verify, "Archive-verify target, not activated")
                compose.onNodeWithText("Восстановить из архива (временно отключено)").assertExists()
                    .assertIsNotEnabled().assertHasNoClickAction()
                compose.onNodeWithText("Резервная копия создаётся локально и сохраняется только в выбранное вами место.").assertExists()
                compose.onNodeWithText("Состав локального архива").assertDoesNotExist()
                compose.onNodeWithText("Операции в этой сессии").assertDoesNotExist()
            }
            // Initial viewport only: no scrolling or actions after opening the overlay.
            assertEmptyJournal(context, journal, JournalGuardPhase.ROOT_READY, rootReadWitness)
            assertPrivateDocumentsAbsent(context)
            compose.runOnIdle {
                assertEquals(dark, store.isDarkTheme)
                assertEquals(raw, prefs.getString(key, null))
                assertEquals(desired, AppearancePreferences.read(context))
                assertPrivateFixtureUnchanged()
            }
            capture("redesign-${if (offline) "offline" else "backup"}-center-premium-$suffix")
        } catch (failure: Throwable) {
            primaryFailure = failure
            throw failure
        } finally {
            try {
                // Restore exact prior raw state (including absent/v2) rather than re-encoding it.
                val editor = prefs.edit()
                if (oldRaw == null) editor.remove(key) else editor.putString(key, oldRaw)
                assertTrue(editor.commit())
                assertEquals(oldRaw, prefs.getString(key, null))
                assertEquals(oldAppearancePresent, prefs.contains(key))
                val localEditor = localPrefs.edit()
                if (oldDark == null) localEditor.remove("dark_theme") else localEditor.putBoolean("dark_theme", oldDark)
                if (oldWelcome == null) localEditor.remove("welcome_complete") else localEditor.putBoolean("welcome_complete", oldWelcome)
                assertTrue(localEditor.commit())
                assertEquals(oldDark != null, localPrefs.contains("dark_theme"))
                assertEquals(oldWelcome != null, localPrefs.contains("welcome_complete"))
                assertEquals(oldDark ?: false, store.isDarkTheme)
                assertEquals(oldWelcome ?: false, store.hasCompletedWelcome)
                assertPrivateFixtureUnchanged()
                // The held verified fresh database must still exist even if rendering aborts.
                // Never delete/repair/seed it merely to make a capture eligible.
                assertEmptyJournal(context, journal, JournalGuardPhase.AFTER_CLEANUP, rootReadWitness)
                assertPrivateDocumentsAbsent(context)
            } catch (cleanupFailure: Throwable) {
                val primary = primaryFailure
                if (primary == null) {
                    throw cleanupFailure
                } else if (primary !== cleanupFailure) {
                    primary.addSuppressed(cleanupFailure)
                }
            }
        }
    }

    /** All known fixed private document keys are absent; dynamic visit/route-link
     * documents have no existing disk XML. Public bundled catalogue is excluded.
     * No raw content or path is printed on failure. */
    private fun assertPrivateDocumentsAbsent(context: Context) {
        listOf("dikora_gear" to "snapshot_v1", "dikora_gear" to "favorite_item_ids_v1",
            "dikora_gear_maintenance" to "events_v1", "dikora_planner" to "plans_v1",
            "dikora_planner_favorites" to "favorite_plan_ids_v1", "dikora_planner_trip_links" to "trip_links_v1",
            "dikora_planner_gear_prep" to "item_states_v1", "dikora_community" to "community_v1",
            "dikora_safety" to "safety_v1", "dikora_weather" to "weather_v1", "dalveter_met_city_pilot" to "weather_v1",
            "dikora_ai" to "ai_snapshot_v1", "dikora_routes_v1" to "routes",
            "dikora_knowledge_personal" to "personal_v1", "dikora_knowledge_collections" to "collections_v1",
            "dikora_journal_preferences" to "favorite_outing_ids_v1", "dikora_journal_gear" to "outing_gear_v1").forEachIndexed { index, (namespace, key) ->
            assertFalse("Only absent synthetic primary document index=$index",
                context.getSharedPreferences(namespace, Context.MODE_PRIVATE).contains(key))
        }
        val preferencesDirectory = File(context.applicationInfo.dataDir, "shared_prefs")
        // Route and visit stores support dynamic per-record keys. No XML or backup
        // file may exist in this pristine fixture (fixed route document checked above).
        for (namespace in listOf("dikora_routes_v1", "dikora_place_visits")) {
            assertFalse("Only absent synthetic dynamic link document", File(preferencesDirectory, "$namespace.xml").exists())
            assertFalse("Only absent synthetic dynamic link backup", File(preferencesDirectory, "$namespace.xml.bak").exists())
        }
        assertFalse("No map catalogue or map file in fixture", File(context.filesDir, "offline-map-catalog").exists())
        assertFalse("No COMMUNITY media in fixture", File(context.filesDir, "community_media").exists())
    }

    private enum class JournalGuardPhase { BEFORE_ROOT, ROOT_READY, AFTER_CLEANUP }

    /** The old singleton is held only as an opaque reference. Never cast it,
     * inspect its database, query it, or close it. Only this verified fresh named
     * synthetic fixture can be queried/closed. */
    private class FreshJournalFixture(
        val singleton: Field,
        val previous: Any?,
        val database: JournalDatabase,
        val handle: SupportSQLiteDatabase,
        val expectedPath: File,
        val caseBits: String,
        val night: Boolean,
    ) {
        var installed: Boolean = false
    }

    private fun bit(value: Boolean) = if (value) 1 else 0

    /** Fixed scalar checks only. A successful result requires all three tables
     * zero; never materialize an entity or expose a path/row/count value. */
    private fun allJournalCountsZero(query: (String) -> android.database.Cursor): Boolean =
        listOf("journal_outings", "journal_events", "journal_photos").all { table ->
            query("SELECT COUNT(*) FROM $table").use { cursor ->
                cursor.moveToFirst() && cursor.getLong(0) == 0L && !cursor.moveToNext()
            }
        }

    private fun journalPaths(file: File): List<java.nio.file.Path> =
        listOf("", "-wal", "-shm", "-journal").map { suffix -> File(file.path + suffix).toPath() }

    private fun absentJournal(file: File): Boolean = journalPaths(file).all { path ->
        // Unlike !exists, notExists is false for an indeterminate/unreadable path.
        Files.notExists(path, LinkOption.NOFOLLOW_LINKS)
    }

    private fun contained(root: File, child: File): Boolean =
        child != root && child.toPath().startsWith(root.toPath())

    private fun ordinaryCanonicalPath(file: File): Boolean =
        file.isAbsolute && file.toPath().toAbsolutePath().normalize() == file.canonicalFile.toPath()

    private fun regularJournal(file: File): Boolean =
        ordinaryCanonicalPath(file) && Files.isRegularFile(file.toPath(), LinkOption.NOFOLLOW_LINKS) &&
            journalPaths(file).drop(1).all { path -> Files.notExists(path, LinkOption.NOFOLLOW_LINKS) ||
                Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) }

    /** Robolectric gives each method a new TempDirectory, but may reuse the
     * classloader containing JournalDatabase.instance. Existing BackupArchiveTest
     * documents exactly this behavior and installs a fresh named Room fixture.
     * Reproduce that project pattern only after the current generic Application,
     * current test sandbox, exact canonical name, and absence are proved. Do not
     * query/open the previous singleton. Creating schema/guards is permitted only
     * in this new, empty, current synthetic database. */
    private fun prepareFreshJournal(context: Context, caseBits: String, night: Boolean): FreshJournalFixture {
        check(caseBits in listOf("0000", "0001", "0010", "0011", "0100", "0101", "0110", "0111", "1000", "1001"))
        check(ownedJournal == null)
        val result = runBlocking {
            withContext(Dispatchers.IO) {
                var contextExact = false
                var sandbox = false
                var expected = false
                var absent = false
                var fieldShape = false
                var freshUnopened = false
                var helperName = false
                var opened = false
                var pathMatch = false
                var regular = false
                var aggregateQueried = false
                var aggregateZero = false
                var installed = false
                val prepared = runCatching {
                    contextExact = context.javaClass == Application::class.java && context === RuntimeEnvironment.getApplication()
                    if (!contextExact) return@runCatching null
                    val sandboxRoot = RuntimeEnvironment.getTempDirectory().basePath.toFile().canonicalFile
                    val appData = context.dataDir.canonicalFile
                    val info = context.applicationInfo
                    // Robolectric 4.16.1 AndroidTestEnvironment creates these
                    // exact credential/device directories under the current temp
                    // root on API24+. Avoid hidden ApplicationInfo fields.
                    val storage = (listOf(appData, File(sandboxRoot, "userDataDir").canonicalFile,
                        File(sandboxRoot, "deviceDataDir").canonicalFile) + listOfNotNull(info.dataDir,
                        info.deviceProtectedDataDir).map { File(it).canonicalFile }).distinct()
                    sandbox = Files.isDirectory(sandboxRoot.toPath(), LinkOption.NOFOLLOW_LINKS) &&
                        storage.all { contained(sandboxRoot, it) && Files.isDirectory(it.toPath(), LinkOption.NOFOLLOW_LINKS) }
                    if (!sandbox) return@runCatching null
                    val file = context.getDatabasePath("dikora_journal.db")
                    val canonical = file.canonicalFile
                    expected = ordinaryCanonicalPath(file) && canonical.name == "dikora_journal.db" &&
                        contained(appData, canonical) && canonical.parentFile == File(appData, "databases").canonicalFile
                    if (!expected) return@runCatching null
                    // Also rule out the named DB/sidecars under the current app's
                    // credential/device/default storage roots; no directory scan or
                    // arbitrary file read. Unknown paths/symlinks fail closed.
                    val candidates = (listOf(canonical) + storage.flatMap { root ->
                        listOf(File(root, "databases/dikora_journal.db"), File(root, "no_backup/dikora_journal.db"))
                    }).distinct()
                    absent = candidates.all { ordinaryCanonicalPath(it) && contained(sandboxRoot, it.canonicalFile) && absentJournal(it) }
                    if (!absent) return@runCatching null
                    val singleton = JournalDatabase::class.java.getDeclaredField("instance")
                    fieldShape = singleton.type == JournalDatabase::class.java && Modifier.isStatic(singleton.modifiers) &&
                        Modifier.isPrivate(singleton.modifiers) && Modifier.isVolatile(singleton.modifiers) && !Modifier.isFinal(singleton.modifiers)
                    if (!fieldShape) return@runCatching null
                    singleton.isAccessible = true
                    // Only save the previous pointer, matching the existing test
                    // precedent. No method is called on this unknown object.
                    synchronized(JournalDatabase.Companion) {
                        val previous = singleton.get(null)
                        val database = JournalDatabase.create(context, "dikora_journal.db")
                        freshUnopened = !database.isOpen
                        helperName = freshUnopened && database.openHelper.databaseName == "dikora_journal.db"
                        if (!helperName || !candidates.all(::absentJournal)) return@synchronized null
                        // First opening is intentionally limited to the proven
                        // absent synthetic current path. It runs only the normal
                        // empty schema/create/open guards, never imports legacy rows.
                        val handle = database.openHelper.readableDatabase
                        opened = database.isOpen && handle.isOpen
                        val actual = handle.path
                        pathMatch = opened && actual != null && File(actual).isAbsolute && File(actual).canonicalFile == canonical &&
                            ordinaryCanonicalPath(File(actual))
                        regular = pathMatch && regularJournal(canonical)
                        if (!regular) return@synchronized null
                        // Ownership becomes eligible for close only after the
                        // open handle is verified as this exact new file.
                        val fixture = FreshJournalFixture(singleton, previous, database, handle, canonical, caseBits, night)
                        ownedJournal = fixture
                        aggregateZero = allJournalCountsZero { sql -> handle.query(sql) }
                        aggregateQueried = true
                        if (!aggregateZero) return@synchronized null
                        singleton.set(null, database)
                        fixture.installed = true
                        installed = singleton.get(null) === database
                        if (installed) fixture else null
                    }
                }.getOrNull()
                val diagnostic = "JOURNAL_FIXTURE caseBits=$caseBits night=${bit(night)} context=${bit(contextExact)} " +
                    "sandbox=${bit(sandbox)} expected=${bit(expected)} absent=${bit(absent)} fieldShape=${bit(fieldShape)} " +
                    "freshUnopened=${bit(freshUnopened)} helperName=${bit(helperName)} opened=${bit(opened)} " +
                    "pathMatch=${bit(pathMatch)} regular=${bit(regular)} aggregateQueried=${bit(aggregateQueried)} " +
                    "aggregateZero=${bit(aggregateZero)} installed=${bit(installed)} accepted=${bit(prepared != null)}"
                prepared to diagnostic
            }
        }
        println(result.second)
        assertTrue(result.second, result.first != null)
        return requireNotNull(result.first)
    }

    /** Before real root and after actual Ready/cleanup, demand the same installed
     * singleton, its same still-open helper/handle and exact current canonical
     * DB path, plus all three scalar zero counts. Never reopen/close here. */
    private fun assertEmptyJournal(context: Context, fixture: FreshJournalFixture, phase: JournalGuardPhase, rootReadWitness: Boolean) {
        check(phase != JournalGuardPhase.BEFORE_ROOT || !rootReadWitness)
        check(phase != JournalGuardPhase.ROOT_READY || rootReadWitness)
        val result = runBlocking {
            withContext(Dispatchers.IO) {
                val file = context.getDatabasePath("dikora_journal.db")
                val exists = Files.exists(file.toPath(), LinkOption.NOFOLLOW_LINKS)
                val regular = exists && regularJournal(file)
                val sidecar = journalPaths(file).drop(1).any { Files.exists(it, LinkOption.NOFOLLOW_LINKS) }
                val orphan = !exists && sidecar
                var roomOpen = false
                var handleOpen = false
                var pathPresent = false
                var pathAbsolute = false
                var pathMemory = false
                var pathMatch = false
                var singletonSame = false
                var handleSame = false
                var helperName = false
                var aggregateQueried = false
                var aggregateZero = false
                if (regular && !orphan && file.canonicalFile == fixture.expectedPath) {
                    runCatching {
                        // Check the raw static reference first, so get() can never
                        // create/retrieve an unexpected replacement object.
                        singletonSame = fixture.installed && fixture.singleton.get(null) === fixture.database &&
                            JournalDatabase.get(context) === fixture.database
                        if (singletonSame) {
                            val room = fixture.database
                            roomOpen = room.isOpen
                            helperName = roomOpen && room.openHelper.databaseName == "dikora_journal.db"
                            // Read the held handle, not a new connection. Root uses
                            // this same singleton and its same cached helper handle.
                            handleOpen = helperName && fixture.handle.isOpen
                            handleSame = handleOpen && room.openHelper.readableDatabase === fixture.handle
                            if (handleSame) {
                                val actualPath = fixture.handle.path
                                pathPresent = actualPath != null
                                pathAbsolute = actualPath != null && File(actualPath).isAbsolute
                                pathMemory = actualPath == ":memory:"
                                pathMatch = actualPath != null && ordinaryCanonicalPath(File(actualPath)) &&
                                    File(actualPath).canonicalFile == fixture.expectedPath
                                if (pathMatch) {
                                    aggregateZero = allJournalCountsZero { sql -> fixture.handle.query(sql) }
                                    aggregateQueried = true
                                }
                            }
                        }
                    }
                }
                val accepted = regular && !orphan && singletonSame && roomOpen && helperName && handleOpen && handleSame &&
                    pathMatch && aggregateQueried && aggregateZero
                val diagnostic = "JOURNAL_GUARD caseBits=${fixture.caseBits} night=${bit(fixture.night)} phase=${phase.name} rootWitness=${bit(rootReadWitness)} " +
                    "preFile=0 file=${bit(exists)} regular=${bit(regular)} sidecar=${bit(sidecar)} orphan=${bit(orphan)} " +
                    "roomOpen=${bit(roomOpen)} handleOpen=${bit(handleOpen)} pathPresent=${bit(pathPresent)} pathAbsolute=${bit(pathAbsolute)} " +
                    "pathMemory=${bit(pathMemory)} pathMatch=${bit(pathMatch)} directAttempted=0 directReadOnly=0 directQueried=0 directZero=0 " +
                    "aggregateQueried=${bit(aggregateQueried)} aggregateZero=${bit(aggregateZero)} singletonSame=${bit(singletonSame)} " +
                    "handleSame=${bit(handleSame)} helperName=${bit(helperName)} accepted=${bit(accepted)}"
                accepted to diagnostic
            }
        }
        println(result.second)
        assertTrue(result.second, result.first)
    }

    /** Called only by the outer JUnit rule after the inner Compose/activity
     * teardown. Restore the exact previous opaque pointer ONLY if this fixture
     * still owns the static slot, and close ONLY the verified new database. */
    private fun releaseOwnedJournal() {
        val fixture = ownedJournal ?: return
        val result = runBlocking {
            withContext(Dispatchers.IO) {
                var staticSame = false
                var restored = false
                var closed = false
                runCatching {
                    synchronized(JournalDatabase.Companion) {
                        staticSame = if (fixture.installed) fixture.singleton.get(null) === fixture.database
                            else fixture.singleton.get(null) === fixture.previous
                        if (staticSame) {
                            if (fixture.installed) fixture.singleton.set(null, fixture.previous)
                            restored = fixture.singleton.get(null) === fixture.previous
                        }
                    }
                }
                runCatching {
                    fixture.database.close()
                    closed = !fixture.database.isOpen
                }
                val accepted = staticSame && restored && closed
                val diagnostic = "JOURNAL_FIXTURE_RELEASE caseBits=${fixture.caseBits} night=${bit(fixture.night)} " +
                    "installed=${bit(fixture.installed)} staticSame=${bit(staticSame)} restored=${bit(restored)} " +
                    "closed=${bit(closed)} accepted=${bit(accepted)}"
                accepted to diagnostic
            }
        }
        ownedJournal = null
        println(result.second)
        assertTrue(result.second, result.first)
    }

    private fun assertUnclipped(node: SemanticsNodeInteraction, label: String) {
        val visible = node.getBoundsInRoot()
        val full = node.getUnclippedBoundsInRoot()
        assertEquals("$label clipped width", (full.right-full.left).value, (visible.right-visible.left).value, 1f)
        assertEquals("$label clipped height", (full.bottom-full.top).value, (visible.bottom-visible.top).value, 1f)
    }

    private fun tab(label: String): SemanticsMatcher {
        val sibling = if (label == "Ещё") "Главная" else "Ещё"
        return SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab) and
            (hasText(label) or hasContentDescription(label)) and
            hasAnySibling(hasText(sibling) or hasContentDescription(sibling))
    }

    private fun await(matcher: SemanticsMatcher): SemanticsNodeInteraction {
        compose.waitUntil(20_000) { compose.onAllNodes(matcher).fetchSemanticsNodes().size == 1 }
        return compose.onNode(matcher)
    }

    private fun capture(name: String) {
        check(name in CAPTURE_NAMES)
        val output = System.getProperty("dalveter.previewDir") ?: return
        val directory = File(output)
        check(directory.isDirectory)
        compose.waitForIdle()
        compose.runOnIdle {
            val view = compose.activity.window.decorView
            check(view.width == 390 && view.height == 844) { "Expected exact 390x844 host" }
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(bitmap))
                // Reject a blank decor frame without mistaking this for visual/device acceptance.
                val sampledColors = mutableSetOf<Int>()
                for (y in 20 until bitmap.height step 20) for (x in 20 until bitmap.width step 20) {
                    sampledColors.add(bitmap.getPixel(x,y))
                }
                check(sampledColors.size >= 6) { "Capture has insufficient pixel variation" }
                Files.newOutputStream(File(directory, "$name.png").toPath(),
                    StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE).use {
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                }
            } finally { bitmap.recycle() }
        }
    }

    private companion object {
        val CAPTURE_NAMES = setOf("redesign-offline-center-premium-pearl-light", "redesign-offline-center-premium-forest-dark",
            "redesign-backup-center-premium-pearl-light", "redesign-backup-center-premium-forest-dark")
    }
}
