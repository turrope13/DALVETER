package ru.dikora.app.ui

import android.app.Application
import android.app.AlarmManager
import android.Manifest
import org.robolectric.Shadows.shadowOf
import ru.dikora.app.data.ai.SharedPreferencesAiStorage
import ru.dikora.app.data.weather.SharedPreferencesWeatherStorage
import ru.dikora.app.data.safety.SafetyReminderState
import ru.dikora.app.data.safety.SafetyReminderScheduler
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.sqlite.db.SupportSQLiteDatabase
import java.io.File
import java.lang.reflect.Field
import java.lang.reflect.Modifier
import java.nio.file.Files
import java.nio.file.LinkOption
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.*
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
import ru.dikora.app.data.appearance.*
import ru.dikora.app.ui.theme.resolveDalveterSwissPresentation
import ru.dikora.app.ui.theme.resolveDalveterAppearanceScheme
import ru.dikora.app.data.journal.JournalDatabase
import ru.dikora.app.data.planner.PlannerLoadResult
import ru.dikora.app.data.planner.SharedPreferencesPlannerStorage

/** Actual plain Tools → Safety root route, fresh synthetic guest only. Existing direct sections
 * must be operable on RED; GREEN requires three meaningful native overview destinations.
 * No phone, SMS, GPS, permission request, clipboard, export or map action is invoked. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SwissSafetyOverviewRootUiTest {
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

    private val dock = hasTestTag("dv_nav_glass_surface")
    private val tab = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
    private val button = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)

    @Test fun swissGuestOverviewThreeRealRoutesNormal() = render("normal",390,844,1f,"11000")
    @Test @Config(qualifiers="ru-rRU-sw320dp-w320dp-h760dp-mdpi",fontScale=2f)
    fun swissGuestOverviewThreeRealRoutesLarge() = render("large",320,760,2f,"11001")

    private fun render(scope:String,expectedWidth:Int,expectedHeight:Int,expectedFont:Float,caseBits:String) {
        val dark = false
        // Intentionally OFF: editorial reference photography is not a glass effect.
        val expectedRaw = "4|swiss|default|outline|off|50|normal|comfortable|inherit|system|flat"
        val appearance = AppearanceCodec.decode(expectedRaw)
        assertEquals(AppearanceBasePalette.SWISS, appearance.basePalette)
        assertEquals(expectedRaw, AppearanceCodec.encode(appearance))
        val colors = resolveDalveterAppearanceScheme(appearance, dark)
        val swiss = resolveDalveterSwissPresentation(colors, appearance)
        assertEquals(Color.White, swiss.canvas)
        assertEquals(Color(0xFFE9111C), swiss.actionFill)
        fun contrast(a: Color, b: Color): Float {
            val x=a.luminance(); val y=b.luminance()
            return (maxOf(x,y)+.05f)/(minOf(x,y)+.05f)
        }
        assertTrue(contrast(swiss.ink,swiss.panel)>=4.5f)
        assertTrue(contrast(swiss.accentText,swiss.panel)>=4.5f)
        assertTrue(contrast(swiss.actionInk,swiss.actionFill)>=4.5f)
        val context = compose.activity.applicationContext
        val app=context as Application
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS) // test shadow only
        val priorLaunch=shadowOf(app).peekNextStartedActivity()
        val alarms=context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val store = LocalStore(context)
        val prefs = context.getSharedPreferences(AppearancePreferences.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val key = AppearancePreferences.DOCUMENT_KEY
        val oldRaw = prefs.getString(key, null)
        val oldAppearancePresent = prefs.contains(key)
        val local = context.getSharedPreferences("dikora_local", Context.MODE_PRIVATE)
        val oldWelcome = if (local.contains("welcome_complete")) local.getBoolean("welcome_complete", false) else null
        val oldDark = if (local.contains("dark_theme")) local.getBoolean("dark_theme", false) else null
        val mapNetwork = context.getSharedPreferences("map_network", Context.MODE_PRIVATE)
        val mapConsentPresent = mapNetwork.contains("enabled")
        val legacy = local.getString("journal_entries", null)
        val legacyPresent = local.contains("journal_entries")
        val places = local.getString("saved_places", null)
        val placesPresent = local.contains("saved_places")
        assertTrue("Only absent or empty synthetic legacy data", legacy == null || legacy == "[]")
        assertTrue("Only absent or empty synthetic places", places == null || places == "[]")
        // These data namespaces must be empty before and after the screenshots; no
        // private values or IDs are returned in a failure message. The Room schema
        // may initialize in a test sandbox, but its actual rows must stay empty.
        val emptyNamespaces = listOf("dikora_planner", "dikora_planner_favorites", "dikora_planner_gear_prep",
            "dikora_planner_trip_links", "dikora_journal_preferences", "dikora_journal_gear", "dikora_gear", "dikora_place_visits")
        fun assertRawUnchanged() {
            assertTrue("Only synthetic guest with no region", store.homeRegionId == null &&
                !local.contains("home_region_id_v1") && local.getString("home_region_id_v1", null) == null)
            assertFalse("No map consent", mapNetwork.getBoolean("enabled", false))
            assertEquals(mapConsentPresent, mapNetwork.contains("enabled"))
            assertTrue("Legacy journal unchanged", local.getString("journal_entries", null) == legacy &&
                local.contains("journal_entries") == legacyPresent)
            assertTrue("Saved places unchanged", local.getString("saved_places", null) == places &&
                local.contains("saved_places") == placesPresent)
            for (name in emptyNamespaces) assertTrue("Only empty synthetic domain namespaces",
                context.getSharedPreferences(name, Context.MODE_PRIVATE).all.isEmpty())
            // Presence only, not contents of any Safety/AI/other domain record. Guest fixture uses isolated Application.
            for((namespace,key) in listOf("dikora_safety" to "safety_v1", "dikora_community" to "community_v1",
                SharedPreferencesAiStorage.PREFERENCES_NAME to SharedPreferencesAiStorage.SNAPSHOT_KEY,
                SharedPreferencesWeatherStorage.PREFERENCES_NAME to "weather_v1", "dikora_knowledge_personal" to "personal_v1"))
                assertFalse("No private document may be created",context.getSharedPreferences(namespace,Context.MODE_PRIVATE).contains(key))
            assertFalse(SafetyReminderScheduler(app).runtimeNotificationPermissionGranted())
            assertTrue("No deadline alarm scheduled",shadowOf(alarms).scheduledAlarms.isEmpty())
            assertSame("No external activity launch",priorLaunch,shadowOf(app).peekNextStartedActivity())
        }
        assertRawUnchanged()
        assertEmptyPlanner(context)
        // All stronger raw/privacy guards must pass before any fresh synthetic schema is created.
        val journal = prepareFreshJournal(context, caseBits, dark)
        assertEmptyJournal(context, journal, JournalGuardPhase.BEFORE_ROOT, rootReadWitness = false)
        var rootReadWitness = false
        fun assertReadyGuest(phase: JournalGuardPhase = JournalGuardPhase.ROOT_READY) {
            assertRawUnchanged()
            assertEmptyPlanner(context)
            assertEmptyJournal(context, journal, phase, rootReadWitness)
            assertEquals(expectedRaw, prefs.getString(key, null))
            assertEquals(appearance, AppearancePreferences.read(context))
            assertEquals(dark, store.isDarkTheme)
        }
        var primaryFailure: Throwable? = null
        try {
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveWelcome(true))
            assertEquals(PreferenceWriteResult.CONFIRMED, store.saveDarkTheme(dark))
            assertEquals(PreferenceWriteResult.CONFIRMED, AppearancePreferences.save(context, appearance))
            assertReadyGuest(JournalGuardPhase.PREPARED_BEFORE_ROOT)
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
                    width = configuration.screenWidthDp; height = configuration.screenHeightDp
                    density = localDensity.density; font = localDensity.fontScale
                    rootContextMatches = rootContext === context
                }
                DikoraApp()
            }
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(60)
            await(bottomTab("Главная"), deadline).assertIsDisplayed().assertIsSelected()
            compose.runOnIdle {
                assertEquals(expectedWidth,width);assertEquals(expectedHeight,height)
                assertEquals(1f,density,0f);assertEquals(expectedFont,font,0f)
                assertTrue("Actual root uses the isolated Application",rootContextMatches)
            }
            // Exact baseline Home tag is generated from actual CREATE state. Witness read completion;
            // scroll only existing synthetic Home list and never choose a Home/map/domain action.
            val home=await(hasTestTag("home-journal-CREATE"),deadline).assertIsDisplayed()
            home.performScrollToNode(hasText("Начать выезд"))
            await(hasText("Начать выезд"),deadline).assertIsDisplayed()
            rootReadWitness=true
            assertReadyGuest()
            val tools=await(bottomTab("Инструменты"),deadline).assertIsDisplayed().assertHasClickAction()
            assertTouch(tools);tools.performTouchInput { click(center) }
            await(bottomTab("Инструменты"),deadline).assertIsSelected()
            await(hasTestTag("dalveter-hub-tools"),deadline).assertIsDisplayed()
            val safety=await(button and hasText("План безопасности") and hasClickAction() and
                hasAnyAncestor(hasTestTag("dalveter-hub-tools")),deadline)
                .performScrollTo().assertIsDisplayed().assertIsEnabled()
            assertTouch(safety);safety.performTouchInput { click(center) }
            val safetyDeadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(60)
            await(hasTestTag("swiss-safety-header"),safetyDeadline).assertIsDisplayed()
            await(hasText("Безопасность"),safetyDeadline).assertIsDisplayed()
            // The new route may await repository load. Do not classify a transient loading frame as missing.
            compose.waitUntil(20_000){compose.onAllNodesWithTag("swiss-safety-overview",useUnmergedTree=true).fetchSemanticsNodes().isNotEmpty()||
                compose.onAllNodesWithText(SafetyReminderState.NO_ACTIVE_DEADLINE.label).fetchSemanticsNodes().isNotEmpty()}
            val overviewCount=compose.onAllNodesWithTag("swiss-safety-overview",useUnmergedTree=true).fetchSemanticsNodes().size
            if(overviewCount==0) {
                // On original source verify existing REAL direct controls before the one missing-feature assertion.
                await(hasText(SafetyReminderState.NO_ACTIVE_DEADLINE.label),safetyDeadline)
                verifyPlans(safetyDeadline)
                selectSection("contacts","Контакты");verifyContacts()
                selectSection("guides","Памятки");verifyGuides()
                selectSection("checklists","Чек-листы");verifyChecklists()
                selectSection("plans","Планы")
                assertReadyGuest()
                println("SWISS_SAFETY_OVERVIEW_CONTROLS_OK scope=$scope routes=3 checklists=true writes=0 launches=0 alarms=0")
            }
            assertEquals("SWISS_SAFETY_OVERVIEW_REQUIRED scope=$scope actual=$overviewCount",1,overviewCount)
            // Once overview exists, every native action must actually navigate to same old detail.
            val overview=compose.onNodeWithTag("swiss-safety-overview",useUnmergedTree=true).assertIsDisplayed()
            assertTrue(overview.fetchSemanticsNode().boundsInRoot.width>0f)
            compose.onNodeWithTag("swiss-safety-section-plans").assertDoesNotExist()
            // This phase adds ONLY the three proven direct routes; a placeholder for unsupported live location/privacy must not claim clickability.
            compose.onAllNodes(hasText("Мои координаты") and hasClickAction()).assertCountEquals(0)
            compose.onAllNodes(hasText("Конфиденциальность") and hasClickAction()).assertCountEquals(0)
            compose.onNodeWithTag("swiss-safety-overview-coordinates").assertDoesNotExist()
            compose.onNodeWithTag("swiss-safety-overview-privacy").assertDoesNotExist()
            val rows=listOf("contacts" to "Экстренные контакты","reminders" to "Напоминания","guides" to "Полевые инструкции")
            var previousBottom=Float.NEGATIVE_INFINITY
            for((id,title) in rows){
                val node=compose.onNodeWithTag("swiss-safety-overview-$id").performScrollTo().assertIsDisplayed()
                    .assertIsEnabled().assertHasClickAction().assertTextContains(title)
                node.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role,Role.Button));assertTouch(node)
                val b=node.getUnclippedBoundsInRoot();assertTrue((b.bottom-b.top).value>=48f)
                if(expectedFont==1f){assertTrue(kotlin.math.abs((b.right-b.left).value-354f)<=1f)
                    assertTrue(b.top.value>=previousBottom-1f);previousBottom=b.bottom.value}
                completeLabel("swiss-safety-overview-$id",title,scope)
            }
            for((id,_) in rows){
                compose.onNodeWithTag("swiss-safety-overview-$id").performScrollTo().assertIsDisplayed().performTouchInput { click(center) }
                compose.onNodeWithTag("swiss-safety-overview",useUnmergedTree=true).assertDoesNotExist()
                when(id){
                    "contacts"->{compose.onNodeWithTag("swiss-safety-section-contacts").assertIsSelected();verifyContacts()}
                    "reminders"->{compose.onNodeWithTag("swiss-safety-section-plans").assertIsSelected();verifyPlans(safetyDeadline)
                        selectSection("checklists","Чек-листы");verifyChecklists();selectSection("plans","Планы")}
                    "guides"->{compose.onNodeWithTag("swiss-safety-section-guides").assertIsSelected();verifyGuides()}
                }
                val back=compose.onNodeWithTag("swiss-safety-back").assertIsDisplayed().assertHasClickAction()
                assertTouch(back);back.performTouchInput { click(center) }
                compose.onNodeWithTag("swiss-safety-overview",useUnmergedTree=true).assertIsDisplayed()
                assertReadyGuest()
            }
            println("SWISS_SAFETY_OVERVIEW_CONTROLS_OK scope=$scope routes=3 checklists=true writes=0 launches=0 alarms=0")
            // Existing header Back leaves the actual overlay, not a second fake screen.
            compose.onNodeWithTag("swiss-safety-back").assertIsDisplayed().performTouchInput { click(center) }
            await(hasTestTag("dalveter-hub-tools"),safetyDeadline).assertIsDisplayed()
            await(bottomTab("Инструменты"),safetyDeadline).assertIsSelected()
            assertReadyGuest()
            println("SWISS_SAFETY_OVERVIEW_NATIVE_PASS scope=$scope routes=3")
        } catch (failure: Throwable) {
            primaryFailure = failure
            throw failure
        } finally {
            try {
                val editor = prefs.edit()
                if (oldRaw == null) editor.remove(key) else editor.putString(key, oldRaw)
                assertTrue(editor.commit())
                assertTrue("Appearance fixture restored exactly", prefs.getString(key, null) == oldRaw && prefs.contains(key) == oldAppearancePresent)
                val localEditor = local.edit()
                if (oldDark == null) localEditor.remove("dark_theme") else localEditor.putBoolean("dark_theme", oldDark)
                if (oldWelcome == null) localEditor.remove("welcome_complete") else localEditor.putBoolean("welcome_complete", oldWelcome)
                assertTrue(localEditor.commit())
                assertEquals(oldDark != null, local.contains("dark_theme")); assertEquals(oldWelcome != null, local.contains("welcome_complete"))
                if (oldDark != null) assertEquals(oldDark, local.getBoolean("dark_theme", false))
                if (oldWelcome != null) assertEquals(oldWelcome, local.getBoolean("welcome_complete", false))
                assertRawUnchanged()
                assertEmptyPlanner(context)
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

    /** The caller requires the complete raw Planner namespace to be empty first.
     * Retain the independent read-only empty-Plan result proof; never accept load failure. */
    private fun assertEmptyPlanner(context: Context) {
        val empty = runBlocking {
            withContext(Dispatchers.IO) {
                val plan = SharedPreferencesPlannerStorage(context).load()
                plan is PlannerLoadResult.Success && plan.plans.isEmpty()
            }
        }
        assertTrue("Only empty readable synthetic Planner data may be captured", empty)
    }

    private enum class JournalGuardPhase { BEFORE_ROOT, PREPARED_BEFORE_ROOT, ROOT_READY, AFTER_CLEANUP }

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
                val diagnostic = "STAGE2_JOURNAL_FIXTURE caseBits=$caseBits night=${bit(night)} context=${bit(contextExact)} " +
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
        check(phase != JournalGuardPhase.PREPARED_BEFORE_ROOT || !rootReadWitness)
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
                val diagnostic = "STAGE2_JOURNAL_GUARD caseBits=${fixture.caseBits} night=${bit(fixture.night)} phase=${phase.name} rootWitness=${bit(rootReadWitness)} " +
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
                val diagnostic = "STAGE2_JOURNAL_FIXTURE_RELEASE caseBits=${fixture.caseBits} night=${bit(fixture.night)} " +
                    "installed=${bit(fixture.installed)} staticSame=${bit(staticSame)} restored=${bit(restored)} " +
                    "closed=${bit(closed)} accepted=${bit(accepted)}"
                accepted to diagnostic
            }
        }
        ownedJournal = null
        println(result.second)
        assertTrue(result.second, result.first)
    }

    private fun bottomTab(label: String) = tab and (hasText(label) or hasContentDescription(label)) and hasAnyAncestor(dock)

    private fun await(matcher: SemanticsMatcher, deadline: Long): SemanticsNodeInteraction {
        val remaining = deadline - System.nanoTime()
        check(remaining > 0) { "Outing segment readiness budget exceeded" }
        compose.waitUntil(minOf(20_000L, TimeUnit.NANOSECONDS.toMillis(remaining).coerceAtLeast(1L))) {
            compose.onAllNodes(matcher).fetchSemanticsNodes().size == 1
        }
        return compose.onNode(matcher)
    }

    private fun assertTouch(node:SemanticsNodeInteraction) {
        val n=node.fetchSemanticsNode();val bounds=n.touchBoundsInRoot
        val minimum=with(n.layoutInfo.density){48.dp.toPx()}
        assertTrue("Actual 48dp touch width",bounds.width>=minimum);assertTrue("Actual 48dp touch height",bounds.height>=minimum)
    }
    private fun selectSection(id:String,label:String) {
        require(id in setOf("plans","contacts","checklists","guides"))
        val node=compose.onNodeWithTag("swiss-safety-section-$id").performScrollTo().assertIsDisplayed().assertIsEnabled().assertTextContains(label)
        assertTouch(node);node.performTouchInput { click(center) };node.assertIsSelected()
    }
    private fun verifyContacts() {
        compose.onNodeWithText("Добавить контакт").assertIsEnabled().assertHasClickAction()
        compose.onNodeWithText("Контактов пока нет").assertExists()
        compose.onNodeWithText("Вызов не выполняется автоматически.",substring=true).assertExists()
    }
    private fun verifyGuides() {
        compose.onNodeWithText("Краткие общие ориентиры, не медицинская инструкция.",substring=true).assertExists()
        compose.onNodeWithText("Потерялся в лесу или незнакомой местности").assertExists()
    }
    private fun verifyChecklists() {
        compose.onNodeWithText("Общий чек-лист безопасности для всех поездок.",substring=true).assertExists()
        compose.onNodeWithText("Добавить недостающие резервные пункты").assertIsEnabled().assertHasClickAction()
        compose.onNodeWithText("Восстановить стандартные").assertIsEnabled().assertHasClickAction()
    }
    private fun verifyPlans(deadline:Long) {
        await(hasText(SafetyReminderState.NO_ACTIVE_DEADLINE.label),deadline).assertExists()
        compose.onNodeWithText("Локальные напоминания могут работать без интернета",substring=true).assertExists()
        compose.onNodeWithText("Приложение не отправляет сигналы спасателям или доверенным лицам автоматически.",substring=true).assertExists()
        compose.onNodeWithText("Экстренная связь 112 — открыть телефон").assertHasClickAction() // NEVER click.
        compose.onNodeWithText("Создать план безопасности").assertIsEnabled()
        compose.onNodeWithText(SafetyReminderState.SCHEDULED_INEXACTLY.label).assertDoesNotExist()
        val reminder=compose.onNodeWithText("Настроить напоминания").performScrollTo().assertIsDisplayed().assertIsEnabled()
        assertTouch(reminder);reminder.performTouchInput { click(center) }
        await(hasText("Локальные напоминания") and hasAnyAncestor(isDialog()),deadline).assertExists()
        compose.onNodeWithText("Позже").assertIsDisplayed().performClick()
        compose.onNodeWithText("Локальные напоминания").assertDoesNotExist()
    }
    private fun completeLabel(tag:String,label:String,scope:String) {
        require(scope in setOf("normal","large"))
        val route=tag.removePrefix("swiss-safety-overview-")
        require(route in setOf("contacts","reminders","guides"))
        val node=compose.onNode(hasText(label) and hasAnyAncestor(hasTestTag(tag)) and
            SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),useUnmergedTree=true)
        val result=mutableListOf<TextLayoutResult>();node.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(result))}
        val t=result.single();assertEquals(label,t.layoutInput.text.text)
        // Bounded synthetic label identity and measured native layout only: never emit displayed text.
        fun milli(value:Float):Int=if(value.isFinite()&&value in -100000f..100000f)kotlin.math.round(value*1000f).toInt() else -100000001
        val c=t.layoutInput.constraints;val b=node.fetchSemanticsNode().boundsInRoot
        val lineEnd=if(t.lineCount>0)t.getLineEnd(t.lineCount-1,visibleEnd=true) else -1
        val lineRight=if(t.lineCount>0)(0 until t.lineCount).maxOf(t::getLineRight) else 0f
        val lineBottom=if(t.lineCount>0)t.getLineBottom(t.lineCount-1) else 0f
        println("SWISS_SAFETY_LABEL_DIAG scope=$scope route=$route overflow_h=${t.didOverflowHeight} overflow_w=${t.didOverflowWidth} exceed=${t.multiParagraph.didExceedMaxLines} lines=${t.lineCount} visible_end=$lineEnd expected_end=${label.length}")
        println("SWISS_SAFETY_LABEL_GEOMETRY scope=$scope route=$route width_px=${t.size.width} height_px=${t.size.height} min_w=${c.minWidth} max_w=${c.maxWidth} min_h=${c.minHeight} max_h=${c.maxHeight} paragraph_w_mpx=${milli(t.multiParagraph.width)} paragraph_h_mpx=${milli(t.multiParagraph.height)} node_w_mpx=${milli(b.width)} node_h_mpx=${milli(b.height)} line_right_mpx=${milli(lineRight)} line_bottom_mpx=${milli(lineBottom)} size_msp=${milli(t.layoutInput.style.fontSize.value)} weight=${t.layoutInput.style.fontWeight?.weight?:-1}")
        assertFalse(t.didOverflowHeight||t.didOverflowWidth||t.multiParagraph.didExceedMaxLines)
        assertEquals(label.length,t.getLineEnd(t.lineCount-1,visibleEnd=true))
    }
    private companion object { val V2_CASE_BITS=listOf("11000","11001") }
}
