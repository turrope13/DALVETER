package ru.dikora.app.ui.screens

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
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
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import ru.dikora.app.ui.theme.DikoraAssetBitmapCache
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlin.math.roundToInt

/** Actual catalogue home with exact public bundled data and zero personal writes.
 * Decoration is the selected theme asset, not a species image or evidence.
 * This is a separate photo lane after the real Home-style hero and shared artwork
 * helper pass. Existing dialogue and semantic controls are actual application code. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class, qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi",fontScale=1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class KnowledgeHeroThemeArtworkUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val writes=AtomicInteger()
    private var exits=0
    @After fun noWrites(){assertEquals(0,writes.get());assertEquals(0,exits)}

    @Test fun taigaActualCatalogueAtlasPhoto()=exercise("taiga",true)
    @Test fun marbleActualCatalogueAtlasPhoto()=exercise("marble",false)
    @Test fun auroraActualCatalogueAtlasPhoto()=exercise("aurora",true)
    @Test fun graphiteActualCatalogueAtlasPhoto()=exercise("graphite",true)
    @Test fun woodActualCatalogueAtlasPhoto()=exercise("wood",true)
    @Test fun lakeActualCatalogueAtlasPhoto()=exercise("lake",true)
    @Test fun stoneActualCatalogueAtlasPhoto()=exercise("stone",true)
    @Test fun legacyCatalogueNoAtlasPhoto()=exercise("taiga",true,legacy=true,show=false,scope="legacy")
    @Test fun glassOffCatalogueNoAtlasPhoto()=exercise("taiga",true,glass=AppearanceGlassMode.OFF,show=false,scope="off")
    @Test fun zeroIntensityCatalogueNoAtlasPhoto()=exercise("taiga",true,intensity=0,show=false,scope="zero")
    @Test @Config(qualifiers="ru-rRU-sw320dp-w320dp-h760dp-mdpi",fontScale=2f)
    fun enlargedCatalogueNoAtlasPhoto()=exercise("taiga",true,width=320,height=760,font=2f,show=false,scope="large")
    @Test @Config(qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi",fontScale=1.2f)
    fun intermediateFontKeepsHomeHeroWithoutAtlasPhoto()=exercise("taiga",true,font=1.2f,show=false,scope="medium")

    private val photoHashes=mapOf(
        "taiga" to "6fd18749cdd1153ca7a4ed63e51b6602bcacd222db904a4e9f22c90b39beac17",
        "marble" to "de1abb785a1d197b89935d7e86d913cd3d66e2c5cd4ecf1eb6f7d1f9fc20c9e3",
        "aurora" to "f2b6d488f39185143018a19c4fe7fe83f630f4ecbb24cdab572cb42660202925",
        "graphite" to "a0ca4be099d627db259bab5e42acfc29337747c13897c11aac0a1283298736bb",
        "wood" to "55ee63d5daa167473af3a4ef430747b515569323321aff358409006e6822189a",
        "lake" to "0b235bbae5ae121d1d3f9fe46384a7b4524a961fc14d6b77c4ab68242c02c965",
        "stone" to "a0c3298529584aa557602aad968bd24826fb745604a7b88420ea7a8a2804afe4"
    )

    private fun exercise(name:String,dark:Boolean,glass:AppearanceGlassMode=AppearanceGlassMode.FROST,
        intensity:Int=65,legacy:Boolean=false,width:Int=390,height:Int=844,font:Float=1f,
        show:Boolean=true,scope:String=name){
        val context=compose.activity.applicationContext
        val path="images/dalveter/themes-v2/$name.webp"
        val bytes=context.assets.open(path).use{it.readBytes()}
        val sha=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){ "%02x".format(it.toInt() and 255) }
        assertEquals(photoHashes.getValue(name),sha)
        val raw="5|$name-v2|default|outline|frost|65|rounded|compact|inherit|system|flat"
        val recipe=AppearanceCodec.decode(raw)
        assertEquals(raw,AppearanceCodec.encode(recipe))
        val appearance=if(legacy)recipe.copy(basePalette=AppearanceBasePalette.PEARL,glassMode=glass,glassIntensity=intensity)
            else recipe.copy(glassMode=glass,glassIntensity=intensity)
        val catalogue=AssetKnowledgeCatalogProvider(context).load().getOrThrow()
        val published=catalogue.articles.filter{!it.isArchived && it.sourceStatus!=KnowledgeSourceStatus.WITHDRAWN}
        val counts="${published.size} материалов · ${published.count{it.isOfflineAvailable}} офлайн"
        assertTrue(published.isNotEmpty())
        val fish=catalogue.articles.single{it.id=="fish-roach"}
        val mammal=catalogue.articles.single{it.id=="mammal-radde-hamster"}
        assertNotNull(fish.imageAssetPath);assertNull(mammal.imageAssetPath)
        assertFalse(requireNotNull(fish.imageAssetPath).startsWith("images/dalveter/themes-v2/"))
        val credits=context.assets.open("knowledge/photo-credits.json").bufferedReader().use{org.json.JSONObject(it.readText())}
        assertTrue(credits.has(fish.id));assertFalse(credits.has(mammal.id))
        val catalogStorage=object:KnowledgeCatalogStorage {
            override fun load()=KnowledgeCatalogLoadResult.Success(catalogue)
            override fun replace(catalog:KnowledgeCatalog):KnowledgeWriteResult=unexpectedWrite()
        }
        val personalStorage=object:KnowledgePersonalStorage {
            override fun load()=KnowledgePersonalLoadResult.Success(emptyList())
            override fun update(transform:(List<KnowledgePersonalRecord>)->List<KnowledgePersonalRecord>):KnowledgeWriteResult=unexpectedWrite()
        }
        val collectionStorage=object:KnowledgeCollectionStorage {
            override fun load()=CollectionLoadResult.Success(CollectionDocument())
            override fun update(transform:(CollectionDocument)->CollectionDocument):CollectionWriteResult=unexpectedWrite()
        }
        val repo=KnowledgeRepository(catalogStorage,personalStorage,KnowledgeCatalogProvider{Result.success(catalogue)})
        val collections=KnowledgeCollectionRepository(collectionStorage)
        val key=DikoraAssetBitmapCache.key(path,384)
        DikoraAssetBitmapCache.drop(key)
        var actualWidth=0;var actualHeight=0;var actualFont=0f;var actualDensity=0f;var surface=0
        try {
            compose.setContent {
                val configuration=LocalConfiguration.current;val density=LocalDensity.current
                SideEffect {
                    actualWidth=configuration.screenWidthDp;actualHeight=configuration.screenHeightDp
                    actualFont=density.fontScale;actualDensity=density.density
                }
                DikoraAppearanceTheme(darkTheme=dark,appearance=appearance){
                    val colors=MaterialTheme.colorScheme
                    SideEffect{surface=colors.surface.toArgb()}
                    KnowledgeScreen(repo,collections,onBack={exits++})
                }
            }
            await(hasText("База знаний")).assertExists()
            compose.runOnIdle{
                assertEquals(width,actualWidth);assertEquals(height,actualHeight)
                assertEquals(font,actualFont,0f);assertEquals(1f,actualDensity,0f)
            }
            complete("База знаний",font)
            val hero=compose.onNodeWithTag("knowledge-catalogue-hero",useUnmergedTree=true).assertExists().assertHasNoClickAction()
            complete("Природа России: виды, особенности, сезоны и практические советы",font)
            complete(counts,font)
            complete("Статус проверки указан в каждой статье.",font)
            complete("Совпадения в каталоге не подтверждают вид или съедобность.",font)
            complete("Определитель по признакам",font)
            val identifier=compose.onNodeWithTag("knowledge-catalogue-identifier")
            reveal(hasTestTag("knowledge-catalogue-identifier"))
            identifier.performScrollTo().assertIsDisplayed().assertIsEnabled().assertHasClickAction()
                .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(if(font>=1.3f)80.dp else 48.dp)
            compose.onAllNodesWithTag("knowledge-catalogue-identifier").assertCountEquals(1)
            val richHero= !legacy && glass!=AppearanceGlassMode.OFF && intensity>0 && width>=360 && font<1.3f
            if(richHero) identifier.assert(hasAnyAncestor(hasTestTag("knowledge-catalogue-hero")))
            else identifier.assert(hasAnyAncestor(hasTestTag("knowledge-catalogue-hero")).not())
            identifier.performTouchInput{click(center)}
            val dialogTitle=hasText("Определитель") and hasAnyAncestor(isDialog())
            await(dialogTitle).assertExists()
            val dialogBack=hasTestTag("knowledge-identifier-back") and hasContentDescription("Назад") and hasClickAction() and hasAnyAncestor(isDialog())
            await(dialogBack).assertIsDisplayed().assertIsEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
                .performTouchInput{click(center)}
            compose.waitUntil(10_000) {
                compose.onAllNodes(isDialog(),useUnmergedTree=true).fetchSemanticsNodes().isEmpty() &&
                    compose.onAllNodes(dialogTitle).fetchSemanticsNodes().isEmpty() &&
                    compose.onAllNodesWithTag("knowledge-catalogue-identifier").fetchSemanticsNodes().size==1
            }
            reveal(hasTestTag("knowledge-catalogue-hero"))
            hero.assertExists()
            println("KNOWLEDGE_HERO_ATLAS_CONTROLS_OK scope=$scope expected=${if(show)1 else 0}")
            val slotMatcher=hasTestTag("knowledge-v2-hero-atlas") and hasAnyAncestor(hasTestTag("knowledge-catalogue-hero"))
            val count=compose.onAllNodes(slotMatcher,useUnmergedTree=true).fetchSemanticsNodes().size
            assertEquals("KNOWLEDGE_HERO_ATLAS_REQUIRED scope=$scope actual=$count",if(show)1 else 0,count)
            if(!show){
                for(tag in listOf("knowledge-v2-hero-atlas","dv_v2_theme_artwork","dv_v2_theme_photo","dv_v2_theme_pattern","dv_v2_theme_icon_well"))
                    compose.onNodeWithTag(tag,useUnmergedTree=true).assertDoesNotExist()
                assertNull(DikoraAssetBitmapCache.get(key))
                println("KNOWLEDGE_HERO_ATLAS_PASS scope=$scope expected=0")
                return
            }
            // Only after actual native slot existence is established, wait for real async asset.
            compose.waitUntil(20_000){DikoraAssetBitmapCache.get(key)?.let{!it.isRecycled && it.width==384 && it.height==384}==true}
            val slot=compose.onNode(slotMatcher,useUnmergedTree=true).performScrollTo().assertIsDisplayed().assertHasNoClickAction()
            val photo=compose.onNode(hasTestTag("dv_v2_theme_photo") and hasAnyAncestor(slotMatcher),useUnmergedTree=true)
                .assertIsDisplayed().assertHasNoClickAction().assertWidthIsEqualTo(88.dp).assertHeightIsEqualTo(88.dp)
                .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription).not())
            val motif=compose.onNode(hasTestTag("dv_v2_theme_pattern") and hasAnyAncestor(slotMatcher),useUnmergedTree=true)
                .assertIsDisplayed().assertHasNoClickAction().assertWidthIsEqualTo(88.dp).assertHeightIsEqualTo(12.dp)
                .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription).not())
            compose.onAllNodesWithTag("dv_v2_theme_photo",useUnmergedTree=true).assertCountEquals(1)
            compose.onAllNodesWithTag("dv_v2_theme_pattern",useUnmergedTree=true).assertCountEquals(1)
            compose.onNodeWithTag("dv_v2_theme_icon_well",useUnmergedTree=true).assertDoesNotExist()
            val p=photo.getUnclippedBoundsInRoot();val m=motif.getUnclippedBoundsInRoot()
            val whole=slot.getUnclippedBoundsInRoot()
            val heading=compose.onNodeWithText("База знаний",useUnmergedTree=true).getUnclippedBoundsInRoot()
            val body=compose.onNodeWithText("Природа России: виды, особенности, сезоны и практические советы",useUnmergedTree=true).getUnclippedBoundsInRoot()
            val countBounds=compose.onNodeWithText(counts,useUnmergedTree=true).getUnclippedBoundsInRoot()
            val status=compose.onNodeWithText("Статус проверки указан в каждой статье.",useUnmergedTree=true).getUnclippedBoundsInRoot()
            val action=identifier.getUnclippedBoundsInRoot()
            val caution=compose.onNodeWithText("Совпадения в каталоге не подтверждают вид или съедобность.",useUnmergedTree=true).getUnclippedBoundsInRoot()
            assertTrue(heading.bottom<=whole.top && whole.bottom<=action.top && action.bottom<=caution.top)
            assertTrue(body.right<=whole.left && countBounds.right<=whole.left && status.right<=whole.left)
            assertTrue(p.bottom<=m.top)
            for(node in listOf(photo,motif,slot)){
                val full=node.getUnclippedBoundsInRoot(); val visible=node.getBoundsInRoot()
                assertEquals(full.left.value,visible.left.value,1f);assertEquals(full.top.value,visible.top.value,1f)
                assertEquals(full.right.value,visible.right.value,1f);assertEquals(full.bottom.value,visible.bottom.value,1f)
            }
            assertPhotoPixels(photo,key,name)
            val motifPixels=crop(motif,88,12)
            val changed=motifPixels.count{distance(it,surface)>1}
            assertTrue("Actual theme ornament strokes",changed>=8 && changed<motifPixels.size/2)
            println("KNOWLEDGE_HERO_ATLAS_NATIVE_PIXELS_OK scope=$scope")
            println("KNOWLEDGE_HERO_ATLAS_PASS scope=$scope expected=1")
        }finally{DikoraAssetBitmapCache.drop(key)}
    }

    private fun distance(a:Int,b:Int)=maxOf(abs(Color.red(a)-Color.red(b)),abs(Color.green(a)-Color.green(b)),abs(Color.blue(a)-Color.blue(b)))
    private fun crop(node:SemanticsNodeInteraction,width:Int,height:Int):IntArray{
        compose.waitForIdle()
        val b=node.fetchSemanticsNode().boundsInWindow
        assertEquals(width.toFloat(),b.width,1f);assertEquals(height.toFloat(),b.height,1f)
        return compose.runOnIdle{
            val view=compose.activity.window.decorView
            assertTrue(view.isAttachedToWindow && view.isLaidOut && view.width==390 && view.height==844)
            val origin=IntArray(2);view.getLocationInWindow(origin)
            val left=(b.left-origin[0]).roundToInt();val top=(b.top-origin[1]).roundToInt()
            assertTrue(left>=0 && top>=0 && left+width<=view.width && top+height<=view.height)
            val actual=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try{
                view.draw(Canvas(actual))
                IntArray(width*height).also{pixels->
                    actual.getPixels(pixels,0,width,left,top,width,height)
                    assertTrue(pixels.all{Color.alpha(it)==255})
                }
            }finally{actual.recycle()}
        }
    }
    /** Same verified source-pixel algorithm as shared native helper gate,
     * but on actual catalogue hierarchy, never injecting or drawing art ourselves. */
    private fun assertPhotoPixels(node:SemanticsNodeInteraction,key:String,name:String){
        val pixels=crop(node,88,88);val bitmap=requireNotNull(DikoraAssetBitmapCache.get(key))
        assertFalse(bitmap.isRecycled);assertEquals(384,bitmap.width);assertEquals(384,bitmap.height)
        val samples=mutableListOf<Triple<Int,Int,Int>>();val bins=mutableSetOf<Int>()
        fun bin(c:Int)=(Color.red(c)/32)*64+(Color.green(c)/32)*8+Color.blue(c)/32
        for(y in 10 until 78 step 3)for(x in 10 until 78 step 3){
            val sx=((x+0.5f)*384f/88f-0.5f).roundToInt()
            val sy=((y+0.5f)*384f/88f-0.5f).roundToInt()
            val p=bitmap.getPixel(sx,sy)
            if(Color.alpha(p)!=255 || (-2..2).any{dy->(-2..2).any{dx->distance(p,bitmap.getPixel(sx+dx,sy+dy))>25}})continue
            samples.add(Triple(x,y,p));bins.add(bin(p))
        }
        var best=0;var actualBins=0
        for(dy in -1..1)for(dx in -1..1){
            val matched=samples.mapNotNull{(x,y,p)->
                val observed=pixels[(y+dy)*88+x+dx]
                if(distance(observed,p)<=30) observed else null
            }
            if(matched.size>best){best=matched.size;actualBins=matched.map(::bin).toSet().size}
        }
        assertTrue("Native theme $name actually matches source",samples.size>=60 && bins.size>=10 && best*100>=samples.size*75 && actualBins>=8)
    }
    private fun unexpectedWrite():Nothing{writes.incrementAndGet();error("Read-only public catalogue fixture")}
    private fun await(matcher:SemanticsMatcher):SemanticsNodeInteraction{
        compose.waitUntil(20_000){compose.onAllNodes(matcher).fetchSemanticsNodes().size==1};return compose.onNode(matcher)
    }
    private fun reveal(matcher:SemanticsMatcher){compose.onNodeWithTag("knowledge-catalogue-list").performScrollToNode(matcher)}
    private fun complete(text:String,font:Float){
        reveal(hasText(text))
        val label=compose.onNode(hasText(text) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),useUnmergedTree=true)
            .performScrollTo().assertIsDisplayed()
        val result=mutableListOf<TextLayoutResult>()
        label.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(result))}
        val layout=result.single()
        assertEquals(text,layout.layoutInput.text.text);assertEquals(font,layout.layoutInput.density.fontScale,0f)
        assertFalse(layout.didOverflowHeight || layout.multiParagraph.didExceedMaxLines || (0 until layout.lineCount).any(layout::isLineEllipsized))
        assertEquals(text.length,layout.getLineEnd(layout.lineCount-1,visibleEnd=true))
    }
}
