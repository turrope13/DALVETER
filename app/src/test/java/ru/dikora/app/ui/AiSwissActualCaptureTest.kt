package ru.dikora.app.ui

import android.app.Application
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.core.app.ActivityOptionsCompat
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.nio.file.Files
import java.nio.file.StandardOpenOption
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
import org.junit.Assert.assertSame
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

/** Actual standalone production AI first viewport under Swiss theme; no model/AI calls, user text, or private-data access. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi",application=Application::class,fontScale=1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AiSwissActualCaptureTest {
    private val compose=createAndroidComposeRule<ComponentActivity>()
    private var ownedDb: JournalDatabase?=null
    // Dispose real Compose/ActivityScenario before closing the isolated in-memory DB.
    @get:Rule val rules:RuleChain=RuleChain.outerRule(TestRule{statement,_->object:Statement(){
        override fun evaluate(){try{statement.evaluate()}finally{ownedDb?.close();ownedDb=null}}
    }}).around(compose)
    @Test fun actualEmptySwissAiGuestNativeFrame() {
        val context = compose.activity.applicationContext
        assertTrue(context.javaClass==Application::class.java&&context===RuntimeEnvironment.getApplication())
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
        val blockedLaunches=AtomicInteger()
        val picker=NeverLaunchPicker(blockedLaunches)
        val app=context as Application
        val activityLaunchBefore=shadowOf(app).peekNextStartedActivity()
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
        var primaryFailure:Throwable?=null
        fun sensitiveCountersZero() {
            assertEquals("AI_CAPTURE_AI_WRITE",0,writes.get())
            assertEquals("AI_CAPTURE_PRIVATE_KNOWLEDGE",0,privateKnowledgeAccess.get())
            assertEquals("AI_CAPTURE_CALLBACK",0,callbacks.get())
            assertEquals("AI_CAPTURE_MEDIA",0,mediaAccess.get())
            assertEquals("AI_CAPTURE_LAUNCH",0,blockedLaunches.get())
        }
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
                motion=AppearanceMotion.OFF,glassMode=AppearanceGlassMode.OFF,glassIntensity=65,
                cardShape=ru.dikora.app.data.appearance.AppearanceCardShape.ROUNDED,
                density=ru.dikora.app.data.appearance.AppearanceDensity.COMPACT,
                iconStyle=ru.dikora.app.data.appearance.AppearanceIconStyle.OUTLINE)
            val swiss=resolveDalveterSwissPresentation(resolveDalveterAppearanceScheme(appearance,false),appearance)
            fun privacyGuard() {
                assertTrue(snapshot.conversations.isEmpty()&&!snapshot.preferences.usePersonalData&&
                    snapshot.preferences.enabledModules.isEmpty()&&!snapshot.preferences.isCloudConsentGranted&&snapshot.preferences.userCloudApiKey.isEmpty())
                sensitiveCountersZero()
                // Initial local insights intentionally consume the bundled PUBLIC catalogue even when personal data is disabled.
                // Its cache is this fixture's in-memory AtomicReference only, never personal reading records.
                assertFalse(db.isOpen);assertPrivateDocumentsAbsent(context)
                assertSame("No external activity launch",activityLaunchBefore,shadowOf(app).peekNextStartedActivity())
            }
            privacyGuard()
            var actualWidth=0;var actualHeight=0;var actualFont=0f;var actualDensity=0f
            compose.setContent{
                val configuration=LocalConfiguration.current;val density=LocalDensity.current
                SideEffect{actualWidth=configuration.screenWidthDp;actualHeight=configuration.screenHeightDp;actualFont=density.fontScale;actualDensity=density.density}
                CompositionLocalProvider(LocalActivityResultRegistryOwner provides picker) {
                    DikoraAppearanceTheme(darkTheme=false,appearance=appearance){
                        CompositionLocalProvider(LocalDalveterVisualGrammar provides DalveterVisualGrammar.SWISS){
                            AiAssistantScreen(repository,AiLaunchContext(),onBack={callbacks.incrementAndGet()},onOpenSource={callbacks.incrementAndGet()})
                        }
                    }
                }
            }
            val question=hasTestTag("dv_ai_question");val send=hasTestTag("dv_ai_send")
            compose.waitUntil(20_000){compose.onAllNodes(question).fetchSemanticsNodes().size==1&&
                compose.onAllNodesWithTag("ai-swiss-workspace",useUnmergedTree=true).fetchSemanticsNodes().size==1}
            // No typing, scroll, guide/privacy/recognition/provider action or submit before screenshot.
            compose.onNode(question).assertIsDisplayed().assertHeightIsAtLeast(48.dp)
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText,AnnotatedString("")))
            compose.onNode(send).assertIsDisplayed().assertIsNotEnabled()
            compose.onNodeWithTag("dv_ai_new").assertIsDisplayed().assertHasClickAction().assertIsEnabled()
            val vision=compose.onNodeWithTag("dv_ai_vision_status").assertIsDisplayed().assertTextContains("Статус функции · фото пока недоступно").assertHasClickAction()
            assertTrue("Actual recognition status has no photo picker",vision.fetchSemanticsNode().touchBoundsInRoot.height>=48f)
            val history=compose.onNodeWithTag("dv_ai_history").assertIsDisplayed().assertTextContains("История (0)").assertHasClickAction()
            val rb=history.getUnclippedBoundsInRoot()
            assertTrue(abs((rb.right-rb.left).value-354f)<=1f&&(rb.bottom-rb.top).value>=64f)
            compose.onNodeWithTag("dv_ai_access").assertExists().assertHasClickAction()
            compose.onNodeWithTag("dv_ai_guide").assertExists().assertHasClickAction()
            compose.onNodeWithTag("dv_ai_provider").assertExists().assertHasClickAction()
            compose.onNodeWithText("Справка работает без сети и модели. Ответы модели могут содержать ошибки.").assertIsDisplayed()
            compose.onNodeWithText("Личные данные выключены · доступен справочник",useUnmergedTree=true).assertExists()
            compose.onNodeWithText("AI Vision · Техническая оценка").assertDoesNotExist()
            val heading=compose.onNode(hasText("ИИ-помощник") and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),useUnmergedTree=true).assertIsDisplayed()
            val title=mutableListOf<TextLayoutResult>();heading.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(title))}
            val t=title.single()
            assertTrue(t.layoutInput.style.fontSize==31.sp&&t.layoutInput.style.fontWeight==FontWeight(780)&&
                !t.didOverflowHeight&&!t.didOverflowWidth&&t.getLineEnd(t.lineCount-1,visibleEnd=true)=="ИИ-помощник".length)
            val path="images/dalveter/themes-v2/taiga.webp";val key=DikoraAssetBitmapCache.key(path,384)
            val hash=MessageDigest.getInstance("SHA-256").digest(context.assets.open(path).use{it.readBytes()}).joinToString(""){"%02x".format(it)}
            assertEquals("6fd18749cdd1153ca7a4ed63e51b6602bcacd222db904a4e9f22c90b39beac17",hash)
            val photo=compose.onNodeWithTag("ai-swiss-photo",useUnmergedTree=true).assertIsDisplayed().assertWidthIsEqualTo(390.dp).assertHeightIsEqualTo(146.dp)
                .assertHasNoClickAction().assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription).not())
            compose.waitUntil(20_000){DikoraAssetBitmapCache.get(key)?.let{!it.isRecycled&&it.width>0&&it.height>0}==true}
            // Public catalogue is expected by AiContextGateway.read; wait for its real bundled load into synthetic memory.
            compose.waitUntil(20_000){catalogLoads.get()>0&&inMemoryCatalog.get()!=null}
            compose.waitForIdle()
            val source=requireNotNull(DikoraAssetBitmapCache.get(key));val b=photo.fetchSemanticsNode().boundsInWindow
            val historyBounds=history.fetchSemanticsNode().boundsInWindow
            compose.runOnIdle {
                assertEquals(390,actualWidth);assertEquals(844,actualHeight)
                assertEquals(1f,actualFont,0f);assertEquals(1f,actualDensity,0f)
                assertTrue(reads.get()>0);assertTrue(catalogLoads.get()>0&&inMemoryCatalog.get()!=null);privacyGuard()
                val view=compose.activity.window.decorView;val origin=IntArray(2);view.getLocationInWindow(origin)
                check(view.isAttachedToWindow&&view.isLaidOut&&view.width==390&&view.height==844)
                val frame=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
                try {
                    view.draw(Canvas(frame));var matching=0;var total=0
                    val scale=maxOf(390f/source.width,146f/source.height)
                    // Original accepted 15 native crop samples and 75% threshold, same frame as PNG.
                    for(x in listOf(50,120,195,270,340))for(y in listOf(36,73,109)){
                        val sx=((x-195f)/scale+source.width/2f).roundToInt();val sy=((y-73f)/scale+source.height/2f).roundToInt()
                        val dx=(b.left-origin[0]+x).roundToInt();val dy=(b.top-origin[1]+y).roundToInt()
                        assertTrue(dx in 0 until frame.width&&dy in 0 until frame.height)
                        val pixel=frame.getPixel(dx,dy);assertEquals(255,android.graphics.Color.alpha(pixel))
                        val delta=(-2..2).minOf{ox->(-2..2).minOf{oy->distance(pixel,
                            source.getPixel((sx+ox).coerceIn(0,source.width-1),(sy+oy).coerceIn(0,source.height-1)))}}
                        if(delta<=55)matching++;total++
                    }
                    assertTrue("Actual original decorative photo crop",total==15&&matching*4>=total*3)
                    // Same native row panel/contrast proof as accepted Swiss cases.
                    for(f in listOf(.17f,.82f)) {
                        val x=(historyBounds.right-origin[0]-3f).roundToInt();val y=(historyBounds.top-origin[1]+historyBounds.height*f).roundToInt()
                        assertTrue(x in 0 until frame.width&&y in 0 until frame.height)
                        val pixel=frame.getPixel(x,y)
                        assertTrue(distance(pixel,swiss.panel.toArgb())<=6&&dalveterSwissContrast(swiss.ink,Color(pixel))>=4.5f)
                    }
                    println("SWISS_AI_CAPTURE_NATIVE_PHOTO_OK samples=15 matched=$matching")
                    privacyGuard()
                    val target=File(requireNotNull(System.getProperty("dalveter.previewDir")))
                    check(target.isDirectory&&target.listFiles()?.isEmpty()==true)
                    Files.newOutputStream(File(target,"swiss-ai-guest.png").toPath(),StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE)
                        .use { check(frame.compress(Bitmap.CompressFormat.PNG,100,it)) }
                } finally { frame.recycle() }
                privacyGuard()
            }
            println("SWISS_AI_CAPTURE_VERIFIED conversations=0 writes=0 personalReads=0 publicCatalog=true media=0 launches=0 callbacks=0 modelProvider=false")
        }catch(failure:Throwable){
            primaryFailure=failure
            throw failure
        }finally{
            try {
                sensitiveCountersZero()
                assertFalse(db.isOpen);assertPrivateDocumentsAbsent(context)
                assertSame("No external activity launch",activityLaunchBefore,shadowOf(app).peekNextStartedActivity())
            } catch(cleanup:Throwable) {
                val primary=primaryFailure
                if(primary==null) throw cleanup
                if(primary!==cleanup) primary.addSuppressed(cleanup)
            }
        }
    }
    private class NeverLaunchPicker(private val launches:AtomicInteger):ActivityResultRegistry(),ActivityResultRegistryOwner {
        override val activityResultRegistry:ActivityResultRegistry get()=this
        override fun <I,O> onLaunch(requestCode:Int,contract:ActivityResultContract<I,O>,input:I,options:ActivityOptionsCompat?) {
            launches.incrementAndGet();error("Capture never launches a picker or external activity")
        }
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
