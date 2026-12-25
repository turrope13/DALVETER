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
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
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
import java.util.concurrent.TimeUnit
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
import ru.dikora.app.data.appearance.AppearancePreferences
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.data.journal.JournalDatabase

import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.data.appearance.AppearanceCardShape
import ru.dikora.app.data.appearance.AppearanceDensity
import ru.dikora.app.data.appearance.AppearanceGlassMode
import ru.dikora.app.data.appearance.AppearanceIconStyle
import ru.dikora.app.data.appearance.AppearanceMotion

/** Actual production root captures of four previously uncovered presentation routes.
 * Only safe guest navigation: no search submitted, no map/destination/permission/network/AI
 * action, no user records. Actual Android-code Robolectric frames, not physical-device proof. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DalveterPremiumShellCaptureTest {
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

    @Test fun shellPearlLight() = renderPreset(false, "light")
    @Test fun shellNatureDark() = renderPreset(true, "dark")

    private fun renderPreset(dark: Boolean, suffix: String) {
        val desired = AppearanceSettings(
            basePalette = if (dark) AppearanceBasePalette.NATURE else AppearanceBasePalette.PEARL,
            iconStyle = AppearanceIconStyle.ROUNDED,
            glassMode = AppearanceGlassMode.CLEAR,
            glassIntensity = 75,
            cardShape = AppearanceCardShape.ROUNDED,
            density = AppearanceDensity.COMPACT,
            motion = AppearanceMotion.OFF,
        )
        val raw = requireNotNull(AppearanceCodec.encode(desired))
        assertEquals("4|${if (dark) "nature" else "pearl"}|default|rounded|clear|75|rounded|compact|inherit|off|flat", raw)
        assertEquals(desired, AppearanceCodec.decode(raw))
        render(dark, desired, raw, suffix)
    }

    private fun render(dark: Boolean, desired: AppearanceSettings, raw: String, suffix: String) {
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
        assertPrimaryDocumentsAbsent(context)
        // Case bits are fixed identities of the two allowed Shell captures, not data.
        val caseBits = if (dark) "0001" else "0000"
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
            assertPrimaryDocumentsAbsent(context)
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
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(90)
            awaitHome(deadline)
            compose.runOnIdle {
                assertEquals(390, width)
                assertEquals(844, height)
                assertEquals(1f, density, 0f)
                assertEquals(1f, font, 0f)
                assertTrue("Actual root uses the isolated Application", rootContextMatches)
            }
            // The genuine loaded Home state witnesses the connection used by the root.
            // Verify fixed aggregate counts through that already-open exact Room handle;
            // the visible empty state alone is not evidence that the journal is empty.
            rootReadWitness = true
            assertEmptyJournal(context, journal, JournalGuardPhase.ROOT_READY, rootReadWitness)
            // Every image is an unscrolled genuine root viewport. The action list below
            // consists exclusively of four safe presentation routes and their Back controls.
            fun assertCaptureFixture() {
                assertEmptyJournal(context, journal, JournalGuardPhase.ROOT_READY, rootReadWitness)
                compose.runOnIdle {
                    assertEquals(dark, store.isDarkTheme)
                    assertTrue("Appearance fixture still exact",
                        raw == prefs.getString(key, null) && AppearancePreferences.read(context) == desired)
                    assertPrivateFixtureUnchanged()
                }
            }
            fun checkedCapture(slug: String) {
                assertCaptureFixture()
                capture("redesign-premium-shell-$slug-$suffix")
                assertCaptureFixture()
            }

            // Home detail: actual local overview with its honest empty plan.
            tap(await(hasTestTag("home-header-overview"), deadline))
            val overview = hasTestTag("home-detailed-overview")
            await(overview, deadline).assertIsDisplayed()
            await(hasText("Уведомления и обзор") and hasAnyAncestor(overview), deadline).assertIsDisplayed()
            await(hasText("Локальная сводка · не журнал доставки уведомлений") and hasAnyAncestor(overview), deadline).assertIsDisplayed()
            await(hasText("Нет подтверждённого ближайшего плана") and hasAnyAncestor(overview), deadline).assertIsDisplayed()
            await(hasText("Подготовка и контроль") and hasAnyAncestor(overview), deadline).assertIsDisplayed()
            checkedCapture("home-detail")
            tap(await(hasContentDescription("Назад") and hasClickAction() and hasAnyAncestor(overview), deadline))
            awaitHome(deadline)

            // Drawer: capture first viewport only. Do not select any of its destinations.
            tap(await(hasTestTag("home-header-menu"), deadline))
            val drawer = hasTestTag("home-drawer")
            await(drawer, deadline).assertIsDisplayed()
            await(hasText("Меню") and hasAnyAncestor(drawer), deadline).assertIsDisplayed()
            await(hasText("Все разделы") and hasClickAction() and hasAnyAncestor(drawer), deadline).assertIsDisplayed()
            await(hasText("ИИ-помощник") and hasClickAction() and hasAnyAncestor(drawer), deadline).assertIsDisplayed()
            await(hasText("Навигация") and hasAnyAncestor(drawer), deadline).assertIsDisplayed()
            checkedCapture("home-drawer")
            tap(await(hasContentDescription("Закрыть меню") and hasClickAction() and hasAnyAncestor(drawer), deadline))
            compose.waitForIdle()
            compose.onNodeWithTag("home-drawer").assertIsNotDisplayed()
            awaitHome(deadline)

            // Real More hub routes: catalogue is pure local navigation. Search is opened
            // with its default empty query; never submit/refocus/retry/open a result.
            tap(await(tab("Ещё"), deadline))
            awaitMore(deadline)
            tap(await(hubAction("Все разделы"), deadline))
            assertHeading("Все возможности DALVETER", deadline)
            assertEmptyEditableField(deadline)
            await(hasText("Выезды и дневник"), deadline).assertIsDisplayed()
            await(hasText("Дневник выездов"), deadline).assertIsDisplayed()
            checkedCapture("feature-catalogue")
            tap(await(hasContentDescription("Назад") and hasClickAction(), deadline))
            awaitMore(deadline)

            tap(await(hubAction("Поиск по приложению"), deadline))
            assertHeading("Глобальный поиск", deadline)
            assertEmptyEditableField(deadline)
            await(hasText("Введите запрос"), deadline).assertIsDisplayed()
            await(hasText("Поиск выполняется только по сохранённым данным на этом устройстве."), deadline).assertIsDisplayed()
            // The refresh action is present but disabled for an empty query.
            await(hasContentDescription("Повторить поиск"), deadline).assertIsNotEnabled()
            checkedCapture("global-search-empty")
            tap(await(hasContentDescription("Назад") and hasClickAction(), deadline))
            awaitMore(deadline)
            assertEmptyJournal(context, journal, JournalGuardPhase.ROOT_READY, rootReadWitness)
            assertPrivateFixtureUnchanged()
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
                // On an aborted pre-render test the database may still be absent.
                // Never delete/repair/seed it merely to make a capture eligible.
                assertEmptyJournal(context, journal, JournalGuardPhase.AFTER_CLEANUP, rootReadWitness)
            } catch (cleanupFailure: Throwable) {
                val primary = primaryFailure
                if (primary == null) {
                    throw cleanupFailure
                } else if (primary !== cleanupFailure) {
                    // Keep the first cause. A cleanup failure is still retained
                    // as suppressed evidence, never reported as a successful test.
                    primary.addSuppressed(cleanupFailure)
                }
            }
        }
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

    private fun assertPrimaryDocumentsAbsent(context: Context) {
        // Do not fetch any protected value. The initial/still-empty keys below are
        // exact local storage identifiers of the read-only Home summaries and search.
        // Public bundled knowledge catalogue may initialize independently; not personal data.
        for ((store, key) in PRIVATE_DOCUMENTS) {
            assertFalse("Synthetic private document unexpectedly present",
                context.getSharedPreferences(store, Context.MODE_PRIVATE).contains(key))
        }
        // Dynamic link namespaces have variable keys. Inspect only the exact
        // metadata of their expected filenames, never preferences or their contents.
        val preferencesDirectories = listOf(File(context.dataDir, "shared_prefs"),
            File(context.applicationInfo.dataDir, "shared_prefs")).distinctBy { it.canonicalFile }
        for (preferencesDirectory in preferencesDirectories) {
            for (namespace in listOf("dikora_routes_v1", "dikora_place_visits")) {
                for (suffix in listOf(".xml", ".xml.bak")) {
                    assertTrue("No synthetic dynamic link document or backup",
                        Files.notExists(File(preferencesDirectory, namespace + suffix).toPath(), LinkOption.NOFOLLOW_LINKS))
                }
            }
        }
        assertTrue("No map catalogue or map file in fixture",
            Files.notExists(File(context.filesDir, "offline-map-catalog").toPath(), LinkOption.NOFOLLOW_LINKS))
        // Same known production media directories; empty ordinary directories are
        // allowed, no filename is consumed or logged, and links/ambiguous paths fail.
        for (directory in listOf("gear_photos", "community_media", "journal_photos", "places/photos", "weather/photos")) {
            val media = File(context.filesDir, directory)
            val path = media.toPath()
            val safe = Files.notExists(path, LinkOption.NOFOLLOW_LINKS) ||
                (ordinaryCanonicalPath(media) && Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS) &&
                    Files.newDirectoryStream(path).use { entries -> !entries.iterator().hasNext() })
            assertTrue("No synthetic media files", safe)
        }
    }

    private fun tab(label: String) = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab) and
        (hasText(label) or hasContentDescription(label)) and hasAnyAncestor(hasTestTag("dv_nav_glass_surface"))

    private fun hubAction(label: String) =
        SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button) and hasText(label) and
            hasClickAction() and hasAnyAncestor(hasTestTag("dalveter-hub-more"))

    private fun awaitHome(deadline: Long) {
        await(tab("Главная"), deadline).assertIsDisplayed().assertIsSelected()
        await(hasTestTag("home-header-title") and hasText("DALVETER"), deadline).assertIsDisplayed()
        await(hasTestTag("home-journal-CREATE"), deadline).assertIsDisplayed()
        await(hasText("Нет сохранённых данных"), deadline).assertIsDisplayed()
        await(hasText("Нет локальных черновиков"), deadline).assertIsDisplayed()
        await(hasTestTag("home-cta-outing"), deadline).assertIsDisplayed().assertIsEnabled()
    }

    private fun awaitMore(deadline: Long) {
        await(tab("Ещё"), deadline).assertIsDisplayed().assertIsSelected()
        await(hasTestTag("dalveter-hub-more"), deadline).assertIsDisplayed()
        await(hubAction("Все разделы"), deadline).assertIsDisplayed()
    }

    private fun assertHeading(label: String, deadline: Long) {
        await(hasText(label) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading), deadline).assertIsDisplayed()
    }

    private fun assertEmptyEditableField(deadline: Long) {
        val query = await(SemanticsMatcher.keyIsDefined(SemanticsActions.SetText), deadline)
            .assertIsDisplayed()
        val editable = query.fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)
        assertTrue("The real search field is blank, without submitted personal data",
            editable != null && editable.text.isEmpty())
    }

    private fun await(matcher: SemanticsMatcher, deadline: Long): SemanticsNodeInteraction {
        val remaining = deadline - System.nanoTime()
        check(remaining > 0) { "Shell capture readiness deadline exceeded" }
        val timeout = minOf(20_000L, TimeUnit.NANOSECONDS.toMillis(remaining).coerceAtLeast(1L))
        compose.waitUntil(timeout) { compose.onAllNodes(matcher).fetchSemanticsNodes().size == 1 }
        return compose.onNode(matcher)
    }

    private fun tap(node: SemanticsNodeInteraction) {
        node.assertIsDisplayed().assertIsEnabled().assertHasClickAction()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        val visible = node.getBoundsInRoot()
        val full = node.getUnclippedBoundsInRoot()
        assertEquals("Shell action width clipped", (full.right-full.left).value, (visible.right-visible.left).value, 1f)
        assertEquals("Shell action height clipped", (full.bottom-full.top).value, (visible.bottom-visible.top).value, 1f)
        node.performTouchInput { click(center) }
        compose.waitForIdle()
    }

    private fun capture(name: String) {
        check(name in CAPTURE_NAMES)
        val output = System.getProperty("dalveter.previewDir") ?: return
        val directory = File(output)
        check(directory.isDirectory)
        compose.waitForIdle()
        compose.runOnIdle {
            val view = compose.activity.window.decorView
            check(view.isAttachedToWindow && view.width == 390 && view.height == 844 && view.resources.displayMetrics.densityDpi == 160) { "Expected attached 390x844 mdpi host" }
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
        val PRIVATE_DOCUMENTS = listOf(
            "dikora_planner" to "plans_v1",
            "dikora_gear" to "snapshot_v1",
            "dikora_weather" to "weather_v1",
            "dalveter_met_city_pilot" to "weather_v1",
            "dikora_safety" to "safety_v1",
            "dikora_community" to "community_v1",
            "dikora_ai" to "ai_snapshot_v1",
            "dikora_planner_gear_prep" to "item_states_v1",
            "dikora_journal_gear" to "outing_gear_v1",
            "dikora_knowledge_personal" to "personal_v1",
            "dikora_knowledge_collections" to "collections_v1",
            "dikora_gear" to "favorite_item_ids_v1",
            "dikora_gear_maintenance" to "events_v1",
            "dikora_planner_favorites" to "favorite_plan_ids_v1",
            "dikora_planner_trip_links" to "trip_links_v1",
            "dikora_routes_v1" to "routes",
            "dikora_journal_preferences" to "favorite_outing_ids_v1",
        )
        val CAPTURE_NAMES = setOf(
            "redesign-premium-shell-home-detail-light",
            "redesign-premium-shell-home-detail-dark",
            "redesign-premium-shell-home-drawer-light",
            "redesign-premium-shell-home-drawer-dark",
            "redesign-premium-shell-feature-catalogue-light",
            "redesign-premium-shell-feature-catalogue-dark",
            "redesign-premium-shell-global-search-empty-light",
            "redesign-premium-shell-global-search-empty-dark",
        )
    }
}
