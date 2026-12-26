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
import ru.dikora.app.data.planner.PlannerLoadResult
import ru.dikora.app.data.planner.SharedPreferencesPlannerStorage

/** Actual DikoraApp guest root, direct Trip/More navigation and fallback.
 * Only existing module navigation, no save/map/model/network requests. Synthetic guest
 * with verified fresh empty journal and planner, no network consent, no physical-device claim. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SwissHubDirectRootNavigationUiTest {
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

    @Test fun actualFreshNormalStartFormOpenAndCancel() = render("Выезд","fresh-start","11011")
    @Test fun actualOutingDirectRoutesOpenAndBack() = render("Выезд","outing","11000")
    @Test fun actualMoreDirectRoutesOpenAndBack() = render("Ещё","more","11001")
    @Test @Config(qualifiers="ru-rRU-sw320dp-w320dp-h760dp-mdpi",fontScale=2f)
    fun actualLargeFontGroupedRoutesRemainReachable() = render("Выезд","large","11010",320,760,2f)

    private fun render(label:String,slug:String,caseBits:String,expectedWidth:Int=390,expectedHeight:Int=844,expectedFont:Float=1f) {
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
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(220)
            await(bottomTab("Главная"), deadline).assertIsDisplayed().assertIsSelected()
            compose.runOnIdle {
                assertEquals(expectedWidth, width); assertEquals(expectedHeight, height)
                assertEquals(1f, density, 0f); assertEquals(expectedFont, font, 0f)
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
            fun enter(tabName:String,hub:String) {
                await(bottomTab(tabName),deadline).assertIsDisplayed().assertHasClickAction().performTouchInput{click(center)}
                await(bottomTab(tabName),deadline).assertIsSelected()
                await(hasTestTag("dalveter-hub-$hub"),deadline).assertIsDisplayed()
            }
            fun pressBack(hub:String) {
                compose.runOnIdle{compose.activity.onBackPressedDispatcher.onBackPressed()}
                await(hasTestTag("dalveter-hub-$hub"),deadline).assertIsDisplayed()
            }
            fun chooseSegment(id:String) {
                compose.onNodeWithTag("dalveter-outing-segment-$id").performScrollTo().assertIsDisplayed().assertHasClickAction()
                    .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).performTouchInput{click(center)}.assertIsSelected()
            }
            fun routeMatcher(hub:String,text:String)=button and hasText(text) and hasClickAction() and hasAnyAncestor(hasTestTag("dalveter-hub-$hub"))
            fun count(hub:String,text:String)=compose.onAllNodes(routeMatcher(hub,text)).fetchSemanticsNodes().size
            fun tap(hub:String,text:String) {
                val node=await(routeMatcher(hub,text),deadline).performScrollTo().assertIsDisplayed().assertIsEnabled()
                    .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
                node.performTouchInput{click(center)}
            }
            fun witness(hub:String,m:SemanticsMatcher){
                await(m,deadline).assertIsDisplayed()
                compose.onNodeWithTag("dalveter-hub-$hub").assertDoesNotExist()
                assertReadyGuest()
                pressBack(hub)
            }
            // Independent normal-font diagnostic: no previous Planner/Gear/Diary cycle.
            // Single genuine hub tap opens the existing start form. Never submit/save.
            fun freshStart(){
                var phase="enter"
                val last=IntArray(8){-1}
                fun reportCounts(){
                    println("DIRECT_FRESH_START_MEASURED dialog=${last[0]} title=${last[1]} labelUnmerged=${last[2]} labelMerged=${last[3]} editable=${last[4]} cancel=${last[5]} hub=${last[6]} diary=${last[7]}")
                }
                try {
                    enter("Выезд","outing")
                    phase="active_segment"
                    chooseSegment("active")
                    phase="start_tap"
                    tap("outing","Начать выезд")
                    println("DIRECT_FRESH_START_TAPPED actual=1")
                    phase="dialog_presence"
                    val withinDialog=hasAnyAncestor(isDialog())
                    val titleMatcher=hasText("Начать выезд") and withinDialog
                    val labelMatcher=hasText("Название выезда *") and withinDialog
                    val editableMatcher=SemanticsMatcher.keyIsDefined(SemanticsProperties.EditableText) and withinDialog
                    val cancelMatcher=hasText("Отмена") and hasClickAction() and withinDialog
                    val remaining=deadline-System.nanoTime();check(remaining>0)
                    compose.waitUntil(minOf(20_000L,TimeUnit.NANOSECONDS.toMillis(remaining).coerceAtLeast(1L))){
                        // Assign after each successful measurement; a thrown Compose exception
                        // leaves prior safe counts intact. Never query Compose again in catch.
                        phase="dialog_root";last[0]=compose.onAllNodes(isDialog(),useUnmergedTree=true).fetchSemanticsNodes().size
                        phase="dialog_title";last[1]=compose.onAllNodes(titleMatcher,useUnmergedTree=true).fetchSemanticsNodes().size
                        phase="dialog_label";last[2]=compose.onAllNodes(labelMatcher,useUnmergedTree=true).fetchSemanticsNodes().size
                        phase="dialog_merged_label";last[3]=compose.onAllNodes(labelMatcher).fetchSemanticsNodes().size
                        phase="dialog_editable";last[4]=compose.onAllNodes(editableMatcher,useUnmergedTree=true).fetchSemanticsNodes().size
                        phase="dialog_cancel";last[5]=compose.onAllNodes(cancelMatcher).fetchSemanticsNodes().size
                        phase="dialog_hub";last[6]=compose.onAllNodesWithTag("dalveter-hub-outing").fetchSemanticsNodes().size
                        phase="dialog_diary";last[7]=compose.onAllNodesWithText("Выезды, наблюдения и воспоминания").fetchSemanticsNodes().size
                        phase="dialog_ready"
                        last[0]==1 && last[1]>=1 && last[2]>=1 && last[4]>=1 && last[5]==1 && last[6]==0
                    }
                    reportCounts()
                    phase="cancel_tap"
                    val cancel=compose.onNode(cancelMatcher).assertIsDisplayed().assertIsEnabled().assertHeightIsAtLeast(48.dp)
                    cancel.performTouchInput{click(center)}
                    phase="cancel_verify"
                    compose.onAllNodes(isDialog(),useUnmergedTree=true).assertCountEquals(0)
                    compose.onAllNodes(labelMatcher,useUnmergedTree=true).assertCountEquals(0)
                    assertReadyGuest()
                    println("DIRECT_FRESH_START_CANCELLED actual=1 writes=0")
                    phase="return_hub"
                    pressBack("outing")
                    assertReadyGuest()
                    println("DIRECT_FRESH_START_PASS actual=1 writes=0")
                }catch(failure:Throwable){
                    // Fixed phase only; preserve original Throwable and do not touch Compose.
                    reportCounts()
                    println("DIRECT_FRESH_START_FAILURE_PHASE $phase")
                    throw failure
                }
            }
            fun outing(){
                enter("Выезд","outing");chooseSegment("planned")
                val direct=count("outing","Снаряжение")==1&&count("outing","Дневник")==1&&count("outing","Начать выезд")==1
                tap("outing","Мои планы");witness("outing",hasTestTag("planner-section-trigger"))
                chooseSegment(if(direct)"planned" else "active")
                tap("outing","Снаряжение");witness("outing",hasText("Снаряжение"))
                chooseSegment(if(direct)"planned" else "active")
                tap("outing",if(direct)"Дневник" else "Дневник выезда");witness("outing",hasText("Выезды, наблюдения и воспоминания"))
                chooseSegment(if(direct)"planned" else "active")
                tap("outing","Начать выезд")
                // AlertDialog is a separate actual semantics root. At compact native size the
                // TextField label can appear more than once in merged semantics during layout.
                // Demand the actual dialog/title, real editable input and scoped cancel instead of
                // a global single label node; no retry click or fallback creation action.
                val withinDialog=hasAnyAncestor(isDialog())
                val titleMatcher=hasText("Начать выезд") and withinDialog
                val labelMatcher=hasText("Название выезда *") and withinDialog
                val editableMatcher=SemanticsMatcher.keyIsDefined(SemanticsProperties.EditableText) and withinDialog
                val cancelMatcher=hasText("Отмена") and hasClickAction() and withinDialog
                fun counts():IntArray=intArrayOf(
                    compose.onAllNodes(isDialog(),useUnmergedTree=true).fetchSemanticsNodes().size,
                    compose.onAllNodes(titleMatcher,useUnmergedTree=true).fetchSemanticsNodes().size,
                    compose.onAllNodes(labelMatcher,useUnmergedTree=true).fetchSemanticsNodes().size,
                    compose.onAllNodes(labelMatcher).fetchSemanticsNodes().size,
                    compose.onAllNodes(editableMatcher,useUnmergedTree=true).fetchSemanticsNodes().size,
                    compose.onAllNodes(cancelMatcher).fetchSemanticsNodes().size,
                    compose.onAllNodesWithTag("dalveter-hub-outing").fetchSemanticsNodes().size,
                    compose.onAllNodesWithText("Выезды, наблюдения и воспоминания").fetchSemanticsNodes().size)
                fun ready(c:IntArray)=c[0]==1 && c[1]>=1 && c[2]>=1 && c[4]>=1 && c[5]==1 && c[6]==0
                try {
                    val remaining=deadline-System.nanoTime();check(remaining>0)
                    compose.waitUntil(minOf(20_000L,TimeUnit.NANOSECONDS.toMillis(remaining).coerceAtLeast(1L))){ready(counts())}
                } catch(failure:Throwable) {
                    val c=counts()
                    println("DIRECT_ROOT_START_DIALOG_DIAG scope=$slug dialog=${c[0]} title=${c[1]} labelUnmerged=${c[2]} labelMerged=${c[3]} editable=${c[4]} cancel=${c[5]} hub=${c[6]} diary=${c[7]}")
                    throw failure
                }
                val c=counts();assertTrue(ready(c))
                println("DIRECT_ROOT_START_DIALOG_DIAG scope=$slug dialog=${c[0]} title=${c[1]} labelUnmerged=${c[2]} labelMerged=${c[3]} editable=${c[4]} cancel=${c[5]} hub=${c[6]} diary=${c[7]}")
                val labels=compose.onAllNodes(labelMatcher,useUnmergedTree=true).fetchSemanticsNodes()
                assertTrue("Actual scoped form label is present",labels.isNotEmpty())
                // Actual scoped title, editable field and cancel are required; do not save.
                compose.onAllNodes(isDialog(),useUnmergedTree=true).assertCountEquals(1)
                val cancel=compose.onNode(cancelMatcher).assertIsDisplayed().assertIsEnabled().assertHeightIsAtLeast(48.dp)
                cancel.performTouchInput{click(center)}
                compose.onAllNodes(isDialog(),useUnmergedTree=true).assertCountEquals(0)
                compose.onAllNodes(labelMatcher,useUnmergedTree=true).assertCountEquals(0)
                println("DIRECT_ROOT_START_DIALOG_CANCELLED scope=$slug actual=1 writes=0")
                assertReadyGuest();pressBack("outing");chooseSegment("planned")
                val gear=count("outing","Снаряжение");val diary=count("outing","Дневник");val start=count("outing","Начать выезд")
                assertReadyGuest();println("DIRECT_ROOT_OUTING_CONTROLS_OK planner=1 gear=1 diary=1 startCancelled=1")
                if(expectedFont==1f){
                    assertTrue("DIRECT_ROOT_OUTING_REQUIRED gear=$gear diary=$diary start=$start",gear==1&&diary==1&&start==1)
                    println("DIRECT_ROOT_OUTING_PASS direct=3 actualRoutes=4")
                }else{assertEquals(0,gear);assertEquals(0,diary);assertEquals(0,start);println("DIRECT_ROOT_OUTING_LARGE_PASS actualRoutes=4")}
            }
            fun more(){
                enter("Ещё","more")
                val direct=count("more","Профиль")==1&&count("more","Каталог занятий")==1&&count("more","Энциклопедия")==1
                tap("more",if(direct)"Каталог занятий" else "Все разделы");witness("more",hasText("Найти функцию"))
                tap("more",if(direct)"Энциклопедия" else "Справочник");witness("more",hasTestTag("knowledge-catalogue-list"))
                tap("more",if(direct)"Сообщество" else "Черновики и публикации");witness("more",hasText("Локальная подготовка · сетевые функции не подключены"))
                tap("more",if(direct)"Профиль" else "Личный профиль");witness("more",hasTestTag("profile-hero"))
                if(direct){
                    tap("more","Данные и офлайн");await(hasTestTag("dalveter-hub-more-data-dialog"),deadline).assertIsDisplayed()
                    await(hasTestTag("dalveter-hub-more-data-cancel"),deadline).assertIsDisplayed().performTouchInput{click(center)}
                    compose.onNodeWithTag("dalveter-hub-more-data-dialog").assertDoesNotExist()
                    tap("more","Данные и офлайн");await(hasTestTag("dalveter-hub-more-data-offline"),deadline).assertIsDisplayed().performTouchInput{click(center)}
                }else tap("more","Офлайн-центр")
                witness("more",hasText("Офлайн-центр"))
                if(direct){tap("more","Данные и офлайн");await(hasTestTag("dalveter-hub-more-data-backup"),deadline).assertIsDisplayed().performTouchInput{click(center)}}
                else tap("more","Резервное копирование")
                witness("more",hasText("Резервное копирование"))
                tap("more",if(direct)"Настройки" else "Центр управления");witness("more",hasText("Центр управления"))
                val counts=listOf("Профиль","Каталог занятий","Энциклопедия","Сообщество","Данные и офлайн","Настройки").map{count("more",it)}
                assertReadyGuest();println("DIRECT_ROOT_MORE_CONTROLS_OK catalog=1 knowledge=1 community=1 profile=1 offline=1 backup=1 settings=1")
                if(expectedFont==1f){
                    assertTrue("DIRECT_ROOT_MORE_REQUIRED profile=${counts[0]} catalog=${counts[1]} knowledge=${counts[2]} community=${counts[3]} data=${counts[4]} settings=${counts[5]}",counts==List(6){1})
                    println("DIRECT_ROOT_MORE_PASS direct=6 actualRoutes=7 chooserCancel=1")
                }else{assertEquals(List(6){0},counts);println("DIRECT_ROOT_MORE_LARGE_PASS actualRoutes=7")}
            }
            when(slug){"fresh-start"->freshStart();"outing"->outing();"more"->more();"large"->{outing();more()};else->error("Unknown fixed route")}
            assertReadyGuest()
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

    private fun actualTile(hubTag: String, label: String, deadline: Long): SemanticsNodeInteraction {
        val node = await(button and hasText(label) and hasClickAction() and hasAnyAncestor(hasTestTag(hubTag)), deadline)
            .assertIsDisplayed().assertIsEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        assertUnclipped(node, label)
        return node
    }

    private fun assertSamePeerGeometry(first: SemanticsNodeInteraction, second: SemanticsNodeInteraction) {
        val a = first.fetchSemanticsNode().boundsInRoot
        val b = second.fetchSemanticsNode().boundsInRoot
        assertEquals(a.width, b.width, 1f)
        assertEquals(a.height, b.height, 1f)
        assertEquals(a.top, b.top, 1f)
        assertTrue(a.right < b.left)
    }

    private fun assertUnclipped(node: SemanticsNodeInteraction, label: String) {
        val visible = node.getBoundsInRoot()
        val full = node.getUnclippedBoundsInRoot()
        assertEquals("$label clipped width", (full.right - full.left).value, (visible.right - visible.left).value, 1f)
        assertEquals("$label clipped height", (full.bottom - full.top).value, (visible.bottom - visible.top).value, 1f)
    }

    private fun completeText(hubTag:String,label:String) {
        val text=compose.onNode(hasText(label) and hasAnyAncestor(hasTestTag(hubTag)) and
            SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),useUnmergedTree=true).assertIsDisplayed()
        assertUnclipped(text,label)
        val result=mutableListOf<TextLayoutResult>()
        text.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(result))}
        val l=result.single()
        val bounds=text.fetchSemanticsNode().boundsInWindow
        assertEquals(label,l.layoutInput.text.text)
        assertEquals(label.length,l.getLineEnd(l.lineCount-1,visibleEnd=true))
        assertFalse(l.didOverflowHeight || l.multiParagraph.didExceedMaxLines || (0 until l.lineCount).any(l::isLineEllipsized))
        for(line in 0 until l.lineCount) assertTrue(l.getLineLeft(line)>=-1f && l.getLineRight(line)<=bounds.width+1f &&
            l.getLineTop(line)>=-1f && l.getLineBottom(line)<=bounds.height+1f)
        label.forEachIndexed { index,c -> if(!c.isWhitespace()) {
            val g=l.getBoundingBox(index)
            assertTrue(g.left>=-1f && g.right<=bounds.width+1f && g.top>=-1f && g.bottom<=bounds.height+1f)
        } }
    }

    /** Native in-memory pixel proof only: no previewDir, PNG, artifact or export. */
    private fun verifyNativeBrand(mark:Rect,dash:Rect,expected:Int) {
        compose.runOnIdle {
            val view=compose.activity.window.decorView
            assertTrue(view.isAttachedToWindow && view.width==390 && view.height==844)
            val origin=IntArray(2);view.getLocationInWindow(origin)
            val bitmap=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(bitmap))
                fun count(b:Rect):Int {
                    val left=(b.left-origin[0]).roundToInt();val right=(b.right-origin[0]).roundToInt()
                    val top=(b.top-origin[1]).roundToInt();val bottom=(b.bottom-origin[1]).roundToInt()
                    assertTrue(left>=0 && right<=bitmap.width && top>=0 && bottom<=bitmap.height)
                    var matching=0
                    for(y in top until bottom)for(x in left until right) {
                        val observed=bitmap.getPixel(x,y)
                        val delta=listOf(16,8,0).sumOf{shift->abs(((observed shr shift) and 255)-((expected shr shift) and 255))}
                        if(delta<=18)matching++
                    }
                    return matching
                }
                assertTrue("Native mountain and dash have real red pixels",count(mark)>=80 && count(dash)>=50)
            } finally {bitmap.recycle()}
        }
    }

    private companion object {
        val V2_CASE_BITS=listOf("11000","11001","11010","11011")
    }
}
