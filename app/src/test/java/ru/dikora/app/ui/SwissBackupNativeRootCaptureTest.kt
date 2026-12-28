package ru.dikora.app.ui

import android.app.Application
import android.Manifest
import android.content.pm.PackageManager
import org.robolectric.Shadows.shadowOf
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.geometry.Rect
import kotlin.math.roundToInt
import kotlin.math.abs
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
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.sqlite.db.SupportSQLiteDatabase
import java.io.File
import java.lang.reflect.Field
import java.lang.reflect.Modifier
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.StandardOpenOption
import java.security.MessageDigest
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
import ru.dikora.app.ui.theme.DikoraAssetBitmapCache
import ru.dikora.app.data.journal.JournalDatabase
import ru.dikora.app.data.knowledge.AssetKnowledgeCatalogProvider
import ru.dikora.app.data.knowledge.KnowledgeCatalog
import ru.dikora.app.data.knowledge.KnowledgeCatalogLoadResult
import ru.dikora.app.data.knowledge.SharedPreferencesKnowledgeCatalogStorage
import ru.dikora.app.data.planner.PlannerLoadResult
import ru.dikora.app.data.planner.SharedPreferencesPlannerStorage

/** Capture-only actual empty guest More → Backup → Back. All archive controls observed,
 * never clicked; no files selected, no archive preparation/verification/restoration.
 * Synthetic native test frames only; no physical-device or full integration acceptance. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SwissBackupNativeRootCaptureTest {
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

    private val dock = hasTestTag("dv_nav_swiss_surface")
    private val tab = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
    private val button = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)

    @Test fun actualBackupNormal() = render("normal",390,844,1f)
    @Test @Config(qualifiers="ru-rRU-sw320dp-w320dp-h844dp-mdpi",fontScale=2f)
    fun actualBackupLarge() = render("large",320,844,2f)

    private fun render(case:String,widthExpected:Int,heightExpected:Int,fontExpected:Float) {
        val label="Ещё"; val caseBits="11001"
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
        val sandbox=RuntimeEnvironment.getTempDirectory().basePath.toFile().canonicalFile
        assertTrue(context.javaClass==Application::class.java && context===RuntimeEnvironment.getApplication())
        assertTrue(contained(sandbox,context.dataDir.canonicalFile))
        val externalActivityBefore=shadowOf(RuntimeEnvironment.getApplication()).peekNextStartedActivity()
        val activityLaunchBefore=shadowOf(compose.activity).peekNextStartedActivity()
        val permissions=arrayOf(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.INTERNET,Manifest.permission.POST_NOTIFICATIONS)
        shadowOf(RuntimeEnvironment.getApplication()).denyPermissions(*permissions)
        // The acceptance-pilot test variant can enable the feature flag; no region means
        // MetCityPilotForecast returns before center/cache/transport. Denied INTERNET and
        // explicit no-click checks below are kept for either actual build variant.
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
            "dikora_planner_trip_links", "dikora_journal_preferences", "dikora_journal_gear", "dikora_gear", "dikora_place_visits",
            "dikora_weather", "dalveter_met_city_pilot", "dikora_safety", "dikora_knowledge_personal", "dikora_knowledge_search", "dikora_knowledge_collections", "dikora_ai", "dikora_community", "dikora_knowledge_catalog")
        var privacyCheckOrdinal=0
        var publicCatalogRaw:String?=null
        var publicCatalogSnapshot:KnowledgeCatalog?=null
        val readOnlyCatalogStorage by lazy { SharedPreferencesKnowledgeCatalogStorage(context) }
        val bundledCatalogProvider by lazy { AssetKnowledgeCatalogProvider(context) }
        fun assertRawUnchanged() {
            privacyCheckOrdinal++
            for(permission in permissions) assertEquals(PackageManager.PERMISSION_DENIED,context.checkSelfPermission(permission))
            assertFalse("No synthetic pilot retry files",Files.exists(context.filesDir.resolve("met-city-pilot").toPath(),LinkOption.NOFOLLOW_LINKS))
            assertTrue("Only synthetic guest with no region", store.homeRegionId == null &&
                !local.contains("home_region_id_v1") && local.getString("home_region_id_v1", null) == null)
            assertFalse("No map consent", mapNetwork.getBoolean("enabled", false))
            assertEquals(mapConsentPresent, mapNetwork.contains("enabled"))
            assertTrue("Legacy journal unchanged", local.getString("journal_entries", null) == legacy &&
                local.contains("journal_entries") == legacyPresent)
            assertTrue("Saved places unchanged", local.getString("saved_places", null) == places &&
                local.contains("saved_places") == placesPresent)
            for ((ordinal,name) in emptyNamespaces.withIndex()) {
                val entries=context.getSharedPreferences(name, Context.MODE_PRIVATE).all
                println("BACKUP_NATIVE_NAMESPACE_DIAG case=$case check=$privacyCheckOrdinal ordinal=$ordinal keys=${entries.size.coerceAtMost(10000)} capped=${if(entries.size>10000)1 else 0}")
                if(ordinal!=16 || privacyCheckOrdinal<=2) {
                    assertTrue("Only empty synthetic domain namespaces",entries.isEmpty())
                } else if(entries.isEmpty()) {
                    assertTrue("Previously observed public bundled catalogue cannot disappear",publicCatalogRaw==null)
                } else {
                    // Only the already-observed synthetic public cache initialization is permitted.
                    // No repository.load/replace/clear: these two readers cannot change persisted data.
                    assertTrue("Only the known public catalogue key",entries.keys==setOf("catalog_v1"))
                    val raw=entries["catalog_v1"] as? String
                    assertTrue("Public catalogue must be a nonempty document",!raw.isNullOrEmpty())
                    val stored=readOnlyCatalogStorage.load() as? KnowledgeCatalogLoadResult.Success
                    val snapshot=stored?.catalog
                    val bundled=bundledCatalogProvider.load().getOrNull()
                    assertTrue("Exact immutable bundled public catalogue",snapshot!=null&&bundled!=null&&snapshot==bundled)
                    if(publicCatalogRaw==null) {
                        publicCatalogRaw=requireNotNull(raw)
                        publicCatalogSnapshot=requireNotNull(snapshot)
                    } else {
                        assertTrue("Public catalogue raw and parsed snapshot unchanged",raw==publicCatalogRaw&&snapshot==publicCatalogSnapshot)
                    }
                    assertTrue("Public cache was stable during read-only verification",
                        context.getSharedPreferences(name,Context.MODE_PRIVATE).getString("catalog_v1",null)==publicCatalogRaw)
                    println("BACKUP_NATIVE_PUBLIC_CATALOG_OK case=$case check=$privacyCheckOrdinal exact=1 frozen=1")
                }
            }
            assertSame(externalActivityBefore,shadowOf(RuntimeEnvironment.getApplication()).peekNextStartedActivity())
            assertSame(activityLaunchBefore,shadowOf(compose.activity).peekNextStartedActivity())
            val archiveLike=listOf(context.filesDir,context.cacheDir).flatMap { it.listFiles().orEmpty().toList() }
            assertTrue("No synthetic archive or staging path",archiveLike.none { f->
                f.extension.lowercase() in setOf("zip","dikora","dikora-backup") || f.name.startsWith("rollback-")
            })
            assertTrue("No model or media directory",listOf("ai_models","journal_photos","places/photos","gear_photos","weather/photos","community_media")
                .none { File(context.filesDir,it).exists() })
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
                assertEquals(widthExpected, width); assertEquals(heightExpected, height)
                assertEquals(1f, density, 0f); assertEquals(fontExpected, font, 0f)
                assertTrue("Actual root uses the isolated Application", rootContextMatches)
            }
            await(hasTestTag("home-swiss-masthead"), deadline).assertIsDisplayed()
            val home = await(hasTestTag("home-journal-CREATE"), deadline).assertIsDisplayed()
            // Swiss has large editorial photos: its LazyColumn may virtualize lower blocks.
            // Scroll only that synthetic Home list, never a data/module/map action.
            home.performScrollToNode(hasText("Нет сохранённых данных"))
            await(hasText("Нет сохранённых данных"), deadline).assertIsDisplayed()
            home.performScrollToNode(hasTestTag("home-cta-outing"))
            await(hasTestTag("home-cta-outing") and hasClickAction(), deadline)
                .performScrollTo().assertIsDisplayed().assertIsEnabled()
            home.performScrollToNode(hasText("Нет локальных черновиков"))
            await(hasText("Нет локальных черновиков"), deadline).assertIsDisplayed()
            rootReadWitness = true
            assertReadyGuest()
            val output = File(requireNotNull(System.getProperty("dalveter.previewDir")))
            assertTrue(output.isDirectory && !Files.isSymbolicLink(output.toPath()))
            val file=File(output,"backup-root-$case.png")
            assertFalse(file.exists())
            val hubTag="dalveter-hub-more"
            fun routeDeadline()=System.nanoTime()+TimeUnit.SECONDS.toNanos(60)
            await(bottomTab(label),routeDeadline()).assertIsDisplayed().assertHasClickAction().performTouchInput{click(center)}
            await(bottomTab(label),routeDeadline()).assertIsSelected()
            await(hasTestTag(hubTag),routeDeadline()).assertIsDisplayed()
            // Real searchable More action, not an injected destination.
            val search=await(hasTestTag("$hubTag-search") and hasSetTextAction(),routeDeadline()).performScrollTo().assertIsDisplayed()
            search.performTextInput("Резервное копирование")
            val entry=await(button and hasText("Резервное копирование") and hasClickAction() and hasAnyAncestor(hasTestTag(hubTag)),routeDeadline())
                .performScrollTo().assertIsDisplayed().assertIsEnabled()
            assertTouch(entry)
            entry.performTouchInput{click(center)}
            val back=await(hasContentDescription("Назад") and hasClickAction(),routeDeadline()).assertIsEnabled()
            compose.onNodeWithTag(hubTag).assertDoesNotExist()
            compose.onNode(dock).assertDoesNotExist() // Actual root intentionally suppresses dock for this overlay.
            assertReadyGuest()
            val title="Резервное копирование"
            val subtitle="Создание и проверка архива данных"
            val partial="Архив частичный. Содержимое можно проверить перед сохранением. Встроенный каталог и внешний прогноз погоды в архив не входят."
            val gps="Личные GPS‑треки в этот архив не входят. Экспортируйте точки нужных треков в GPX и проверьте файлы."
            val privacy="Храните архив в защищённом месте. В нём могут быть координаты, контакты, заметки и фотографии. Место сохранения выбираете вы."
            val restore="Восстановить из архива (временно отключено)"
            val warning="Восстановление временно недоступно. Даже успешно проверенный архив не означает, что восстановление данных уже поддерживается."
            val status="Резервная копия создаётся локально и сохраняется только в выбранное вами место."
            val witnesses=listOf(title to swiss.canvas, subtitle to swiss.canvas,
                "Перенос данных и резервная копия" to colors.surface, partial to colors.surface, gps to colors.surface,
                privacy to colors.surface, "Создать копию" to colors.primary, "Проверить архив" to colors.surface,
                restore to colors.surfaceVariant, warning to colors.surface, status to colors.surface)
            var minimumContrast=Int.MAX_VALUE
            for((value,bg) in witnesses) {
                val proof=readable(value,bg)
                minimumContrast=minOf(minimumContrast,proof.first)
            }
            for(value in listOf("Создать копию","Проверить архив")) {
                val action=compose.onNodeWithText(value).performScrollTo().assertIsDisplayed().assertIsEnabled().assertHasClickAction()
                assertTouch(action) // observe only, deliberately no click.
            }
            compose.onNodeWithText(restore).performScrollTo().assertIsDisplayed().assertIsNotEnabled().assertHasNoClickAction()
            for(value in listOf("Вернуться к составу копии","Операции в этой сессии","Проверьте состав перед сохранением."))
                compose.onNodeWithText(value).assertDoesNotExist()
            val captureValue=if(case=="normal") title else warning
            val captureBackground=if(case=="normal") swiss.canvas else colors.surface
            // At 200%, scroll to actual restore warning; do not claim the entire page is visible.
            val (captureContrast,proofBounds)=readable(captureValue,captureBackground)
            if(case=="normal") {
                assertCompleteVisible(subtitle)
            } else {
                assertCompleteVisible(restore)
                compose.onNodeWithText(restore).assertIsNotEnabled().assertHasNoClickAction()
            }
            compose.onNode(dock).assertDoesNotExist()
            assertReadyGuest()
            compose.runOnIdle {
                val view=compose.activity.window.decorView
                check(view.isAttachedToWindow&&view.isLaidOut&&view.width==widthExpected&&view.height==heightExpected&&
                    view.resources.displayMetrics.densityDpi==160)
                val frame=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
                try {
                    view.draw(Canvas(frame))
                    val sample=mutableSetOf<Int>()
                    for(y in 0 until frame.height step 7) for(x in 0 until frame.width step 7) {
                        val pixel=frame.getPixel(x,y);assertEquals(255,android.graphics.Color.alpha(pixel));sample.add(pixel)
                    }
                    val region=proofBounds
                    assertTrue(region.left>=0&&region.top>=0&&region.right<=frame.width&&region.bottom<=frame.height)
                    var ink=0
                    val bg=captureBackground.toArgb()
                    var background=0
                    for(y in region.top.roundToInt() until region.bottom.roundToInt())
                        for(x in region.left.roundToInt() until region.right.roundToInt()) {
                            val pixel=frame.getPixel(x,y)
                            if(pixel==bg)background++
                            val p=Color(pixel)
                            val a=p.luminance(); val b=captureBackground.luminance()
                            if((maxOf(a,b)+.05f)/(minOf(a,b)+.05f)>=4.5f)ink++
                        }
                    assertTrue(sample.size>=8&&background>=20&&ink>=20)
                    Files.newOutputStream(file.toPath(),StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE).use{
                        check(frame.compress(Bitmap.CompressFormat.PNG,100,it))
                    }
                    println("BACKUP_NATIVE_CAPTURE_OK case=$case width=$widthExpected height=$heightExpected font=${(fontExpected*100).roundToInt()} colors=${sample.size} ink=$ink bg=$background contrastMilli=$captureContrast dock=0 synthetic=1 physical=0")
                } finally { frame.recycle() }
            }
            back.performScrollTo().assertIsDisplayed().assertHasClickAction().assertIsEnabled()
            assertTouch(back)
            back.performTouchInput{click(center)}
            await(hasTestTag(hubTag),routeDeadline()).assertIsDisplayed()
            await(bottomTab(label),routeDeadline()).assertIsSelected().assertIsDisplayed()
            compose.onNode(dock).assertIsDisplayed()
            compose.onNodeWithText("Создать копию").assertDoesNotExist()
            assertReadyGuest()
            println("BACKUP_NATIVE_ROOT_OK case=$case route=1 back=1 dockRestored=1 labels=${witnesses.size} minContrastMilli=$minimumContrast controls48=3 restoreDisabled=1 picker=0 archiveActions=0 privateWrites=0 publicCatalogExact=${if(publicCatalogRaw!=null)1 else 0} synthetic=1 physical=0")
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

    private fun assertUnclipped(node: SemanticsNodeInteraction, label: String) {
        val visible = node.getBoundsInRoot()
        val full = node.getUnclippedBoundsInRoot()
        assertEquals("$label clipped width", (full.right - full.left).value, (visible.right - visible.left).value, 1f)
        assertEquals("$label clipped height", (full.bottom - full.top).value, (visible.bottom - visible.top).value, 1f)
    }

    private val layout=SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)

    private fun assertTouch(node:SemanticsNodeInteraction) {
        val n=node.fetchSemanticsNode()
        val minimum=with(n.layoutInfo.density){48.dp.toPx()}
        assertTrue("Actual 48dp touch width/height",n.touchBoundsInRoot.width>=minimum&&n.touchBoundsInRoot.height>=minimum)
    }

    private fun assertCompleteVisible(value:String):Pair<TextLayoutResult,Rect> {
        val node=compose.onNode(hasText(value) and layout,useUnmergedTree=true).assertIsDisplayed()
        assertUnclipped(node,"Backup text")
        val results=mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(results))}
        val l=results.single()
        val bounds=node.fetchSemanticsNode().boundsInWindow
        assertEquals(value,l.layoutInput.text.text)
        assertEquals(value.length,l.getLineEnd(l.lineCount-1,visibleEnd=true))
        assertFalse(l.didOverflowHeight||l.multiParagraph.didExceedMaxLines||(0 until l.lineCount).any(l::isLineEllipsized))
        for(line in 0 until l.lineCount) assertTrue(l.getLineLeft(line)>=-1f&&l.getLineRight(line)<=bounds.width+1f&&l.getLineTop(line)>=-1f&&l.getLineBottom(line)<=bounds.height+1f)
        value.forEachIndexed{index,c->if(!c.isWhitespace()){
            val g=l.getBoundingBox(index)
            assertTrue(g.left>=-1f&&g.right<=bounds.width+1f&&g.top>=-1f&&g.bottom<=bounds.height+1f)
        }}
        return l to bounds
    }

    private fun readable(value:String,bg:Color):Pair<Int,Rect> {
        compose.onNode(hasText(value) and layout,useUnmergedTree=true).performScrollTo()
        val (l,bounds)=assertCompleteVisible(value)
        val ink=l.layoutInput.style.color
        assertTrue(ink!=Color.Unspecified&&ink.alpha==1f&&bg.alpha==1f)
        val a=ink.luminance();val b=bg.luminance()
        val contrast=(maxOf(a,b)+.05f)/(minOf(a,b)+.05f)
        assertTrue("Actual resolved text contrast",contrast>=4.5f)
        return (contrast*1000f).roundToInt() to bounds
    }

    private companion object {
        val V2_CASE_BITS=listOf("11001")
    }
}
