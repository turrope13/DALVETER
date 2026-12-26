package ru.dikora.app.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlin.math.abs
import java.util.concurrent.atomic.AtomicInteger
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.*
import ru.dikora.app.data.community.*
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import ru.dikora.app.ui.theme.DikoraAssetBitmapCache

/** Actual local community UI with empty, immutable synthetic state. No identity,
 * materials, personal photos, network or write actions are provided. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CommunityV2PresentationUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val initializes = AtomicInteger()
    private val otherWrites = AtomicInteger()

    @After fun noDomainWrites() {
        assertEquals(1, initializes.get())
        assertEquals(0, otherWrites.get())
    }

    @Test fun v2OverviewRetainsHonestMetricsAndShowsApprovedDecorativeImage() {
        val ctx = compose.activity.applicationContext
        val asset = "images/dalveter/season_winter.webp"
        val cacheKey = DikoraAssetBitmapCache.key(asset, 128)
        val decoded = runBlocking { withContext(Dispatchers.IO) { DikoraAssetBitmapCache.prefetch(ctx, asset, 128) } }
        val reference = requireNotNull(decoded)
        assertTrue(reference.width in 60..70 && reference.height in 32..40)
        try {
            render(AppearanceBasePalette.TAIGA_V2, true)
            overviewControls()
            println("COMMUNITY_V2_CONTROLS_OK case=overview")
            val count = compose.onAllNodesWithTag("community-v2-overview-art", useUnmergedTree = true).fetchSemanticsNodes().size
            assertEquals("COMMUNITY_V2_ART_MISSING case=overview actual=$count", 1, count)
            val art = compose.onNodeWithTag("community-v2-overview-art", useUnmergedTree = true)
                .performScrollTo().assertIsDisplayed().assertHasNoClickAction()
                .assertWidthIsEqualTo(64.dp).assertHeightIsEqualTo(36.dp)
            val heading = compose.onNodeWithText("Мастерская материалов", useUnmergedTree = true).assertIsDisplayed()
            val motif = compose.onNodeWithTag("community-v2-overview-motif", useUnmergedTree = true)
                .assertIsDisplayed().assertHasNoClickAction().assertWidthIsEqualTo(12.dp).assertHeightIsEqualTo(36.dp)
            assertTrue(heading.getUnclippedBoundsInRoot().right <= art.getUnclippedBoundsInRoot().left)
            assertTrue(art.getUnclippedBoundsInRoot().right <= motif.getUnclippedBoundsInRoot().left)
            assertActualArt(art, reference)
            println("COMMUNITY_V2_PASS case=overview")
        } finally { DikoraAssetBitmapCache.drop(cacheKey) }
    }

    @Test fun v2EmptyPublicationsKeepsOfflineTruthAndDecoratesOnlyBlankEdges() {
        render(AppearanceBasePalette.MARBLE_V2, false)
        publicationControls()
        println("COMMUNITY_V2_CONTROLS_OK case=publications")
        val count = compose.onAllNodesWithTag("community-v2-empty-panel", useUnmergedTree = true).fetchSemanticsNodes().size
        assertEquals("COMMUNITY_V2_ART_MISSING case=publications actual=$count", 1, count)
        val panel = compose.onNodeWithTag("community-v2-empty-panel", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
            .assertHasNoClickAction()
        val left = compose.onNodeWithTag("community-v2-empty-left", useUnmergedTree = true).assertIsDisplayed()
            .assertHasNoClickAction().assertWidthIsEqualTo(12.dp).assertHeightIsEqualTo(36.dp).getUnclippedBoundsInRoot()
        val right = compose.onNodeWithTag("community-v2-empty-right", useUnmergedTree = true).assertIsDisplayed()
            .assertHasNoClickAction().assertWidthIsEqualTo(12.dp).assertHeightIsEqualTo(36.dp).getUnclippedBoundsInRoot()
        val badge = compose.onNodeWithTag("community-v2-empty-badge", useUnmergedTree = true).assertIsDisplayed()
            .assertHasNoClickAction().assertWidthIsEqualTo(48.dp).assertHeightIsEqualTo(48.dp).getUnclippedBoundsInRoot()
        assertTrue(left.right <= badge.left && badge.right <= right.left)
        assertEquals((panel.getUnclippedBoundsInRoot().left.value + panel.getUnclippedBoundsInRoot().right.value)/2f,
            (badge.left.value+badge.right.value)/2f, 1f)
        assertEquals(left.top.value,right.top.value,1f)
        compose.onNodeWithTag("community-v2-overview-art", useUnmergedTree = true).assertDoesNotExist()
        println("COMMUNITY_V2_PASS case=publications")
    }

    @Test fun legacyPaletteDoesNotGainV2Decoration() {
        render(AppearanceBasePalette.PEARL, false)
        overviewControls()
        noHeaderArt()
        publicationControls()
        noEmptyArt()
        println("COMMUNITY_V2_PASS case=legacy")
    }

    @Test fun noGlassV2PreservesExistingOfflineEmptyCard() {
        render(AppearanceBasePalette.AURORA_V2, true, AppearanceGlassMode.OFF)
        overviewControls()
        noHeaderArt()
        publicationControls()
        noEmptyArt()
        println("COMMUNITY_V2_PASS case=off")
    }

    @Test @Config(qualifiers = "ru-rRU-sw320dp-w320dp-h760dp-mdpi", fontScale = 2f)
    fun enlargedTextRemainsCompleteAndHasNoDecorativeHeader() {
        render(AppearanceBasePalette.TAIGA_V2, true)
        overviewControls()
        noHeaderArt()
        assertComplete("Мастерская материалов",2f)
        publicationControls()
        compose.onNodeWithTag("community-v2-empty-left", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("community-v2-empty-right", useUnmergedTree = true).assertDoesNotExist()
        assertComplete("Подтверждённых публикаций нет",2f)
        println("COMMUNITY_V2_PASS case=large")
    }

    private fun render(palette: AppearanceBasePalette, dark: Boolean, glass: AppearanceGlassMode = AppearanceGlassMode.FROST) {
        val ctx=compose.activity.applicationContext
        val initial=CommunitySnapshot()
        val store=object : CommunityStorage {
            override fun load() = CommunityLoadResult.Success(initial)
            override fun update(transform: (CommunitySnapshot) -> CommunitySnapshot): CommunityWriteResult {
                val candidate=transform(initial)
                if (candidate==initial && initializes.compareAndSet(0,1)) return CommunityWriteResult.Saved(initial)
                otherWrites.incrementAndGet()
                error("Unexpected update in synthetic community fixture")
            }
        }
        val repository=CommunityRepository(store,CommunityPhotoStore(ctx))
        val appearance=AppearanceSettings(basePalette=palette, iconStyle=AppearanceIconStyle.OUTLINE,
            glassMode=glass, glassIntensity=65, cardShape=AppearanceCardShape.ROUNDED,
            density=AppearanceDensity.COMPACT, motion=AppearanceMotion.OFF)
        compose.setContent {
            DikoraAppearanceTheme(darkTheme=dark, appearance=appearance) {
                CommunityScreen(repository, emptyList(), emptyList(), onBack={})
            }
        }
        await("Мастерская материалов").assertExists()
    }

    private fun await(text: String, substring:Boolean=false): SemanticsNodeInteraction {
        val matcher=hasText(text,substring=substring)
        compose.waitUntil(20_000){compose.onAllNodes(matcher).fetchSemanticsNodes().size==1}
        return compose.onNode(matcher)
    }

    private fun overviewControls() {
        await("Локальные материалы и подготовка · публикация в интернете не подключена").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("community-create-draft").performScrollTo().assertIsDisplayed()
            .assertHasClickAction().assertIsEnabled().assertHeightIsAtLeast(56.dp)
        for ((key,value) in listOf("drafts" to "0","prepared" to "0","unfinished" to "0","profile" to "0 из 5")) {
            val card=hasTestTag("community-metric-$key")
            compose.onNode(card,useUnmergedTree=true).performScrollTo().assertIsDisplayed()
            compose.onNode(hasText(value) and hasAnyAncestor(card),useUnmergedTree=true).assertExists()
        }
        await("Подписчики, просмотры и лайки не рассчитываются.",substring=true).performScrollTo().assertIsDisplayed()
        await("Материалов пока нет").performScrollTo().assertIsDisplayed()
        // Return to the top without invoking any data action.
        await("Мастерская материалов").performScrollTo().assertIsDisplayed()
    }

    private fun publicationControls() {
        compose.onNodeWithTag("community-section-PUBLICATIONS").performScrollTo().assertIsDisplayed()
            .assertHasClickAction().assertHeightIsAtLeast(48.dp).performTouchInput { click(center) }
        await("Сетевая функция пока не подключена. Лента, чужие профили, лайки, комментарии и счётчики активности не загружаются и не имитируются.")
            .performScrollTo().assertIsDisplayed()
        await("Подтверждённых публикаций нет").performScrollTo().assertIsDisplayed()
        await("Локальные черновики не считаются опубликованными.").performScrollTo().assertIsDisplayed()
        compose.onAllNodesWithTag("community-draft-preview").assertCountEquals(0)
    }

    private fun noHeaderArt() {
        compose.onNodeWithTag("community-v2-overview-art", useUnmergedTree=true).assertDoesNotExist()
        compose.onNodeWithTag("community-v2-overview-motif", useUnmergedTree=true).assertDoesNotExist()
    }
    private fun noEmptyArt() {
        compose.onNodeWithTag("community-v2-empty-panel", useUnmergedTree=true).assertDoesNotExist()
        compose.onNodeWithTag("community-v2-empty-left", useUnmergedTree=true).assertDoesNotExist()
        compose.onNodeWithTag("community-v2-empty-right", useUnmergedTree=true).assertDoesNotExist()
    }
    private fun assertComplete(text:String,font:Float) {
        val n=compose.onNode(hasText(text) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),useUnmergedTree=true)
            .performScrollTo().assertIsDisplayed()
        val layouts=mutableListOf<TextLayoutResult>()
        n.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(layouts))}
        val l=layouts.single()
        assertEquals(font,l.layoutInput.density.fontScale,0f)
        assertFalse(l.didOverflowHeight || l.didOverflowWidth || (0 until l.lineCount).any(l::isLineEllipsized))
        assertEquals(text.length,l.getLineEnd(l.lineCount-1,visibleEnd=true))
    }

    /** Verify native pixels of original decorative crop, not semantic tag or cache alone. */
    private fun assertActualArt(node:SemanticsNodeInteraction, reference:Bitmap) {
        val bounds=node.fetchSemanticsNode().boundsInWindow
        compose.runOnIdle {
            val view=compose.activity.window.decorView
            val origin=IntArray(2);view.getLocationInWindow(origin)
            val actual=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(actual))
                var match=0
                val colors=mutableSetOf<Int>()
                val fractions=listOf(.20f,.35f,.50f,.65f,.80f)
                for(u in fractions) for(v in fractions) {
                    val x=(bounds.left+bounds.width*u-origin[0]).toInt()
                    val y=(bounds.top+bounds.height*v-origin[1]).toInt()
                    assertTrue(x in 0 until actual.width && y in 0 until actual.height)
                    val a=actual.getPixel(x,y)
                    colors.add(a)
                    val e=reference.getPixel((reference.width*u).toInt(),(reference.height*v).toInt())
                    if(listOf(16,8,0).sumOf{shift->abs(((a shr shift) and 255)-((e shr shift) and 255))}<=96)match++
                }
                assertTrue(colors.size>=8)
                assertTrue(match>=18)
            } finally {actual.recycle()}
        }
        println("COMMUNITY_V2_ART_PIXELS_OK")
    }
}
