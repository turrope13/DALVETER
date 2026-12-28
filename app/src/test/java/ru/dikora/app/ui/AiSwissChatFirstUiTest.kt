package ru.dikora.app.ui

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.CompositionLocalProvider
import kotlin.math.roundToInt
import kotlin.math.abs
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import java.security.MessageDigest
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runners.model.Statement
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
import ru.dikora.app.data.ai.AiConversation
import ru.dikora.app.data.ai.AiMessage
import ru.dikora.app.data.ai.AiMessageRole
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
import ru.dikora.app.ui.theme.*

/** Actual Swiss chat-first UI; synthetic empty or saved local chat, no real model/network or private writes. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi",application=Application::class,fontScale=1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AiSwissChatFirstUiTest {
    private val compose=createAndroidComposeRule<ComponentActivity>()
    private var ownedDb: JournalDatabase?=null
    // Dispose real Compose/ActivityScenario before closing the isolated in-memory DB.
    @get:Rule val rules:RuleChain=RuleChain.outerRule(TestRule{statement,_->object:Statement(){
        override fun evaluate(){try{statement.evaluate()}finally{ownedDb?.close();ownedDb=null}}
    }}).around(compose)
    @Test fun normalEmptyChatFirst()=exercise("normal-empty",390,1f,false)
    @Test @Config(qualifiers="ru-rRU-sw320dp-w320dp-h760dp-mdpi",fontScale=2f)
    fun enlargedEmptyChatFirst()=exercise("large-empty",320,2f,false)
    @Test fun normalSavedChatFirst()=exercise("normal-saved",390,1f,true)
    @Test @Config(qualifiers="ru-rRU-sw320dp-w320dp-h760dp-mdpi",fontScale=2f)
    fun enlargedSavedChatFirst()=exercise("large-saved",320,2f,true)

    private fun exercise(scope:String,widthDp:Int,fontScale:Float,withHistory:Boolean){
        val context = compose.activity.applicationContext
        assertPrivateDocumentsAbsent(context)
        val savedQuestion="Синтетический вопрос"
        val savedAnswer="Синтетический офлайн-ответ."
        val snapshot = if (withHistory) AiSnapshot(conversations=listOf(AiConversation(
            title="Тестовый диалог",createdAt=1L,updatedAt=3L,messages=listOf(
                AiMessage(role=AiMessageRole.USER,text=savedQuestion,createdAt=2L),
                AiMessage(role=AiMessageRole.ASSISTANT,text=savedAnswer,createdAt=3L,
                    evidenceSummary="Онлайн-пилот недоступен · офлайн-ответ DALVETER. Синтетическая проверка.")
            )))) else AiSnapshot()
        assertTrue(!snapshot.preferences.usePersonalData &&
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
        ownedDb = db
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
            val appearance=AppearanceSettings(basePalette=AppearanceBasePalette.SWISS,
                motion=AppearanceMotion.OFF,glassMode=AppearanceGlassMode.FROST,glassIntensity=65,
                cardShape=ru.dikora.app.data.appearance.AppearanceCardShape.ROUNDED,
                density=ru.dikora.app.data.appearance.AppearanceDensity.COMPACT,
                iconStyle=ru.dikora.app.data.appearance.AppearanceIconStyle.OUTLINE)
            val swiss=resolveDalveterSwissPresentation(resolveDalveterAppearanceScheme(appearance,false),appearance)
            var actualWidth=0;var actualFont=0f
            compose.setContent{
                val configuration=LocalConfiguration.current;val density=LocalDensity.current
                SideEffect{actualWidth=configuration.screenWidthDp;actualFont=density.fontScale}
                DikoraAppearanceTheme(darkTheme=false,appearance=appearance){
                    CompositionLocalProvider(LocalDalveterVisualGrammar provides DalveterVisualGrammar.SWISS){
                        AiAssistantScreen(repository,AiLaunchContext(),onBack={callbacks.incrementAndGet()},onOpenSource={callbacks.incrementAndGet()})
                    }
                }
            }
            val question=hasTestTag("dv_ai_question");val send=hasTestTag("dv_ai_send")
            await(question).assertIsDisplayed().assertHeightIsAtLeast(48.dp)
            compose.runOnIdle{assertEquals(widthDp,actualWidth);assertEquals(fontScale,actualFont,0f)}
            compose.onAllNodes(question).assertCountEquals(1)
            compose.onAllNodes(send).assertCountEquals(1)
            compose.onNode(send).assertIsDisplayed().assertIsNotEnabled()
            compose.onNode(question).performTextReplacement("Синтетический черновик")
            touchTarget(compose.onNode(send).assertIsEnabled())
            println("AI_CHAT_FIRST_COMPOSER_OK scope=$scope input1 send1")
            val title=hasText("Помощник") and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)
            val menu=hasTestTag("dv_ai_chat_menu")
            val hidden=listOf("dv_ai_qwen_setup","dv_ai_provider","dv_ai_guide","dv_ai_prompts","dv_ai_vision_status","dv_ai_search_encyclopedia")
            val observed=listOf(compose.onAllNodes(title,useUnmergedTree=true).fetchSemanticsNodes().size,
                compose.onAllNodes(menu).fetchSemanticsNodes().size)+hidden.map{compose.onAllNodesWithTag(it).fetchSemanticsNodes().size}
            println("AI_CHAT_FIRST_LAYOUT scope=$scope counts=${observed.joinToString(",")}")
            assertEquals("AI_CHAT_FIRST_LAYOUT_ONLY $scope",listOf(1,1,0,0,0,0,0,0),observed)
            val heading=compose.onNode(title,useUnmergedTree=true).assertIsDisplayed()
            val layouts=mutableListOf<TextLayoutResult>()
            heading.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(layouts))}
            val layout=layouts.single()
            assertFalse(layout.didOverflowHeight||layout.didOverflowWidth||layout.multiParagraph.didExceedMaxLines)
            assertFalse((0 until layout.lineCount).any(layout::isLineEllipsized))
            assertEquals("Помощник".length,layout.getLineEnd(layout.lineCount-1,visibleEnd=true))
            if (!withHistory) compose.onNodeWithText("Задай вопрос").assertIsDisplayed()
            else {
                compose.onNodeWithText(savedAnswer).assertExists()
                // Explicit provenance of the stored synthetic fallback must remain discoverable.
                compose.onNodeWithText("Офлайн-ответ DALVETER · пилот недоступен").assertExists()
            }
            touchTarget(compose.onNode(menu))
            compose.onNode(menu).performClick()
            await(hasText("Настройки помощника") and hasAnyAncestor(isDialog()))
            // All advanced controls remain available, but not on the conversation surface.
            fun action(tag:String)=compose.onNode(hasTestTag(tag) and hasAnyAncestor(isDialog())).performScrollTo().assertIsDisplayed()
            action("dv_ai_provider").assertHasClickAction()
            action("dv_ai_qwen_setup").assertHasClickAction()
            action("dv_ai_guide").assertHasClickAction()
            action("dv_ai_history").performClick()
            await(hasText("История диалогов · только устройство") and hasAnyAncestor(isDialog()))
            val clear=compose.onNodeWithText("Удалить всю историю").performScrollTo().assertIsDisplayed()
            if (withHistory) {
                clear.assertIsEnabled().performClick()
                await(hasText("Очистить всю историю AI?") and hasAnyAncestor(isDialog()))
                compose.onNodeWithText("Отмена").performClick()
            } else clear.assertIsNotEnabled()
            compose.onNodeWithText("Готово").performClick()
            compose.onNode(menu).performClick()
            action("dv_ai_access").performClick()
            await(hasText("AI · приватность и доступ") and hasAnyAncestor(isDialog()))
            compose.onNodeWithText("Разрешить анализ личных данных").assertExists()
            compose.onNodeWithText("Отмена").performClick()
            compose.onNode(question).assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText,AnnotatedString("Синтетический черновик")))
            compose.onNode(question).performTextReplacement("")
            compose.onNode(send).assertIsNotEnabled()
            compose.runOnIdle{
                assertEquals(0,writes.get());assertEquals(0,privateKnowledgeAccess.get());assertEquals(0,callbacks.get());assertEquals(0,mediaAccess.get())
                assertFalse(db.isOpen);assertPrivateDocumentsAbsent(context)
            }
            println("AI_CHAT_FIRST_PASS scope=$scope privateWrites0 model0 historyAndPrivacy1")
        }finally{
            assertEquals(0,writes.get());assertEquals(0,privateKnowledgeAccess.get());assertEquals(0,callbacks.get());assertEquals(0,mediaAccess.get())
            assertFalse(db.isOpen);assertPrivateDocumentsAbsent(context)
        }
    }
    private fun touchTarget(target: SemanticsNodeInteraction) {
        target.assertIsDisplayed().assertIsEnabled().assertHasClickAction()
        val node=target.fetchSemanticsNode()
        val min=with(node.layoutInfo.density){48.dp.toPx()}
        assertTrue(node.touchBoundsInRoot.width>=min)
        assertTrue(node.touchBoundsInRoot.height>=min)
    }
    private fun await(matcher:SemanticsMatcher):SemanticsNodeInteraction {
        compose.waitUntil(20_000){compose.onAllNodes(matcher).fetchSemanticsNodes().size==1}
        return compose.onNode(matcher)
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

}
