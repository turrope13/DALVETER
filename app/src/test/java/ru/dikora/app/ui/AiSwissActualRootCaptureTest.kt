package ru.dikora.app.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import java.security.MessageDigest
import java.nio.file.StandardOpenOption
import kotlin.math.roundToInt
import kotlin.math.abs
import androidx.compose.ui.graphics.toArgb
import ru.dikora.app.ui.theme.DikoraAssetBitmapCache
import ru.dikora.app.ui.theme.dalveterSwissContrast
import android.app.AlarmManager
import android.Manifest
import org.robolectric.Shadows.shadowOf
import ru.dikora.app.data.ai.SharedPreferencesAiStorage
import ru.dikora.app.data.weather.SharedPreferencesWeatherStorage
import ru.dikora.app.data.safety.SafetyReminderScheduler
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.luminance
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

/** Actual production DikoraApp root → Tools → AI, fresh synthetic guest native first-frame capture.
 * No prompt, provider, recognizer, personal record, model or external action. The existing
 * root dock is real; no component imitation, generated screenshot, or fake selection. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AiSwissActualRootCaptureTest {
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

    @Test fun actualCanonicalSwissAiRootGuestNativeFrame() = render()

    private fun render() {
        val caseBits="11000"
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
            // AiModelManager only creates this directory on actual model file/preflight access.
            assertFalse("No model directory may be created",File(context.filesDir,"ai_models").exists())
            // Only already-empty synthetic media namespaces may be present; inspect presence, not content.
            for(path in listOf("journal_photos","places/photos","gear_photos","weather/photos","community_media")) {
                val dir=File(context.filesDir,path)
                assertTrue("No private media fixture",!dir.exists()||(dir.isDirectory&&dir.list()?.isEmpty()==true))
            }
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
                assertEquals(390,width);assertEquals(844,height)
                assertEquals(1f,density,0f);assertEquals(1f,font,0f)
                assertTrue("Actual root uses the isolated Application",rootContextMatches)
            }
            // Existing root Home CREATE witness; never click a domain, map or outgoing action.
            val home=await(hasTestTag("home-journal-CREATE"),deadline).assertIsDisplayed()
            home.performScrollToNode(hasText("Начать выезд"))
            await(hasText("Начать выезд"),deadline).assertIsDisplayed()
            rootReadWitness=true
            assertReadyGuest()
            val tools=await(bottomTab("Инструменты"),deadline).assertIsDisplayed().assertHasClickAction()
            assertTouch(tools);tools.performTouchInput { click(center) }
            await(bottomTab("Инструменты"),deadline).assertIsSelected()
            await(hasTestTag("dalveter-hub-tools"),deadline).assertIsDisplayed()
            val ai=await(button and hasText("Локальный помощник") and hasClickAction() and
                hasAnyAncestor(hasTestTag("dalveter-hub-tools")),deadline)
                .performScrollTo().assertIsDisplayed().assertIsEnabled()
            assertTouch(ai);ai.performTouchInput { click(center) }
            val aiDeadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(60)
            await(hasTestTag("ai-swiss-workspace"),aiDeadline).assertIsDisplayed()
            val question=await(hasTestTag("dv_ai_question"),aiDeadline).assertIsDisplayed()
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText,AnnotatedString("")))
            val send=compose.onNodeWithTag("dv_ai_send").assertIsDisplayed().assertIsNotEnabled()
            // Existing production root nav only; do not tap map or synthesize another dock.
            compose.onAllNodesWithTag("dv_nav_glass_surface",useUnmergedTree=true).assertCountEquals(1)
            compose.onAllNodes(tab and hasAnyAncestor(dock)).assertCountEquals(5)
            for(name in listOf("Главная","Карта","Выезд","Инструменты","Ещё")) {
                val item=await(bottomTab(name),aiDeadline).assertIsDisplayed().assertHasClickAction()
                assertTouch(item)
                if(name=="Инструменты")item.assertIsSelected() else item.assertIsNotSelected()
            }
            val dockBounds=compose.onNodeWithTag("dv_nav_glass_surface",useUnmergedTree=true).fetchSemanticsNode().boundsInRoot
            assertTrue(question.fetchSemanticsNode().boundsInRoot.bottom<=dockBounds.top+1f)
            assertTrue(send.fetchSemanticsNode().boundsInRoot.bottom<=dockBounds.top+1f)
            val photo=compose.onNodeWithTag("ai-swiss-photo",useUnmergedTree=true).assertIsDisplayed().assertHasNoClickAction()
                .assertWidthIsEqualTo(390.dp).assertHeightIsEqualTo(146.dp)
            compose.onNodeWithText("Справка работает без сети и модели. Ответы модели могут содержать ошибки.").assertExists()
            val title=compose.onNode(hasText("ИИ-помощник") and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),useUnmergedTree=true).assertIsDisplayed()
            val layout=mutableListOf<TextLayoutResult>();title.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(layout))}
            val tl=layout.single();assertTrue(tl.layoutInput.style.fontSize==31.sp&&tl.layoutInput.style.fontWeight==FontWeight(780)&&
                !tl.didOverflowHeight&&!tl.didOverflowWidth&&tl.getLineEnd(tl.lineCount-1,visibleEnd=true)=="ИИ-помощник".length)
            val rows=listOf("dv_ai_new" to "Новый диалог","dv_ai_vision_status" to "Распознавание", "dv_ai_history" to "История (0)","dv_ai_access" to "Конфиденциальность")
            // First fold is observed BEFORE any in-pane scrolling. Actual old root may compress one row near the composer.
            var fold=0;var priorBottom=Float.NEGATIVE_INFINITY
            for((tag,label) in rows) {
                val node=compose.onNodeWithTag(tag).assertExists().assertHasClickAction().assertTextContains(label)
                node.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role,Role.Button))
                if(tag=="dv_ai_vision_status")node.assertTextContains("Статус функции · фото пока недоступно")
                val full=node.getUnclippedBoundsInRoot();val visible=node.getBoundsInRoot()
                val complete=kotlin.math.abs((visible.right-visible.left).value-(full.right-full.left).value)<=1f&&
                    kotlin.math.abs((visible.bottom-visible.top).value-(full.bottom-full.top).value)<=1f&&
                    full.bottom.value<=question.getBoundsInRoot().top.value+1f&&(full.bottom-full.top).value>=48f
                if(complete){assertTrue(full.top.value>=priorBottom-1f);priorBottom=full.bottom.value;fold++}
            }
            val mastheads=compose.onAllNodesWithTag("ai-swiss-masthead",useUnmergedTree=true).fetchSemanticsNodes().size
            assertEquals(1,mastheads)
            val mast=compose.onNodeWithTag("ai-swiss-masthead",useUnmergedTree=true).assertIsDisplayed().assertHasNoClickAction()
            val brand=compose.onNode(hasText("DALVETER") and hasAnyAncestor(hasTestTag("ai-swiss-masthead")),useUnmergedTree=true).assertIsDisplayed()
            compose.onNode(hasText("АУТДОР / ПУТЕШЕСТВИЯ") and hasAnyAncestor(hasTestTag("ai-swiss-masthead")),useUnmergedTree=true).assertIsDisplayed()
            assertTrue(mast.fetchSemanticsNode().boundsInRoot.bottom<=title.fetchSemanticsNode().boundsInRoot.top+1f)
            assertTrue(brand.fetchSemanticsNode().boundsInRoot.width>0f)
            assertTrue(title.fetchSemanticsNode().boundsInRoot.bottom<=photo.fetchSemanticsNode().boundsInRoot.top+1f)
            assertEquals("Four real complete first-viewport rows above real composer and dock",4,fold)
            // Inspect the secondary real actions without scrolling or activating anything; previous strict39 proved reachability.
            compose.onNodeWithTag("dv_ai_guide").assertExists().assertHasClickAction()
            compose.onNodeWithTag("dv_ai_provider").assertExists().assertHasClickAction()
            compose.onNodeWithText("Личные данные выключены · доступен справочник",useUnmergedTree=true).assertExists()
            compose.onNodeWithTag("dv_ai_send").assertIsNotEnabled()
            compose.onNodeWithTag("dv_ai_question").assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText,AnnotatedString("")))
            // Bundled original art, same known native crop samples as prior accepted Swiss tests. No image/model inference.
            val assetPath="images/dalveter/themes-v2/taiga.webp";val assetKey=DikoraAssetBitmapCache.key(assetPath,384)
            val assetHash=MessageDigest.getInstance("SHA-256").digest(context.assets.open(assetPath).use{it.readBytes()}).joinToString(""){"%02x".format(it)}
            assertEquals("6fd18749cdd1153ca7a4ed63e51b6602bcacd222db904a4e9f22c90b39beac17",assetHash)
            compose.waitUntil(20_000){DikoraAssetBitmapCache.get(assetKey)?.let{!it.isRecycled&&it.width>0&&it.height>0}==true}
            compose.waitForIdle()
            // Recheck the exact initial fold after asynchronous bundled art has reached the actual frame.
            for((tag,_) in rows) {
                val n=compose.onNodeWithTag(tag).assertIsDisplayed().assertHasClickAction()
                val full=n.getUnclippedBoundsInRoot();val visible=n.getBoundsInRoot()
                assertTrue(abs((visible.right-visible.left).value-(full.right-full.left).value)<=1f&&
                    abs((visible.bottom-visible.top).value-(full.bottom-full.top).value)<=1f&&
                    full.bottom.value<=question.getBoundsInRoot().top.value+1f)
            }
            compose.onNodeWithTag("ai-swiss-masthead",useUnmergedTree=true).assertIsDisplayed()
            compose.onAllNodes(tab and hasAnyAncestor(dock)).assertCountEquals(5)
            val source=requireNotNull(DikoraAssetBitmapCache.get(assetKey))
            val photoBounds=photo.fetchSemanticsNode().boundsInWindow
            val historyBounds=compose.onNodeWithTag("dv_ai_history").assertIsDisplayed().fetchSemanticsNode().boundsInWindow
            assertReadyGuest()
            compose.runOnIdle {
                // Immediately before the draw, repeat non-disclosing presence and zero-launch guards.
                assertRawUnchanged()
                val view=compose.activity.window.decorView;val origin=IntArray(2);view.getLocationInWindow(origin)
                check(view.isAttachedToWindow&&view.isLaidOut&&view.width==390&&view.height==844&&view.resources.displayMetrics.densityDpi==160)
                val frame=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
                try {
                    view.draw(Canvas(frame));var matching=0;var total=0
                    fun distance(a:Int,b:Int)=listOf(16,8,0).sumOf{shift->abs(((a shr shift) and 255)-((b shr shift) and 255))}
                    val scale=maxOf(390f/source.width,146f/source.height)
                    for(x in listOf(50,120,195,270,340))for(y in listOf(36,73,109)){
                        val sx=((x-195f)/scale+source.width/2f).roundToInt();val sy=((y-73f)/scale+source.height/2f).roundToInt()
                        val dx=(photoBounds.left-origin[0]+x).roundToInt();val dy=(photoBounds.top-origin[1]+y).roundToInt()
                        assertTrue(dx in 0 until frame.width&&dy in 0 until frame.height)
                        val pixel=frame.getPixel(dx,dy);assertEquals(255,android.graphics.Color.alpha(pixel))
                        val delta=(-2..2).minOf{ox->(-2..2).minOf{oy->distance(pixel,source.getPixel((sx+ox).coerceIn(0,source.width-1),(sy+oy).coerceIn(0,source.height-1)))}}
                        if(delta<=55)matching++;total++
                    }
                    assertTrue("Actual original decorative photo crop",total==15&&matching*4>=total*3)
                    // Keep the accepted native Swiss row panel/contrast proof on the same captured frame.
                    for(f in listOf(.17f,.82f)) {
                        val x=(historyBounds.right-origin[0]-3f).roundToInt();val y=(historyBounds.top-origin[1]+historyBounds.height*f).roundToInt()
                        assertTrue(x in 0 until frame.width&&y in 0 until frame.height)
                        val pixel=frame.getPixel(x,y)
                        assertTrue(distance(pixel,swiss.panel.toArgb())<=6&&dalveterSwissContrast(swiss.ink,Color(pixel))>=4.5f)
                    }
                    assertRawUnchanged()
                    val target=File(requireNotNull(System.getProperty("dalveter.previewDir")))
                    check(target.isDirectory&&target.listFiles()?.isEmpty()==true)
                    Files.newOutputStream(File(target,"swiss-ai-root-guest.png").toPath(),StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE)
                        .use { check(frame.compress(Bitmap.CompressFormat.PNG,100,it)) }
                    println("SWISS_AI_ROOT_CAPTURE_NATIVE_PHOTO_OK samples=15 matched=$matching")
                } finally { frame.recycle() }
                assertRawUnchanged()
            }
            assertReadyGuest()
            val back=compose.onNode(hasContentDescription("Назад") and hasClickAction()).assertIsDisplayed()
            assertTouch(back);back.performTouchInput { click(center) }
            await(hasTestTag("dalveter-hub-tools"),aiDeadline).assertIsDisplayed()
            await(bottomTab("Инструменты"),aiDeadline).assertIsSelected()
            assertReadyGuest()
            println("SWISS_AI_ROOT_CAPTURE_VERIFIED masthead=1 dock=5 firstFold=4 back=true empty=true disabledSend=true modelDir=false launches=0")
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
    private companion object { val V2_CASE_BITS=listOf("11000") }
}
