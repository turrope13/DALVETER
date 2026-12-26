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
import ru.dikora.app.ui.theme.DikoraAssetBitmapCache
import ru.dikora.app.data.journal.JournalDatabase
import ru.dikora.app.data.knowledge.AssetKnowledgeCatalogProvider
import ru.dikora.app.data.knowledge.KnowledgeCatalogLoadResult
import ru.dikora.app.data.knowledge.SharedPreferencesKnowledgeCatalogStorage
import ru.dikora.app.data.planner.PlannerLoadResult
import ru.dikora.app.data.planner.SharedPreferencesPlannerStorage

/** Actual production root and full module views, not synthetic component crops. Read-only
 * navigation and display of genuinely empty guest Planner/Journal data. No map, GPS, online
 * provider, create/edit/save, export, backup or real personal-data operation may run. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DalveterPlannerJournalPremiumRootCaptureTest {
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

    @Test fun plannerJournalPremiumPearlLight() = render(false, "light")
    @Test fun plannerJournalPremiumNatureDark() = render(true, "dark")

    @Test fun taigaV2ActualPlannerJournal() = render(true, "01-taiga-dark", "taiga-v2")
    @Test fun marbleV2ActualPlannerJournal() = render(false, "02-marble-light", "marble-v2")
    @Test fun auroraV2ActualPlannerJournal() = render(true, "03-aurora-dark", "aurora-v2")
    @Test fun graphiteV2ActualPlannerJournal() = render(true, "04-graphite-dark", "graphite-v2")
    @Test fun woodV2ActualPlannerJournal() = render(true, "05-wood-dark", "wood-v2")
    @Test fun lakeV2ActualPlannerJournal() = render(true, "06-lake-dark", "lake-v2")
    @Test fun stoneV2ActualPlannerJournal() = render(true, "07-stone-dark", "stone-v2")

    private fun render(dark: Boolean, suffix: String, styleV2: String? = null) {
        val context = compose.activity.applicationContext
        val store = LocalStore(context)
        val appearance = if (styleV2 != null) AppearanceCodec.decode("5|$styleV2|default|outline|frost|65|rounded|compact|inherit|system|flat") else AppearanceSettings(basePalette = if (dark) AppearanceBasePalette.NATURE else AppearanceBasePalette.PEARL,
            iconStyle = AppearanceIconStyle.ROUNDED, glassMode = AppearanceGlassMode.FROST, glassIntensity = 75,
            cardShape = AppearanceCardShape.ROUNDED, density = AppearanceDensity.COMPACT, motion = AppearanceMotion.OFF)
        val expectedRaw = if (styleV2 != null) "5|$styleV2|default|outline|frost|65|rounded|compact|inherit|system|flat" else "4|${if (dark) "nature" else "pearl"}|default|rounded|frost|75|rounded|compact|inherit|off|flat"
        assertEquals(expectedRaw, AppearanceCodec.encode(appearance))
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
            if (styleV2 != null) {
                assertPrivateDocumentsAbsent(context, allowDefaultCommunity = false)
                assertEmptyMedia(context)
                if (context.getSharedPreferences("dikora_knowledge_catalog", Context.MODE_PRIVATE).contains("catalog_v1"))
                    assertOnlyBundledCatalogueCache(context)
            }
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
        }
        if (styleV2 != null) assertFalse("No existing public catalogue cache",
            context.getSharedPreferences("dikora_knowledge_catalog", Context.MODE_PRIVATE).contains("catalog_v1"))
        assertRawUnchanged()
        assertEmptyPlanner(context)
        // All stronger raw/privacy guards must pass before any fresh synthetic schema is created.
        val journal = prepareFreshJournal(context, "1010", dark)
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
                assertEquals(390, width); assertEquals(844, height)
                assertEquals(1f, density, 0f); assertEquals(1f, font, 0f)
                assertTrue("Actual root uses the isolated Application", rootContextMatches)
            }
            await(hasTestTag("home-header-title") and hasText("DALVETER"), deadline).assertIsDisplayed()
            await(hasTestTag("home-journal-CREATE"), deadline).assertIsDisplayed()
            await(hasText("Нет сохранённых данных"), deadline).assertIsDisplayed()
            await(hasText("Нет локальных черновиков"), deadline).assertIsDisplayed()
            await(hasTestTag("home-cta-outing") and hasClickAction(), deadline).assertIsDisplayed().assertIsEnabled()
            // Genuine loaded empty Home plus its actual live action witnesses the
            // real root. Require the exact held fresh singleton and zero counts again
            // before any module route or screenshot, never an unknown/stale handle.
            rootReadWitness = true
            assertReadyGuest()
            val outing = bottomTab("Выезд")
            val hub = hasTestTag("dalveter-hub-outing")
            await(outing, deadline).assertIsDisplayed().performTouchInput { click(center) }
            await(outing, deadline).assertIsSelected()
            await(hub, deadline).assertIsDisplayed()
            await(hasTestTag("dalveter-outing-segment-planned"), deadline).assertIsSelected()

            // Real read-only Planner entry: openHubPlanner(create=false), ALL plans.
            hubAction(hub, "Мои планы", deadline).performTouchInput { click(center) }
            await(hasText("Путешествия и подготовка к выездам"), deadline).assertIsDisplayed()
            await(hasTestTag("planner-section-trigger") and hasText("Раздел: Все планы · 0"), deadline).assertIsDisplayed()
            await(hasText("Найдено: 0"), deadline).assertIsDisplayed()
            val summary = await(hasTestTag("planner-summary"), deadline).assertIsDisplayed()
            await(hasText("Мои путешествия"), deadline).assertIsDisplayed()
            await(hasText("Планов: 0 · Текущие и ближайшие: 0"), deadline).let { if (styleV2 != null) it.performScrollTo() else it }.assertIsDisplayed()
            await(hasText("Планов пока нет"), deadline).assertExists()
            await(hasText("Создать план") and hasClickAction(), deadline).assertIsEnabled()
            compose.onNode(dock).assertDoesNotExist()
            compose.onNode(hasTestTag("planner-summary-metric-0")).assertDoesNotExist()
            assertReadyGuest()
            // No scroll before this capture; the actual Planner screen and its collapsed
            // summary must be visible in the ordinary initial viewport.
            if (styleV2 == null) capture("redesign-premium-planner-root-first-$suffix") else {
                verifyV2Art("planner-v2-photo", "planner-v2-motif", "images/planner_hero.jpg", 640, deadline)
                await(hasText("Мои путешествия"), deadline).assertIsDisplayed()
                assertReadyGuest()
                capture("v2-planner-$suffix")
            }
            val disclosure = await(hasTestTag("planner-summary-toggle") and hasText("Подробнее"), deadline)
                .let { if (styleV2 != null) it.performScrollTo() else it }.assertIsDisplayed().assertIsEnabled().assertHeightIsAtLeast(48.dp)
            disclosure.performTouchInput { click(center) }
            await(hasTestTag("planner-summary-toggle") and hasText("Свернуть"), deadline).assertExists()
            val m0 = await(hasTestTag("planner-summary-metric-0"), deadline).let { if (styleV2 != null) it.performScrollTo() else it }.assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            val m1 = await(hasTestTag("planner-summary-metric-1"), deadline).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            assertEquals(m0.width, m1.width, 1f); assertEquals(m0.height, m1.height, 1f); assertEquals(m0.top, m1.top, 1f)
            assertTrue(m0.right < m1.left)
            await(hasText("Всего планов"), deadline).assertIsDisplayed()
            await(hasText("Текущие и ближайшие"), deadline).assertIsDisplayed()
            summary.assertIsDisplayed()
            assertReadyGuest()
            // This changes only the existing disclosure flag; no actual plan is saved or edited.
            if (styleV2 == null) capture("redesign-premium-planner-root-summary-expanded-$suffix")
            backToOuting(hub, deadline)

            // Safe Diary route from the local Active hub (create=false, request=0).
            await(hasTestTag("dalveter-outing-segment-active"), deadline).performScrollTo()
                .assertIsDisplayed().performTouchInput { click(center) }
            await(hasTestTag("dalveter-outing-segment-active"), deadline).assertIsSelected()
            hubAction(hub, "Дневник выезда", deadline).performTouchInput { click(center) }
            await(hasText("Выезды, наблюдения и воспоминания"), deadline).assertIsDisplayed()
            val historyTab = tab and hasText("История")
            val analyticsTab = tab and hasText("Аналитика")
            await(historyTab, deadline).assertIsSelected()
            val historyList = await(hasScrollToIndexAction(), deadline)
            historyList.performScrollToNode(hasText("Записей выездов пока нет"))
            await(hasText("Записей выездов пока нет"), deadline).performScrollTo().assertIsDisplayed()
            // Return to index zero to recover the genuine first history viewport.
            historyList.performScrollToIndex(0)
            await(hasText("Выезды, наблюдения и воспоминания"), deadline).assertIsDisplayed()
            await(hasText("Начать выезд") and hasClickAction(), deadline).assertIsDisplayed().assertIsEnabled()
            val loadedFavorites = hasText("Избранное") and hasClickAction() and isEnabled() and hasAnyAncestor(hasScrollToIndexAction())
            await(loadedFavorites, deadline).assertIsEnabled().assertIsNotSelected()
            await(outing, deadline).assertIsDisplayed().assertIsSelected()
            assertReadyGuest()
            if (styleV2 == null) capture("redesign-premium-journal-root-history-first-$suffix")

            // Analytics opens a real read-only Room snapshot, not an invented chart or
            // component crop. Wait for loaded zero count, not the initial empty placeholder.
            await(analyticsTab, deadline).assertIsDisplayed().assertIsEnabled().performTouchInput { click(center) }
            await(analyticsTab, deadline).assertIsSelected()
            await(hasText("Статистика выездов"), deadline).let { if (styleV2 != null) it.performScrollTo() else it }.assertIsDisplayed()
            await(hasText("Локальная статистика по сохранённым записям"), deadline).assertIsDisplayed()
            await(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading) and hasText("Выезды"), deadline).assertIsDisplayed()
            await(hasText("Всего записей: 0"), deadline).let { if (styleV2 != null) it.performScrollTo() else it }.assertIsDisplayed()
            await(hasText("Завершено: 0"), deadline).let { if (styleV2 != null) it.performScrollTo() else it }.assertIsDisplayed()
            compose.onNodeWithText("Загружаем аналитику выездов…").assertDoesNotExist()
            await(outing, deadline).assertIsSelected()
            assertReadyGuest()
            if (styleV2 == null) capture("redesign-premium-journal-root-analytics-first-$suffix") else {
                verifyV2Art("journal-v2-photo", "journal-v2-motif", "images/planner_hero.jpg", 640, deadline)
                await(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading) and hasText("Выезды"), deadline).assertIsDisplayed()
                assertReadyGuest()
                capture("v2-journal-$suffix")
            }
            await(historyTab, deadline).assertIsEnabled().performTouchInput { click(center) }
            await(historyTab, deadline).assertIsSelected()
            await(hasText("Выезды, наблюдения и воспоминания"), deadline).assertIsDisplayed()
            backToOuting(hub, deadline)
            assertReadyGuest()
            if (styleV2 != null) println("V2_MODULE_ROUTE_VERIFIED route=planner-journal suffix=$suffix")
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
        check(caseBits == "1010")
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

    private fun hubAction(hub: SemanticsMatcher, label: String, deadline: Long): SemanticsNodeInteraction =
        await(button and hasText(label) and hasClickAction() and hasAnyAncestor(hub), deadline)
            .performScrollTo().assertIsDisplayed().assertIsEnabled().assertHeightIsAtLeast(48.dp)

    private fun backToOuting(hub: SemanticsMatcher, deadline: Long) {
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        await(bottomTab("Выезд"), deadline).assertIsDisplayed().assertIsSelected()
        await(hub, deadline).assertIsDisplayed()
    }

    private fun await(matcher: SemanticsMatcher, deadline: Long): SemanticsNodeInteraction {
        val remaining = deadline - System.nanoTime()
        check(remaining > 0) { "Planner/Journal actual root readiness budget exceeded" }
        compose.waitUntil(minOf(20_000L, TimeUnit.NANOSECONDS.toMillis(remaining).coerceAtLeast(1L))) {
            compose.onAllNodes(matcher).fetchSemanticsNodes().size == 1
        }
        return compose.onNode(matcher)
    }

    private fun assertPrivateDocumentsAbsent(context: Context, allowDefaultCommunity: Boolean) {
        PRIVATE_DOCUMENTS.forEach { (namespace, key) ->
            if (!(allowDefaultCommunity && namespace == "dikora_community")) {
                assertFalse("Synthetic private document unexpectedly present",
                    context.getSharedPreferences(namespace, Context.MODE_PRIVATE).contains(key))
            }
        }
        // Dynamic place-visit keys are not enumerated or materialized; fail closed on a pre-existing store file.
        assertFalse("No local place-visit document", File(context.applicationInfo.dataDir, "shared_prefs/dikora_place_visits.xml").exists())
    }

    private fun assertEmptyMedia(context: Context) {
        listOf("gear_photos", "community_media", "journal_photos", "places/photos", "weather/photos").forEach { directory ->
            val media = File(context.filesDir, directory)
            assertTrue("No local photo files", !media.exists() || (media.isDirectory && media.list()?.isEmpty() == true))
        }
    }

    private fun assertOnlyBundledCatalogueCache(context: Context) {
        val bundled = AssetKnowledgeCatalogProvider(context).load().getOrThrow()
        val cachePrefs = context.getSharedPreferences("dikora_knowledge_catalog", Context.MODE_PRIVATE)
        assertEquals(setOf("catalog_v1"), cachePrefs.all.keys)
        val cached = SharedPreferencesKnowledgeCatalogStorage(context).load()
        assertTrue("Only app-bundled catalogue cache allowed", cached is KnowledgeCatalogLoadResult.Success)
        assertTrue("No non-bundled catalogue content", bundled == (cached as KnowledgeCatalogLoadResult.Success).catalog)
    }

    private fun verifyV2Art(photoTag: String, motifTag: String, asset: String, edge: Int, deadline: Long) {
        val photo = await(hasTestTag(photoTag), deadline).performScrollTo().assertIsDisplayed().assertHasNoClickAction()
        // Several journal sections can have a motif; only the one next to this actual image is relevant.
        val motif = if (motifTag == "journal-v2-motif")
            compose.onAllNodesWithTag(motifTag, useUnmergedTree = true).onFirst()
        else await(hasTestTag(motifTag), deadline)
        motif.assertIsDisplayed().assertHasNoClickAction()
        val p = photo.getUnclippedBoundsInRoot(); val m = motif.getUnclippedBoundsInRoot()
        val pv=photo.getBoundsInRoot();val mv=motif.getBoundsInRoot()
        assertEquals((p.right-p.left).value,(pv.right-pv.left).value,1f);assertEquals((p.bottom-p.top).value,(pv.bottom-pv.top).value,1f)
        assertEquals((m.right-m.left).value,(mv.right-mv.left).value,1f);assertEquals((m.bottom-m.top).value,(mv.bottom-mv.top).value,1f)
        assertTrue(p.right <= m.left || p.bottom <= m.top)
        val cacheKey = DikoraAssetBitmapCache.key(asset, edge)
        val remaining = TimeUnit.NANOSECONDS.toMillis(deadline - System.nanoTime()).coerceAtLeast(1L)
        compose.waitUntil(remaining) { DikoraAssetBitmapCache.get(cacheKey) != null }
        // Native root bitmap must contain a varied real image region, not a placeholder.
        val bounds = photo.fetchSemanticsNode().boundsInWindow
        compose.runOnIdle {
            val view=compose.activity.window.decorView
            val offset=IntArray(2);view.getLocationInWindow(offset)
            val bitmap=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(bitmap))
                val colors=mutableSetOf<Int>()
                for (u in listOf(.2f,.35f,.5f,.65f,.8f)) for (v in listOf(.2f,.35f,.5f,.65f,.8f)) {
                    val x=(bounds.left+bounds.width*u-offset[0]).toInt()
                    val y=(bounds.top+bounds.height*v-offset[1]).toInt()
                    check(x in 0 until bitmap.width && y in 0 until bitmap.height)
                    colors.add(bitmap.getPixel(x,y))
                }
                check(colors.size>=8) { "Actual root decorative image did not render varied pixels" }
            } finally { bitmap.recycle() }
        }
        println("V2_MODULE_ART_READY tag=$photoTag")
    }

    private fun capture(name: String) {
        check(name in CAPTURE_NAMES)
        val output = System.getProperty("dalveter.previewDir") ?: return
        val directory = File(output)
        check(directory.isDirectory)
        compose.waitForIdle()
        compose.runOnIdle {
            val view = compose.activity.window.decorView
            check(view.isAttachedToWindow && view.width == 390 && view.height == 844 && view.resources.displayMetrics.densityDpi == 160)
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(bitmap))
                val colors = mutableSetOf<Int>()
                for (y in 0 until bitmap.height step 12) for (x in 0 until bitmap.width step 12) colors += bitmap.getPixel(x, y)
                check(colors.size >= 24) { "Blank or incomplete synthetic UI capture" }
                val target = File(directory, "$name.png").toPath()
                Files.newOutputStream(target, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE).use {
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                }
            } finally { bitmap.recycle() }
        }
        if (name.startsWith("v2-")) println("V2_MODULE_CAPTURE_VERIFIED name=$name")
    }

    private companion object {
        val PRIVATE_DOCUMENTS = listOf(
            "dikora_planner" to "plans_v1",
            "dikora_gear" to "snapshot_v1",
            "dikora_gear" to "favorite_item_ids_v1",
            "dikora_gear_maintenance" to "events_v1",
            "dikora_weather" to "weather_v1",
            "dalveter_met_city_pilot" to "weather_v1",
            "dikora_safety" to "safety_v1",
            "dikora_community" to "community_v1",
            "dikora_ai" to "ai_snapshot_v1",
            "dikora_planner_gear_prep" to "item_states_v1",
            "dikora_planner_favorites" to "favorite_plan_ids_v1",
            "dikora_planner_trip_links" to "trip_links_v1",
            "dikora_journal_gear" to "outing_gear_v1",
            "dikora_journal_preferences" to "favorite_outing_ids_v1",
            "dikora_knowledge_personal" to "personal_v1",
            "dikora_knowledge_collections" to "collections_v1",
            "dikora_knowledge_search" to "queries_v1",
            "dikora_knowledge_preferences" to "reader_text_scale_percent",
        )
        val CAPTURE_NAMES = setOf(
            "redesign-premium-planner-root-first-light", "redesign-premium-planner-root-first-dark",
            "redesign-premium-planner-root-summary-expanded-light", "redesign-premium-planner-root-summary-expanded-dark",
            "redesign-premium-journal-root-history-first-light", "redesign-premium-journal-root-history-first-dark",
            "redesign-premium-journal-root-analytics-first-light", "redesign-premium-journal-root-analytics-first-dark",
        ) + setOf("v2-planner-01-taiga-dark","v2-journal-01-taiga-dark","v2-planner-02-marble-light","v2-journal-02-marble-light","v2-planner-03-aurora-dark","v2-journal-03-aurora-dark","v2-planner-04-graphite-dark","v2-journal-04-graphite-dark","v2-planner-05-wood-dark","v2-journal-05-wood-dark","v2-planner-06-lake-dark","v2-journal-06-lake-dark","v2-planner-07-stone-dark","v2-journal-07-stone-dark")
    }
}
