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

/** Actual initial AI screen under explicit Swiss grammar; no model/AI calls or private data writes. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi",application=Application::class,fontScale=1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AiSwissWorkspaceUiTest {
    private val compose=createAndroidComposeRule<ComponentActivity>()
    private var ownedDb: JournalDatabase?=null
    // Dispose real Compose/ActivityScenario before closing the isolated in-memory DB.
    @get:Rule val rules:RuleChain=RuleChain.outerRule(TestRule{statement,_->object:Statement(){
        override fun evaluate(){try{statement.evaluate()}finally{ownedDb?.close();ownedDb=null}}
    }}).around(compose)
    @Test fun swissCanonicalInitialNativeWorkspace()=exercise("normal",true)
    @Test fun swissCanonicalEffectsOffNativePhoto()=exercise("off",true,glass=AppearanceGlassMode.OFF)
    @Test fun swissCanonicalZeroStrengthNativePhoto()=exercise("zero",true,intensity=0)
    @Test @Config(qualifiers="ru-rRU-sw320dp-w320dp-h760dp-mdpi",fontScale=2f)
    fun swissLargeInitialControlsNoPhoto()=exercise("large",false,widthDp=320,fontScale=2f)
    @Test @Config(fontScale=1.2f)
    fun swissMediumInitialControlsNoPhoto()=exercise("medium",false,fontScale=1.2f)
    @Test @Config(qualifiers="ru-rRU-sw390dp-w844dp-h390dp-mdpi")
    fun swissLandscapeInitialControlsNoPhoto()=exercise("landscape",false,widthDp=844)
    @Test fun v2SwissEffectsOffInitialNoPhoto()=exercise("v2-off",false,canonical=false,glass=AppearanceGlassMode.OFF)
    @Test fun v2SwissZeroStrengthInitialNoPhoto()=exercise("v2-zero",false,canonical=false,intensity=0)
    @Test fun legacyInitialControlsStillWork()=exercise("legacy",false,canonical=false,legacy=true)

    private fun exercise(scope:String,positive:Boolean,widthDp:Int=390,fontScale:Float=1f,canonical:Boolean=true,legacy:Boolean=false,
                         glass:AppearanceGlassMode=AppearanceGlassMode.FROST,intensity:Int=65){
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
            val appearance=AppearanceSettings(basePalette=if(canonical)AppearanceBasePalette.SWISS else AppearanceBasePalette.MARBLE_V2,
                motion=AppearanceMotion.OFF,glassMode=glass,glassIntensity=intensity,
                cardShape=ru.dikora.app.data.appearance.AppearanceCardShape.ROUNDED,
                density=ru.dikora.app.data.appearance.AppearanceDensity.COMPACT,
                iconStyle=ru.dikora.app.data.appearance.AppearanceIconStyle.OUTLINE)
            val swiss=resolveDalveterSwissPresentation(resolveDalveterAppearanceScheme(appearance,false),appearance)
            var actualWidth=0;var actualFont=0f
            compose.setContent{
                val configuration=LocalConfiguration.current;val density=LocalDensity.current
                SideEffect{actualWidth=configuration.screenWidthDp;actualFont=density.fontScale}
                DikoraAppearanceTheme(darkTheme=false,appearance=appearance){
                    CompositionLocalProvider(LocalDalveterVisualGrammar provides if(legacy)DalveterVisualGrammar.LEGACY else DalveterVisualGrammar.SWISS){
                        AiAssistantScreen(repository,AiLaunchContext(),onBack={callbacks.incrementAndGet()},onOpenSource={callbacks.incrementAndGet()})
                    }
                }
            }
            val question=hasTestTag("dv_ai_question");val send=hasTestTag("dv_ai_send")
            await(question).assertIsDisplayed().assertHeightIsAtLeast(48.dp)
            compose.runOnIdle{assertEquals(widthDp,actualWidth);assertEquals(fontScale,actualFont,0f)}
            compose.onNode(send).assertIsDisplayed().assertIsNotEnabled()
            compose.onNode(question).performTextReplacement("Синтетический черновик")
            assertEnabledSendTouchTarget(send)
            // The one legacy case retains its original direct controls and checks.
            if(legacy) {
                openGuideWithTouch()
                await(hasText("Справка без сети") and hasAnyAncestor(isDialog()))
                compose.onNodeWithText("Что видно на карте без сети?").assertExists()
                compose.onNodeWithText("Закрыть справку").performClick()
                compose.onNode(question).assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText,AnnotatedString("Синтетический черновик")))
                reveal(hasTestTag("dv_ai_history")).assertTextContains("История (0)").assertHasClickAction().performClick()
                await(hasText("История диалогов · только устройство") and hasAnyAncestor(isDialog()))
                compose.onNodeWithText("Удалить всю историю").assertIsNotEnabled()
                compose.onNodeWithText("Готово").performClick()
                reveal(hasTestTag("dv_ai_access")).assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).assertHasClickAction().performClick()
                await(hasText("AI · приватность и доступ") and hasAnyAncestor(isDialog()))
                compose.onNodeWithText("Разрешить анализ личных данных").assertExists()
                compose.onNodeWithText("Отмена").performClick()
                reveal(hasTestTag("dv_ai_provider")).assertHasClickAction().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
                // No provider/model diagnostic or download is executed in this fixture.
                reveal(hasTestTag("dv_ai_new")).assertHasClickAction().assertIsEnabled()
                val privacy="Личные данные выключены · доступен справочник"
                val privacyNode=reveal(hasText(privacy) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),unmerged=true)
                val ls=mutableListOf<TextLayoutResult>();privacyNode.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(ls))}
                val l=ls.single();assertEquals(privacy,l.layoutInput.text.text);assertFalse(l.didOverflowHeight||l.didOverflowWidth||l.multiParagraph.didExceedMaxLines)
                assertEquals(privacy.length,l.getLineEnd(l.lineCount-1,visibleEnd=true))
                reveal(hasText("Справка работает без сети и модели. Ответы модели могут содержать ошибки."))
                compose.onNode(question).performTextReplacement("")
                compose.onNode(send).assertIsNotEnabled()
                compose.runOnIdle{
                    assertEquals(0,writes.get());assertEquals(0,privateKnowledgeAccess.get());assertEquals(0,callbacks.get());assertEquals(0,mediaAccess.get())
                    assertFalse(db.isOpen);assertPrivateDocumentsAbsent(context)
                }
                println("AI_SWISS_CONTROLS_OK scope=$scope")
                if(!positive){
                    compose.onNodeWithTag("ai-swiss-photo",useUnmergedTree=true).assertDoesNotExist()
                    if(legacy)compose.onNodeWithTag("ai-swiss-workspace",useUnmergedTree=true).assertDoesNotExist()
                    println("AI_SWISS_CONTROL_PASS scope=$scope");return
                }
            }
            // Swiss cases use the compact chat menu, retaining the actual dialogs.
            fun openMenu() {
                val menu=await(hasTestTag("dv_ai_chat_menu")).assertIsDisplayed()
                    .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).assertIsEnabled().assertHasClickAction()
                menu.assert(hasContentDescription("Настройки помощника"))
                menu.performTouchInput { click(center) }
                await(hasText("Настройки помощника") and hasAnyAncestor(isDialog())).assertIsDisplayed()
            }
            fun action(tag:String,label:String):SemanticsNodeInteraction {
                return await(hasTestTag(tag) and hasAnyAncestor(isDialog())).performScrollTo()
                    .assertIsDisplayed().assertTextContains(label).assertIsEnabled().assertHasClickAction()
                    .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            }
            fun closeMenu() {
                await(hasText("Готово") and hasAnyAncestor(isDialog())).performClick()
                compose.onNodeWithText("Настройки помощника").assertDoesNotExist()
            }
            openMenu()
            val guide=action("dv_ai_guide","Офлайн-справка")
            val guideNode=guide.fetchSemanticsNode()
            val minimum=with(guideNode.layoutInfo.density){48.dp.toPx()}
            assertTrue("Offline guide real touch width",guideNode.touchBoundsInRoot.width>=minimum)
            assertTrue("Offline guide real touch height",guideNode.touchBoundsInRoot.height>=minimum)
            guide.performTouchInput { click(center) }
            await(hasText("Справка без сети") and hasAnyAncestor(isDialog()))
            compose.onNodeWithText("Что видно на карте без сети?").assertExists()
            compose.onNodeWithText("Закрыть справку").performClick()
            compose.onNode(question).assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText,AnnotatedString("Синтетический черновик")))
            openMenu()
            action("dv_ai_history","История (0)").performTouchInput { click(center) }
            await(hasText("История диалогов · только устройство") and hasAnyAncestor(isDialog()))
            compose.onNodeWithText("Удалить всю историю").assertIsNotEnabled()
            compose.onNodeWithText("Готово").performClick()
            openMenu()
            action("dv_ai_access","Приватность").performTouchInput { click(center) }
            await(hasText("AI · приватность и доступ") and hasAnyAncestor(isDialog()))
            compose.onNodeWithText("Разрешить анализ личных данных").assertExists()
            compose.onNodeWithText("Отмена").performClick()
            openMenu()
            action("dv_ai_provider","Дополнительно: другие подключения")
            action("dv_ai_new","Новый диалог")
            // No provider/model diagnostic, download, new conversation or send.
            val privacy="Личные данные выключены · доступен справочник"
            val privacyNode=compose.onNode(hasText(privacy) and hasAnyAncestor(isDialog()) and
                SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),useUnmergedTree=true)
                .performScrollTo().assertIsDisplayed()
            val ls=mutableListOf<TextLayoutResult>();privacyNode.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(ls))}
            val l=ls.single()
            val n=l.lineCount
            val visibleEnd=l.getLineEnd(n-1,visibleEnd=true)
            val bounds=privacyNode.fetchSemanticsNode().boundsInRoot
            val overflowHeight=l.didOverflowHeight
            val overflowWidth=l.didOverflowWidth
            val overflowLines=l.multiParagraph.didExceedMaxLines
            // Only fixed fixture geometry/boolean metrics. Never print answer text, user data or bitmap.
            println("AI_PRIVACY_LAYOUT scope=$scope textEqual=${if(privacy==l.layoutInput.text.text)1 else 0} height=${if(overflowHeight)1 else 0} width=${if(overflowWidth)1 else 0} maxLines=${if(overflowLines)1 else 0} n=$n visibleEnd=$visibleEnd expectedEnd=${privacy.length}")
            println("AI_PRIVACY_GEOMETRY scope=$scope sizeW=${l.size.width} sizeH=${l.size.height} paraW=${l.multiParagraph.width} paraH=${l.multiParagraph.height} maxW=${l.layoutInput.constraints.maxWidth} maxH=${l.layoutInput.constraints.maxHeight} lastBottom=${l.getLineBottom(n-1)} maxRight=${(0 until n).maxOf{l.getLineRight(it)}} minLeft=${(0 until n).minOf{l.getLineLeft(it)}} boundsW=${bounds.width} boundsH=${bounds.height} fontScale=$fontScale")
            assertEquals("AI_PRIVACY_TEXT_EQUAL",privacy,l.layoutInput.text.text)
            assertFalse("AI_PRIVACY_HEIGHT_OVERFLOW",overflowHeight)
            assertFalse("AI_PRIVACY_WIDTH_OVERFLOW",overflowWidth)
            assertFalse("AI_PRIVACY_MAXLINES_OVERFLOW",overflowLines)
            assertEquals("AI_PRIVACY_VISIBLE_END",privacy.length,visibleEnd)
            closeMenu()
            compose.onNode(question).assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText,AnnotatedString("Синтетический черновик")))
            // Actual offline/model limitations are visible in the compact empty-chat body.
            val warning="Ответы могут содержать ошибки. Без сети доступна офлайн-справка."
            val warningNode=reveal(hasText(warning) and hasAnyAncestor(hasTestTag("ai-swiss-chat-empty")) and
                SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),unmerged=true)
            val warningLayouts=mutableListOf<TextLayoutResult>()
            warningNode.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(warningLayouts))}
            val w=warningLayouts.single()
            val wn=w.lineCount
            val we=w.getLineEnd(wn-1,visibleEnd=true)
            val wb=warningNode.fetchSemanticsNode().boundsInRoot
            val wh=w.didOverflowHeight;val ww=w.didOverflowWidth;val wm=w.multiParagraph.didExceedMaxLines
            println("AI_WARNING_LAYOUT scope=$scope textEqual=${if(warning==w.layoutInput.text.text)1 else 0} height=${if(wh)1 else 0} width=${if(ww)1 else 0} maxLines=${if(wm)1 else 0} n=$wn visibleEnd=$we expectedEnd=${warning.length}")
            println("AI_WARNING_GEOMETRY scope=$scope sizeW=${w.size.width} sizeH=${w.size.height} paraW=${w.multiParagraph.width} paraH=${w.multiParagraph.height} maxW=${w.layoutInput.constraints.maxWidth} maxH=${w.layoutInput.constraints.maxHeight} lastBottom=${w.getLineBottom(wn-1)} maxRight=${(0 until wn).maxOf{w.getLineRight(it)}} minLeft=${(0 until wn).minOf{w.getLineLeft(it)}} boundsW=${wb.width} boundsH=${wb.height} fontScale=$fontScale")
            assertEquals("AI_WARNING_TEXT_EQUAL",warning,w.layoutInput.text.text)
            assertFalse("AI_WARNING_HEIGHT_OVERFLOW",wh)
            assertFalse("AI_WARNING_WIDTH_OVERFLOW",ww)
            assertFalse("AI_WARNING_MAXLINES_OVERFLOW",wm)
            assertEquals("AI_WARNING_VISIBLE_END",warning.length,we)
            compose.onNode(question).performTextReplacement("")
            compose.onNode(send).assertIsNotEnabled()
            compose.runOnIdle{
                assertEquals(0,writes.get());assertEquals(0,privateKnowledgeAccess.get());assertEquals(0,callbacks.get());assertEquals(0,mediaAccess.get())
                assertFalse(db.isOpen);assertPrivateDocumentsAbsent(context)
            }
            println("AI_SWISS_CONTROLS_OK scope=$scope")
            // Recognition is the existing read-only evidence dialog, never a photo/inference action.
            openMenu()
            action("dv_ai_vision_status","Распознавание · статус функции").performTouchInput { click(center) }
            await(hasText("AI Vision · Техническая оценка") and hasAnyAncestor(isDialog()))
            compose.onNodeWithText("Текущий статус: Текстовая модель Qwen2.5-0.5B не содержит весов",substring=true).assertExists()
            compose.onNodeWithText("Понятно").performClick()
            println("AI_SWISS_VISION_STATUS_OK scope=$scope")
            compose.onNodeWithTag("ai-swiss-chat-empty",useUnmergedTree=true).assertIsDisplayed()
            compose.onNodeWithTag("ai-swiss-photo",useUnmergedTree=true).assertDoesNotExist()
            compose.onNodeWithTag("ai-swiss-intro",useUnmergedTree=true).assertDoesNotExist()
            val heading=compose.onNode(hasText("Помощник") and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),useUnmergedTree=true).assertIsDisplayed()
            val title=mutableListOf<TextLayoutResult>();heading.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(title))}
            val t=title.single()
            assertEquals("Помощник",t.layoutInput.text.text)
            assertEquals(if(fontScale>=1.3f)18.sp else 27.sp,t.layoutInput.style.fontSize)
            assertEquals(FontWeight(780),t.layoutInput.style.fontWeight)
            assertEquals(swiss.ink,t.layoutInput.style.color)
            assertTrue(dalveterSwissContrast(t.layoutInput.style.color,swiss.canvas)>=4.5f)
            assertFalse(t.didOverflowHeight||t.didOverflowWidth||t.multiParagraph.didExceedMaxLines)
            assertEquals("Помощник".length,t.getLineEnd(t.lineCount-1,visibleEnd=true))
            val menu=compose.onNodeWithTag("dv_ai_chat_menu").assertIsDisplayed().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            val hb=heading.getUnclippedBoundsInRoot();val mb=menu.getUnclippedBoundsInRoot()
            assertTrue(hb.right.value<=mb.left.value+1f)
            if(positive) {
                val b=menu.fetchSemanticsNode().boundsInWindow
                val colors=compose.runOnIdle {
                    val view=compose.activity.window.decorView;val origin=IntArray(2);view.getLocationInWindow(origin)
                    val frame=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
                    try {
                        view.draw(Canvas(frame))
                        listOf(.25f,.75f).map { f ->
                            val x=frame.width-3;val y=(b.top+b.height*f-origin[1]).roundToInt()
                            assertTrue(y in 0 until frame.height);frame.getPixel(x,y)
                        }
                    } finally { frame.recycle() }
                }
                assertTrue(colors.all { android.graphics.Color.alpha(it)==255 &&
                    distance(it,swiss.canvas.toArgb())<=6 && dalveterSwissContrast(t.layoutInput.style.color,Color(it))>=4.5f })
            }
            // Original authored asset remains independently verified, not rendered.
            val path="images/dalveter/themes-v2/taiga.webp"
            val hash=MessageDigest.getInstance("SHA-256").digest(context.assets.open(path).use{it.readBytes()}).joinToString(""){"%02x".format(it)}
            assertEquals("6fd18749cdd1153ca7a4ed63e51b6602bcacd222db904a4e9f22c90b39beac17",hash)
            println("AI_SWISS_COMPACT_REBASE_OK scope=$scope menus=5 guide=1 history=1 privacy=1 controls=2 vision=1 warning=1 noPhoto=1 assetHash=1 nativeCanvas=${if(positive)1 else 0} noWrites=1")
        }finally{
            assertEquals(0,writes.get());assertEquals(0,privateKnowledgeAccess.get());assertEquals(0,callbacks.get());assertEquals(0,mediaAccess.get())
            assertFalse(db.isOpen);assertPrivateDocumentsAbsent(context)
        }
    }
    private fun assertEnabledSendTouchTarget(matcher: SemanticsMatcher) {
        val target = compose.onNode(matcher).assertIsDisplayed().assertIsEnabled().assertHasClickAction()
        val node = target.fetchSemanticsNode()
        val bounds = node.touchBoundsInRoot
        val minTouch = with(node.layoutInfo.density) { 48.dp.toPx() }
        assertTrue("Send touch target width must be at least 48dp", bounds.width >= minTouch)
        assertTrue("Send touch target height must be at least 48dp", bounds.height >= minTouch)
    }

    private fun openGuideWithTouch() {
        val target = reveal(hasTestTag("dv_ai_guide"))
        target.assertTextContains("Офлайн-справка").assertIsEnabled().assertHasClickAction()
        val node = target.fetchSemanticsNode()
        val bounds = node.touchBoundsInRoot
        val minimum = with(node.layoutInfo.density) { 48.dp.toPx() }
        assertTrue("Offline guide touch target width must be at least 48dp", bounds.width >= minimum)
        assertTrue("Offline guide touch target height must be at least 48dp", bounds.height >= minimum)
        target.performTouchInput { click(center) }
    }

    private fun await(matcher:SemanticsMatcher):SemanticsNodeInteraction{
        compose.waitUntil(20_000){compose.onAllNodes(matcher).fetchSemanticsNodes().size==1};return compose.onNode(matcher)
    }
    private fun reveal(matcher:SemanticsMatcher,unmerged:Boolean=false):SemanticsNodeInteraction{
        val node=compose.onNode(matcher,useUnmergedTree=unmerged)
        if(compose.onAllNodes(matcher and hasAnyAncestor(hasScrollAction()),useUnmergedTree=unmerged).fetchSemanticsNodes().size==1)node.performScrollTo()
        return node.assertIsDisplayed()
    }
    private fun distance(a:Int,b:Int)=listOf(16,8,0).sumOf{shift->abs(((a shr shift) and 255)-((b shr shift) and 255))}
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
