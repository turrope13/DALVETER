package ru.dikora.app.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.roundToInt
import java.security.MessageDigest
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.*
import ru.dikora.app.ui.theme.*

/** Actual public Hubs and native rendering, explicit shared visual grammar only. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="ru-rRU-w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DalveterHubSwissUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private var calls=0
    private val cb:()->Unit={calls++}
    @Test fun swissOutingNativeGeometry()=verify("outing",true)
    @Test fun swissToolsNativeGeometry()=verify("tools",true)
    @Test fun swissMoreNativeGeometry()=verify("more",true)
    @Test @Config(qualifiers="ru-rRU-w320dp-h760dp-mdpi")
    fun swissOutingDoubleFontControls()=verify("outing",false,2f,320,760)
    @Test @Config(qualifiers="ru-rRU-w320dp-h760dp-mdpi")
    fun swissToolsDoubleFontControls()=verify("tools",false,2f,320,760)
    @Test @Config(qualifiers="ru-rRU-w320dp-h760dp-mdpi")
    fun swissMoreDoubleFontControls()=verify("more",false,2f,320,760)
    @Test fun swissOutingMediumControls()=verify("outing",false,1.2f)
    @Test fun swissToolsMediumControls()=verify("tools",false,1.2f)
    @Test fun swissMoreMediumControls()=verify("more",false,1.2f)
    @Test @Config(qualifiers="ru-rRU-w844dp-h390dp-mdpi")
    fun swissOutingLandscapeControls()=verify("outing",false,1f,844,390)
    @Test @Config(qualifiers="ru-rRU-w844dp-h390dp-mdpi")
    fun swissToolsLandscapeControls()=verify("tools",false,1f,844,390)
    @Test @Config(qualifiers="ru-rRU-w844dp-h390dp-mdpi")
    fun swissMoreLandscapeControls()=verify("more",false,1f,844,390)
    @Test fun swissOutingEffectsOffCanonicalPhoto()=verify("outing",true,glass=AppearanceGlassMode.OFF)
    @Test fun swissMoreEffectsOffCanonicalPhoto()=verify("more",true,glass=AppearanceGlassMode.OFF)
    @Test fun swissOutingZeroStrengthCanonicalPhoto()=verify("outing",true,intensity=0)
    @Test fun swissMoreZeroStrengthCanonicalPhoto()=verify("more",true,intensity=0)
    @Test fun v2OutingEffectsOffNoPhoto()=verify("outing",false,glass=AppearanceGlassMode.OFF,canonical=false)
    @Test fun v2MoreEffectsOffNoPhoto()=verify("more",false,glass=AppearanceGlassMode.OFF,canonical=false)
    @Test fun v2OutingZeroStrengthNoPhoto()=verify("outing",false,intensity=0,canonical=false)
    @Test fun v2MoreZeroStrengthNoPhoto()=verify("more",false,intensity=0,canonical=false)
    @Test fun legacyOutingStillWorks()=verify("outing",false,legacy=true)
    @Test fun legacyToolsStillWorks()=verify("tools",false,legacy=true)
    @Test fun legacyMoreStillWorks()=verify("more",false,legacy=true)

    private fun verify(route:String, positive:Boolean,font:Float=1f,width:Int=390,height:Int=844,legacy:Boolean=false,glass:AppearanceGlassMode=AppearanceGlassMode.FROST,intensity:Int=65,canonical:Boolean=true){
        val settings=AppearanceSettings(basePalette=if(legacy || !canonical) AppearanceBasePalette.MARBLE_V2 else AppearanceBasePalette.SWISS,
            cardShape=AppearanceCardShape.ROUNDED,density=AppearanceDensity.COMPACT,
            glassMode=glass,glassIntensity=intensity,iconStyle=AppearanceIconStyle.OUTLINE,
            motion=AppearanceMotion.OFF)
        val colors=resolveDalveterAppearanceScheme(settings,false)
        val swiss=resolveDalveterSwissPresentation(colors,settings)
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f,font)) {
                DikoraAppearanceTheme(darkTheme=false,appearance=settings) {
                    CompositionLocalProvider(LocalDalveterVisualGrammar provides if(legacy) DalveterVisualGrammar.LEGACY else DalveterVisualGrammar.SWISS) {
                        Box(Modifier.size(width.dp,height.dp)) {
                            when(route){
                                "outing" -> OutingHubScreen(cb,cb,cb,cb,cb,cb,cb,cb)
                                "tools" -> ToolsHubScreen(cb,cb,cb,cb,cb,cb,cb,onOpenFieldMode=cb,onOpenPlaces=cb)
                                else -> MoreHubScreen(cb,cb,cb,cb,cb,cb,cb,onOpenKnowledge=cb)
                            }
                        }
                    }
                }
            }
        }
        compose.runOnIdle { assertEquals(0,calls) }
        val root="dalveter-hub-$route"
        val title=when(route){"outing"->"Выезд";"tools"->"Инструменты";else->"Ещё"}
        val base=if(route=="more") "dalveter-hub-section-1-action-" else "dalveter-hub-section-0-action-"
        val labels=when(route){
            "outing"->listOf("Мои планы","Планировщик и чек-листы","Создать план","Подготовка следующей поездки")
            "tools"->listOf("Карта и места","Точки и маршруты","Офлайн-карты","Пакеты территорий и состояние данных")
            else->listOf("Справочник","Природа и полезные знания","Поиск по приложению","Найти материалы и личные записи")
        }
        val headingProof=complete(title,font)
        if(route=="outing"){
            val active=compose.onNodeWithTag("dalveter-outing-segment-active").performScrollTo().assertIsDisplayed()
                .assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp).assertHasClickAction()
            active.performTouchInput{click(center)}
            compose.onNodeWithTag("dalveter-outing-segment-active").assertIsSelected()
            compose.onNodeWithText("Начать выезд").assertExists()
            val planned=compose.onNodeWithTag("dalveter-outing-segment-planned").performScrollTo().assertIsDisplayed()
            planned.performTouchInput{click(center)}
            compose.onNodeWithTag("dalveter-outing-segment-planned").assertIsSelected()
        }else{
            val search=compose.onNodeWithTag("$root-search").performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
            search.performTextInput(labels[0])
            val entered=SemanticsMatcher.expectValue(SemanticsProperties.EditableText,androidx.compose.ui.text.AnnotatedString(labels[0]))
            compose.onNodeWithTag("$root-search").assert(entered)
            // Filtered section indices are recomputed by the actual hub. A text-field
            // echo must never satisfy the result assertion on the real clickable row.
            val filteredTag=hasTestTag("dalveter-hub-section-0-action-0")
            val filteredLabel=hasText(labels[0]) and hasAnyAncestor(filteredTag) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)
            compose.onAllNodes(filteredLabel,useUnmergedTree=true).assertCountEquals(1)
            compose.onNode(filteredLabel,useUnmergedTree=true).assertExists()
            compose.onAllNodes(filteredTag and hasClickAction()).assertCountEquals(1)
            compose.onNode(filteredTag and hasClickAction()).assertExists()
            compose.onNodeWithTag("dalveter-hub-section-0-action-1").assertDoesNotExist()
            compose.onNodeWithTag("dalveter-hub-section-1-action-0").assertDoesNotExist()
            println("HUB_SWISS_SEARCH_OK route=$route matchingResult=1 queryExact=true exclusions=2")
            compose.onNodeWithTag("$root-clear-search").performClick()
            compose.onNodeWithTag("$root-search").assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText,androidx.compose.ui.text.AnnotatedString("")))
        }
        val a=card(base+"0").performScrollTo().assertIsDisplayed()
        val aBounds=a.getUnclippedBoundsInRoot()
        val firstTitle=complete(labels[0],font);if(route=="more"&&!legacy)compose.onAllNodesWithText(labels[1],useUnmergedTree=true).assertCountEquals(0) else complete(labels[1],font)
        // Sample actual opaque route row, away from hairline and glyph; no exported screenshot.
        a.performScrollTo().assertIsDisplayed()
        val samples=if(positive) sampleSurface(a) else emptyList()
        val b=card(base+"1").performScrollTo().assertIsDisplayed()
        val bBounds=b.getUnclippedBoundsInRoot()
        complete(labels[2],font);if(route=="more"&&!legacy)compose.onAllNodesWithText(labels[3],useUnmergedTree=true).assertCountEquals(0) else complete(labels[3],font)
        b.performScrollTo().assertIsDisplayed().performTouchInput{click(center)}
        compose.runOnIdle{assertEquals(1,calls)}
        if(route=="more"&&!legacy){
            compose.onNodeWithTag("$root-swiss-photo",useUnmergedTree=true).assertDoesNotExist()
            listOf("activities","knowledge","community","profile","data","settings").forEach { key ->
                compose.onNodeWithTag("more-section-photo-$key",useUnmergedTree=true).assertDoesNotExist()
            }
            compose.onNodeWithTag("more-section-photo-caption",useUnmergedTree=true).assertDoesNotExist()
            println("MORE_CONCISE_ART_ABSENT font=$font width=$width height=$height")
        }
        val scope=if(legacy)"legacy" else if(glass==AppearanceGlassMode.OFF) if(canonical)"off" else "v2-off" else if(intensity==0) if(canonical)"zero" else "v2-zero" else if(font==2f)"large" else if(font==1.2f)"medium" else if(height==390)"landscape" else "normal"
        println("HUB_SWISS_CONTROLS_OK route=$route scope=$scope")
        if(!positive){
            compose.onNodeWithTag("$root-swiss-photo",useUnmergedTree=true).assertDoesNotExist()
            if(legacy)compose.onNodeWithTag("$root-swiss",useUnmergedTree=true).assertDoesNotExist()
            println("HUB_SWISS_CONTROL_PASS route=$route scope=$scope")
            return
        }
        val direction=if(route=="tools") abs((aBounds.right-aBounds.left).value-(bBounds.right-bBounds.left).value)<=1f && abs((aBounds.bottom-aBounds.top).value-(bBounds.bottom-bBounds.top).value)<=1f &&
            abs(aBounds.top.value-bBounds.top.value)<=1f && abs((bBounds.left-aBounds.right).value-8f)<=1f
            else abs(aBounds.left.value-bBounds.left.value)<=1f && abs((aBounds.right-aBounds.left).value-(bBounds.right-bBounds.left).value)<=1f &&
                (bBounds.right-bBounds.left).value>=350f && (aBounds.right-aBounds.left).value>=350f
        val paint=samples.all{distance(it,swiss.panel.toArgb())<=6 && contrast(swiss.ink,Color(it))>=4.5f && contrast(swiss.mutedInk,Color(it))>=4.5f}
        val typography=headingProof.layoutInput.style.fontSize==31.sp && headingProof.layoutInput.style.fontWeight==FontWeight(780) &&
            firstTitle.layoutInput.style.fontSize==(if(route=="tools")15.sp else 16.sp)
        assertTrue("HUB_SWISS_PRESENTATION_REQUIRED route=$route scope=$scope geometry=$direction paint=$paint typography=$typography",direction && paint && typography)
        compose.onNodeWithTag("$root-swiss",useUnmergedTree=true).assertExists()
        if(route=="tools")compose.onNodeWithTag("$root-swiss-photo",useUnmergedTree=true).assertDoesNotExist()
        else verifyCanonicalPhoto(route,root)
        if(route=="outing")compose.onNodeWithTag("dalveter-outing-segment-planned-swiss-rule",useUnmergedTree=true).assertHeightIsEqualTo(2.dp)
        println("HUB_SWISS_NATIVE_PASS route=$route scope=$scope")
    }
    /** Exact approved photo identity, native pixel crop and actual reserved full-width band. */
    private fun verifyCanonicalPhoto(route:String,root:String){
        val trip=route=="outing"
        val path=if(trip)"images/planner_hero.jpg" else "images/dalveter/themes-v2/lake.webp"
        val expectedSha=if(trip)"e707d663e94478e2e19b45978c5f6e4a3ad4b0d51f1ed91e5f881a2dd5c35b12"
            else "0b235bbae5ae121d1d3f9fe46384a7b4524a961fc14d6b77c4ab68242c02c965"
        val context=compose.activity.applicationContext
        val hash=MessageDigest.getInstance("SHA-256").digest(context.assets.open(path).use{it.readBytes()}).joinToString(""){"%02x".format(it)}
        assertEquals(expectedSha,hash)
        if(route=="more"){
            compose.onNodeWithTag("$root-swiss-photo",useUnmergedTree=true).assertDoesNotExist()
            println("MORE_CONCISE_RETAINED_ASSET_OK")
            return
        }
        val key=DikoraAssetBitmapCache.key(path,if(trip)780 else 384)
        val h=if(trip)160 else 130
        val photo=compose.onNodeWithTag("$root-swiss-photo",useUnmergedTree=true).performScrollTo().assertIsDisplayed()
            .assertWidthIsEqualTo(390.dp).assertHeightIsEqualTo(h.dp).assertHasNoClickAction()
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription).not())
        compose.waitUntil(20_000){DikoraAssetBitmapCache.get(key)?.let{!it.isRecycled && it.width>0 && it.height>0}==true}
        val source=requireNotNull(DikoraAssetBitmapCache.get(key))
        val bounds=photo.fetchSemanticsNode().boundsInWindow
        compose.runOnIdle {
            val view=compose.activity.window.decorView;val origin=IntArray(2);view.getLocationInWindow(origin)
            val frame=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(frame));var matching=0;var total=0
                val scale=maxOf(390f/source.width,h.toFloat()/source.height)
                for(x in listOf(50,120,195,270,340))for(y in listOf(h/4,h/2,h*3/4)){
                    val sx=((x-195f)/scale+source.width/2f).roundToInt().coerceIn(0,source.width-1)
                    val sy=((y-h/2f)/scale+source.height/2f).roundToInt().coerceIn(0,source.height-1)
                    val dx=(bounds.left-origin[0]+x).roundToInt();val dy=(bounds.top-origin[1]+y).roundToInt()
                    assertTrue(dx in 0 until frame.width && dy in 0 until frame.height)
                    // Allow resampling within 2 source pixels only; still the exact known photograph.
                    val delta=(-2..2).minOf{ox->(-2..2).minOf{oy->distance(frame.getPixel(dx,dy),
                        source.getPixel((sx+ox).coerceIn(0,source.width-1),(sy+oy).coerceIn(0,source.height-1)))}}
                    if(delta<=55)matching++;total++
                }
                assertTrue("Actual canonical photo crop",matching*4>=total*3)
            }finally{frame.recycle()}
        }
        println("HUB_SWISS_CANONICAL_PHOTO_OK route=$route")
    }
    private fun card(tag:String)=compose.onNodeWithTag(tag).assertHasClickAction().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
    private fun complete(text:String,font:Float):TextLayoutResult{
        val n=compose.onNode(hasText(text) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),useUnmergedTree=true)
            .performScrollTo().assertIsDisplayed()
        val results=mutableListOf<TextLayoutResult>();n.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(results))}
        val l=results.single();assertEquals(text,l.layoutInput.text.text);assertEquals(font,l.layoutInput.density.fontScale,0f)
        assertFalse(l.didOverflowHeight || l.didOverflowWidth || l.multiParagraph.didExceedMaxLines || (0 until l.lineCount).any(l::isLineEllipsized))
        assertEquals(text.length,l.getLineEnd(l.lineCount-1,visibleEnd=true));return l
    }
    private fun sampleSurface(node:SemanticsNodeInteraction):List<Int>{
        val b=node.fetchSemanticsNode().boundsInWindow
        return compose.runOnIdle {
            val view=compose.activity.window.decorView
            val origin=IntArray(2);view.getLocationInWindow(origin)
            val frame=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(frame));listOf(.40f,.60f,.80f).map{f->
                    val x=(b.left-origin[0]+4f).roundToInt();val y=(b.top-origin[1]+b.height*f).roundToInt()
                    assertTrue(x in 0 until frame.width && y in 0 until frame.height);frame.getPixel(x,y)
                }
            }finally{frame.recycle()}
        }
    }
    private fun distance(a:Int,b:Int)=listOf(16,8,0).sumOf{shift->abs(((a shr shift) and 255)-((b shr shift) and 255))}
    private fun contrast(a:Color,b:Color):Float {val x=a.luminance();val y=b.luminance();return(maxOf(x,y)+.05f)/(minOf(x,y)+.05f)}
}
