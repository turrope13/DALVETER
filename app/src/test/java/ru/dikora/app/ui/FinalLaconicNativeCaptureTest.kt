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

/** Actual root direct Tools routes. Synthetic empty guest, local-only, no map,
 * location request, network consent, forecast refresh or saved content. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FinalLaconicNativeCaptureTest {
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

    @Test fun captureActualLaconicRootsNormal390() = render("normal",390,1f)

    private fun render(size:String,expectedWidth:Int,expectedFont:Float) {
        val label="Инструменты"; val slug="tools"; val caseBits="11001"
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
        val permissions=arrayOf(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.INTERNET,Manifest.permission.POST_NOTIFICATIONS)
        shadowOf(RuntimeEnvironment.getApplication()).denyPermissions(*permissions)
        // The acceptance-pilot test variant can enable the feature flag; no region means
        // MetCityPilotForecast returns before center/cache/transport. Denied INTERNET and
        // explicit no-click checks below are kept for either actual build variant.
        val pilotEnabled=ru.dikora.app.ui.screens.metCityPilotEnabled()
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
            "dikora_weather", "dalveter_met_city_pilot", "dikora_safety", "dikora_knowledge_personal", "dikora_knowledge_search", "dikora_knowledge_collections")
        fun assertRawUnchanged() {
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
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(60)
            await(bottomTab("Главная"), deadline).assertIsDisplayed().assertIsSelected()
            compose.runOnIdle {
                assertEquals(expectedWidth, width); assertEquals(844, height)
                assertEquals(1f, density, 0f); assertEquals(expectedFont, font, 0f)
                assertTrue("Actual root uses the isolated Application", rootContextMatches)
            }
            if(size=="normal")await(hasTestTag("home-swiss-masthead"), deadline).assertIsDisplayed()
            else await(hasTestTag("home-block-weather"),deadline).assertExists()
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
            val hubTag="dalveter-hub-$slug"
            await(bottomTab(label), deadline).assertIsDisplayed().assertHasClickAction().performTouchInput { click(center) }
            await(bottomTab(label), deadline).assertIsSelected()
            await(hasTestTag(hubTag), deadline).assertIsDisplayed()
            await(hasTestTag("$hubTag-swiss"), deadline).assertIsDisplayed()
            compose.waitForIdle()
            listOf("Главная","Карта","Выезд","Инструменты","Ещё").forEach { tabName ->
                await(bottomTab(tabName),deadline).assertIsDisplayed()
                    .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            }
            completeText(hubTag,label)
            // Existing actual navigation must work before a missing direct layout can be credited.
            val originalRoutes=listOf(
                Triple("Прогноз и небесные явления","Погода","weather"),
                Triple("Справочник","Природа","nature"),
                Triple("План безопасности","Безопасность","safety"),
            )
            fun deadline()=System.nanoTime()+TimeUnit.SECONDS.toNanos(60)
            fun tool(label:String):SemanticsNodeInteraction =
                await(button and hasText(label) and hasClickAction() and hasAnyAncestor(hasTestTag(hubTag)),deadline())
                    .performScrollTo().assertIsDisplayed().assertIsEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
                    .also{assertUnclipped(it,label)}
            val kit=listOf("Компас" to "Направление","Высота" to "Барометрическая оценка",
                "Расстояние" to "По прямой и азимут","Солнце" to "Восход / закат","Луна" to "Фазы",
                "Погода" to "Ветер / давление","Природа" to "Справочник и определитель","Безопасность" to "План и памятки")
            val dockTopInitial=compose.onNode(dock).getBoundsInRoot().top.value
            val firstFold=kit.count { (title,_) ->
                val row=compose.onNode(button and hasText(title) and hasClickAction() and hasAnyAncestor(hasTestTag(hubTag)))
                if(!row.isDisplayed()) false else {
                    val v=row.getBoundsInRoot();val f=row.getUnclippedBoundsInRoot()
                    kotlin.math.abs((v.right-v.left).value-(f.right-f.left).value)<=1f &&
                        kotlin.math.abs((v.bottom-v.top).value-(f.bottom-f.top).value)<=1f &&
                        v.top.value>=0f && v.bottom.value<=dockTopInitial+1f
                }
            }
            val decorations=listOf("$hubTag-swiss-masthead","tools-fieldkit-photo-caption",
                "tools-fieldkit-photo-compass","tools-fieldkit-photo-altitude","tools-fieldkit-photo-distance",
                "tools-fieldkit-photo-sun","tools-fieldkit-photo-moon","tools-fieldkit-photo-weather",
                "tools-fieldkit-photo-nature","tools-fieldkit-photo-safety")
            val decorative=decorations.sumOf { compose.onAllNodesWithTag(it,useUnmergedTree=true).fetchSemanticsNodes().size }
            val secondary=kit.sumOf { (_,subtitle) -> compose.onAllNodesWithText(subtitle,useUnmergedTree=true).fetchSemanticsNodes().size }
            val extra=listOf("Полевой набор","Всё необходимое на природе").sumOf {
                compose.onAllNodesWithText(it,useUnmergedTree=true).fetchSemanticsNodes().size }
            assertEquals(8,firstFold)
            assertEquals(0,decorative);assertEquals(0,secondary);assertEquals(0,extra)
            kit.forEach { (title,_) -> 
                val card=compose.onNode(button and hasText(title) and hasClickAction() and hasAnyAncestor(hasTestTag(hubTag)))
                    .assertIsDisplayed().assertIsEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
                assertUnclipped(card,title);assertEquals(1,completeText(hubTag,title).lineCount)
            }
            assertReadyGuest()
            captureFrame("tools",8,true)
            var geometry=0;var oneLine=0;var compact=0
            kit.forEachIndexed { index,(title,_) ->
                val row=tool(title)
                val layout=completeText(hubTag,title)
                val b=row.getUnclippedBoundsInRoot()
                val w=(b.right-b.left).value;val h=(b.bottom-b.top).value
                val expectedW=if(size=="normal")173f else (expectedWidth-36).toFloat()
                val expectedLeft=if(size=="normal" && index%2==1)199f else 18f
                if(kotlin.math.abs(w-expectedW)<=1f && kotlin.math.abs(b.left.value-expectedLeft)<=1f)geometry++
                if(layout.lineCount==1)oneLine++
                if(h<=80f)compact++
            }
            listOf("Карта и места","Офлайн-карты","Полевые расчёты","Снаряжение",
                "Локальный помощник","Каталог инструментов").forEach { title ->
                tool(title);completeText(hubTag,title)
            }
            val search=await(hasTestTag("$hubTag-search"),deadline()).performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
            search.performTextInput("Барометрическая")
            tool("Высота")
            kit.filter { it.first!="Высота" }.forEach { (title,_) ->
                compose.onAllNodes(button and hasText(title) and hasClickAction() and hasAnyAncestor(hasTestTag(hubTag))).assertCountEquals(0)
            }
            compose.onNodeWithTag("$hubTag-clear-search").performScrollTo().assertIsDisplayed().performTouchInput { click(center) }
            assertReadyGuest()
            fun backToTools() {
                compose.runOnIdle{compose.activity.onBackPressedDispatcher.onBackPressed()}
                await(bottomTab("Инструменты"),deadline()).assertIsSelected()
                await(hasTestTag(hubTag),deadline()).assertIsDisplayed()
                assertReadyGuest()
            }
            for((oldLabel,directLabel,route) in originalRoutes) {
                val directMatcher=button and hasText(directLabel) and hasClickAction() and hasAnyAncestor(hasTestTag(hubTag))
                val chosen=if(compose.onAllNodes(directMatcher).fetchSemanticsNodes().size==1)directLabel else oldLabel
                tool(chosen).performTouchInput{click(center)}
                when(route) {
                    "weather" -> {
                        await(hasTestTag("dv_weather_sections"),deadline()).assertIsDisplayed()
                        await(hasTestTag("dv_weather_now"),deadline()).assertIsSelected()
                        if(pilotEnabled) {
                            await(hasText("Выбери регион в настройках."),deadline()).performScrollTo().assertIsDisplayed()
                        } else {
                            await(hasText("Онлайн-прогноз не подключён. Погодный дневник работает без интернета."),deadline())
                                .performScrollTo().assertIsDisplayed()
                        }
                        compose.onNodeWithText("Получить прогноз").assertDoesNotExist()
                        compose.onNodeWithText("Проверить обновление прогноза").assertDoesNotExist()
                        println("SWISS_TOOLS_ROOT_WEATHER_NO_REQUEST_OK pilot=${if(pilotEnabled)1 else 0} noRegion=1 noRefresh=1")
                    }
                    "nature" -> await(hasTestTag("knowledge-catalogue-list"),deadline()).assertIsDisplayed()
                    "safety" -> {
                        await(hasTestTag("swiss-safety-header"),deadline()).assertIsDisplayed()
                        // Plain Tools entry now opens the accepted native Safety overview.
                        // Preserve the original real Plans proof and the complete two-level Back stack.
                        await(hasTestTag("swiss-safety-overview"),deadline()).assertIsDisplayed()
                        val reminders=await(hasTestTag("swiss-safety-overview-reminders") and hasClickAction(),deadline())
                            .performScrollTo().assertIsDisplayed().assertIsEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
                        reminders.performTouchInput{click(center)}
                        compose.onNodeWithTag("swiss-safety-overview").assertDoesNotExist()
                        await(hasTestTag("swiss-safety-section-plans"),deadline()).assertIsSelected()
                        assertReadyGuest()
                        val safetyBack=await(hasTestTag("swiss-safety-back") and hasClickAction(),deadline())
                            .assertIsDisplayed().assertIsEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
                        safetyBack.performTouchInput{click(center)}
                        await(hasTestTag("swiss-safety-overview"),deadline()).assertIsDisplayed()
                        assertReadyGuest()
                        println("SWISS_TOOLS_ROOT_SAFETY_APPROVED_OVERVIEW_OK overview=1 plans=1 backOverview=1 local_guest=1")
                    }
                }
                compose.onNodeWithTag(hubTag).assertDoesNotExist()
                backToTools()
                println("SWISS_TOOLS_ROOT_ORIGINAL_ROUTE_OK route=$route local_guest=1 returned=1")
            }
            // Existing search/favorite controls remain reachable; never enter a real personal query or pin a map.
            await(hasTestTag("$hubTag-search"),deadline()).performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
            await(hasTestTag("$hubTag-edit-favorites"),deadline()).performScrollTo().assertIsDisplayed()
                .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).assertHasClickAction()
            await(hasTestTag("$hubTag-only-favorites"),deadline()).performScrollTo().assertIsDisplayed()
                .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).assertIsOff()
            assertReadyGuest()
            println("SWISS_TOOLS_ROOT_ORIGINAL_CONTROLS_OK routes=3 favorites=1 noLocationNetwork=1")
            val newRoutes=listOf("Компас" to "compass","Высота" to "altitude","Расстояние" to "distance",
                "Солнце" to "sun","Луна" to "moon")
            val found=newRoutes.count{(name,_) ->
                compose.onAllNodes(button and hasText(name) and hasClickAction() and hasAnyAncestor(hasTestTag(hubTag))).fetchSemanticsNodes().size==1
            }
            assertTrue("SWISS_TOOLS_ROOT_DIRECT_REQUIRED visible=$found expected=5",found==5)
            // Future GREEN: actual distinct native panels, not marks or no-op callback counts.
            for((name,route) in newRoutes) {
                tool(name).performTouchInput{click(center)}
                val shell="swiss-direct-tool-$route"
                await(hasTestTag(shell),deadline()).assertIsDisplayed()
                when(route) {
                    "compass" -> await(hasTestTag("field-swiss-compass"),deadline()).assertIsDisplayed()
                    "altitude" -> {
                        await(hasText("Получить показание барометра"),deadline()).performScrollTo().assertIsDisplayed()
                        await(hasText("Первое давление, гПа"),deadline()).performScrollTo().assertIsDisplayed()
                        await(hasText("Это не фактическая высота местности",substring=true),deadline()).performScrollTo().assertIsDisplayed()
                    }
                    "distance" -> listOf("Широта точки A","Долгота точки A","Широта точки B","Долгота точки B").forEach{field ->
                        await(hasText(field),deadline()).performScrollTo().assertIsDisplayed()
                    }
                    "sun" -> {
                        await(hasText("Для восхода и заката нужны координаты сохранённого места (широта до 89°)."),deadline()).performScrollTo().assertIsDisplayed()
                        await(hasText("Сегодня"),deadline()).performScrollTo().assertIsDisplayed()
                        compose.onNodeWithText("Фаза Луны:",substring=true).assertDoesNotExist()
                    }
                    "moon" -> {
                        await(hasText("Фаза Луны:",substring=true),deadline()).performScrollTo().assertIsDisplayed()
                        await(hasText("Сегодня"),deadline()).performScrollTo().assertIsDisplayed()
                        compose.onNodeWithText("Для восхода и заката нужны координаты сохранённого места",substring=true).assertDoesNotExist()
                    }
                }
                compose.onNodeWithTag(hubTag).assertDoesNotExist()
                backToTools()
                println("SWISS_TOOLS_ROOT_DIRECT_ROUTE_OK route=$route actual_panel=1 returned=1")
            }
            assertReadyGuest()
            println("SWISS_TOOLS_ROOT_DIRECT_NATIVE_OK routes=8 noLocationNetwork=1")
            println("TOOLS_CONCISE_TERMINAL case=$size firstFold=$firstFold decorative=$decorative secondary=$secondary extra=$extra geometry=$geometry oneLine=$oneLine compact=$compact controls=14 actualRoutes=8 hiddenSubtitleSearch=1 privacy=true")
            assertTrue("TOOLS_CONCISE_REQUIRED case=$size",
                firstFold >= (if(size=="normal") 8 else 3) && decorative==0 && secondary==0 && extra==0 && geometry==8 &&
                    (size!="normal" || (oneLine==8 && compact==8)))
            fun switchHub(tabName:String,tag:String) {
                await(bottomTab(tabName),deadline()).assertIsDisplayed().assertHasClickAction().performTouchInput{click(center)}
                await(bottomTab(tabName),deadline()).assertIsSelected()
                await(hasTestTag(tag),deadline()).assertIsDisplayed()
                await(hasTestTag("$tag-swiss"),deadline()).assertIsDisplayed()
                assertReadyGuest()
            }
            fun visibleAction(tag:String,title:String) {
                val row=await(button and hasText(title) and hasClickAction() and hasAnyAncestor(hasTestTag(tag)),deadline())
                    .assertIsDisplayed().assertIsEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
                assertUnclipped(row,title)
                completeText(tag,title)
                assertTrue(row.getBoundsInRoot().bottom.value<=compose.onNode(dock).getBoundsInRoot().top.value+1f)
            }
            val more="dalveter-hub-more"
            switchHub("Ещё",more)
            completeText(more,"Ещё")
            await(hasTestTag("$more-search"),deadline()).assertIsDisplayed().assertHeightIsAtLeast(48.dp)
            listOf("Все разделы","Справочник","Поиск по приложению","Черновики и публикации",
                "Личный профиль","Офлайн-центр","Резервное копирование","Центр управления").forEach { visibleAction(more,it) }
            compose.onNodeWithTag("$more-swiss-masthead",useUnmergedTree=true).assertDoesNotExist()
            compose.onNodeWithTag("$more-swiss-photo",useUnmergedTree=true).assertDoesNotExist()
            compose.onNodeWithTag("more-section-photo-caption",useUnmergedTree=true).assertDoesNotExist()
            assertReadyGuest()
            captureFrame("more",8,true)
            val outing="dalveter-hub-outing"
            switchHub("Выезд",outing)
            completeText(outing,"Выезд")
            for(tag in listOf("dalveter-outing-segment-planned","dalveter-outing-segment-active","dalveter-outing-segment-history")) {
                val node=compose.onNodeWithTag(tag).assertIsDisplayed().assertHasClickAction().assertHeightIsAtLeast(48.dp)
                assertUnclipped(node,tag)
                if(tag.endsWith("-planned"))node.assertIsSelected() else node.assertIsNotSelected()
            }
            listOf("Мои планы","Создать план","Начать выезд").forEach { visibleAction(outing,it) }
            compose.onAllNodesWithText("Подготовка, работа в поле и история поездок",useUnmergedTree=true).assertCountEquals(0)
            assertReadyGuest()
            captureFrame("outing",3,true)
            switchHub("Инструменты",hubTag)
            val aiPrefs=context.getSharedPreferences(ru.dikora.app.data.ai.SharedPreferencesAiStorage.PREFERENCES_NAME,Context.MODE_PRIVATE)
            assertFalse(aiPrefs.contains(ru.dikora.app.data.ai.SharedPreferencesAiStorage.SNAPSHOT_KEY))
            assertFalse(File(context.filesDir,"ai_models").exists())
            tool("Локальный помощник").performTouchInput{click(center)}
            val question=await(hasTestTag("dv_ai_question"),deadline()).assertIsDisplayed().assertIsEnabled().assertHeightIsAtLeast(48.dp)
            val send=await(hasTestTag("dv_ai_send"),deadline()).assertIsDisplayed().assertIsNotEnabled()
            val menu=await(hasTestTag("dv_ai_chat_menu"),deadline()).assertIsDisplayed().assertHasClickAction().assertHeightIsAtLeast(48.dp)
            assertUnclipped(question,"empty question");assertUnclipped(send,"send");assertUnclipped(menu,"chat menu")
            question.assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText,androidx.compose.ui.text.AnnotatedString("")))
            compose.onNodeWithText("Помощник",useUnmergedTree=true).assertIsDisplayed()
            compose.onNodeWithText("Задай вопрос").assertIsDisplayed()
            compose.onNodeWithTag(hubTag).assertDoesNotExist()
            assertFalse(aiPrefs.contains(ru.dikora.app.data.ai.SharedPreferencesAiStorage.SNAPSHOT_KEY))
            assertFalse(File(context.filesDir,"ai_models").exists())
            assertReadyGuest()
            captureFrame("chat",3,false)
            backToTools()
            assertFalse(aiPrefs.contains(ru.dikora.app.data.ai.SharedPreferencesAiStorage.SNAPSHOT_KEY))
            assertFalse(File(context.filesDir,"ai_models").exists())
            assertReadyGuest()
            println("LACONIC_CAPTURE_ALL exact4 tools=8 more=8 outing=3 chat=3 emptyChat=true noSend=true noModel=true privacy=true actualBack=true")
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

    private fun captureFrame(name:String,controls:Int,dock:Boolean) {
        assertTrue(name in setOf("tools","more","outing","chat"))
        if(dock)compose.onNode(this.dock).assertIsDisplayed()
        val output=File(requireNotNull(System.getProperty("dalveter.previewDir")))
        assertTrue(output.isDirectory && !Files.isSymbolicLink(output.toPath()))
        val file=File(output,"laconic-$name-normal-guest.png")
        assertFalse(file.exists())
        val colors=compose.runOnIdle {
            val view=compose.activity.window.decorView
            assertEquals(390,view.width);assertEquals(844,view.height)
            val bitmap=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(bitmap))
                val sampled=mutableSetOf<Int>()
                for(y in 0 until bitmap.height step 7) for(x in 0 until bitmap.width step 7) {
                    val pixel=bitmap.getPixel(x,y)
                    assertEquals(255,android.graphics.Color.alpha(pixel));sampled.add(pixel)
                }
                assertTrue(sampled.size>=8)
                Files.newOutputStream(file.toPath(),java.nio.file.StandardOpenOption.CREATE_NEW,
                    java.nio.file.StandardOpenOption.WRITE).use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) }
                sampled.size
            } finally { bitmap.recycle() }
        }
        println("LACONIC_CAPTURE_FRAME name=$name width=390 height=844 controls=$controls dock=$dock colors=$colors synthetic=true physical=false")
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

    private fun completeText(hubTag:String,label:String):TextLayoutResult {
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
        return l
    }

    private companion object {
        val V2_CASE_BITS=listOf("11001")
    }
}
