package ru.dikora.app.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import java.security.MessageDigest
import kotlin.math.roundToInt
import ru.dikora.app.ui.theme.DalveterVisualGrammar
import ru.dikora.app.ui.theme.LocalDalveterVisualGrammar
import ru.dikora.app.ui.theme.LocalDalveterAppearanceSettings
import ru.dikora.app.ui.theme.resolveDalveterSwissPresentation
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
class CommunitySwissEditorialRedUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val initializes = AtomicInteger()
    private val otherWrites = AtomicInteger()

    @After fun noDomainWrites() {
        assertEquals(1, initializes.get())
        assertEquals(0, otherWrites.get())
    }

    @Test fun canonicalSwissOffExactForestAndActualLocalRoutes() =
        positive(AppearanceBasePalette.SWISS,"forest",AppearanceGlassMode.OFF,0,routeActions=true)
    @Test fun canonicalSwissZeroStillShowsExactForest() =
        positive(AppearanceBasePalette.SWISS,"forest",AppearanceGlassMode.FROST,0)
    @Test fun taigaUsesOwnPhoto()=positive(AppearanceBasePalette.TAIGA_V2,"taiga")
    @Test fun marbleUsesOwnPhoto()=positive(AppearanceBasePalette.MARBLE_V2,"marble")
    @Test fun auroraUsesOwnPhoto()=positive(AppearanceBasePalette.AURORA_V2,"aurora")
    @Test fun graphiteUsesOwnPhoto()=positive(AppearanceBasePalette.GRAPHITE_V2,"graphite")
    @Test fun woodUsesOwnPhoto()=positive(AppearanceBasePalette.WOOD_V2,"wood")
    @Test fun lakeUsesOwnPhoto()=positive(AppearanceBasePalette.LAKE_V2,"lake")
    @Test fun stoneUsesOwnPhoto()=positive(AppearanceBasePalette.STONE_V2,"stone")
    @Test fun legacyGrammarNoSwissArt()=fallback("legacy-grammar",AppearanceBasePalette.TAIGA_V2,grammar=DalveterVisualGrammar.LEGACY)
    @Test fun legacyPaletteNoSwissArt()=fallback("legacy-palette",AppearanceBasePalette.PEARL)
    @Test fun olderV2OffNoSwissArt()=fallback("v2-off",AppearanceBasePalette.TAIGA_V2,glass=AppearanceGlassMode.OFF)
    @Test fun olderV2ZeroNoSwissArt()=fallback("v2-zero",AppearanceBasePalette.TAIGA_V2,intensity=0)
    @Test @Config(qualifiers="ru-rRU-sw320dp-w320dp-h760dp-mdpi",fontScale=2f)
    fun enlargedCanonicalNoArtButControlsRemain()=fallback("large",AppearanceBasePalette.SWISS,glass=AppearanceGlassMode.OFF,intensity=0)
    @Test @Config(qualifiers="ru-rRU-sw390dp-w844dp-h390dp-land-mdpi",fontScale=1f)
    fun landscapeCanonicalNoArtButControlsRemain()=fallback("landscape",AppearanceBasePalette.SWISS,glass=AppearanceGlassMode.OFF,intensity=0)

    private var actionColor=0;private var canvasColor=0
    private fun positive(palette:AppearanceBasePalette,name:String,glass:AppearanceGlassMode=AppearanceGlassMode.FROST,
        intensity:Int=65,routeActions:Boolean=false) {
        val scope = "${palette.name}-${glass.name}-$intensity"
        render(palette,false,glass,intensity)
        overviewControls()
        if(routeActions) {
            compose.onNodeWithTag("community-create-draft").performScrollTo().assertIsDisplayed()
                .performTouchInput { click(center) }
            await("Новая публикация · локально").assertIsDisplayed()
            await("По умолчанию это личный черновик. Создание или подготовка не отправляет его в сеть.").assertExists()
            await("Закрыть").assertHasClickAction().performTouchInput{click(center)}
            goOverview()
        }
        publicationControls()
        goOverview()
        assertEquals(1,initializes.get());assertEquals(0,otherWrites.get())
        println("COMMUNITY_SWISS_RED_CONTROLS scope=$scope")
        val photo=compose.onAllNodesWithTag("community-swiss-photo",useUnmergedTree=true).fetchSemanticsNodes().size==1
        val rows=listOf("drafts","publications","personal").all {
            compose.onAllNodesWithTag("community-swiss-row-$it").fetchSemanticsNodes().size==1
        }
        assertTrue("COMMUNITY_SWISS_REQUIRED scope=$scope photo=$photo rows=$rows", photo && rows)
    }

    private fun goOverview() {
        compose.onNodeWithTag("community-section-OVERVIEW").performScrollTo().assertIsDisplayed().performTouchInput{click(center)}
        await("Мастерская материалов").performScrollTo().assertIsDisplayed()
    }

    private fun fallback(scope:String,palette:AppearanceBasePalette,glass:AppearanceGlassMode=AppearanceGlassMode.FROST,intensity:Int=65,
        grammar:DalveterVisualGrammar=DalveterVisualGrammar.SWISS) {
        val key=DikoraAssetBitmapCache.key("images/dalveter/swiss/community/forest.webp",640)
        val taiga=DikoraAssetBitmapCache.key("images/dalveter/themes-v2/taiga.webp",384)
        DikoraAssetBitmapCache.drop(key);DikoraAssetBitmapCache.drop(taiga)
        try {
            render(palette,false,glass,intensity,grammar)
            overviewControls()
            compose.onNodeWithTag("community-swiss-photo",useUnmergedTree=true).assertDoesNotExist()
            compose.onNodeWithTag("community-swiss-row-drafts").assertDoesNotExist()
            assertNull(DikoraAssetBitmapCache.get(key));assertNull(DikoraAssetBitmapCache.get(taiga))
            publicationControls()
            assertEquals(1,initializes.get());assertEquals(0,otherWrites.get())
            println("COMMUNITY_SWISS_RED_CONTROLS scope=$scope")
            println("COMMUNITY_SWISS_FALLBACK_OK scope=$scope")
        } finally { DikoraAssetBitmapCache.drop(key);DikoraAssetBitmapCache.drop(taiga) }
    }

    private fun render(palette: AppearanceBasePalette, dark: Boolean, glass: AppearanceGlassMode = AppearanceGlassMode.FROST, intensity:Int=65, grammar:DalveterVisualGrammar=DalveterVisualGrammar.SWISS) {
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
            glassMode=glass, glassIntensity=intensity, cardShape=AppearanceCardShape.ROUNDED,
            density=AppearanceDensity.COMPACT, motion=AppearanceMotion.OFF)
        compose.setContent {
            DikoraAppearanceTheme(darkTheme=dark, appearance=appearance) {
                CompositionLocalProvider(LocalDalveterVisualGrammar provides grammar) {
                    val tokens=resolveDalveterSwissPresentation(MaterialTheme.colorScheme,LocalDalveterAppearanceSettings.current)
                    SideEffect { actionColor=tokens.actionFill.toArgb();canvasColor=tokens.canvas.toArgb() }
                    CommunityScreen(repository, emptyList(), emptyList(), onBack={})
                }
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

}
