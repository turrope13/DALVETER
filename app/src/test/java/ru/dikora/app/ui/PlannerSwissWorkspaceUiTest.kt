package ru.dikora.app.ui

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlin.math.roundToInt
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.InternalPlacePhotoStorage
import ru.dikora.app.data.LocalPlaceRepository
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.appearance.*
import ru.dikora.app.data.gear.GearRepository
import ru.dikora.app.data.gear.InternalGearPhotoStorage
import ru.dikora.app.data.gear.SharedPreferencesGearStorage
import ru.dikora.app.data.knowledge.KnowledgeCatalog
import ru.dikora.app.data.knowledge.KnowledgeCatalogLoadResult
import ru.dikora.app.data.knowledge.KnowledgeCatalogProvider
import ru.dikora.app.data.knowledge.KnowledgeCatalogStorage
import ru.dikora.app.data.knowledge.KnowledgeRepository
import ru.dikora.app.data.knowledge.KnowledgeWriteResult
import ru.dikora.app.data.knowledge.SharedPreferencesKnowledgePersonalStorage
import ru.dikora.app.data.planner.*
import ru.dikora.app.data.safety.SafetyRepository
import ru.dikora.app.data.safety.SharedPreferencesSafetyStorage
import ru.dikora.app.ui.screens.PlannerScreen
import ru.dikora.app.ui.theme.*

