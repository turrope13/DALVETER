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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier as ComposeModifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.semantics.getOrNull
import java.security.MessageDigest
import ru.dikora.app.ui.screens.ToolsHubScreen
import ru.dikora.app.ui.screens.DalveterDirectFieldTool
import ru.dikora.app.ui.theme.DalveterVisualGrammar
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import ru.dikora.app.ui.theme.LocalDalveterVisualGrammar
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
import androidx.compose.ui.text.AnnotatedString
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
import ru.dikora.app.ui.theme.DalveterSwissTokens
import ru.dikora.app.ui.theme.dalveterSwissContrast
import ru.dikora.app.ui.theme.resolveDalveterAppearanceScheme
import ru.dikora.app.ui.theme.DikoraAssetBitmapCache
import ru.dikora.app.data.journal.JournalDatabase
import ru.dikora.app.data.planner.PlannerLoadResult
import ru.dikora.app.data.planner.SharedPreferencesPlannerStorage

/** Photo-only extension RED for actual dark and custom Swiss direct Tools.
 * The accepted light fixture stays unchanged. Synthetic empty guest, no map/provider,
 * exact first-fold, 8 genuine routes, opaque positive image + 24 negative checks. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SwissToolsFieldKitVariantPhotoRootUiTest {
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

    @Test fun actualDarkSwissFieldKitNativeInsetPhotos() = render("dark",dark=true,custom=false)
    @Test fun actualCustomLightSwissFieldKitNativeInsetPhotos() = render("customLight",dark=false,custom=true)
    @Test fun actualCustomDarkSwissFieldKitNativeInsetPhotos() = render("customDark",dark=true,custom=true)

    private fun render(variant:String,dark:Boolean,custom:Boolean) {
        val label="Инструменты"; val slug="tools"; val caseBits="11001"
        // Intentionally OFF: editorial reference photography is not a glass effect.
        val accent=if(custom)"#1565C0" else "default"
        val navAccent=if(custom)"#147D64" else "inherit"
        val expectedRaw = "4|swiss|$accent|outline|off|50|normal|comfortable|$navAccent|system|flat"
        val appearance = AppearanceCodec.decode(expectedRaw)
        assertEquals(AppearanceBasePalette.SWISS, appearance.basePalette)
        assertEquals(expectedRaw, AppearanceCodec.encode(appearance))
        val colors = resolveDalveterAppearanceScheme(appearance, dark)
        val swiss = resolveDalveterSwissPresentation(colors, appearance)
        assertEquals(if(custom)"#1565C0" else null,appearance.accentHex)
        assertEquals(if(custom)"#147D64" else null,appearance.navigationAccentHex)
        assertEquals(dark,swiss.canvas.luminance()<.5f)
        assertEquals(1f,swiss.canvas.alpha,0f)
        assertEquals(1f,swiss.panel.alpha,0f)
        assertEquals(1f,swiss.mutedInk.alpha,0f)
        assertTrue(dalveterSwissContrast(swiss.ink,swiss.panel)>=4.5f)
        assertTrue(dalveterSwissContrast(swiss.accentText,swiss.panel)>=4.5f)
        assertTrue(dalveterSwissContrast(swiss.actionInk,swiss.actionFill)>=4.5f)
        val canvasRatio=dalveterSwissContrast(swiss.mutedInk,swiss.canvas)
        val panelRatio=dalveterSwissContrast(swiss.mutedInk,swiss.panel)
        assertTrue(canvasRatio>=4.5f && panelRatio>=4.5f)
        println("FIELDKIT_VARIANT_PALETTE scope=$variant dark=${if(dark)1 else 0} custom=${if(custom)1 else 0} canvasMilli=${(canvasRatio*1000).roundToInt()} panelMilli=${(panelRatio*1000).roundToInt()} opaque=1")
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
            val compact = inspectCompactFieldKit(context,swiss,variant)
            // Do not fail on missing proposed decoration until every original route
            // and privacy control has run unchanged below.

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
            println("FIELDKIT_COMPACT_TERMINAL scope=$variant rows=${compact.first} decorations=${compact.second} originalRoutes=8 noLocationNetwork=1")
            assertEquals("FIELDKIT_COMPACT_REQUIRED rows=8 decorations=0 scope=$variant",8 to 0,compact)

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


    /** Inspect actual root first fold before any search/route. No screenshot file.
     * On the pre-change baseline exactly zero thumbnails and zero caption are allowed to reach
     * the final RED assertion; partial decoration must fail at its own nonterminal assertion. */
    // The compact design supersedes the decorative photo treatment; retain the
    // original direct route, touch, text, contrast and repository asset checks.
    private fun inspectCompactFieldKit(context:Context,swiss:DalveterSwissTokens,variant:String):Pair<Int,Int> {
        val records=listOf(
            Triple("compass","Компас","Направление"),
            Triple("altitude","Высота","Барометрическая оценка"),
            Triple("distance","Расстояние","По прямой и азимут"),
            Triple("sun","Солнце","Восход / закат"),
            Triple("moon","Луна","Фазы"),
            Triple("weather","Погода","Ветер / давление"),
            Triple("nature","Природа","Справочник и определитель"),
            Triple("safety","Безопасность","План и памятки"),
        )
        val dockTop=compose.onNode(dock).assertIsDisplayed().getBoundsInRoot().top.value
        val tops=mutableListOf<Float>()
        val bottoms=mutableListOf<Float>()
        val bounds=mutableMapOf<String,Rect>()
        val inks=mutableMapOf<String,Color>()
        val decorations=listOf("dalveter-hub-tools-swiss-masthead","dalveter-hub-tools-swiss-photo","tools-fieldkit-photo-caption")+
            records.map { "tools-fieldkit-photo-${it.first}" }
        for(tag in decorations) assertTrue(compose.onAllNodesWithTag(tag,useUnmergedTree=true).fetchSemanticsNodes().isEmpty())
        for(label in listOf("Полевой набор","Всё необходимое на природе","Иллюстрации · не текущие условия"))
            assertTrue(compose.onAllNodesWithText(label,useUnmergedTree=true).fetchSemanticsNodes().isEmpty())
        for((index,item) in records.withIndex()) {
            val (key,title,subtitle)=item
            val tag="dalveter-hub-section-0-action-$index"
            val card=compose.onNode(hasTestTag(tag) and button and hasText(title) and hasClickAction())
                .assertIsDisplayed().assertIsEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            val full=card.getUnclippedBoundsInRoot()
            assertUnclipped(card,"Compact direct action")
            assertEquals(173f,(full.right-full.left).value,1f)
            assertEquals(if(index%2==0)18f else 199f,full.left.value,1f)
            assertTrue((full.bottom-full.top).value in 48f..80f)
            assertTrue(full.bottom.value<=dockTop+1f)
            tops.add(full.top.value);bottoms.add(full.bottom.value)
            val icon=compose.onNodeWithTag("$tag-icon",useUnmergedTree=true).assertIsDisplayed()
            val arrow=compose.onNodeWithTag("$tag-arrow",useUnmergedTree=true).assertIsDisplayed()
            assertUnclipped(icon,"Field kit icon");assertUnclipped(arrow,"Field kit arrow")
            val titleNode=compose.onNode(hasText(title) and hasAnyAncestor(hasTestTag(tag)) and
                SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),useUnmergedTree=true).assertIsDisplayed()
            completeText(tag,title)
            val layout=mutableListOf<TextLayoutResult>()
            titleNode.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(layout))}
            val text=layout.single()
            assertEquals(1,text.lineCount)
            assertFalse(text.didOverflowWidth)
            val ink=text.layoutInput.style.color
            assertEquals(swiss.ink,ink)
            assertTrue(ink.alpha==1f && dalveterSwissContrast(ink,swiss.panel)>=4.5f)
            val ib=icon.getBoundsInRoot();val ab=arrow.getBoundsInRoot();val tb=titleNode.getBoundsInRoot()
            assertTrue(ib.right.value<=ab.left.value+1f)
            assertTrue(tb.bottom.value<=dockTop+1f)
            assertTrue(compose.onAllNodesWithText(subtitle,useUnmergedTree=true).fetchSemanticsNodes().isEmpty())
            bounds[key]=card.fetchSemanticsNode().boundsInWindow
            inks[key]=ink
        }
        for(i in 0 until 8 step 2) {
            assertEquals(tops[i],tops[i+1],1f)
            assertEquals(bottoms[i],bottoms[i+1],1f)
            if(i>0) assertEquals(8f,tops[i]-bottoms[i-2],1f)
        }
        // Independent archival asset identity remains required even though the
        // new layout deliberately does not render these files on the Tools root.
        val assets=mapOf(
            "compass" to ("images/dalveter/themes-v2/taiga.webp" to "6fd18749cdd1153ca7a4ed63e51b6602bcacd222db904a4e9f22c90b39beac17"),
            "altitude" to ("images/dalveter/themes-v2/stone.webp" to "a0c3298529584aa557602aad968bd24826fb745604a7b88420ea7a8a2804afe4"),
            "distance" to ("images/dalveter/themes-v2/lake.webp" to "0b235bbae5ae121d1d3f9fe46384a7b4524a961fc14d6b77c4ab68242c02c965"),
            "sun" to ("images/dalveter/themes-v2/lake.webp" to "0b235bbae5ae121d1d3f9fe46384a7b4524a961fc14d6b77c4ab68242c02c965"),
            "moon" to ("images/dalveter/themes-v2/aurora.webp" to "f2b6d488f39185143018a19c4fe7fe83f630f4ecbb24cdab572cb42660202925"),
            "weather" to ("images/weather_hero.jpg" to "2cf57c879fb689ea79241a77eb0d396784a734f7487115d17bfd45c8491117a6"),
            "nature" to ("images/dalveter/swiss/community/forest.webp" to "4c36f3eba10d09757f846c70168e1111438ff7d667330dc9c6994fa68585de51"),
            "safety" to ("images/dalveter/themes-v2/wood.webp" to "55ee63d5daa167473af3a4ef430747b515569323321aff358409006e6822189a"),
        )
        for((key,pair) in assets) {
            val(path,sha)=pair
            assertEquals(sha,MessageDigest.getInstance("SHA-256").digest(context.assets.open(path).use{it.readBytes()}).joinToString(""){"%02x".format(it)})
        }
        compose.waitForIdle()
        compose.runOnIdle {
            val view=compose.activity.window.decorView
            check(view.isAttachedToWindow&&view.isLaidOut&&view.width==390&&view.height==844)
            val frame=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(frame));val origin=IntArray(2);view.getLocationInWindow(origin)
                for((key,b) in bounds) {
                    // Sample the opaque side gutter of the actual rendered card,
                    // well inside its edge and outside title/icon glyphs.
                    val x=(b.left+2-origin[0]).toInt()
                    val y=(b.center.y-origin[1]).toInt()
                    assertTrue(x in 0 until frame.width&&y in 0 until frame.height)
                    val pixel=frame.getPixel(x,y)
                    assertEquals(255,android.graphics.Color.alpha(pixel))
                    assertEquals(swiss.panel.toArgb(),pixel)
                    assertTrue(dalveterSwissContrast(inks.getValue(key),Color(pixel))>=4.5f)
                }
            } finally { frame.recycle() }
        }
        println("FIELDKIT_COMPACT_ROOT_OK scope=$variant rows=8 width=173 compact=8 oneLine=8 photos=0 caption=0 secondary=0 opaquePanels=8 titleContrast=8 assetHashes=8")
        return bounds.size to 0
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

