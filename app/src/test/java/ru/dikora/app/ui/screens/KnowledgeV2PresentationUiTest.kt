package ru.dikora.app.ui.screens

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import kotlin.math.abs
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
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
import ru.dikora.app.ui.theme.KNOWLEDGE_THUMBNAIL_EDGE
import ru.dikora.app.ui.theme.KNOWLEDGE_READER_IMAGE_EDGE

/** Shipped, immutable fish and intentionally unillustrated mammal fixtures; no repository/write/network calls. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class, qualifiers="ru-rRU-w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class KnowledgeV2PresentationUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()

    @Test fun v2NeutralTileUsesMotifWithoutDuplicatingRealPhoto() =
        tiles(AppearanceBasePalette.TAIGA_V2,AppearanceGlassMode.CLEAR,80,390,1f,true)
    @Test fun legacyNeutralTileKeepsItsOriginalAppearance() =
        tiles(AppearanceBasePalette.NATURE,AppearanceGlassMode.CLEAR,80,390,1f,false)
    @Test fun v2OffNeutralTileRetainsRealCreditWithoutMotif() =
        tiles(AppearanceBasePalette.TAIGA_V2,AppearanceGlassMode.OFF,80,390,1f,false)
    @Test fun v2ZeroNeutralTileRetainsRealCreditWithoutMotif() =
        tiles(AppearanceBasePalette.TAIGA_V2,AppearanceGlassMode.CLEAR,0,390,1f,false)
    @Test @Config(qualifiers="ru-rRU-w320dp-h760dp-mdpi",fontScale=2f)
    fun enlargedV2TileRetainsCompleteCreditWithoutMotif() =
        tiles(AppearanceBasePalette.TAIGA_V2,AppearanceGlassMode.CLEAR,80,320,2f,false)

    @Test fun catalogueOverviewKeepsCountsInPassiveV2Panel() = overview(true)
    @Test fun catalogueOverviewOffKeepsOriginalCounts() = overview(false)
    @Test fun collectionRowV2KeepsRealArticleAndLocalOpenAction() = collection(true)
    @Test fun collectionRowOffKeepsRealArticleAndLocalOpenAction() = collection(false)

    @Test fun readerV2KeepsPhotoCreditAndActualNavigation() = reader(true)
    @Test fun readerOffKeepsPhotoCreditAndActualNavigation() = reader(false)

    private fun fixture():Pair<KnowledgeArticle,KnowledgeArticle> {
        val ctx=compose.activity.applicationContext
        val catalog=AssetKnowledgeCatalogProvider(ctx).load().getOrThrow()
        val fish=catalog.articles.single{it.id=="fish-roach"}
        val mammal=catalog.articles.single{it.id=="mammal-radde-hamster"}
        assertNotNull(fish.imageAssetPath)
        assertNull(mammal.imageAssetPath)
        val credits=creditJson()
        assertTrue(credits.has(fish.id))
        assertFalse(credits.has(mammal.id))
        return fish to mammal
    }
    private fun creditJson()=compose.activity.applicationContext.assets.open("knowledge/photo-credits.json")
        .bufferedReader().use{org.json.JSONObject(it.readText())}
    private fun complete(text:String,font:Float) {
        val node=compose.onNodeWithText(text,useUnmergedTree=true).performScrollTo().assertIsDisplayed()
        val layouts=mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(layouts)) }
        val l=layouts.single()
        assertEquals(font,l.layoutInput.density.fontScale,0f)
        assertFalse(l.didOverflowHeight || l.multiParagraph.didExceedMaxLines)
        assertFalse((0 until l.lineCount).any(l::isLineEllipsized))
        assertEquals(text.length,l.getLineEnd(l.lineCount-1,visibleEnd=true))
    }
    private fun tiles(palette:AppearanceBasePalette,glass:AppearanceGlassMode,intensity:Int,width:Int,font:Float,expected:Boolean) {
        val (fish,mammal)=fixture()
        val path=requireNotNull(fish.imageAssetPath)
        val credit=creditJson().getJSONObject(fish.id).let{"Фото: ${it.getString("author")} · ${it.getString("license")}"}
        val key=DikoraAssetBitmapCache.key(path,KNOWLEDGE_THUMBNAIL_EDGE)
        DikoraAssetBitmapCache.drop(key)
        var clicked=""
        try {
            compose.setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f,font)) {
                    DikoraAppearanceTheme(darkTheme=true,appearance=AppearanceSettings(basePalette=palette,glassMode=glass,
                        glassIntensity=intensity,density=AppearanceDensity.COMPACT,motion=AppearanceMotion.OFF)) {
                        Column(Modifier.width(width.dp).verticalScroll(rememberScrollState()).padding(12.dp)) {
                            KnowledgeSectionTile(KnowledgeBrowseSection.FISHES,1,{clicked=fish.id},cover=fish)
                            Spacer(Modifier.height(6.dp))
                            KnowledgeSectionTile(KnowledgeBrowseSection.MAMMALS,1,{clicked=mammal.id},cover=mammal)
                        }
                    }
                }
            }
            compose.waitUntil(20_000){
                compose.onAllNodesWithText(credit,useUnmergedTree=true).fetchSemanticsNodes().size==1 &&
                    DikoraAssetBitmapCache.get(key)!=null
            }
            complete(credit,font)
            complete(KnowledgeBrowseSection.MAMMALS.title,font)
            val matcher=hasText(KnowledgeBrowseSection.MAMMALS.title) and hasClickAction()
            val tile=compose.onNode(matcher).performScrollTo().assertIsDisplayed().assertIsEnabled()
                .assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
            if(font>=1.3f) complete(KnowledgeBrowseSection.MAMMALS.description,font)
            // Confirm baseline actual click before the missing decorative feature assertion.
            tile.performScrollTo().performTouchInput{click(center)}
            compose.runOnIdle{assertEquals(mammal.id,clicked)}
            compose.onAllNodesWithText(credit,useUnmergedTree=true).assertCountEquals(1)
            compose.onNodeWithTag("knowledge-v2-neutral-motif-FISHES",useUnmergedTree=true).assertDoesNotExist()
            println("KNOWLEDGE_V2_BASELINE_OK scope=tile expected=${if(expected)1 else 0}")
            val motifTag="knowledge-v2-neutral-motif-MAMMALS"
            requireDecoration(motifTag,"tile",expected)
            if(expected) {
                val motif=compose.onNodeWithTag(motifTag,useUnmergedTree=true).assertIsDisplayed()
                    .assertWidthIsEqualTo(48.dp).assertHeightIsEqualTo(24.dp).assertHasNoClickAction()
                val title=compose.onNodeWithText(KnowledgeBrowseSection.MAMMALS.title,useUnmergedTree=true)
                assertTrue(motif.getUnclippedBoundsInRoot().bottom<=title.getUnclippedBoundsInRoot().top)
                assertMotifPixels(motif)
            }
            println("KNOWLEDGE_V2_PASS scope=tile expected=${if(expected)1 else 0}")
        }finally{DikoraAssetBitmapCache.drop(key)}
    }

    private fun overview(expected:Boolean){
        val (fish,mammal)=fixture()
        val entries=listOf(fish,mammal).map{KnowledgeEntry(it,KnowledgePersonalRecord(it.id))}
        compose.setContent{
            DikoraAppearanceTheme(darkTheme=false,appearance=AppearanceSettings(basePalette=AppearanceBasePalette.MARBLE_V2,
                glassMode=if(expected) AppearanceGlassMode.CLEAR else AppearanceGlassMode.OFF,glassIntensity=80)){
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())){KnowledgeCatalogueOverviewPanel(entries)}
            }
        }
        complete("Состояние каталога",1f)
        complete("Опубликовано: 2 · архив / снято: 0",1f)
        complete("Подсчёт по однозначным записям. Статус и ссылка не подтверждают правильность всех сведений или безопасность применения.",1f)
        println("KNOWLEDGE_V2_BASELINE_OK scope=overview expected=${if(expected)1 else 0}")
        requireDecoration("knowledge-v2-overview-chrome","overview",expected)
        println("KNOWLEDGE_V2_PASS scope=overview expected=${if(expected)1 else 0}")
    }

    private fun collection(expected:Boolean){
        val (fish,_)=fixture()
        val entry=KnowledgeEntry(fish,KnowledgePersonalRecord(fish.id))
        var opened=""
        val list=KnowledgeCollection("00000000-0000-0000-0000-000000000001","Тестовая подборка",createdAt=0,updatedAt=0,
            articleIds=listOf(fish.id))
        compose.setContent{
            DikoraAppearanceTheme(darkTheme=false,appearance=AppearanceSettings(basePalette=AppearanceBasePalette.MARBLE_V2,
                glassMode=if(expected) AppearanceGlassMode.CLEAR else AppearanceGlassMode.OFF,glassIntensity=80)){
                KnowledgeCollectionDetail(list,listOf(entry),false,null,false,{opened=it.article.id},{},{},{},{},{})
            }
        }
        complete(fish.title,1f)
        val action=compose.onNode(hasText(fish.title) and hasClickAction()).performScrollTo()
            .assertIsDisplayed().assertIsEnabled().assertHeightIsAtLeast(48.dp)
        // Click near the text rather than nested remove/reorder buttons.
        action.performTouchInput{click(androidx.compose.ui.geometry.Offset(center.x,16f))}
        compose.runOnIdle{assertEquals(fish.id,opened)}
        println("KNOWLEDGE_V2_BASELINE_OK scope=collection expected=${if(expected)1 else 0}")
        requireDecoration("knowledge-v2-collection-chrome","collection",expected)
        println("KNOWLEDGE_V2_PASS scope=collection expected=${if(expected)1 else 0}")
    }

    private fun reader(expected:Boolean){
        val (fish,_)=fixture()
        val entry=KnowledgeEntry(fish,KnowledgePersonalRecord(fish.id))
        val key=DikoraAssetBitmapCache.key(requireNotNull(fish.imageAssetPath),KNOWLEDGE_READER_IMAGE_EDGE)
        val credit=creditJson().getJSONObject(fish.id).let{"Фото: ${it.getString("author")} · ${it.getString("license")}"}
        DikoraAssetBitmapCache.drop(key)
        var planner=0
        try {
            compose.setContent {
                DikoraAppearanceTheme(darkTheme=false,appearance=AppearanceSettings(basePalette=AppearanceBasePalette.MARBLE_V2,
                    glassMode=if(expected) AppearanceGlassMode.CLEAR else AppearanceGlassMode.OFF,glassIntensity=80)){
                    KnowledgeReader(entry=entry,readerScroll=rememberScrollState(),onAskArticle=null,comparisonSelected=false,
                        comparisonCount=0,onToggleComparison={},onCompare={},textScalePercent=100,onTextScalePercentChange={},
                        recommendations=emptyList(),previousArticle=null,nextArticle=null,personalWarning=null,busy=false,
                        navigationBusy=false,onFavorite={},onOffline={},onSaveNote={_,_->},onAddToCollection={},collectionsEnabled=true,
                        onOpenRelated={},onOpenAdjacent={},onOpenGear={},onOpenPlanner={planner++},onOpenJournal={},onOpenSafety={})
                }
            }
            compose.waitUntil(20_000) {
                compose.onAllNodesWithText(credit,useUnmergedTree=true).fetchSemanticsNodes().size==1 &&
                    DikoraAssetBitmapCache.get(key)!=null
            }
            complete(credit,1f)
            complete("ПЕРЕХОДЫ DALVETER",1f)
            val action=compose.onNodeWithText("Открыть планировщик").performScrollTo().assertIsDisplayed()
                .assertIsEnabled().assertHasClickAction().assertWidthIsAtLeast(48.dp)
            assertTrue(action.fetchSemanticsNode().touchBoundsInRoot.height>=48f)
            action.performTouchInput{click(center)}
            compose.runOnIdle{assertEquals(1,planner)}
            println("KNOWLEDGE_V2_BASELINE_OK scope=reader expected=${if(expected)1 else 0}")
            requireDecoration("knowledge-v2-reader-chrome","reader",expected)
            println("KNOWLEDGE_V2_PASS scope=reader expected=${if(expected)1 else 0}")
        }finally{DikoraAssetBitmapCache.drop(key)}
    }

    private fun assertMotifPixels(motif:SemanticsNodeInteraction){
        val b=motif.fetchSemanticsNode().boundsInWindow
        compose.runOnIdle {
            val view=compose.activity.window.decorView
            val origin=IntArray(2);view.getLocationInWindow(origin)
            val actual=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(actual))
                val x0=b.left.toInt()-origin[0];val y0=b.top.toInt()-origin[1]
                var pixels=0
                for(y in 2 until 22) {
                    // Same scanline in reserved blank space immediately before the motif: same opaque panel gradient.
                    val base=actual.getPixel(x0-8,y0+y)
                    for(x in 2 until 46){
                        val color=actual.getPixel(x0+x,y0+y)
                        if(listOf(16,8,0).sumOf{shift->abs(((color shr shift) and 255)-((base shr shift) and 255))}>=6) pixels++
                    }
                }
                assertTrue("Actual motif contains rendered strokes",pixels>=16)
            }finally{actual.recycle()}
        }
        println("KNOWLEDGE_V2_MOTIF_PIXELS_OK")
    }

    private fun requireDecoration(tag:String,scope:String,expected:Boolean){
        val n=compose.onAllNodesWithTag(tag,useUnmergedTree=true).fetchSemanticsNodes().size
        assertEquals("KNOWLEDGE_V2_DECOR_REQUIRED scope=$scope actual=$n",if(expected)1 else 0,n)
    }
}