/** Actual public workspace + actual create/cancel dialog with synthetic empty persistent state. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="ru-rRU-w390dp-h844dp-mdpi",application=Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlannerSwissWorkspaceUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val writes=AtomicInteger();private val backs=AtomicInteger();private val starts=AtomicInteger()
    private val create=hasText("Создать план") and hasClickAction()
    private val search=hasText("Название, место, цели или заметки") and hasSetTextAction()
    private val name=hasText("Название *") and hasSetTextAction()
    private val selector=hasTestTag("planner-section-trigger")
    @Test fun swissWorkspaceNativeHeroAndCreateGeometry()=verify(true,"normal")
    @Test @Config(qualifiers="ru-rRU-w320dp-h760dp-mdpi")
    fun swissWorkspaceDoubleFontControls()=verify(false,"large",320,760,2f)
    @Test fun swissWorkspaceMediumFontControls()=verify(false,"medium",font=1.2f)
    @Test @Config(qualifiers="ru-rRU-w844dp-h390dp-mdpi")
    fun swissWorkspaceLandscapeControls()=verify(false,"landscape",844,390)
    @Test fun swissWorkspaceEffectsOffCanonicalPhoto()=verify(true,"off",glass=AppearanceGlassMode.OFF)
    @Test fun swissWorkspaceZeroStrengthCanonicalPhoto()=verify(true,"zero",intensity=0)
    @Test fun v2WorkspaceEffectsOffNoPhoto()=verify(false,"v2-off",glass=AppearanceGlassMode.OFF,canonical=false)
    @Test fun v2WorkspaceZeroStrengthNoPhoto()=verify(false,"v2-zero",intensity=0,canonical=false)
    @Test fun legacyWorkspaceControlsStillWork()=verify(false,"legacy",legacy=true)

    private fun verify(positive:Boolean,scope:String,width:Int=390,height:Int=844,font:Float=1f,
                       glass:AppearanceGlassMode=AppearanceGlassMode.FROST,intensity:Int=65,legacy:Boolean=false,canonical:Boolean=true){
        val context=compose.activity.applicationContext
        val storage=object:PlannerStorage{
            override fun load()=PlannerLoadResult.Success(emptyList())
            override fun update(transform:(List<PlannerPlan>)->List<PlannerPlan>):PlannerUpdateResult {
                writes.incrementAndGet();return PlannerUpdateResult.Rejected("Unexpected fixture write")
            }
        }
        val repository=PlannerRepository(storage)
        val places=LocalPlaceRepository(LocalStore(context), InternalPlacePhotoStorage(context))
        val gear=GearRepository(SharedPreferencesGearStorage(context), InternalGearPhotoStorage(context))
        val preparation=PlannerGearPreparationStore(context);val links=PlannerTripLinksStore(context)
        val safety=SafetyRepository(SharedPreferencesSafetyStorage(context));val favorites=PlannerFavoriteStore(context)
        val knowledge=KnowledgeRepository(object:KnowledgeCatalogStorage{
            override fun load()=KnowledgeCatalogLoadResult.Success(null)
            override fun replace(catalog:KnowledgeCatalog):KnowledgeWriteResult=KnowledgeWriteResult.Updated
        },SharedPreferencesKnowledgePersonalStorage(context),KnowledgeCatalogProvider{
            Result.failure(IllegalStateException("Synthetic catalogue unavailable"))})
        val settings=AppearanceSettings(basePalette=if(legacy || !canonical)AppearanceBasePalette.MARBLE_V2 else AppearanceBasePalette.SWISS,
            iconStyle=AppearanceIconStyle.OUTLINE,glassMode=glass,glassIntensity=intensity,
            cardShape=AppearanceCardShape.ROUNDED,density=AppearanceDensity.COMPACT,motion=AppearanceMotion.OFF)
        val swiss=resolveDalveterSwissPresentation(resolveDalveterAppearanceScheme(settings,false),settings)
        compose.setContent{
            CompositionLocalProvider(LocalDensity provides Density(1f,font)){
                DikoraAppearanceTheme(darkTheme=false,appearance=settings){
                    CompositionLocalProvider(LocalDalveterVisualGrammar provides if(legacy)DalveterVisualGrammar.LEGACY else DalveterVisualGrammar.SWISS){
                        Box(Modifier.size(width.dp,height.dp)){
                            PlannerScreen(repository,places,gear,preparation,links,safety,knowledge,favorites,emptyList(),
                                onBack={backs.incrementAndGet()},onStartOuting={starts.incrementAndGet()})
                        }
                    }
                }
            }
        }
        compose.waitUntil(20_000){compose.onAllNodes(create and isEnabled()).fetchSemanticsNodes().size==1}
        compose.onAllNodes(create).assertCountEquals(1)
        reveal(selector).assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithTag("planner-section-option-ALL").assertExists().performClick()
        reveal(selector).assertTextContains("Раздел:", substring=true)
        reveal(search).assertHeightIsAtLeast(48.dp).performTextReplacement("Синтетический запрос")
        reveal(search).assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText,AnnotatedString("Синтетический запрос")))
        reveal(search).performTextReplacement("")
        reveal(search).assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText,AnnotatedString(""))).performImeAction()
        reveal(search).assertIsNotFocused()
        println("PLANNER_SWISS_SEARCH_IME_DONE scope=$scope")
        reveal(create).assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).performClick()
        compose.waitUntil(10_000){compose.onAllNodes(name).fetchSemanticsNodes().size==1}
        compose.onNodeWithText("Новый план").assertExists()
        reveal(name).performTextReplacement("Синтетический черновик")
        compose.onNode(name).assertTextContains("Синтетический черновик")
        compose.onNodeWithText("Отмена").performClick()
        compose.waitUntil(10_000){compose.onAllNodes(name).fetchSemanticsNodes().isEmpty()}
        compose.onAllNodes(create).assertCountEquals(1)
        val back=hasContentDescription("Назад") and hasClickAction()
        reveal(back).assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(1,backs.get());assertEquals(0,starts.get());assertEquals(0,writes.get())
        assertTrue((storage.load() as PlannerLoadResult.Success).plans.isEmpty())
        println("PLANNER_SWISS_CONTROLS_OK scope=$scope")
        if(!positive){
            val actualHeading=listOf("Планировщик","План").map{hasText(it) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)}
                .single{compose.onAllNodes(it,useUnmergedTree=true).fetchSemanticsNodes().size==1}
            val textNode=compose.onNode(actualHeading,useUnmergedTree=true)
            if(compose.onAllNodes(actualHeading and hasAnyAncestor(hasScrollAction()),useUnmergedTree=true).fetchSemanticsNodes().size==1)textNode.performScrollTo()
            val layouts=mutableListOf<TextLayoutResult>();textNode.assertIsDisplayed().performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(layouts))}
            val t=layouts.single();assertEquals(font,t.layoutInput.density.fontScale,0f)
            val lineLeft=(0 until t.lineCount).minOf { t.getLineLeft(it) }
            val lineRight=(0 until t.lineCount).maxOf { t.getLineRight(it) }
            val lineTop=(0 until t.lineCount).minOf { t.getLineTop(it) }
            val lineBottom=(0 until t.lineCount).maxOf { t.getLineBottom(it) }
            val glyphs=t.layoutInput.text.text.indices.filter { !t.layoutInput.text.text[it].isWhitespace() }.map { t.getBoundingBox(it) }
            val visible=textNode.getBoundsInRoot();val full=textNode.getUnclippedBoundsInRoot()
            println("PLANNER_SWISS_HEADING_DIAG scope=$scope ow=${t.didOverflowWidth} oh=${t.didOverflowHeight} max=${t.multiParagraph.didExceedMaxLines} ell=${(0 until t.lineCount).any(t::isLineEllipsized)} " +
                "w=${t.size.width} h=${t.size.height} paragraphW=${t.multiParagraph.width.roundToInt()} paragraphH=${t.multiParagraph.height.roundToInt()} lines=${t.lineCount} visibleEnd=${t.getLineEnd(t.lineCount-1,visibleEnd=true)} length=${t.layoutInput.text.length} " +
                "lineL=${lineLeft.roundToInt()} lineR=${lineRight.roundToInt()} lineT=${lineTop.roundToInt()} lineB=${lineBottom.roundToInt()} " +
                "glyphL=${glyphs.minOf{it.left}.roundToInt()} glyphR=${glyphs.maxOf{it.right}.roundToInt()} glyphT=${glyphs.minOf{it.top}.roundToInt()} glyphB=${glyphs.maxOf{it.bottom}.roundToInt()} " +
                "visibleW=${(visible.right-visible.left).value.roundToInt()} visibleH=${(visible.bottom-visible.top).value.roundToInt()} fullW=${(full.right-full.left).value.roundToInt()} fullH=${(full.bottom-full.top).value.roundToInt()}")
            assertFalse(t.didOverflowHeight || t.didOverflowWidth || t.multiParagraph.didExceedMaxLines || (0 until t.lineCount).any(t::isLineEllipsized))
            assertEquals(t.layoutInput.text.length,t.getLineEnd(t.lineCount-1,visibleEnd=true))
            compose.onNodeWithTag("planner-swiss-photo",useUnmergedTree=true).assertDoesNotExist()
            if(legacy)compose.onNodeWithTag("planner-swiss-intro",useUnmergedTree=true).assertDoesNotExist()
            println("PLANNER_SWISS_CONTROL_PASS scope=$scope")
            return
        }
        val button=reveal(create).assertIsEnabled()
        val b=button.getUnclippedBoundsInRoot();val section=compose.onNode(selector).getUnclippedBoundsInRoot()
        val geometry=abs((b.right-b.left).value-354f)<=1f && (b.bottom-b.top).value>=53f && b.bottom<=section.top
        val pixels=sample(button)
        val paint=pixels.all{distance(it,swiss.actionFill.toArgb())<=6 && dalveterSwissContrast(swiss.actionInk,Color(it))>=4.5f}
        val titleMatcher=hasText("Планировщик") and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)
        val layout=if(compose.onAllNodes(titleMatcher,useUnmergedTree=true).fetchSemanticsNodes().size==1) {
            val node=compose.onNode(titleMatcher,useUnmergedTree=true)
            val ls=mutableListOf<TextLayoutResult>();node.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(ls))};ls.single()
        }else null
        val typography=layout?.let{it.layoutInput.style.fontSize==31.sp && it.layoutInput.style.fontWeight==FontWeight(780) &&
            !it.didOverflowHeight && !it.didOverflowWidth && it.getLineEnd(it.lineCount-1,visibleEnd=true)=="Планировщик".length}==true
        assertTrue("PLANNER_SWISS_REQUIRED scope=$scope geometry=$geometry paint=$paint typography=$typography",geometry&&paint&&typography)
        compose.onNodeWithTag("planner-swiss-intro",useUnmergedTree=true).assertExists()
        compose.onNodeWithTag("planner-v2-photo",useUnmergedTree=true).assertDoesNotExist()
        proofPhoto(context)
        assertEquals(0,writes.get())
        println("PLANNER_SWISS_NATIVE_PASS scope=$scope")
    }
    private fun reveal(matcher:SemanticsMatcher):SemanticsNodeInteraction{
        val node=compose.onNode(matcher)
        if(compose.onAllNodes(matcher and hasAnyAncestor(hasScrollAction())).fetchSemanticsNodes().size==1)node.performScrollTo()
        return node.assertIsDisplayed()
    }
    private fun sample(node:SemanticsNodeInteraction):List<Int>{
        val b=node.fetchSemanticsNode().boundsInWindow
        return compose.runOnIdle {
            val view=compose.activity.window.decorView;val origin=IntArray(2);view.getLocationInWindow(origin)
            val frame=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try{view.draw(Canvas(frame));listOf(.28f,.5f,.72f).map{f->
                val x=(b.left-origin[0]+5f).roundToInt();val y=(b.top-origin[1]+b.height*f).roundToInt()
                assertTrue(x in 0 until frame.width&&y in 0 until frame.height);frame.getPixel(x,y)}}finally{frame.recycle()}
        }
    }
    private fun proofPhoto(context:Context){
        val path="images/planner_hero.jpg";val key=DikoraAssetBitmapCache.key(path,780)
        val hash=MessageDigest.getInstance("SHA-256").digest(context.assets.open(path).use{it.readBytes()}).joinToString(""){"%02x".format(it)}
        assertEquals("e707d663e94478e2e19b45978c5f6e4a3ad4b0d51f1ed91e5f881a2dd5c35b12",hash)
        val photo=compose.onNodeWithTag("planner-swiss-photo",useUnmergedTree=true).performScrollTo().assertIsDisplayed()
            .assertWidthIsEqualTo(390.dp).assertHeightIsEqualTo(155.dp).assertHasNoClickAction()
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription).not())
        compose.waitUntil(20_000){DikoraAssetBitmapCache.get(key)?.let{!it.isRecycled && it.width>0 && it.height>0}==true}
        val source=requireNotNull(DikoraAssetBitmapCache.get(key));val b=photo.fetchSemanticsNode().boundsInWindow
        compose.runOnIdle {
            val view=compose.activity.window.decorView;val origin=IntArray(2);view.getLocationInWindow(origin)
            val frame=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try{view.draw(Canvas(frame));var matching=0;var total=0
                val scale=maxOf(390f/source.width,155f/source.height)
                for(x in listOf(50,120,195,270,340))for(y in listOf(38,77,116)){
                    val sx=((x-195f)/scale+source.width/2f).roundToInt();val sy=((y-77.5f)/scale+source.height/2f).roundToInt()
                    val dx=(b.left-origin[0]+x).roundToInt();val dy=(b.top-origin[1]+y).roundToInt()
                    assertTrue(dx in 0 until frame.width&&dy in 0 until frame.height)
                    val delta=(-2..2).minOf{ox->(-2..2).minOf{oy->distance(frame.getPixel(dx,dy),
                        source.getPixel((sx+ox).coerceIn(0,source.width-1),(sy+oy).coerceIn(0,source.height-1)))}}
                    if(delta<=55)matching++;total++
                }
                assertTrue("Actual reference photograph crop",matching*4>=total*3)
            }finally{frame.recycle()}
        }
        println("PLANNER_SWISS_CANONICAL_PHOTO_OK")
    }
    private fun distance(a:Int,b:Int)=listOf(16,8,0).sumOf{shift->abs(((a shr shift) and 255)-((b shr shift) and 255))}
}
