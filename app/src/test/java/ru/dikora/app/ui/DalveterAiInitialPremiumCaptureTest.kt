package ru.dikora.app.ui

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import kotlin.math.roundToInt
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.room.Room
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardOpenOption
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.PlacePhotoStorage
import ru.dikora.app.data.LocalPlaceRepository
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.PlaceVisitStore
import ru.dikora.app.data.ai.AiContextGateway
import ru.dikora.app.data.ai.AiLaunchContext
import ru.dikora.app.data.ai.AiLoadResult
import ru.dikora.app.data.ai.AiRepository
import ru.dikora.app.data.ai.AiSnapshot
import ru.dikora.app.data.ai.AiStorage
import ru.dikora.app.data.ai.AiWriteResult
import ru.dikora.app.data.ai.SharedPreferencesAiStorage
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.data.appearance.AppearanceGlassMode
import ru.dikora.app.data.appearance.AppearanceMotion
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.data.community.CommunityPhotoStore
import ru.dikora.app.data.community.CommunityRepository
import ru.dikora.app.data.community.SharedPreferencesCommunityStorage
import ru.dikora.app.data.gear.GearMaintenanceStore
import ru.dikora.app.data.gear.GearRepository
import ru.dikora.app.data.gear.GearPhotoStorage
import ru.dikora.app.data.gear.SharedPreferencesGearStorage
import ru.dikora.app.data.journal.JournalPhotoStore
import ru.dikora.app.data.journal.StoredJournalPhoto
import ru.dikora.app.data.journal.JournalDatabase
import ru.dikora.app.data.journal.JournalGearRepository
import ru.dikora.app.data.journal.JournalRepository
import ru.dikora.app.data.journal.SharedPreferencesJournalGearStorage
import ru.dikora.app.data.knowledge.AssetKnowledgeCatalogProvider
import ru.dikora.app.data.knowledge.KnowledgeCatalog
import ru.dikora.app.data.knowledge.KnowledgeCatalogLoadResult
import ru.dikora.app.data.knowledge.KnowledgeCatalogProvider
import ru.dikora.app.data.knowledge.KnowledgeCatalogStorage
import ru.dikora.app.data.knowledge.KnowledgePersonalLoadResult
import ru.dikora.app.data.knowledge.KnowledgePersonalRecord
import ru.dikora.app.data.knowledge.KnowledgePersonalStorage
import ru.dikora.app.data.knowledge.KnowledgeRepository
import ru.dikora.app.data.knowledge.KnowledgeWriteResult
import ru.dikora.app.data.planner.PlannerGearPreparationStore
import ru.dikora.app.data.planner.PlannerRepository
import ru.dikora.app.data.planner.PlannerTripLinksStore
import ru.dikora.app.data.planner.SharedPreferencesPlannerStorage
import ru.dikora.app.data.safety.SafetyRepository
import ru.dikora.app.data.safety.SharedPreferencesSafetyStorage
import ru.dikora.app.data.weather.SharedPreferencesWeatherStorage
import ru.dikora.app.data.weather.WeatherPhotoStore
import ru.dikora.app.data.weather.WeatherRepository
import ru.dikora.app.ui.screens.AiAssistantScreen
import ru.dikora.app.ui.theme.DikoraAppearanceTheme