/** Test-first Swiss field-kit layout against the real existing ToolsHubScreen.
 * Components inject local callback witnesses; direct destination integration is a separate root gate.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="ru-rRU-w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SwissToolsFieldKitVariantControlsUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val callbacks=mutableMapOf<String,Int>()
    private val directCallbacks=mutableMapOf<DalveterDirectFieldTool,Int>()
    private fun cb(key:String):()->Unit = { callbacks[key]=(callbacks[key]?:0)+1 }
    @Test fun darkNormalControls()=verify("dark",1f,390,844,true,dark=true,custom=false)
    @Test fun customLightNormalControls()=verify("customLight",1f,390,844,true,dark=false,custom=true)
    @Test fun customDarkNormalControls()=verify("customDark",1f,390,844,true,dark=true,custom=true)
    @Test @Config(qualifiers="ru-rRU-w320dp-h760dp-mdpi")
    fun darkLargeControlsNoPhotos()=verify("dark",2f,320,760,false,dark=true,custom=false)
    @Test @Config(qualifiers="ru-rRU-w320dp-h760dp-mdpi")
    fun customLightLargeControlsNoPhotos()=verify("customLight",2f,320,760,false,dark=false,custom=true)
    @Test @Config(qualifiers="ru-rRU-w320dp-h760dp-mdpi")
    fun customDarkLargeControlsNoPhotos()=verify("customDark",2f,320,760,false,dark=true,custom=true)

    private fun verify(variant:String,font:Float,width:Int,height:Int,normal:Boolean,dark:Boolean,custom:Boolean) {
        val settings=AppearanceSettings(basePalette=AppearanceBasePalette.SWISS,cardShape=AppearanceCardShape.ROUNDED,
            density=AppearanceDensity.COMPACT,glassMode=AppearanceGlassMode.OFF,glassIntensity=0,
            iconStyle=AppearanceIconStyle.OUTLINE,motion=AppearanceMotion.OFF,
            accentHex=if(custom)"#1565C0" else null,navigationAccentHex=if(custom)"#147D64" else null)
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f,font)) {
                DikoraAppearanceTheme(darkTheme=dark,appearance=settings) {
                    CompositionLocalProvider(LocalDalveterVisualGrammar provides DalveterVisualGrammar.SWISS) {
                        Box(ComposeModifier.size(width.dp,height.dp)) {
                            ToolsHubScreen(onOpenCatalog=cb("catalog"),onOpenKnowledge=cb("nature"),onOpenAi=cb("ai"),
                                onOpenGear=cb("gear"),onOpenSafety=cb("safety"),onOpenWeather=cb("weather"),
                                onOpenOfflineCenter=cb("offline"),onOpenFieldMode=cb("field"),onOpenPlaces=cb("places"),
                                onOpenDirectFieldTool={ destination -> directCallbacks[destination]=(directCallbacks[destination]?:0)+1 })
                        }
                    }
                }
            }
        }
        val root="dalveter-hub-tools"
        fun search(query:String) {
            compose.onNodeWithTag("$root-search").performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
                .performTextInput(query)
            compose.onNodeWithTag("$root-search").assert(SemanticsMatcher.expectValue(
                SemanticsProperties.EditableText,AnnotatedString(query)))
        }
        fun clear() {
            compose.onNodeWithTag("$root-clear-search").performScrollTo().assertIsDisplayed().performClick()
            compose.onNodeWithTag("$root-search").assert(SemanticsMatcher.expectValue(
                SemanticsProperties.EditableText,AnnotatedString("")))
        }
        // Old exact query capabilities retained as aliases even if future Swiss display titles become shorter.
        // Never tap map/offline or invoke network/location: callbacks only count synthetic local intent.
        for((query,key) in listOf("Прогноз и небесные явления" to "weather","Справочник" to "nature","План безопасности" to "safety")) {
            search(query)
            val actual=compose.onNodeWithTag("dalveter-hub-section-0-action-0")
                .performScrollTo().assertIsDisplayed().assertHasClickAction().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            compose.onNodeWithText("Карта и места").assertDoesNotExist()
            compose.onNodeWithText("Офлайн-карты").assertDoesNotExist()
            actual.performTouchInput{click(center)}
            compose.runOnIdle{assertEquals(1,callbacks[key] ?: 0)}
            clear()
        }
        // Genuine independent editor and filter; their compact presentation must not destroy functionality.
        val edit=compose.onNodeWithTag("$root-edit-favorites").performScrollTo().assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).assertHasClickAction()
        val filter=compose.onNodeWithTag("$root-only-favorites").performScrollTo().assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).assertIsOff()
        filter.performClick()
        compose.onNodeWithText("Нет закреплённых инструментов").performScrollTo().assertIsDisplayed()
        filter.performScrollTo().performClick()
        filter.assertIsOff()
        edit.performScrollTo().performClick()
        val pin=compose.onNodeWithText("Закрепить: Карта и места").performScrollTo().assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp).assertIsOff()
        pin.performClick();pin.assertIsOn()
        edit.performScrollTo().performClick()
        filter.performScrollTo().performClick()
        filter.assertIsOn()
        compose.onNodeWithText("Карта и места").assertExists()
        compose.onNodeWithText("Офлайн-карты").assertDoesNotExist()
        filter.performScrollTo().performClick()
        edit.performScrollTo().performClick()
        pin.performScrollTo().performClick();pin.assertIsOff()
        edit.performScrollTo().performClick()
        compose.runOnIdle{assertEquals(mapOf("weather" to 1,"nature" to 1,"safety" to 1),callbacks)}
        val scope="$variant-${if(normal)"normal" else "large"}"
        println("SWISS_FIELD_KIT_ORIGINAL_CONTROLS_OK scope=$scope weather=1 nature=1 safety=1 favorites=1 noOther=1")
        val names=listOf("Компас","Высота","Расстояние","Солнце","Луна","Погода","Природа","Безопасность")
        val found=names.count { label -> compose.onAllNodes(hasText(label) and hasClickAction()).fetchSemanticsNodes().size==1 }
        assertTrue("SWISS_FIELD_KIT_REFERENCE_REQUIRED visible=$found expected=8",found==8)
        // Compact favorites must be genuinely accessible in the initial header, not a second tall panel.
        if(normal) {
            val editBounds=edit.performScrollTo().getUnclippedBoundsInRoot()
            val filterBounds=filter.performScrollTo().getUnclippedBoundsInRoot()
            assertTrue("Swiss compact independent favorites controls",abs(editBounds.top.value-filterBounds.top.value)<=8f)
        }
        val rows=names.map { label ->
            compose.onNode(hasText(label) and hasClickAction()).performScrollTo().assertIsDisplayed()
                .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).getUnclippedBoundsInRoot()
        }
        if(normal) rows.chunked(2).forEach { pair ->
            val (a,b)=pair
            assertEquals((a.right-a.left).value,(b.right-b.left).value,1f)
            assertEquals((a.bottom-a.top).value,(b.bottom-b.top).value,1f)
            assertEquals(a.top.value,b.top.value,1f)
            assertTrue(a.right.value<=b.left.value)
        } else rows.forEach { bounds -> assertEquals((width-36).toFloat(),(bounds.right-bounds.left).value,1f) }
        val typed=listOf("Компас" to DalveterDirectFieldTool.COMPASS,"Высота" to DalveterDirectFieldTool.ALTITUDE,
            "Расстояние" to DalveterDirectFieldTool.DISTANCE,"Солнце" to DalveterDirectFieldTool.SUN,"Луна" to DalveterDirectFieldTool.MOON)
        typed.forEach { (label,destination) ->
            compose.onNode(hasText(label) and hasClickAction()).performScrollTo().assertIsDisplayed()
                .performTouchInput{click(center)}
            compose.runOnIdle{assertEquals(1,directCallbacks[destination] ?: 0)}
        }
        compose.runOnIdle { assertEquals(DalveterDirectFieldTool.entries.associateWith{1},directCallbacks) }
        for((label,key) in listOf("Погода" to "weather","Природа" to "nature","Безопасность" to "safety")) {
            compose.onNode(hasText(label) and hasClickAction()).performScrollTo().assertIsDisplayed()
                .performTouchInput{click(center)}
            compose.runOnIdle{assertEquals(2,callbacks[key] ?: 0)}
        }
        compose.runOnIdle{assertEquals(mapOf("weather" to 2,"nature" to 2,"safety" to 2),callbacks)}
        println("SWISS_FIELD_KIT_GEOMETRY_PASS scope=$scope direct=8")
        if(!normal) {
            for(key in listOf("compass","altitude","distance","sun","moon","weather","nature","safety"))
                compose.onNodeWithTag("tools-fieldkit-photo-$key",useUnmergedTree=true).assertDoesNotExist()
            compose.onNodeWithTag("tools-fieldkit-photo-caption",useUnmergedTree=true).assertDoesNotExist()
            println("FIELDKIT_VARIANT_LARGE_FALLBACK scope=$variant rows=8 width=284 font=200 photos=0 caption=0")
        }
    }
}
