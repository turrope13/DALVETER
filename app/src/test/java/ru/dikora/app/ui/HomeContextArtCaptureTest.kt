package ru.dikora.app.ui

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.geometry.Rect
import kotlin.math.roundToInt
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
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
import ru.dikora.app.data.appearance.AppearanceBadgeStyle
import ru.dikora.app.data.appearance.AppearanceCodec
import ru.dikora.app.ui.screens.dalveterReadyAppearanceSettings
import ru.dikora.app.ui.theme.resolveDalveterAppearanceScheme
import ru.dikora.app.data.appearance.AppearancePreferences
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.data.journal.JournalDatabase

/** Actual app-root Home screenshots for every ready appearance recipe in both themes.
 * Uses the same pure production collection as the real Appearance picker (never a
 * duplicated settings guess). Synthetic empty guest preferences only; no map, GPS,
 * refresh, route or physical-device claim. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomeContextArtCaptureTest {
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

    @Test fun taigaV2ApprovedDarkHome() = renderV2Recipe("taiga-v2", true, "v2-home-01-taiga-dark")
    @Test fun marbleV2ApprovedLightHome() = renderV2Recipe("marble-v2", false, "v2-home-02-marble-light")
    @Test fun auroraV2ApprovedDarkHome() = renderV2Recipe("aurora-v2", true, "v2-home-03-aurora-dark")
    @Test fun graphiteV2ApprovedDarkHome() = renderV2Recipe("graphite-v2", true, "v2-home-04-graphite-dark")
    @Test fun woodV2ApprovedDarkHome() = renderV2Recipe("wood-v2", true, "v2-home-05-wood-dark")
    @Test fun lakeV2ApprovedDarkHome() = renderV2Recipe("lake-v2", true, "v2-home-06-lake-dark")
    @Test fun stoneV2ApprovedDarkHome() = renderV2Recipe("stone-v2", true, "v2-home-07-stone-dark")

    /** Use actual canonical persisted recipe; don't reproduce or inject a mock colour scheme. */
    private fun renderV2Recipe(key: String, dark: Boolean, name: String) {
        val index = V2_KEYS.indexOf(key)
        check(index >= 0)
        val expectedRaw = "5|$key|default|outline|frost|65|rounded|compact|inherit|system|flat"
        val desired = AppearanceCodec.decode(expectedRaw)
        assertTrue("V2_CAPTURE_CANONICAL_REQUIRED index=$index", desired.basePalette.name.endsWith("_V2"))
        assertEquals(expectedRaw, AppearanceCodec.encode(desired))
        val recipes = dalveterReadyAppearanceSettings()
        assertEquals(READY_KEYS, recipes.map { it.first })
        assertEquals(READY_KEYS.size, recipes.map { it.second }.distinct().size)
        assertEquals(desired, recipes.toMap().getValue(key))
        val colors = resolveDalveterAppearanceScheme(desired, dark)
        assertEquals(Color(V2_REFERENCE_BACKGROUND[index]), colors.background)
        assertEquals(dark, colors.background.luminance() < 0.5f)
        fun contrast(a: Color, b: Color): Float {
            val x = a.luminance(); val y = b.luminance()
            return (maxOf(x, y) + 0.05f) / (minOf(x, y) + 0.05f)
        }
        for (surface in listOf(colors.background, colors.surface, colors.surfaceVariant,
            colors.surfaceContainerLow, colors.surfaceContainerHigh, colors.surfaceContainerHighest)) {
            for (ink in listOf(colors.onSurface, colors.onSurfaceVariant, colors.primary,
                colors.secondary, colors.tertiary, colors.error)) {
                assertTrue("V2_CAPTURE_SURFACE_CONTRAST index=$index", contrast(ink, surface) >= 4.5f)
            }
        }
        assertTrue(contrast(colors.onPrimary, colors.primary) >= 4.5f)
        assertTrue(contrast(colors.onPrimaryContainer, colors.primaryContainer) >= 4.5f)
        // Issue a distinct 5-bit fixture identity; preserve every historical 4-bit identity.
        val caseBits = (16 + index).toString(2)
        render(dark, desired, expectedRaw, name, caseBits)
        // Default full regression remains useful without screenshot export.
        // The dedicated visual gate must instead require the exact seven PNGs.
        if (System.getProperty("dalveter.previewDir") != null) {
            println("V2_HOME_CAPTURE_VERIFIED index=$index night=${if (dark) 1 else 0}")
        } else {
            println("V2_HOME_GEOMETRY_VERIFIED index=$index night=${if (dark) 1 else 0}")
        }
    }

    private fun render(dark: Boolean, desired: AppearanceSettings, raw: String, name: String, caseBits: String) {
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
        // All existing raw/presence guest guards above must pass before any
        // current synthetic journal can be created. Never open a previous handle.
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
            assertFirstViewport(desired.badgeStyle)
            if (desired.basePalette.name.endsWith("_V2")) {
                assertV2TitleAndActionAlignment()
                assertV2DecorReadiness(desired, dark)
            }
            // The complete actual Home first viewport and genuine loaded state now
            // witness the singleton opened by DikoraApp, but are not enough alone.
            // Require zero aggregate rows on that same already-open Room handle.
            rootReadWitness = true
            assertEmptyJournal(context, journal, JournalGuardPhase.ROOT_READY, rootReadWitness)
            compose.runOnIdle {
                assertEquals(dark, store.isDarkTheme)
                assertEquals(raw, prefs.getString(key, null))
                assertEquals(desired, AppearancePreferences.read(context))
                assertPrivateFixtureUnchanged()
            }
            capture(name)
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
        check(caseBits in V2_CASE_BITS)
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

    private fun assertFirstViewport(badgeStyle: AppearanceBadgeStyle) {
        val nav = hasTestTag("dv_nav_glass_surface")
        val navNode = compose.onNode(nav, useUnmergedTree = true).assertIsDisplayed()
        val navBounds = navNode.fetchSemanticsNode().boundsInRoot
        val knownBlocks = SemanticsMatcher("Home block") { node ->
            node.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("home-block-") == true
        }
        compose.onAllNodes(knownBlocks, useUnmergedTree = true).assertCountEquals(3)
        val blocks = listOf(Triple("weather", "Погода", "Подробнее о погоде"),
            Triple("outing", "Выезд", "Начать выезд"), Triple("community", "Сообщество", "Открыть сообщество"))
        val boxes = blocks.map { (key, title, action) ->
            val block = hasTestTag("home-block-$key")
            val card = compose.onNode(block, useUnmergedTree = true).assertIsDisplayed()
                .assertWidthIsEqualTo(354.dp).assertHeightIsEqualTo(198.dp)
            assertUnclipped(card, key)
            val artworkKey = when (key) { "weather" -> "WEATHER"; "outing" -> "NAV_OUTING"; else -> "PROFILE" }
            val slot = compose.onNodeWithTag("home-expressive-icon-$key", useUnmergedTree = true)
                .assertIsDisplayed().assertWidthIsEqualTo(56.dp).assertHeightIsEqualTo(56.dp).assertHasNoClickAction()
            assertUnclipped(slot, "$key badge slot")
            val art = compose.onNodeWithTag("home-relief-art-$artworkKey", useUnmergedTree = true)
            if (badgeStyle == AppearanceBadgeStyle.RELIEF) {
                art.assertIsDisplayed().assertWidthIsEqualTo(56.dp).assertHeightIsEqualTo(56.dp).assertHasNoClickAction()
                assertUnclipped(art, "$key actual relief artwork")
                assertEquals(slot.getBoundsInRoot().left.value, art.getBoundsInRoot().left.value, 1f)
                assertEquals(slot.getBoundsInRoot().top.value, art.getBoundsInRoot().top.value, 1f)
            } else {
                // Graphite/classic Violet keep the actual FLAT semantic icon pack.
                // Independent native badge pixel tests cover the selected flat glyphs.
                art.assertDoesNotExist()
            }
            assertCompleteSingleLine(title, block)
            val cta = compose.onNode(hasTestTag("home-cta-$key") and hasText(action) and hasClickAction())
                .assertIsDisplayed().assertIsEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            assertUnclipped(cta, "$key action")
            assertCompleteSingleLine(action, hasTestTag("home-cta-$key"))
            val bounds = card.fetchSemanticsNode().boundsInRoot
            val actionBounds = cta.fetchSemanticsNode().boundsInRoot
            assertTrue("Action must be inside visible card", actionBounds.left >= bounds.left - 1f &&
                actionBounds.right <= bounds.right + 1f && actionBounds.top >= bounds.top - 1f &&
                actionBounds.bottom <= bounds.bottom + 1f)
            assertTrue("Navigation covers $key", bounds.bottom <= navBounds.top + 1f)
            assertTrue("$key outside 390px viewport", bounds.left >= 0f && bounds.right <= 390f && bounds.top >= 0f)
            assertEquals("Symmetric card gutters", bounds.left, 390f - bounds.right, 1f)
            bounds
        }
        assertTrue("Home cards missing order or overlap", boxes.zipWithNext().all { (a,b) -> a.bottom <= b.top })
        boxes.zipWithNext().forEach { (a, b) -> assertEquals("Equal compact card gap", 12f, b.top - a.bottom, 1f) }
        boxes.forEach {
            assertEquals("Common left card edge", boxes.first().left, it.left, 1f)
            assertEquals("Common right card edge", boxes.first().right, it.right, 1f)
        }
        compose.onNodeWithTag("home-detailed-overview").assertDoesNotExist()
        val role = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
        val labels = listOf("Главная", "Карта", "Выезд", "Инструменты", "Ещё")
        // Home's mounted NavigationDrawerItem also exposes Role.Tab and "Главная".
        // Scope interaction geometry to the actual glass dock, not off-screen drawer roles.
        // Accessible names locate targets; the independent text layout gate below still
        // requires all five visible, full labels and rejects icon-only fallback at 390dp.
        val dockRole = role and hasAnyAncestor(nav)
        val dockCount = compose.onAllNodes(dockRole).fetchSemanticsNodes().size
        assertEquals("NAV_DOCK_ROLE_COUNT count=${dockCount.coerceIn(0, 20)}", 5, dockCount)
        val targets = labels.mapIndexed { index, label ->
            val matcher = dockRole and (hasText(label) or hasContentDescription(label))
            val count = compose.onAllNodes(matcher).fetchSemanticsNodes().size
            assertEquals("NAV_DOCK_TARGET_COUNT index=$index count=${count.coerceIn(0, 20)}", 1, count)
            val target = compose.onNode(matcher)
            target.assertIsDisplayed()
            target.assertHasClickAction()
            target.assertWidthIsAtLeast(48.dp)
            target.assertHeightIsAtLeast(48.dp)
            if (index == 0) target.assertIsSelected() else target.assertIsNotSelected()
            assertUnclipped(target, "nav $index")
            target.fetchSemanticsNode().boundsInRoot
        }
        assertTrue("Five targets must be disjoint", targets.zipWithNext().all { (a,b) -> a.right <= b.left + 1f })
        targets.forEach { assertEquals("Equal navigation cells", targets.first().width, it.width, 1f) }
        val textGeometry = labels.mapIndexed { index, label ->
            val text = hasText(label) and hasAnyAncestor(nav) and
                SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)
            val count = compose.onAllNodes(text, useUnmergedTree = true).fetchSemanticsNodes().size
            assertEquals("NAV_DOCK_LABEL_COUNT index=$index count=${count.coerceIn(0, 20)}", 1, count)
            val node = compose.onNode(text, useUnmergedTree = true).assertIsDisplayed()
            val layouts = mutableListOf<TextLayoutResult>()
            node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { get -> assertTrue(get(layouts)) }
            val layout = layouts.single()
            assertEquals(label, layout.layoutInput.text.text)
            assertEquals("Navigation label $index wraps", 1, layout.lineCount)
            assertFalse("Navigation label $index hidden/ellipsized", layout.isLineEllipsized(0))
            assertFalse("Navigation label $index overflows", layout.didOverflowHeight || layout.multiParagraph.didExceedMaxLines)
            assertEquals(label.length, layout.getLineEnd(0, visibleEnd = true))
            val position = node.fetchSemanticsNode().positionInRoot
            Triple(position.x + layout.getLineLeft(0), position.x + layout.getLineRight(0), position.y + layout.firstBaseline)
        }
        textGeometry.forEachIndexed { index, (left,right,baseline) ->
            assertEquals("Shared label baseline", textGeometry.first().third, baseline, 1f)
            assertEquals("Label centered in its cell", targets[index].center.x, (left + right) / 2f, 1.5f)
        }
        assertTrue("Navigation labels overlap", textGeometry.zipWithNext().all { (a,b) -> b.first - a.second >= 4f })
        assertTrue("Navigation edge labels clipped", textGeometry.first().first >= targets.first().left &&
            textGeometry.last().second <= targets.last().right)
    }

    /** Actual native glyph geometry, not Text composable box alignment. */
    private fun assertV2TitleAndActionAlignment() {
        val blocks = listOf(Triple("weather", "Погода", "Подробнее о погоде"),
            Triple("outing", "Выезд", "Начать выезд"), Triple("community", "Сообщество", "Открыть сообщество"))
        fun line(label: String, ancestor: SemanticsMatcher): Pair<androidx.compose.ui.semantics.SemanticsNode, TextLayoutResult> {
            val node = compose.onNode(hasText(label) and hasAnyAncestor(ancestor) and
                SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)
                .assertIsDisplayed()
            val out = mutableListOf<TextLayoutResult>()
            node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(out)) }
            return node.fetchSemanticsNode() to out.single()
        }
        val origins = blocks.map { (key, title, action) ->
            val cardTag = hasTestTag("home-block-$key")
            val card = compose.onNode(cardTag, useUnmergedTree = true).fetchSemanticsNode()
            val (titleNode, titleLayout) = line(title, cardTag)
            val actionTag = hasTestTag("home-cta-$key")
            val button = compose.onNode(actionTag and hasClickAction()).fetchSemanticsNode()
            val (captionNode, captionLayout) = line(action, actionTag)
            for (i in 0 until captionLayout.lineCount) {
                val glyphCenter = captionNode.positionInRoot.x +
                    (captionLayout.getLineLeft(i) + captionLayout.getLineRight(i)) / 2f
                val buttonCenter = button.positionInRoot.x + button.size.width / 2f
                assertEquals("V2_CAPTURE_ACTION_ALIGNMENT", buttonCenter, glyphCenter, 2f)
            }
            (titleNode.positionInRoot.x - card.positionInRoot.x) to
                (titleNode.positionInRoot.y - card.positionInRoot.y + titleLayout.getLineBaseline(0))
        }
        origins.forEach { (x, baseline) ->
            assertEquals("V2_CAPTURE_TITLE_COLUMN", origins.first().first, x, 1f)
            assertEquals("V2_CAPTURE_TITLE_BASELINE", origins.first().second, baseline, 1f)
        }
    }

    /** Actual decoder-readiness tags and actual decor framebuffer, not the
     * source bitmap or a simulated concept. Sample only unobstructed native
     * photo pixels outside measured heading/subtitle glyph line rectangles. */
    private fun assertV2DecorReadiness(desired: AppearanceSettings, dark: Boolean) {
        val styleIndex = V2_KEYS.indexOf(desired.basePalette.name.removeSuffix("_V2").lowercase() + "-v2")
        assertTrue("V2 decorated capture must use exact style", styleIndex in 0..6)
        val tags = listOf("weather", "outing", "community")
        val photoTags = tags.map { "home-v2-photo-$it" }
        val wallpaper = "home-v2-wallpaper"
        val motif = "home-v2-motif-${desired.basePalette.name}"
        val expected = photoTags + listOf(wallpaper, motif)
        compose.waitUntil(20_000) {
            expected.all { compose.onAllNodesWithTag(it, useUnmergedTree = true).fetchSemanticsNodes().size == 1 }
        }
        expected.forEach { id ->
            compose.onNodeWithTag(id, useUnmergedTree = true).assertIsDisplayed().assertHasNoClickAction()
        }
        data class Sample(val photo: Rect, val occupied: List<Rect>)
        val titles = listOf("Погода", "Выезд", "Сообщество")
        val subtitles = listOf("Нет сохранённых данных", "Подготовка, планирование и запись", "Мои материалы")
        val samples = tags.mapIndexed { i, key ->
            val cardTag = hasTestTag("home-block-$key")
            val card = compose.onNode(cardTag, useUnmergedTree = true).fetchSemanticsNode().boundsInWindow
            val photo = compose.onNodeWithTag(photoTags[i], useUnmergedTree = true)
                .assertWidthIsEqualTo(160.dp).assertHeightIsEqualTo(56.dp)
            assertUnclipped(photo, "V2 decorative photo")
            val b = photo.fetchSemanticsNode().boundsInWindow
            assertTrue("V2 photo must be confined to actual card", b.left >= card.left && b.top >= card.top &&
                b.right <= card.right && b.bottom <= card.bottom)
            val occupied = listOf(titles[i], subtitles[i]).flatMap { label ->
                val text = compose.onNode(hasText(label) and hasAnyAncestor(cardTag) and
                    SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true).assertIsDisplayed()
                val layouts = mutableListOf<TextLayoutResult>()
                text.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(layouts)) }
                val result = layouts.single()
                val bounds = text.fetchSemanticsNode().boundsInWindow
                assertEquals(label.length, result.getLineEnd(result.lineCount - 1, visibleEnd = true))
                assertFalse(result.didOverflowHeight || result.multiParagraph.didExceedMaxLines)
                (0 until result.lineCount).map { line ->
                    Rect(bounds.left + result.getLineLeft(line) - 2f, bounds.top + result.getLineTop(line) - 2f,
                        bounds.left + result.getLineRight(line) + 2f, bounds.top + result.getLineBottom(line) + 2f)
                }
            }
            Sample(b, occupied)
        }
        val colors = resolveDalveterAppearanceScheme(desired, dark)
        val evidence = compose.runOnIdle {
            val view = compose.activity.window.decorView
            check(view.isAttachedToWindow && view.isLaidOut && view.width == 390 && view.height == 844)
            val origin = IntArray(2); view.getLocationInWindow(origin)
            val frame = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(frame))
                val gutter = (150..650 step 25).flatMap { y -> listOf(frame.getPixel(7,y), frame.getPixel(382,y)) }
                assertTrue("V2 wallpaper must paint actual unobstructed gutters", gutter.toSet().size >= 6)
                assertTrue(gutter.all { android.graphics.Color.alpha(it) == 255 })
                val variation = samples.map { sample ->
                    val b = sample.photo
                    val left = (b.left-origin[0]).roundToInt()
                    val top = (b.top-origin[1]).roundToInt()
                    assertTrue(left >= 0 && top >= 0 && left+160 <= view.width && top+56 <= view.height)
                    val distinct = mutableSetOf<Int>()
                    var n = 0
                    // Right half only, without rounded corners or actual glyph ink.
                    for (dy in 8 until 48 step 2) for (dx in 80 until 152 step 2) {
                        val wx = left + dx + origin[0] + 0.5f
                        val wy = top + dy + origin[1] + 0.5f
                        if (sample.occupied.any { wx >= it.left && wx <= it.right && wy >= it.top && wy <= it.bottom }) continue
                        val pixel = frame.getPixel(left+dx,top+dy)
                        assertEquals(255, android.graphics.Color.alpha(pixel))
                        val bg = Color(pixel)
                        for (ink in listOf(colors.onSurface, colors.onSurfaceVariant)) {
                            val x=ink.luminance(); val y=bg.luminance()
                            assertTrue("V2 actual photo pixel contrast index=$styleIndex", (maxOf(x,y)+0.05f)/(minOf(x,y)+0.05f) >= 4.5f)
                        }
                        distinct += pixel; n++
                    }
                    assertTrue("V2 photo needs real visible non-text sample area", n >= 50)
                    assertTrue("V2 original photo must create actual native spatial variation", distinct.size >= 12)
                    distinct.size
                }
                gutter.toSet().size to variation.minOrNull()!!
            } finally { frame.recycle() }
        }
        println("V2_HOME_DECOR_READY index=$styleIndex photos=3 wallpaper=1 motif=1 gutterColors=${evidence.first} photoColorsMin=${evidence.second}")
    }

    private fun assertCompleteSingleLine(label: String, ancestor: SemanticsMatcher) {
        val text = hasText(label) and hasAnyAncestor(ancestor) and
            SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)
        val node = compose.onNode(text, useUnmergedTree = true).assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(layouts)) }
        val layout = layouts.single()
        assertEquals(label, layout.layoutInput.text.text)
        val diagnostic = homeLayoutDiagnostic(layout, label.length)
        assertEquals(diagnostic, 1, layout.lineCount)
        assertEquals(diagnostic, label.length, layout.getLineEnd(0, visibleEnd = true))
        assertFalse(diagnostic, layout.didOverflowHeight || layout.multiParagraph.didExceedMaxLines || layout.isLineEllipsized(0))
        assertUnclipped(node, "Home label")
    }

    /** Numeric-only layout receipt. The CI allowlist never exports user or label text. */
    private fun homeLayoutDiagnostic(layout: TextLayoutResult, expectedEnd: Int): String {
        val lines = layout.lineCount
        val end = if (lines > 0) layout.getLineEnd(lines-1, visibleEnd = true) else -1
        val ellipsized = (0 until lines).any(layout::isLineEllipsized)
        val left = (0 until lines).minOfOrNull(layout::getLineLeft) ?: 0f
        val right = (0 until lines).maxOfOrNull(layout::getLineRight) ?: 0f
        val bottom = if (lines > 0) layout.getLineBottom(lines-1) else 0f
        fun px(value: Float) = if (value.isFinite()) kotlin.math.ceil(value).toInt().coerceIn(-1, 99999) else -1
        return "DV_HOME_LAYOUT widthPx=${layout.size.width} heightPx=${layout.size.height} " +
            "paragraphWidthPx=${px(layout.multiParagraph.width)} paragraphHeightPx=${px(layout.multiParagraph.height)} " +
            "overflowWidth=${layout.didOverflowWidth} overflowHeight=${layout.didOverflowHeight} " +
            "lines=$lines lastEnd=$end expectedEnd=$expectedEnd ellipsized=$ellipsized " +
            "leftPx=${px(left)} rightPx=${px(right)} bottomPx=${px(bottom)}"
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
        val READY_KEYS = listOf("pearl", "forest", "taiga", "marble", "wood", "aurora", "lake", "sunrise", "graphite", "violet", "taiga-v2", "marble-v2", "aurora-v2", "graphite-v2", "wood-v2", "lake-v2", "stone-v2")
        val V2_KEYS = listOf("taiga-v2", "marble-v2", "aurora-v2", "graphite-v2", "wood-v2", "lake-v2", "stone-v2")
        val V2_CASE_BITS = listOf("10000", "10001", "10010", "10011", "10100", "10101", "10110")
        val V2_REFERENCE_BACKGROUND = listOf(0xFF07110F, 0xFFF8F5EC, 0xFF0A0D1D, 0xFF0D1014, 0xFF22160F, 0xFF061A23, 0xFF15191C)
        val V2_CAPTURE_NAMES = setOf("v2-home-01-taiga-dark", "v2-home-02-marble-light",
            "v2-home-03-aurora-dark", "v2-home-04-graphite-dark", "v2-home-05-wood-dark",
            "v2-home-06-lake-dark", "v2-home-07-stone-dark")
        val CAPTURE_NAMES = V2_CAPTURE_NAMES
    }
}