/**
 * Actual initial AiAssistantScreen component, not a root navigation/runtime
 * acceptance test. Fresh generic Application, empty immutable in-memory AI
 * snapshot, no local LLM provider or cloud credentials/consent. The automatic
 * deterministic overview may read ONLY bundled public catalogue assets into
 * an in-memory cache. Real conversation history, personal encyclopedia data,
 * model files, downloads, permission dialogs, source links, and Send are never
 * used by this screenshot fixture.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi",
    application = Application::class, fontScale = 1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DalveterAiInitialPremiumCaptureTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun initialAiComponentPearlLight() = render(false, "light")
    @Test fun initialAiComponentNatureDark() = render(true, "dark")

    @Test fun v2GreetingUsesNativePanelAndMotifWithoutAnyChatOrProviderChange() =
        render(true, "v2", v2 = true)

    @Test
    @Config(qualifiers = "ru-rRU-sw320dp-w320dp-h844dp-mdpi", fontScale = 2f)
    fun enlargedV2GreetingKeepsCompleteTextAndDisabledSendWithoutDecoration() =
        render(true, "v2-large", v2 = true, expectedWidth = 320, expectedFont = 2f)

    private fun render(dark: Boolean, suffix: String, v2: Boolean = false, expectedWidth: Int = 390, expectedFont: Float = 1f) {
        val context = compose.activity.applicationContext
        assertPrivateDocumentsAbsent(context)
        val snapshot = AiSnapshot()
        assertTrue(snapshot.conversations.isEmpty() && !snapshot.preferences.usePersonalData &&
            snapshot.preferences.enabledModules.isEmpty() && !snapshot.preferences.isCloudConsentGranted &&
            snapshot.preferences.userCloudApiKey.isEmpty())
        val reads = AtomicInteger()
        val writes = AtomicInteger()
        val privateKnowledgeAccess = AtomicInteger()
        val catalogLoads = AtomicInteger()
        val inMemoryCatalog = AtomicReference<KnowledgeCatalog?>()
        val callbacks = AtomicInteger()
        val mediaAccess = AtomicInteger()
        fun blockedMedia(): Nothing {
            mediaAccess.incrementAndGet()
            error("Медиа не допускаются в тестовом снимке")
        }
        val storage = object : AiStorage {
            override fun load(): AiLoadResult {
                reads.incrementAndGet()
                return AiLoadResult.Success(snapshot)
            }
            override fun update(transform: (AiSnapshot) -> AiSnapshot): AiWriteResult {
                writes.incrementAndGet()
                // Do not execute even the transform: no history or settings write.
                return AiWriteResult.Failure("Запись не допускается в тестовом снимке")
            }
            override fun clearHistory(): AiWriteResult {
                writes.incrementAndGet()
                return AiWriteResult.Failure("Запись не допускается в тестовом снимке")
            }
        }
        val assets = AssetKnowledgeCatalogProvider(context)
        val knowledge = KnowledgeRepository(
            object : KnowledgeCatalogStorage {
                override fun load(): KnowledgeCatalogLoadResult =
                    KnowledgeCatalogLoadResult.Success(inMemoryCatalog.get())
                override fun replace(catalog: KnowledgeCatalog): KnowledgeWriteResult {
                    inMemoryCatalog.set(catalog)
                    return KnowledgeWriteResult.Updated
                }
            },
            object : KnowledgePersonalStorage {
                override fun load(): KnowledgePersonalLoadResult {
                    privateKnowledgeAccess.incrementAndGet()
                    return KnowledgePersonalLoadResult.Failure("Личный каталог не допускается")
                }
                override fun update(transform: (List<KnowledgePersonalRecord>) -> List<KnowledgePersonalRecord>): KnowledgeWriteResult {
                    privateKnowledgeAccess.incrementAndGet()
                    return KnowledgeWriteResult.Failure("Личный каталог не допускается")
                }
            },
            KnowledgeCatalogProvider {
                catalogLoads.incrementAndGet()
                assets.load() // Actual local public app asset; no fake reference facts.
            }
        )
        val db = Room.inMemoryDatabaseBuilder(context, JournalDatabase::class.java).build()
        try {
            val placeVisits = PlaceVisitStore(context)
            val repository = AiRepository(
                storage = storage,
                localLlmProvider = null,
                gateway = AiContextGateway(
                    journal = JournalRepository(db, object : JournalPhotoStore {
                        override suspend fun copyIntoPrivateStorage(uri: Uri): StoredJournalPhoto = blockedMedia()
                        override fun delete(localFileName: String): Unit = blockedMedia()
                        override fun file(localFileName: String): File = blockedMedia()
                    }, placeVisits),
                    placeRepository = LocalPlaceRepository(LocalStore(context), object : PlacePhotoStorage {
                        override suspend fun copyFrom(uri: Uri): String = blockedMedia()
                        override fun delete(fileName: String): Boolean = blockedMedia()
                        override fun file(fileName: String): File = blockedMedia()
                    }),
                    placeVisits = placeVisits,
                    gear = GearRepository(SharedPreferencesGearStorage(context), object : GearPhotoStorage {
                        override suspend fun copyFrom(uri: Uri): String = blockedMedia()
                        override fun delete(fileName: String): Boolean = blockedMedia()
                        override fun file(fileName: String): File = blockedMedia()
                        override fun totalBytes(): Long = blockedMedia()
                    }),
                    gearMaintenance = GearMaintenanceStore(context),
                    journalGear = JournalGearRepository(SharedPreferencesJournalGearStorage(context)),
                    planner = PlannerRepository(SharedPreferencesPlannerStorage(context)),
                    plannerGearPreparation = PlannerGearPreparationStore(context),
                    plannerTripLinks = PlannerTripLinksStore(context),
                    knowledge = knowledge,
                    weather = WeatherRepository(SharedPreferencesWeatherStorage(context), WeatherPhotoStore(context)),
                    safety = SafetyRepository(SharedPreferencesSafetyStorage(context)),
                    community = CommunityRepository(SharedPreferencesCommunityStorage(context), CommunityPhotoStore(context))
                )
            )
            var width = 0
            var height = 0
            var density = 0f
            var font = 0f
            val appearance = mutableStateOf(AppearanceSettings(
                basePalette = if (v2) AppearanceBasePalette.TAIGA_V2 else if (dark) AppearanceBasePalette.NATURE else AppearanceBasePalette.PEARL,
                motion = AppearanceMotion.OFF,
                glassMode = if (v2 && expectedFont >= 1.3f) AppearanceGlassMode.FROST else AppearanceGlassMode.OFF,
                glassIntensity = if (v2) 65 else 50,
            ))
            compose.activityRule.scenario.onActivity { it.enableEdgeToEdge() }
            compose.setContent {
                val configuration = LocalConfiguration.current
                val localDensity = LocalDensity.current
                SideEffect {
                    width = configuration.screenWidthDp
                    height = configuration.screenHeightDp
                    density = localDensity.density
                    font = localDensity.fontScale
                }
                DikoraAppearanceTheme(darkTheme = dark, appearance = appearance.value) {
                    AiAssistantScreen(repository, AiLaunchContext(), onBack = { callbacks.incrementAndGet() },
                        onOpenSource = { callbacks.incrementAndGet() })
                }
            }
            // Initial screen only: no clicks, typing, permission, history, or model
            // settings. Wait for the real deterministic public overview to settle.
            compose.waitUntil(20_000) {
                reads.get() >= 3 && catalogLoads.get() > 0 && inMemoryCatalog.get() != null &&
                    compose.onAllNodesWithText("Привет!").fetchSemanticsNodes().size == 1 &&
                    compose.onAllNodesWithText("Последние выводы по разрешённым данным").fetchSemanticsNodes().size == 1
            }
            compose.onNodeWithText("ИИ-помощник").assertIsDisplayed()
            if (v2 && expectedFont >= 1.3f) compose.onNodeWithText("Привет!").performScrollTo().assertIsDisplayed()
            else compose.onNodeWithText("Привет!").assertIsDisplayed()
            compose.onNodeWithText("Личные данные выключены · доступен справочник").assertExists()
            compose.onNodeWithText("Справка работает без сети и модели. Ответы модели могут содержать ошибки.").assertExists()
            compose.onNodeWithTag("dv_ai_history").assertTextContains("История (0)")
            compose.onNodeWithTag("dv_ai_question").assertIsDisplayed()
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("")))
            compose.onNodeWithTag("dv_ai_send").assertIsDisplayed().assertIsNotEnabled()
            compose.waitForIdle()
            compose.runOnIdle {
                assertEquals(expectedWidth, width)
                assertEquals(844, height)
                assertEquals(1f, density, 0f)
                assertEquals(expectedFont, font, 0f)
                assertEquals(0, writes.get())
                assertEquals(0, privateKnowledgeAccess.get())
                assertEquals(0, callbacks.get())
            assertEquals(0, mediaAccess.get())
                assertTrue(inMemoryCatalog.get()?.articles?.isNotEmpty() == true)
                // No query may open even the isolated journal database.
                assertFalse(db.isOpen)
                assertPrivateDocumentsAbsent(context)
            }
            if (expectedFont == 1f) {
                val privacyLabel = "Личные данные выключены · доступен справочник"
                val privacyNode = compose.onNode(
                    hasText(privacyLabel) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),
                    useUnmergedTree = true
                ).assertIsDisplayed()
                val privacyLayouts = mutableListOf<TextLayoutResult>()
                privacyNode.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(privacyLayouts)) }
                val privacyLayout = privacyLayouts.single()
                assertEquals(privacyLabel, privacyLayout.layoutInput.text.text)
                assertTrue("Privacy status has real text lines", privacyLayout.lineCount > 0)
                assertFalse("Privacy status must not be ellipsized", (0 until privacyLayout.lineCount).any(privacyLayout::isLineEllipsized))
                assertFalse(privacyLayout.didOverflowHeight || privacyLayout.multiParagraph.didExceedMaxLines)
                assertEquals(privacyLabel.length, privacyLayout.getLineEnd(privacyLayout.lineCount - 1, visibleEnd = true))
                assertTrue(privacyLayout.multiParagraph.width <= privacyLayout.layoutInput.constraints.maxWidth)
                val visiblePrivacy = privacyNode.getBoundsInRoot()
                val fullPrivacy = privacyNode.getUnclippedBoundsInRoot()
                assertEquals("Privacy status width must be fully visible",
                    (fullPrivacy.right - fullPrivacy.left).value,
                    (visiblePrivacy.right - visiblePrivacy.left).value, 1f)
                assertEquals("Privacy status height must be fully visible",
                    (fullPrivacy.bottom - fullPrivacy.top).value,
                    (visiblePrivacy.bottom - visiblePrivacy.top).value, 1f)
            }
            if (v2) {
                val greeting = hasText("Привет!") and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)
                val panel = hasTestTag("ai-v2-greeting-panel")
                val motif = hasTestTag("ai-v2-greeting-motif")
                fun originalControls() {
                    compose.onNodeWithTag("dv_ai_history").assertTextContains("История (0)")
                    compose.onNodeWithTag("dv_ai_question").assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("")))
                    compose.onNodeWithTag("dv_ai_send").assertIsNotEnabled()
                    compose.onNodeWithText("Личные данные выключены · доступен справочник").assertExists()
                    val title = compose.onNode(greeting, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
                    val layouts = mutableListOf<TextLayoutResult>()
                    title.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(layouts)) }
                    val result = layouts.single()
                    assertEquals("Привет!".length, result.getLineEnd(result.lineCount-1, visibleEnd = true))
                    assertFalse(result.didOverflowHeight || result.multiParagraph.didExceedMaxLines)
                    assertFalse((0 until result.lineCount).any(result::isLineEllipsized))
                    val bodyText = "Задай конкретный вопрос. Я распознаю несколько тематик, ищу локальные записи и показываю источники. При недостатке данных скажу об этом."
                    val body = compose.onNode(hasText(bodyText) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree=true)
                        .performScrollTo().assertIsDisplayed()
                    val bodyLayouts = mutableListOf<TextLayoutResult>()
                    body.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(bodyLayouts)) }
                    val bodyLayout=bodyLayouts.single()
                    assertEquals(bodyText.length,bodyLayout.getLineEnd(bodyLayout.lineCount-1,visibleEnd=true))
                    assertFalse(bodyLayout.didOverflowHeight || bodyLayout.multiParagraph.didExceedMaxLines)
                    assertFalse((0 until bodyLayout.lineCount).any(bodyLayout::isLineEllipsized))
                    title.performScrollTo().assertIsDisplayed()
                    compose.runOnIdle {
                        assertEquals(0,writes.get()); assertEquals(0,privateKnowledgeAccess.get())
                        assertEquals(0,callbacks.get()); assertEquals(0,mediaAccess.get())
                        assertFalse(db.isOpen)
                    }
                }
                originalControls()
                compose.onNode(panel, useUnmergedTree = true).assertDoesNotExist()
                compose.onNode(motif, useUnmergedTree = true).assertDoesNotExist()
                if (expectedFont >= 1.3f) {
                    println("AI_V2_GREETING_CONTROL_OK case=large")
                } else {
                    val off = greetingNativeCrop(greeting, maxWidth=88, maxHeight=32)
                    compose.runOnIdle { appearance.value = appearance.value.copy(glassMode = AppearanceGlassMode.FROST) }
                    originalControls()
                    println("AI_V2_GREETING_CONTROL_OK case=normal")
                    assertEquals("AI_V2_GREETING_PANEL_REQUIRED",1,
                        compose.onAllNodes(panel,useUnmergedTree=true).fetchSemanticsNodes().size)
                    compose.onNode(panel,useUnmergedTree=true).assertHasNoClickAction()
                    val decoration = compose.onNode(motif,useUnmergedTree=true).assertIsDisplayed().assertHasNoClickAction()
                    decoration.assertWidthIsEqualTo(76.dp).assertHeightIsEqualTo(36.dp)
                    val pixels = greetingNativeCrop(motif)
                    assertTrue("Real native motif must paint varied pixels", pixels.toSet().size >= 3)
                    val decorated = greetingNativeCrop(greeting, maxWidth=88,maxHeight=32)
                    assertTrue("Shared V2 greeting chrome must repaint actual background", !off.contentEquals(decorated))
                    originalControls()
                    compose.runOnIdle { appearance.value = appearance.value.copy(glassIntensity=0) }
                    compose.onNode(panel,useUnmergedTree=true).assertDoesNotExist()
                    compose.onNode(motif,useUnmergedTree=true).assertDoesNotExist()
                    assertTrue("Zero strength matches actual OFF greeting", off.contentEquals(greetingNativeCrop(greeting,maxWidth=88,maxHeight=32)))
                    compose.runOnIdle { appearance.value = appearance.value.copy(basePalette=AppearanceBasePalette.TAIGA,glassIntensity=65) }
                    compose.onNode(panel,useUnmergedTree=true).assertDoesNotExist()
                    compose.onNode(motif,useUnmergedTree=true).assertDoesNotExist()
                    originalControls()
                }
            } else {
                capture("redesign-premium-ai-initial-component-$suffix")
            }
        } finally {
            db.close()
            assertEquals(0, writes.get())
            assertEquals(0, privateKnowledgeAccess.get())
            assertEquals(0, callbacks.get())
                assertEquals(0, mediaAccess.get())
            assertPrivateDocumentsAbsent(context)
        }
    }

    /** Actual native decor crop, no PixelCopy timeout, no screenshot file. */
    private fun greetingNativeCrop(matcher: SemanticsMatcher, maxWidth:Int=Int.MAX_VALUE,maxHeight:Int=Int.MAX_VALUE): IntArray {
        compose.waitForIdle()
        val b=compose.onNode(matcher,useUnmergedTree=true).fetchSemanticsNode().boundsInWindow
        return compose.runOnIdle {
            val view=compose.activity.window.decorView
            val offset=IntArray(2);view.getLocationInWindow(offset)
            val x=(b.left-offset[0]).roundToInt();val y=(b.top-offset[1]).roundToInt()
            val w=minOf(b.width.roundToInt(),maxWidth);val h=minOf(b.height.roundToInt(),maxHeight)
            check(view.isAttachedToWindow && view.isLaidOut && view.resources.displayMetrics.densityDpi==160)
            check(w>0 && h>0 && x>=0 && y>=0 && x+w<=view.width && y+h<=view.height)
            val frame=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(frame))
                IntArray(w*h).also { pixels ->
                    frame.getPixels(pixels,0,w,x,y,w,h)
                    assertTrue(pixels.all { android.graphics.Color.alpha(it)==255 })
                }
            } finally { frame.recycle() }
        }
    }

    /** Fail closed by presence only. Never read or decrypt any private document. */
    private fun assertPrivateDocumentsAbsent(context: Context) {
        for ((namespace, key) in listOf(
            SharedPreferencesAiStorage.PREFERENCES_NAME to SharedPreferencesAiStorage.SNAPSHOT_KEY,
            "dikora_local" to "journal_entries", "dikora_local" to "saved_places",
            "dikora_local" to "home_region_id_v1", "map_network" to "enabled",
            "dikora_planner" to "plans_v1", "dikora_gear" to "snapshot_v1",
            "dikora_journal_gear" to "outing_gear_v1", "dikora_safety" to "safety_v1",
            "dikora_community" to "community_v1",
            SharedPreferencesWeatherStorage.PREFERENCES_NAME to "weather_v1",
            "dalveter_met_city_pilot" to "weather_v1",
            "dikora_knowledge_catalog" to "catalog_v1", "dikora_knowledge_personal" to "personal_v1"
        )) {
            assertFalse("Expected an unused synthetic document", context.getSharedPreferences(namespace, Context.MODE_PRIVATE).contains(key))
        }
        val journal = context.getDatabasePath("dikora_journal.db")
        assertTrue("No real journal database or sidecar may be opened",
            listOf("", "-wal", "-shm", "-journal").none { suffix -> File(journal.path + suffix).exists() })
        assertTrue("No model or media directory may be created",
            listOf("ai_models", "journal_photos", "places/photos", "gear_photos", "weather/photos", "community_media")
                .none { path -> File(context.filesDir, path).exists() })
    }

    private fun capture(name: String) {
        check(name in setOf("redesign-premium-ai-initial-component-light", "redesign-premium-ai-initial-component-dark"))
        val output = System.getProperty("dalveter.previewDir") ?: return
        val directory = File(output)
        check(directory.isDirectory)
        compose.waitForIdle()
        compose.runOnIdle {
            val view = compose.activity.window.decorView
            check(view.width == 390 && view.height == 844)
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(bitmap))
                val colors = mutableSetOf<Int>()
                for (y in 20 until bitmap.height step 20) for (x in 20 until bitmap.width step 20) colors.add(bitmap.getPixel(x, y))
                check(colors.size >= 6)
                Files.newOutputStream(File(directory, "$name.png").toPath(),
                    StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE).use {
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                }
            } finally { bitmap.recycle() }
        }
    }
}
