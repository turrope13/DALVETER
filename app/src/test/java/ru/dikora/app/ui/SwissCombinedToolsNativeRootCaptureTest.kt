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
import ru.dikora.app.data.planner.PlannerLoadResult
import ru.dikora.app.data.planner.SharedPreferencesPlannerStorage

/** Capture-only actual combined source 8d6c4d4e7218d7d8646dbe8607ffd4bb5a6b3d07.
 * Cloned native Tools capture and accepted actual Safety route; synthetic guest only.
 * No physical-device, full-regression or final visual acceptance. No map/provider actions. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SwissCombinedToolsNativeRootCaptureTest {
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

    @Test fun actualCombinedGuestRootNineNativeFrames() = render()

    private fun render() {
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
                assertEquals(390, width); assertEquals(844, height)
                assertEquals(1f, density, 0f); assertEquals(1f, font, 0f)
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
            val target = File(requireNotNull(System.getProperty("dalveter.previewDir")))
            assertTrue("Fresh dedicated screenshot directory only", target.isDirectory &&
                !Files.isSymbolicLink(target.toPath()) && target.listFiles()?.isEmpty() == true)
            // The same native Android window as the direct photo captures; no composited visual mock.
            fun captureRoot(route:String, dockVisible:Boolean) {
                val expectedDock=if(dockVisible)1 else 0
                assertEquals(expectedDock,compose.onAllNodes(dock).fetchSemanticsNodes().size)
                if(dockVisible) compose.onNode(dock).assertIsDisplayed()
                assertRawUnchanged()
                compose.waitForIdle()
                compose.runOnIdle {
                    assertRawUnchanged()
                    val view=compose.activity.window.decorView
                    check(view.isAttachedToWindow && view.isLaidOut && view.width==390 && view.height==844 &&
                        view.resources.displayMetrics.densityDpi==160)
                    val frame=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
                    try {
                        view.draw(Canvas(frame))
                        val colors=mutableSetOf<Int>()
                        for(y in 0 until frame.height step 7) for(x in 0 until frame.width step 7) {
                            val pixel=frame.getPixel(x,y)
                            assertEquals(255,android.graphics.Color.alpha(pixel));colors.add(pixel)
                        }
                        assertTrue(colors.size>=8)
                        Files.newOutputStream(File(target,"swiss-tools-direct-visual-$route-guest.png").toPath(),
                            StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE).use { check(frame.compress(Bitmap.CompressFormat.PNG,100,it)) }
                        println("COMBINED_ROOT_CAPTURE_NATIVE route=$route width=390 height=844 dock=$expectedDock colors=${colors.size}")
                    } finally { frame.recycle() }
                    assertRawUnchanged()
                }
            }
            // Native home top, after the accepted real-empty journal readiness witness.
            home.performScrollToIndex(0)
            await(hasTestTag("home-swiss-masthead"),deadline).assertIsDisplayed()
            await(bottomTab("Главная"),deadline).assertIsSelected()
            captureRoot("home",true)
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
            captureRoot("tools",true)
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
                    "nature" -> {
                        assertEquals("Природа",chosen)
                        await(hasTestTag("knowledge-catalogue-list"),deadline()).assertIsDisplayed()
                        await(hasTestTag("knowledge-catalogue-search") and hasClickAction(),deadline()).assertExists()
                        await(bottomTab("Инструменты"),deadline()).assertIsSelected()
                        compose.onNode(bottomTab("Карта")).assertIsNotSelected()
                        captureRoot("nature",true)
                    }
                    "safety" -> {
                        await(hasTestTag("swiss-safety-header"),deadline()).assertIsDisplayed()
                        // Plain Tools entry now opens the accepted native Safety overview.
                        // Preserve the original real Plans proof and the complete two-level Back stack.
                        await(hasTestTag("swiss-safety-overview"),deadline()).assertIsDisplayed()
                        captureRoot("safety",false)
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
            // Capture-only clone: each initial frame uses the same actual native route before the original scroll checks.
            for((name,route) in newRoutes) {
                tool(name).performTouchInput{click(center)}
                val shell="swiss-direct-tool-$route"
                await(hasTestTag(shell),deadline()).assertIsDisplayed()
                compose.onNodeWithTag(hubTag).assertDoesNotExist()
                compose.onNodeWithTag("dv_nav_swiss_surface").assertDoesNotExist()
                // The exact approved editorial masthead and actual current artwork are visible in this first fold.
                await(hasTestTag("$shell-swiss-masthead"),deadline()).assertIsDisplayed()
                await(hasTestTag("$shell-swiss-wordmark"),deadline()).assertIsDisplayed().assertTextEquals("DALVETER")
                await(hasTestTag("$shell-swiss-mark"),deadline()).assertIsDisplayed().assertWidthIsEqualTo(37.dp).assertHeightIsEqualTo(27.dp)
                await(hasTestTag("$shell-swiss-dash"),deadline()).assertIsDisplayed().assertWidthIsEqualTo(27.dp).assertHeightIsEqualTo(4.dp)
                await(hasTestTag("$shell-swiss-masthead-rule"),deadline()).assertIsDisplayed().assertHeightIsEqualTo(1.dp)
                val photo=await(hasTestTag("$shell-swiss-photo"),deadline()).assertIsDisplayed()
                    .assertWidthIsEqualTo(354.dp).assertHeightIsEqualTo(144.dp)
                photo.assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription).not())
                photo.assert(SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick).not())
                val caption=await(hasText("Иллюстрация · не текущие условия"),deadline()).assertIsDisplayed()
                assertUnclipped(photo,"Original decoration");assertUnclipped(caption,"Decorative caption")
                val (asset,expectedSha)=when(route) {
                    "compass" -> "taiga.webp" to "6fd18749cdd1153ca7a4ed63e51b6602bcacd222db904a4e9f22c90b39beac17"
                    "altitude" -> "stone.webp" to "a0c3298529584aa557602aad968bd24826fb745604a7b88420ea7a8a2804afe4"
                    "distance","sun" -> "lake.webp" to "0b235bbae5ae121d1d3f9fe46384a7b4524a961fc14d6b77c4ab68242c02c965"
                    "moon" -> "aurora.webp" to "f2b6d488f39185143018a19c4fe7fe83f630f4ecbb24cdab572cb42660202925"
                    else -> error("Unknown fixed visual route")
                }
                val path="images/dalveter/themes-v2/$asset"
                val actualSha=MessageDigest.getInstance("SHA-256").digest(context.assets.open(path).use{it.readBytes()}).joinToString(""){"%02x".format(it)}
                assertEquals(expectedSha,actualSha)
                val key=DikoraAssetBitmapCache.key(path,384)
                compose.waitUntil(20_000){DikoraAssetBitmapCache.get(key)?.let{!it.isRecycled&&it.width>0&&it.height>0}==true}
                compose.waitForIdle()
                val original=requireNotNull(DikoraAssetBitmapCache.get(key))
                val photoBounds=photo.fetchSemanticsNode().boundsInWindow
                val captionBounds=caption.fetchSemanticsNode().boundsInWindow
                assertTrue("Art is separated from truthful caption",captionBounds.top>=photoBounds.bottom-1f)
                // No device sensor sample, coordinates, forecast refresh, or manual input is supplied.
                // Verify genuine initial visible contents before drawing the unmodified Android window.
                when(route) {
                    "compass" -> {
                        await(hasTestTag("field-swiss-compass"),deadline()).assertIsDisplayed()
                        await(hasText("Датчик ориентации недоступен на этом устройстве — компас не показывается."),deadline()).assertIsDisplayed()
                        compose.onNodeWithText("Азимут",substring=true).assertDoesNotExist()
                    }
                    "altitude" -> await(hasText("Получить показание барометра"),deadline()).assertIsDisplayed()
                    "distance" -> await(hasText("Широта точки A"),deadline()).assertIsDisplayed()
                    "sun" -> {
                        compose.waitUntil(20_000) {
                            compose.onAllNodesWithText("Читаем сохранённые места…").fetchSemanticsNodes().isEmpty()
                        }
                        compose.onNodeWithText("Не удалось прочитать сохранённые места.").assertDoesNotExist()
                        await(hasText("Для восхода и заката нужны координаты сохранённого места (широта до 89°)."),deadline()).assertIsDisplayed()
                        compose.onNodeWithText("Фаза Луны:",substring=true).assertDoesNotExist()
                    }
                    "moon" -> {
                        await(hasText("Фаза Луны:",substring=true),deadline()).assertIsDisplayed()
                        compose.onNodeWithText("Для восхода и заката нужны координаты сохранённого места",substring=true).assertDoesNotExist()
                    }
                }
                assertReadyGuest()
                compose.runOnIdle {
                    assertRawUnchanged()
                    val view=compose.activity.window.decorView
                    check(view.isAttachedToWindow && view.isLaidOut && view.width==390 && view.height==844 &&
                        view.resources.displayMetrics.densityDpi==160)
                    val frame=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
                    try {
                        view.draw(Canvas(frame))
                        val origin=IntArray(2);view.getLocationInWindow(origin)
                        // Independently identify the original opaque atlas crop in the very same frame being delivered.
                        val scale=maxOf(photoBounds.width/original.width,photoBounds.height/original.height)
                        val cw=photoBounds.width/scale;val ch=photoBounds.height/scale
                        val left=(original.width-cw)/2f;val top=(original.height-ch)/2f
                        val photoColors=mutableSetOf<Int>();var matching=0
                        val samples=listOf(.15f,.3f,.45f,.6f,.75f,.9f)
                        fun delta(a:Int,z:Int)=listOf(16,8,0).sumOf{shift->abs(((a shr shift) and 255)-((z shr shift) and 255))}
                        for(u in samples)for(v in samples) {
                            val x=(photoBounds.left+photoBounds.width*u-origin[0]).toInt()
                            val y=(photoBounds.top+photoBounds.height*v-origin[1]).toInt()
                            assertTrue(x in 0 until frame.width&&y in 0 until frame.height)
                            val actual=frame.getPixel(x,y)
                            assertEquals(255,android.graphics.Color.alpha(actual));photoColors.add(actual)
                            val expected=original.getPixel((left+cw*u).toInt().coerceIn(0,original.width-1),
                                (top+ch*v).toInt().coerceIn(0,original.height-1))
                            if(delta(actual,expected)<=80)matching++
                        }
                        assertTrue("Original visible contextual art in delivered frame",matching>=29&&photoColors.size>=12)
                        val sampledColors=mutableSetOf<Int>()
                        for(y in 0 until frame.height step 7) for(x in 0 until frame.width step 7) {
                            val pixel=frame.getPixel(x,y)
                            assertEquals("Opaque Android window",255,android.graphics.Color.alpha(pixel))
                            sampledColors.add(pixel)
                        }
                        assertTrue("Native screen not blank",sampledColors.size>=8)
                        assertRawUnchanged()
                        val filename="swiss-tools-direct-visual-$route-guest.png"
                        Files.newOutputStream(File(target,filename).toPath(),StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE)
                            .use { check(frame.compress(Bitmap.CompressFormat.PNG,100,it)) }
                        println("SWISS_TOOLS_VISUAL_CAPTURE_NATIVE_PHOTO route=$route samples=36 matching=$matching colors=${photoColors.size} masthead=1 caption=1")
                        println("SWISS_TOOLS_CAPTURE_NATIVE_OK route=$route width=390 height=844 firstFold=1 colors=${sampledColors.size}")
                    } finally { frame.recycle() }
                    assertRawUnchanged()
                }
                assertReadyGuest()
                // Original strict native controls and complete scroll reachability remain unchanged.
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
            val expectedFrames=(newRoutes.map { it.second }+listOf("home","tools","nature","safety")).map { "swiss-tools-direct-visual-$it-guest.png" }.toSet()
            assertEquals(expectedFrames,target.listFiles()?.map { it.name }?.toSet())
            assertTrue(target.listFiles()?.all { it.isFile && !Files.isSymbolicLink(it.toPath()) }==true)
            println("COMBINED_ROOT_CAPTURE_VERIFIED files=9 routes=8 privacy=26 directMastheads=5 nativePhotos=5 syntheticRobolectric=1 physical=0")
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

    private companion object {
        val V2_CASE_BITS=listOf("11001")
    }
}
