package ru.dikora.app.ui

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.geometry.Rect
import kotlin.math.roundToInt
import kotlin.math.floor
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.graphics.toArgb
import java.security.MessageDigest
import android.graphics.Bitmap
import android.graphics.Canvas
import ru.dikora.app.ui.theme.DikoraAssetBitmapCache
import ru.dikora.app.ui.theme.resolveDalveterSwissPresentation
import ru.dikora.app.ui.theme.resolveDalveterAppearanceScheme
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
import ru.dikora.app.data.appearance.AppearancePreferences
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.data.journal.JournalDatabase

/** Actual app-root Swiss Home viewport geometry and native pixel checks; no exports.
 * Uses the actual canonical persisted Swiss preference. Synthetic empty guest preferences only; no map, GPS,
 * refresh, route or physical-device claim. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SwissHomeReferenceActualCaptureTest {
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

    @Test fun actualExactReferenceGuestFrame()=exercise("off","off",50,"11001")

    private fun exercise(scope:String,glass:String,intensity:Int,caseBits:String,positive:Boolean=true,
                         expectedWidth:Int=390,expectedHeight:Int=844,expectedFont:Float=1f,legacy:Boolean=false) {
        val raw = "4|${if(legacy) "pearl" else "swiss"}|default|outline|$glass|$intensity|normal|compact|inherit|system|flat"
        val desired = AppearanceCodec.decode(raw)
        assertEquals(if(legacy)"PEARL" else "SWISS", desired.basePalette.name)
        assertEquals(raw, AppearanceCodec.encode(desired))
        render(false,desired,raw,scope,caseBits,positive,expectedWidth,expectedHeight,expectedFont,legacy)
    }

    private fun render(dark:Boolean,desired:AppearanceSettings,raw:String,scope:String,caseBits:String,positive:Boolean,
                       expectedWidth:Int,expectedHeight:Int,expectedFont:Float,legacy:Boolean) {
        val context = compose.activity.applicationContext
        val store = LocalStore(context)
        val panelArgb=resolveDalveterSwissPresentation(resolveDalveterAppearanceScheme(desired,dark),desired).panel.toArgb()
        val approvedArt=if(positive)runBlocking {withContext(Dispatchers.IO){
            ART.map { (path,sha)->
                val actual=MessageDigest.getInstance("SHA-256").digest(context.assets.open(path).use{it.readBytes()}).joinToString(""){"%02x".format(it)}
                assertEquals(sha,actual);requireNotNull(DikoraAssetBitmapCache.prefetch(context,path,640))
            }
        }} else emptyList()
        val prefs = context.getSharedPreferences(AppearancePreferences.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val key = AppearancePreferences.DOCUMENT_KEY
        val oldRaw = prefs.getString(key, null)
        val oldAppearancePresent = prefs.contains(key)
        val localPrefs = context.getSharedPreferences("dikora_local", Context.MODE_PRIVATE)
        val oldWelcome = if (localPrefs.contains("welcome_complete")) localPrefs.getBoolean("welcome_complete", false) else null
        val oldDark = if (localPrefs.contains("dark_theme")) localPrefs.getBoolean("dark_theme", false) else null
        val legacyJournalRaw = localPrefs.getString("journal_entries", null)
        val legacyPresent = localPrefs.contains("journal_entries")
        val savedPlaces = localPrefs.getString("saved_places", null)
        val placesPresent = localPrefs.contains("saved_places")
        val mapNetwork = context.getSharedPreferences("map_network", Context.MODE_PRIVATE)
        val mapConsentPresent = mapNetwork.contains("enabled")
        // Fail closed before entering root. No raw trip, place or region value in errors.
        assertTrue("Only absent or empty synthetic legacy input", legacyJournalRaw == null || legacyJournalRaw == "[]")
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
                localPrefs.getString("journal_entries", null) == legacyJournalRaw && localPrefs.contains("journal_entries") == legacyPresent)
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
                assertEquals(expectedWidth, width)
                assertEquals(expectedHeight, height)
                assertEquals(1f, density, 0f)
                assertEquals(expectedFont, font, 0f)
                assertTrue("Actual root uses the isolated Application", rootContextMatches)
                assertEquals(dark, store.isDarkTheme)
            }
            assertEquals(desired, AppearancePreferences.read(context))
            val list = compose.onNodeWithTag("home-journal-CREATE")
            await(hasTestTag(if(legacy)"home-header-chrome" else "home-swiss-masthead")).assertIsDisplayed()
            await(hasTestTag("home-journal-CREATE")).assertIsDisplayed()
            compose.waitUntil(20_000) { compose.onAllNodesWithText("Нет сохранённых данных").fetchSemanticsNodes().size == 1 }
            if(positive) {
                compose.waitUntil(20_000) { compose.onAllNodesWithTag("home-swiss-photo-weather",useUnmergedTree=true).fetchSemanticsNodes().size==1 }
                val weather=compose.onNodeWithTag("home-swiss-photo-weather",useUnmergedTree=true).assertIsDisplayed()
                    .assertWidthIsEqualTo(390.dp).assertHeightIsAtLeast(180.dp)
                assertUnclipped(weather,"canonical panorama")
            }
            compose.onNodeWithText("+4°").assertDoesNotExist()
            compose.onNodeWithText("В горах").assertDoesNotExist()
            verifyDock(legacy)
            compose.waitForIdle()
            // Measure actual first frame before ANY scroll; bitmap is already decoded from exact public bytes.
            val initial=if(positive)viewportGeometry() else null
            val initialPixels=if(initial?.pass==true)nativePhotos(approvedArt,panelArgb) else false
            val referenceInitial=if(positive)referenceGeometry() else true
            rootReadWitness=true
            assertEmptyJournal(context,journal,JournalGuardPhase.ROOT_READY,rootReadWitness)
            assertTrue("Actual unscrolled reference geometry",referenceInitial && initial?.pass==true && initialPixels)
            assertTrue("Exact unscrolled reference capture oracle",nativePhotos(approvedArt,panelArgb,"swiss-home-reference-top"))
            println("SWISS_REFERENCE_CAPTURE_FRAME_OK unscrolled=1 reference=1 pixels=2")
            // Every real control is still accessible. Do not click a navigation or mutation action
            // in this isolated root layout fixture; existing interaction tests cover callbacks.
            for(tag in listOf("home-cta-weather","home-cta-outing","home-outing-shortcut-plan","home-outing-shortcut-gear",
                "home-outing-shortcut-diary","home-cta-community","home-header-overview","home-header-menu")){
                list.performScrollToNode(hasTestTag(tag))
                compose.onNodeWithTag(tag).assertIsDisplayed().assertHasClickAction().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            }
            list.performScrollToNode(hasText("Нет локальных черновиков"))
            compose.onNodeWithText("Нет локальных черновиков").assertExists()
            compose.onNodeWithText("Сетевые функции пока не подключены").assertExists()
            if(positive){
                list.performScrollToNode(hasTestTag("home-block-community"))
                compose.waitUntil(20_000){compose.onAllNodesWithTag("home-swiss-photo-community",useUnmergedTree=true).fetchSemanticsNodes().size==1}
                compose.onNodeWithTag("home-swiss-photo-community",useUnmergedTree=true).assertHasNoClickAction()
            }else{
                compose.onNodeWithTag("home-swiss-photo-community",useUnmergedTree=true).assertDoesNotExist()
            }
            println("SWISS_HOME_VIEWPORT_CONTROLS_OK scope=$scope")
            // Return to index0 only; no scroll to the community target after this point.
            list.performScrollToIndex(0)
            compose.waitForIdle()
            await(hasTestTag(if(legacy)"home-header-chrome" else "home-swiss-masthead")).assertIsDisplayed()
            verifyDock(legacy)
            if(positive) {
                val restored=viewportGeometry()
                val referenceRestored=referenceGeometry()
                assertTrue("SWISS_HOME_FIRST_VIEWPORT_REQUIRED scope=$scope initialPhoto=${initial?.photo==true} initialAction=${initial?.communityAction==true} initialWeather=${initial?.weather==true} restoredPhoto=${restored.photo} restoredAction=${restored.communityAction} restoredWeather=${restored.weather}",
                    initial?.pass==true&&restored.pass)
                assertTrue("Actual initial viewport native photo colour witness",initialPixels)
                assertTrue("Actual restored viewport native photo colour witness",nativePhotos(approvedArt,panelArgb))
                compose.onNodeWithTag("home-swiss-photo-community",useUnmergedTree=true).assertWidthIsAtLeast(180.dp).assertHeightIsAtLeast(130.dp)
                compose.onNodeWithTag("home-cta-community").assertIsDisplayed().assertHasClickAction().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
                println("SWISS_HOME_FIRST_VIEWPORT_PIXELS_OK scope=$scope exact2")
                println("SWISS_HOME_FIRST_VIEWPORT_PASS scope=$scope")
                assertTrue("SWISS_REFERENCE_LAYOUT_REQUIRED initial=$referenceInitial restored=$referenceRestored",referenceInitial&&referenceRestored)
                println("SWISS_REFERENCE_LAYOUT_PASS exact_geometry_and_native_photos")
            }else{
                compose.onNodeWithTag("home-swiss-photo-weather",useUnmergedTree=true).assertDoesNotExist()
                if(legacy)compose.onNodeWithTag("home-swiss-masthead",useUnmergedTree=true).assertDoesNotExist()
                println("SWISS_HOME_VIEWPORT_FALLBACK_PASS scope=$scope")
            }
            assertEmptyJournal(context,journal,JournalGuardPhase.ROOT_READY,rootReadWitness)
            compose.runOnIdle { assertPrivateFixtureUnchanged(); assertEquals(raw,prefs.getString(key,null)) }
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

    private data class Viewport(val photo:Boolean,val communityAction:Boolean,val weather:Boolean) {
        val pass:Boolean get()=photo&&communityAction&&weather
    }
    private fun viewportGeometry():Viewport {
        val dock=compose.onNodeWithTag("dv_nav_swiss_surface",useUnmergedTree=true).getBoundsInRoot()
        fun fullBeforeDock(tag:String,unmerged:Boolean):Boolean {
            val nodes=compose.onAllNodesWithTag(tag,useUnmergedTree=unmerged).fetchSemanticsNodes()
            if(nodes.size!=1)return false
            val node=compose.onNodeWithTag(tag,useUnmergedTree=unmerged)
            val full=node.getUnclippedBoundsInRoot();val visible=node.getBoundsInRoot()
            return (full.right-full.left).value>0f&&(full.bottom-full.top).value>0f&&
                kotlin.math.abs((full.right-full.left).value-(visible.right-visible.left).value)<=1f&&
                kotlin.math.abs((full.bottom-full.top).value-(visible.bottom-visible.top).value)<=1f&&
                full.top.value>=0f&&full.bottom.value<=dock.top.value+1f
        }
        return Viewport(fullBeforeDock("home-swiss-photo-community",true),fullBeforeDock("home-cta-community",false),
            fullBeforeDock("home-swiss-photo-weather",true))
    }

    private fun referenceGeometry():Boolean {
        fun bounds(tag:String,unmerged:Boolean=false)=compose.onNodeWithTag(tag,useUnmergedTree=unmerged).getUnclippedBoundsInRoot()
        fun near(value:Float,target:Float,tolerance:Float=8f)=kotlin.math.abs(value-target)<=tolerance
        val header=bounds("home-swiss-masthead",true);val weather=bounds("home-swiss-photo-weather",true)
        val weatherPanel=bounds("home-block-weather",true);val cta=bounds("home-cta-outing");val community=bounds("home-swiss-photo-community",true)
        val dock=bounds("dv_nav_swiss_surface",true)
        val mark=bounds("home-swiss-brand-mark",true);val rule=bounds("dv_nav_swiss_selected_0",true)
        val status=compose.onAllNodesWithText("Нет локальных черновиков",useUnmergedTree=true).fetchSemanticsNodes()
        val statusPeeks=status.any{it.boundsInRoot.width>1f && it.boundsInRoot.height>1f && it.boundsInRoot.top<dock.top.value-1f}
        val title=compose.onNodeWithTag("home-header-title",useUnmergedTree=true)
        val layouts=mutableListOf<TextLayoutResult>();title.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(layouts))}
        val logoSize=layouts.single().layoutInput.style.fontSize.value
        val nativePaint=referencePaint()
        val correct=near(header.bottom.value,100f,5f)&&near(logoSize,37f,1f)&&near(weather.left.value,0f,1f)&&near(weather.right.value,390f,1f)&&near(weather.top.value,100f)&&near(weather.bottom.value,287f)&&near(weatherPanel.bottom.value,459f)&&near(cta.left.value,13f,5f)&&near(cta.right.value,377f,5f)&&near(cta.top.value,476f)&&near(cta.bottom.value,548f)&&near(community.left.value,115f,8f)&&near(community.right.value,390f,1f)&&near(community.top.value,570f,8f)&&near(community.bottom.value,770f,8f)&&near(dock.top.value,777f,5f)&&near(mark.top.value,30f,12f)&&near(mark.left.value,208f,20f)&&near((rule.right-rule.left).value,66f,4f)&&!statusPeeks&&nativePaint
        println("SWISS_REFERENCE_GEOMETRY header=${header.bottom.value.toInt()} logo=${logoSize.toInt()} weather=${weather.top.value.toInt()}_${weather.bottom.value.toInt()} panel=${weatherPanel.bottom.value.toInt()} cta=${cta.left.value.toInt()}_${cta.top.value.toInt()}_${cta.right.value.toInt()}_${cta.bottom.value.toInt()} community=${community.left.value.toInt()}_${community.top.value.toInt()}_${community.right.value.toInt()}_${community.bottom.value.toInt()} dock=${dock.top.value.toInt()} rule=${(rule.right-rule.left).value.toInt()} statusPeek=$statusPeeks")
        return correct
    }

    /** Native raster checks for the reference's red logo/action and active dock rule.
     * Dynamic weather copy is never compared as a literal raster: its spatial bounds and truthful state remain checked. */
    private fun referencePaint():Boolean=compose.runOnIdle {
        val view=compose.activity.window.decorView
        if(view.width!=390 || view.height!=844)return@runOnIdle false
        val frame=Bitmap.createBitmap(390,844,Bitmap.Config.ARGB_8888)
        try {
            view.draw(Canvas(frame))
            fun red(p:Int):Boolean { val r=android.graphics.Color.red(p);val g=android.graphics.Color.green(p);val b=android.graphics.Color.blue(p);return r>=220&&g<=45&&b<=55 }
            fun count(x0:Int,y0:Int,x1:Int,y1:Int)= (y0 until y1).sumOf{y->(x0 until x1).count{x->red(frame.getPixel(x,y))}}
            val mark=count(204,20,256,69);val action=count(18,484,29,541);val rule=count(5,778,77,794)
            println("SWISS_REFERENCE_NATIVE_RASTER mark=$mark action=$action rule=$rule")
            mark>=180 && action>=450 && rule>=100
        }finally{frame.recycle()}
    }

    private fun nativePhotos(decoded:List<Bitmap>,panelArgb:Int,captureName:String?=null):Boolean {
        assertEquals(2,decoded.size)
        val refs=listOf(compose.onNodeWithTag("home-swiss-photo-weather",useUnmergedTree=true),
            compose.onNodeWithTag("home-swiss-photo-community",useUnmergedTree=true))
        val bounds=refs.map{it.fetchSemanticsNode().boundsInWindow}
        return compose.runOnIdle {
            val view=compose.activity.window.decorView;val origin=IntArray(2);view.getLocationInWindow(origin)
            val frame=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(frame))
                val valid=bounds.indices.all { i -> photoMatches(frame,origin,bounds[i],decoded[i],i==1,panelArgb) }
                if(valid && captureName!=null) {
                    check(captureName=="swiss-home-reference-top")
                    check(view.isAttachedToWindow && view.width==390 && view.height==844)
                    System.getProperty("dalveter.previewDir")?.let{output->
                        val directory=File(output);check(directory.isDirectory)
                        Files.newOutputStream(File(directory,"$captureName.png").toPath(),StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE).use{
                            check(frame.compress(Bitmap.CompressFormat.PNG,100,it))
                        }
                    }
                }
                valid
            }finally{frame.recycle()}
        }
    }

    /** Same independent destination-rounding and premultiplied bilinear oracle as prior photo gate.
     * Samples actual native root pixels; only the approved transparent mask samples use panel colour. */
    private fun photoMatches(frame:Bitmap,origin:IntArray,bounds:Rect,reference:Bitmap,masked:Boolean,panelArgb:Int):Boolean {
        val colors=mutableSetOf<Int>();var matching=0;var compared=0;var exterior=0
        val scale=if(masked)minOf(bounds.width/reference.width,bounds.height/reference.height)
            else maxOf(bounds.width/reference.width,bounds.height/reference.height)
        val paintSize=IntSize((reference.width*scale).roundToInt().coerceAtLeast(1),(reference.height*scale).roundToInt().coerceAtLeast(1))
        val boxSize=IntSize(bounds.width.roundToInt(),bounds.height.roundToInt())
        val paintOffset=Alignment.Center.align(paintSize,boxSize,LayoutDirection.Ltr)
        fun expectedPixel(sx:Float,sy:Float):Int {
            val tx=sx.coerceIn(0f,(reference.width-1).toFloat());val ty=sy.coerceIn(0f,(reference.height-1).toFloat())
            val x0=floor(tx).toInt();val y0=floor(ty).toInt();val x1=(x0+1).coerceAtMost(reference.width-1);val y1=(y0+1).coerceAtMost(reference.height-1)
            val fx=tx-x0;val fy=ty-y0
            val pixels=intArrayOf(reference.getPixel(x0,y0),reference.getPixel(x1,y0),reference.getPixel(x0,y1),reference.getPixel(x1,y1))
            val weights=floatArrayOf((1-fx)*(1-fy),fx*(1-fy),(1-fx)*fy,fx*fy)
            var a=0f;val rgb=FloatArray(3);val shifts=intArrayOf(16,8,0)
            for(i in pixels.indices){val alpha=(pixels[i] ushr 24)*weights[i];a+=alpha;for(c in shifts.indices)rgb[c]+=((pixels[i] ushr shifts[c]) and 255)*alpha}
            val opacity=a.roundToInt().coerceIn(0,255);if(opacity==0)return 0
            var result=opacity shl 24;for(c in shifts.indices)result=result or ((rgb[c]/a).roundToInt().coerceIn(0,255) shl shifts[c]);return result
        }
        fun distance(a:Int,b:Int)=listOf(16,8,0).sumOf{shift->kotlin.math.abs(((a shr shift) and 255)-((b shr shift) and 255))}
        for(u in listOf(.08f,.18f,.3f,.43f,.56f,.68f,.8f,.9f))for(v in listOf(.12f,.25f,.4f,.55f,.7f,.85f)){
            val x=(bounds.left+bounds.width*u-origin[0]).toInt();val y=(bounds.top+bounds.height*v-origin[1]).toInt()
            if(x !in 0 until frame.width||y !in 0 until frame.height)return false
            val value=frame.getPixel(x,y);if(android.graphics.Color.alpha(value)!=255)return false
            val dx=x+.5f+origin[0]-bounds.left-paintOffset.x;val dy=y+.5f+origin[1]-bounds.top-paintOffset.y
            if(dx<0f||dx>=paintSize.width||dy<0f||dy>=paintSize.height)return false
            val expected=expectedPixel(dx*reference.width/paintSize.width-.5f,dy*reference.height/paintSize.height-.5f)
            val alpha=android.graphics.Color.alpha(expected)
            if(masked&&alpha<=5){exterior++;if(distance(value,panelArgb)>15)return false;continue}
            if(alpha<250||(!masked&&u<.18f))continue
            colors.add(value);compared++;if(distance(value,expected)<=72)matching++
        }
        return colors.size>=12&&compared>=18&&matching>=18&&matching*5>=compared*4&&(!masked||exterior>=3)
    }

    private fun verifyDock(legacy:Boolean=false) {
        val nav = hasTestTag(if(legacy)"dv_nav_glass_surface" else "dv_nav_swiss_surface")
        compose.onNode(nav,useUnmergedTree=true).assertIsDisplayed()
        val role=SemanticsMatcher.expectValue(SemanticsProperties.Role,Role.Tab) and hasAnyAncestor(nav)
        val labels=listOf("Главная","Карта","Выезд","Инструменты","Ещё")
        compose.onAllNodes(role).assertCountEquals(5)
        for ((i,label) in labels.withIndex()) {
            val node=compose.onNode(role and (hasText(label) or hasContentDescription(label)))
                .assertIsDisplayed().assertHasClickAction().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            if(i==0) node.assertIsSelected() else node.assertIsNotSelected()
            assertUnclipped(node,"dock target")
        }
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

    private companion object {
        val ART = listOf("images/dalveter/swiss/weather_panorama.webp" to "7d720968ce06991e093f1944f62883a1b3dc304319f2a1ffe8cd6b62f92af442",
            "images/dalveter/swiss/community_hikers.webp" to "b8d8fb5139374632ac6955568fe7e5011ac010e25a6766822902779ce7874e73")
        val V2_CASE_BITS = listOf("11001","11010","11011","11100","11101")
    }
}
