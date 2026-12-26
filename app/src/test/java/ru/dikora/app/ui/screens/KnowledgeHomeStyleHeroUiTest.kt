package ru.dikora.app.ui.screens

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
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
import java.util.concurrent.atomic.AtomicInteger

/** Actual catalogue home, exact shipped public article records, no personal data or writes.
 * The old identifier action remains the sole action; never open a source/network/AI operation.
 * Positive acceptance measures the physical relation of existing nodes, not just a new marker. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class, qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class KnowledgeHomeStyleHeroUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val writes=AtomicInteger()
    private var exits=0
    @After fun noWrites(){assertEquals(0,writes.get());assertEquals(0,exits)}

    @Test fun taigaHeroUsesHomePhysicalCardGrammar() = exercise("taiga",AppearanceBasePalette.TAIGA_V2,true,AppearanceGlassMode.FROST,65,390,1f,true)
    @Test fun marbleHeroUsesHomePhysicalCardGrammar() = exercise("marble",AppearanceBasePalette.MARBLE_V2,false,AppearanceGlassMode.FROST,65,390,1f,true)
    @Test fun legacyCatalogueRetainsExistingHeroAndAction() = exercise("legacy",AppearanceBasePalette.PEARL,false,AppearanceGlassMode.FROST,65,390,1f,false)
    @Test fun v2GlassOffRetainsExistingHeroAndAction() = exercise("off",AppearanceBasePalette.TAIGA_V2,true,AppearanceGlassMode.OFF,65,390,1f,false)
    @Test fun v2ZeroIntensityRetainsExistingHeroAndAction() = exercise("zero",AppearanceBasePalette.TAIGA_V2,true,AppearanceGlassMode.FROST,0,390,1f,false)
    @Test @Config(qualifiers="ru-rRU-sw320dp-w320dp-h760dp-mdpi",fontScale=2f)
    fun enlargedV2RetainsCompleteCatalogueAndIdentifier() = exercise("large",AppearanceBasePalette.TAIGA_V2,true,AppearanceGlassMode.FROST,65,320,2f,false)

    private fun exercise(scope:String,palette:AppearanceBasePalette,dark:Boolean,glass:AppearanceGlassMode,intensity:Int,width:Int,font:Float,expected:Boolean) {
        val ctx=compose.activity.applicationContext
        val catalogue=AssetKnowledgeCatalogProvider(ctx).load().getOrThrow()
        val published=catalogue.articles.filter{!it.isArchived && it.sourceStatus!=KnowledgeSourceStatus.WITHDRAWN}
        val counts="${published.size} материалов · ${published.count{it.isOfflineAvailable}} офлайн"
        assertTrue(published.isNotEmpty())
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
        var actualWidth=0;var actualFont=0f
        compose.setContent {
            val configuration=LocalContext.current.resources.configuration;val density=LocalDensity.current
            SideEffect { actualWidth=configuration.screenWidthDp;actualFont=density.fontScale }
            DikoraAppearanceTheme(darkTheme=dark,appearance=AppearanceSettings(basePalette=palette,glassMode=glass,
                glassIntensity=intensity,density=AppearanceDensity.COMPACT,cardShape=AppearanceCardShape.ROUNDED,
                iconStyle=AppearanceIconStyle.OUTLINE,motion=AppearanceMotion.OFF)) {
                KnowledgeScreen(repo,collections,onBack={exits++})
            }
        }
        await(hasText("База знаний")).assertExists()
        compose.runOnIdle{assertEquals(width,actualWidth);assertEquals(font,actualFont,0f)}
        complete("База знаний",font)
        // Verify the actual passive hero while the header is in the viewport.
        // At 200% a later CTA scroll can dispose this LazyColumn content.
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
        // Real original route is proven before any new visual relation is checked.
        reveal(hasTestTag("knowledge-catalogue-identifier"))
        identifier.performScrollTo().assertIsDisplayed().assertIsEnabled()
        println("KNOWLEDGE_HOME_HERO_CONTROLS_OK scope=$scope expected=${if(expected)1 else 0}")
        if(expected){
            // Normal-size positive cases must prove real physical enclosure and runtime ancestry.
            val h=hero.getUnclippedBoundsInRoot();val a=identifier.getUnclippedBoundsInRoot()
            val inside=a.left>=h.left && a.right<=h.right && a.top>=h.top && a.bottom<=h.bottom
            assertEquals("KNOWLEDGE_HOME_HERO_CTA_CONTAINMENT_REQUIRED scope=$scope actual=${if(inside)1 else 0}",1,if(inside)1 else 0)
            identifier.assert(hasAnyAncestor(hasTestTag("knowledge-catalogue-hero")))
            reveal(hasTestTag("knowledge-catalogue-hero"))
            val title=compose.onNodeWithText("База знаний",useUnmergedTree=true).assertIsDisplayed()
            val badge=compose.onNodeWithTag("knowledge-catalogue-book",useUnmergedTree=true)
                .assertIsDisplayed().assertHasNoClickAction().assertWidthIsEqualTo(52.dp).assertHeightIsEqualTo(52.dp)
            val t=title.getUnclippedBoundsInRoot();val b=badge.getUnclippedBoundsInRoot()
            assertTrue("Header text is beside icon well, not below it",b.right<=t.left && t.top<b.bottom && t.bottom>b.top)
            assertTrue("Home-style balanced horizontal insets",(a.left-h.left).value in 12f..20f && (h.right-a.right).value in 12f..20f)
            val arrow=compose.onNodeWithTag("knowledge-v2-identifier-arrow",useUnmergedTree=true).assertIsDisplayed()
                .assertHasNoClickAction().assertWidthIsAtLeast(24.dp).assertHeightIsAtLeast(24.dp)
            val arrowBounds=arrow.getUnclippedBoundsInRoot()
            val label=compose.onNodeWithText("Определитель по признакам",useUnmergedTree=true).getUnclippedBoundsInRoot()
            assertTrue("Arrow is separate and inside real CTA",label.right<=arrowBounds.left && a.right>=arrowBounds.right)
            assertEquals((a.left.value+a.right.value)/2f,(label.left.value+label.right.value)/2f,2f)
            println("KNOWLEDGE_HOME_HERO_NATIVE_GEOMETRY_OK scope=$scope")
        }else{
            // This actual button remains separate even when its old hero is no longer
            // composed after scrolling at large font; do not query disposed geometry.
            identifier.assert(hasAnyAncestor(hasTestTag("knowledge-catalogue-hero")).not())
            compose.onNodeWithTag("knowledge-v2-identifier-arrow",useUnmergedTree=true).assertDoesNotExist()
        }
        println("KNOWLEDGE_HOME_HERO_PASS scope=$scope expected=${if(expected)1 else 0}")
    }

    private fun unexpectedWrite():Nothing{writes.incrementAndGet();error("Read-only public catalogue fixture")}
    private fun await(matcher:SemanticsMatcher):SemanticsNodeInteraction{
        compose.waitUntil(20_000){compose.onAllNodes(matcher).fetchSemanticsNodes().size==1}
        return compose.onNode(matcher)
    }
    private fun reveal(matcher:SemanticsMatcher){
        compose.onNodeWithTag("knowledge-catalogue-list").performScrollToNode(matcher)
    }
    private fun complete(text:String,font:Float){
        reveal(hasText(text))
        val label=compose.onNode(hasText(text) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),useUnmergedTree=true)
            .performScrollTo().assertIsDisplayed()
        val result=mutableListOf<TextLayoutResult>()
        label.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(result))}
        val layout=result.single()
        assertEquals(text,layout.layoutInput.text.text)
        assertEquals(font,layout.layoutInput.density.fontScale,0f)
        assertFalse(layout.didOverflowHeight || layout.multiParagraph.didExceedMaxLines || (0 until layout.lineCount).any(layout::isLineEllipsized))
        assertEquals(text.length,layout.getLineEnd(layout.lineCount-1,visibleEnd=true))
    }
}
