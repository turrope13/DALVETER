package ru.dikora.app.ui.screens

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlin.math.roundToInt
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.*
import ru.dikora.app.data.knowledge.*
import ru.dikora.app.ui.theme.*

/** Actual public catalogue and genuine route/filter actions. No species ID claims or personal writes. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=Application::class,qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class KnowledgeSwissCatalogueUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val writes=AtomicInteger();private var exits=0
    @After fun noWrites(){assertEquals(0,writes.get());assertEquals(0,exits)}
    @Test fun swissCanonicalCatalogueNativeIllustrations()=exercise("normal",true)
    @Test fun swissCanonicalEffectsOffNativeIllustrations()=exercise("off",true,glass=AppearanceGlassMode.OFF)
    @Test fun swissCanonicalZeroStrengthNativeIllustrations()=exercise("zero",true,intensity=0)
    @Test @Config(qualifiers="ru-rRU-sw320dp-w320dp-h760dp-mdpi",fontScale=2f)
    fun swissLargeCatalogueControlsNoIllustration()=exercise("large",false,width=320,font=2f)
    @Test @Config(fontScale=1.2f)
    fun swissMediumCatalogueControlsNoIllustration()=exercise("medium",false,font=1.2f)
    @Test @Config(qualifiers="ru-rRU-sw390dp-w844dp-h390dp-mdpi")
    fun swissLandscapeCatalogueControlsNoIllustration()=exercise("landscape",false,width=844)
    @Test fun v2SwissEffectsOffCatalogueControls()=exercise("v2-off",false,canonical=false,glass=AppearanceGlassMode.OFF)
    @Test fun v2SwissZeroStrengthCatalogueControls()=exercise("v2-zero",false,canonical=false,intensity=0)
    @Test fun legacyCatalogueRetainsRealControls()=exercise("legacy",false,canonical=false,legacy=true)

    private val sections=listOf(
        Triple("PLANTS_FUNGI","Растения","images/dalveter/themes-v2/taiga.webp"),
        Triple("FUNGI","Грибы","images/dalveter/themes-v2/wood.webp"),
        Triple("FISHES","Рыбы","images/dalveter/themes-v2/lake.webp"),
        Triple("MAMMALS","Звери и млекопитающие","images/dalveter/swiss/community/forest.webp"))
    private val shas=listOf("6fd18749cdd1153ca7a4ed63e51b6602bcacd222db904a4e9f22c90b39beac17",
        "55ee63d5daa167473af3a4ef430747b515569323321aff358409006e6822189a",
        "0b235bbae5ae121d1d3f9fe46384a7b4524a961fc14d6b77c4ab68242c02c965",
        "4c36f3eba10d09757f846c70168e1111438ff7d667330dc9c6994fa68585de51")

    private fun exercise(scope:String,positive:Boolean,width:Int=390,font:Float=1f,canonical:Boolean=true,legacy:Boolean=false,
                         glass:AppearanceGlassMode=AppearanceGlassMode.FROST,intensity:Int=65){
        val ctx=compose.activity.applicationContext
        val catalogue=AssetKnowledgeCatalogProvider(ctx).load().getOrThrow()
        val published=catalogue.articles.filter{!it.isArchived && it.sourceStatus!=KnowledgeSourceStatus.WITHDRAWN}
        val publicFish=published.single{it.id=="fish-roach"}
        assertTrue(published.isNotEmpty());assertEquals(KnowledgeCategory.FISH,publicFish.category)
        val counts="${published.size} материалов · ${published.count{it.isOfflineAvailable}} офлайн"
        val catalogStorage=object:KnowledgeCatalogStorage{
            override fun load()=KnowledgeCatalogLoadResult.Success(catalogue)
            override fun replace(catalog:KnowledgeCatalog):KnowledgeWriteResult=unexpectedWrite()
        }
        val personalStorage=object:KnowledgePersonalStorage{
            override fun load()=KnowledgePersonalLoadResult.Success(emptyList())
            override fun update(transform:(List<KnowledgePersonalRecord>)->List<KnowledgePersonalRecord>):KnowledgeWriteResult=unexpectedWrite()
        }
        val collectionStorage=object:KnowledgeCollectionStorage{
            override fun load()=CollectionLoadResult.Success(CollectionDocument())
            override fun update(transform:(CollectionDocument)->CollectionDocument):CollectionWriteResult=unexpectedWrite()
        }
        val repo=KnowledgeRepository(catalogStorage,personalStorage,KnowledgeCatalogProvider{Result.success(catalogue)})
        val collections=KnowledgeCollectionRepository(collectionStorage)
        val settings=AppearanceSettings(basePalette=if(canonical)AppearanceBasePalette.SWISS else AppearanceBasePalette.MARBLE_V2,
            glassMode=glass,glassIntensity=intensity,density=AppearanceDensity.COMPACT,cardShape=AppearanceCardShape.ROUNDED,
            iconStyle=AppearanceIconStyle.OUTLINE,motion=AppearanceMotion.OFF)
        val swiss=resolveDalveterSwissPresentation(resolveDalveterAppearanceScheme(settings,false),settings)
        var actualWidth=0;var actualFont=0f
        compose.setContent{
            val config=LocalContext.current.resources.configuration;val density=LocalDensity.current
            SideEffect { actualWidth=config.screenWidthDp;actualFont=density.fontScale }
            DikoraAppearanceTheme(darkTheme=false,appearance=settings){
                CompositionLocalProvider(LocalDalveterVisualGrammar provides if(legacy)DalveterVisualGrammar.LEGACY else DalveterVisualGrammar.SWISS){
                    KnowledgeScreen(repo,collections,onBack={exits++})
                }
            }
        }
        await(hasText(counts));compose.runOnIdle{assertEquals(width,actualWidth);assertEquals(font,actualFont,0f)}
        val search=hasTestTag("knowledge-search-field")
        val initialSearch=compose.onAllNodes(search).fetchSemanticsNodes().size==1
        compose.onNodeWithTag("knowledge-catalogue-search").assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp).performClick()
        await(search).assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithText("Избранное").assertExists()
        // Real query is typed but its history-save action is intentionally not invoked.
        compose.onNode(search).performTextReplacement(publicFish.title)
        compose.waitUntil(20_000){compose.onAllNodes(hasText("Результаты поиска по всей энциклопедии")).fetchSemanticsNodes().isNotEmpty()}
        compose.onNode(search).assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText,AnnotatedString(publicFish.title)))
        compose.onNode(search).performTextReplacement("")
        await(hasTestTag("knowledge-catalogue-back"))
        // Return original optional filters to collapsed state; Swiss search stays persistent.
        compose.onNodeWithTag("knowledge-catalogue-search").performClick()
        val fishMatcher=hasText("Рыбы") and hasClickAction()
        reveal(fishMatcher)
        compose.onNode(fishMatcher).performScrollTo().assertIsDisplayed().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            .performTouchInput{click(center)}
        await(hasText("← Все разделы · Сбросить фильтры")).assertExists()
        compose.onNode(hasContentDescription("Назад") and hasClickAction()).performClick()
        await(hasTestTag("knowledge-catalogue-back"))
        // Actual category expansion and original toggle; all genuine sections remain available.
        reveal(hasText("Все разделы · 17") and hasClickAction())
        compose.onNode(hasText("Все разделы · 17") and hasClickAction()).performScrollTo().performClick()
        reveal(hasText("Свернуть дополнительные разделы") and hasClickAction())
        compose.onNode(hasText("Свернуть дополнительные разделы") and hasClickAction()).performScrollTo().performClick()
        val identifier=hasTestTag("knowledge-catalogue-identifier") and hasClickAction()
        reveal(identifier)
        compose.onNode(identifier).performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
            .performTouchInput{click(center)}
        val dialogTitle=hasText("Определитель") and hasAnyAncestor(isDialog());await(dialogTitle)
        val dialogBack=hasTestTag("knowledge-identifier-back") and hasContentDescription("Назад") and hasClickAction() and hasAnyAncestor(isDialog())
        await(dialogBack).assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp).performTouchInput{click(center)}
        compose.waitUntil(10_000){compose.onAllNodes(isDialog(),useUnmergedTree=true).fetchSemanticsNodes().isEmpty()}
        assertEquals(0,writes.get());assertEquals(0,exits)
        println("KNOWLEDGE_SWISS_CONTROLS_OK scope=$scope")
        if(!positive){
            reveal(fishMatcher)
            compose.onNodeWithTag("knowledge-swiss-section-FISHES-illustration",useUnmergedTree=true).assertDoesNotExist()
            if(legacy)compose.onNodeWithTag("knowledge-swiss-categories",useUnmergedTree=true).assertDoesNotExist()
            println("KNOWLEDGE_SWISS_CONTROL_PASS scope=$scope");return
        }
        reveal(fishMatcher)
        val row=compose.onNode(fishMatcher).performScrollTo().assertIsDisplayed()
        val bounds=row.getUnclippedBoundsInRoot()
        val geometry=abs((bounds.right-bounds.left).value-354f)<=1f && (bounds.bottom-bounds.top).value>=125f
        val titleMatcher=hasText("Энциклопедия") and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)
        val title=if(compose.onAllNodes(titleMatcher,useUnmergedTree=true).fetchSemanticsNodes().size==1){
            val ls=mutableListOf<TextLayoutResult>();compose.onNode(titleMatcher,useUnmergedTree=true).performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(ls))};ls.single()
        }else null
        val typography=title?.let{it.layoutInput.style.fontSize==31.sp && it.layoutInput.style.fontWeight==FontWeight(780) &&
            !it.didOverflowHeight && !it.didOverflowWidth && it.getLineEnd(it.lineCount-1,visibleEnd=true)=="Энциклопедия".length}==true
        val panelSamples=samplePanel(row)
        val paint=panelSamples.all{distance(it,swiss.panel.toArgb())<=6 && dalveterSwissContrast(swiss.ink,Color(it))>=4.5f}
        val diagFont=title?.layoutInput?.style?.fontSize?.value?.takeIf{it.isFinite()}?.times(100)?.roundToInt()?:-1
        val diagWeight=title?.layoutInput?.style?.fontWeight?.weight?:-1
        val diagEnd=title?.let{it.getLineEnd(it.lineCount-1,visibleEnd=true)}?:-1
        println("KNOWLEDGE_SWISS_DIAG scope=$scope width100=${((bounds.right-bounds.left).value*100).roundToInt()} height100=${((bounds.bottom-bounds.top).value*100).roundToInt()} font100=$diagFont weight=$diagWeight lines=${title?.lineCount?:-1} end=$diagEnd overflowW=${title?.didOverflowWidth?:false} overflowH=${title?.didOverflowHeight?:false} distance1=${distance(panelSamples[0],swiss.panel.toArgb())} distance2=${distance(panelSamples[1],swiss.panel.toArgb())} contrast1000a=${(dalveterSwissContrast(swiss.ink,Color(panelSamples[0]))*1000).roundToInt()} contrast1000b=${(dalveterSwissContrast(swiss.ink,Color(panelSamples[1]))*1000).roundToInt()} geometry=$geometry typography=$typography paint=$paint search=$initialSearch")
        assertTrue("KNOWLEDGE_SWISS_REQUIRED scope=$scope geometry=$geometry typography=$typography paint=$paint search=$initialSearch",
            geometry&&typography&&paint&&initialSearch)
        sections.forEachIndexed{index,(key,label,path)->
            val tag="knowledge-swiss-section-$key";val tile=hasTestTag(tag) and hasClickAction()
            reveal(tile);compose.onNode(tile).performScrollTo().assertIsDisplayed().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            val m=hasText(label) and hasAnyAncestor(hasTestTag(tag)) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)
            val text=compose.onNode(m,useUnmergedTree=true);val ls=mutableListOf<TextLayoutResult>();text.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(ls))}
            val l=ls.single()
            val categoryMaxLine100=((0 until l.lineCount).maxOf{l.getLineRight(it)-l.getLineLeft(it)}*100).roundToInt()
            println("KNOWLEDGE_SWISS_CATEGORY_DIAG scope=$scope section=$key width=${l.size.width} height=${l.size.height} maxWidth=${l.layoutInput.constraints.maxWidth} maxHeight=${l.layoutInput.constraints.maxHeight} maxLine100=$categoryMaxLine100 lines=${l.lineCount} end=${l.getLineEnd(l.lineCount-1,visibleEnd=true)} expected=${label.length} overflowW=${l.didOverflowWidth} overflowH=${l.didOverflowHeight}")
            assertFalse(l.didOverflowHeight||l.didOverflowWidth);assertEquals(label.length,l.getLineEnd(l.lineCount-1,visibleEnd=true))
            val caption=if(key=="MAMMALS")"Иллюстрация · CC0" else "Иллюстрация DALVETER"
            compose.onNode(hasText(caption) and hasAnyAncestor(hasTestTag(tag)),useUnmergedTree=true).assertExists()
            proofIllustration(path,shas[index],tag)
            println("KNOWLEDGE_SWISS_NATIVE_ILLUSTRATION_OK scope=$scope section=$key")
        }
        println("KNOWLEDGE_SWISS_NATIVE_PASS scope=$scope")
    }
    private fun samplePanel(node:SemanticsNodeInteraction):List<Int>{
        val b=node.fetchSemanticsNode().boundsInWindow
        return compose.runOnIdle{
            val view=compose.activity.window.decorView;val origin=IntArray(2);view.getLocationInWindow(origin)
            val frame=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try{view.draw(Canvas(frame));listOf(.17f,.82f).map{f->
                val x=(b.right-origin[0]-4f).roundToInt();val y=(b.top-origin[1]+b.height*f).roundToInt()
                assertTrue(x in 0 until frame.width&&y in 0 until frame.height);frame.getPixel(x,y)}}finally{frame.recycle()}
        }
    }
    private fun proofIllustration(path:String,sha:String,tag:String){
        val context=compose.activity.applicationContext
        val hash=MessageDigest.getInstance("SHA-256").digest(context.assets.open(path).use{it.readBytes()}).joinToString(""){"%02x".format(it)}
        assertEquals(sha,hash)
        val key=DikoraAssetBitmapCache.key(path,384)
        val photo=compose.onNodeWithTag("$tag-illustration",useUnmergedTree=true).performScrollTo().assertIsDisplayed()
            .assertWidthIsEqualTo(118.dp).assertHeightIsEqualTo(104.dp).assertHasNoClickAction()
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription).not())
        compose.waitUntil(20_000){DikoraAssetBitmapCache.get(key)?.let{!it.isRecycled && it.width>0 && it.height>0}==true}
        val source=requireNotNull(DikoraAssetBitmapCache.get(key));val b=photo.fetchSemanticsNode().boundsInWindow
        compose.runOnIdle{
            val view=compose.activity.window.decorView;val origin=IntArray(2);view.getLocationInWindow(origin)
            val frame=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try{view.draw(Canvas(frame));var matching=0;var total=0
                val scale=maxOf(118f/source.width,104f/source.height)
                for(x in listOf(16,36,59,82,102))for(y in listOf(26,52,78)){
                    val sx=((x-59f)/scale+source.width/2f).roundToInt();val sy=((y-52f)/scale+source.height/2f).roundToInt()
                    val dx=(b.left-origin[0]+x).roundToInt();val dy=(b.top-origin[1]+y).roundToInt()
                    assertTrue(dx in 0 until frame.width&&dy in 0 until frame.height)
                    val delta=(-3..3).minOf{ox->(-3..3).minOf{oy->distance(frame.getPixel(dx,dy),
                        source.getPixel((sx+ox).coerceIn(0,source.width-1),(sy+oy).coerceIn(0,source.height-1)))}}
                    if(delta<=55)matching++;total++
                };assertTrue("Actual approved category landscape pixels",matching*4>=total*3)
            }finally{frame.recycle()}
        }
    }
    private fun distance(a:Int,b:Int)=listOf(16,8,0).sumOf{shift->abs(((a shr shift) and 255)-((b shr shift) and 255))}
    private fun unexpectedWrite():Nothing{writes.incrementAndGet();error("Read-only public catalogue fixture")}
    private fun await(matcher:SemanticsMatcher):SemanticsNodeInteraction{
        compose.waitUntil(20_000){compose.onAllNodes(matcher).fetchSemanticsNodes().size==1};return compose.onNode(matcher)
    }
    private fun reveal(matcher:SemanticsMatcher){compose.onNodeWithTag("knowledge-catalogue-list").performScrollToNode(matcher)}
}
