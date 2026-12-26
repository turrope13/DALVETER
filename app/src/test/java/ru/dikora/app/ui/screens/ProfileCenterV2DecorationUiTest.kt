package ru.dikora.app.ui.screens

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.*
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import ru.dikora.app.ui.theme.DikoraAssetBitmapCache

/** Actual passive Profile and ControlCenter presentation components; no root store,
 * private profile, fake account, network, map or file export. All actions local counters. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class, qualifiers="ru-rRU-w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ProfileCenterV2DecorationUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()

    @Test fun profileV2HeroUsesApprovedDecorativeArtAndSeparateMotif() =
        verify(true,AppearanceBasePalette.TAIGA_V2,AppearanceGlassMode.FROST,65,1f,390,true)

    @Test fun centerV2HelpUsesApprovedDecorativeArtAndSeparateMotif() =
        verify(false,AppearanceBasePalette.MARBLE_V2,AppearanceGlassMode.FROST,65,1f,390,true)

    @Test fun profileLegacyRetainsOriginalHeroWithoutV2Art() =
        verify(true,AppearanceBasePalette.PEARL,AppearanceGlassMode.FROST,65,1f,390,false)

    @Test fun centerOffRetainsOriginalHeadingWithoutArt() =
        verify(false,AppearanceBasePalette.MARBLE_V2,AppearanceGlassMode.OFF,65,1f,390,false)

    @Test fun profileOffRetainsOriginalHeroWithoutArt() =
        verify(true,AppearanceBasePalette.TAIGA_V2,AppearanceGlassMode.OFF,65,1f,390,false)

    @Test fun centerLegacyRetainsOriginalHeadingWithoutV2Art() =
        verify(false,AppearanceBasePalette.PEARL,AppearanceGlassMode.FROST,65,1f,390,false)

    @Test fun centerZeroRetainsOriginalHeadingWithoutArt() =
        verify(false,AppearanceBasePalette.MARBLE_V2,AppearanceGlassMode.CLEAR,0,1f,390,false)

    @Test fun profileZeroRetainsOriginalHeroWithoutArt() =
        verify(true,AppearanceBasePalette.TAIGA_V2,AppearanceGlassMode.CLEAR,0,1f,390,false)

    @Test @Config(qualifiers="ru-rRU-w320dp-h760dp-mdpi",fontScale=2f)
    fun profileDoubleFontRetainsFullHeadingWithoutArt() =
        verify(true,AppearanceBasePalette.TAIGA_V2,AppearanceGlassMode.FROST,65,2f,320,false)

    @Test @Config(qualifiers="ru-rRU-w320dp-h760dp-mdpi",fontScale=2f)
    fun centerDoubleFontRetainsFullHeadingWithoutArt() =
        verify(false,AppearanceBasePalette.MARBLE_V2,AppearanceGlassMode.FROST,65,2f,320,false)

    private fun verify(profile:Boolean,palette:AppearanceBasePalette,glass:AppearanceGlassMode,intensity:Int,
        font:Float,width:Int,expectArt:Boolean) {
        val scope=if(profile) "profile" else "center"
        val title=if(profile) "Профиль" else "Помощь и информация"
        var clicked=0
        val asset="images/dalveter/season_winter.webp"
        val cacheKey=DikoraAssetBitmapCache.key(asset,128)
        val decoded=if(expectArt) {
            // Access ActivityScenario on the test thread, before switching to IO.
            // Only the application context and actual asset decode cross dispatchers.
            val appContext=compose.activity.applicationContext
            runBlocking {
                withContext(Dispatchers.IO) { DikoraAssetBitmapCache.prefetch(appContext,asset,128) }
            }
        } else null
        if(expectArt) {
            assertNotNull(decoded)
            assertEquals(64,decoded!!.width)
            assertEquals(36,decoded.height)
        }
        try {
            compose.setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f,font)) {
                    DikoraAppearanceTheme(darkTheme=profile,appearance=AppearanceSettings(basePalette=palette,
                        glassMode=glass,glassIntensity=intensity,density=AppearanceDensity.COMPACT,
                        cardShape=AppearanceCardShape.ROUNDED,motion=AppearanceMotion.OFF)) {
                        Box(Modifier.size(width.dp,if(width==320) 760.dp else 844.dp)) {
                            if(profile) ProfileScreen(true,{}, { clicked++ },{}, {},{}, onOpenAppearance={})
                            else Column {
                                CenterSection(title,cardModifier=Modifier.testTag("center-local-panel")) {
                                    CenterRow("Синтетический статус","Нет данных","Проверка отображения")
                                    OutlinedButton(onClick={clicked++},
                                        modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).testTag("center-local-action")) {
                                        Text("Закрыть")
                                    }
                                }
                            }
                        }
                    }
                }
            }
            val heading=compose.onNodeWithText(title,useUnmergedTree=true).assertIsDisplayed()
            val headingBounds=heading.getUnclippedBoundsInRoot()
            val layouts=mutableListOf<TextLayoutResult>()
            heading.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(layouts)) }
            val layout=layouts.single()
            assertEquals(font,layout.layoutInput.density.fontScale,0f)
            assertFalse(layout.didOverflowHeight || layout.multiParagraph.didExceedMaxLines)
            assertEquals(title.length,layout.getLineEnd(layout.lineCount-1,visibleEnd=true))
            assertFalse((0 until layout.lineCount).any(layout::isLineEllipsized))
            val action=compose.onNodeWithTag(if(profile) "profile-row-account" else "center-local-action")
                .assertExists().assertIsEnabled().assertHasClickAction().assertHeightIsAtLeast(48.dp)
                .assertWidthIsAtLeast(48.dp)
            compose.runOnIdle { assertEquals(0,clicked) }
            println("PROFILE_CENTER_V2_CONTROLS_OK scope=$scope expectedArt=${if(expectArt) 1 else 0}")
            val photoTag="$scope-v2-art"
            val motifTag="$scope-v2-motif"
            if(expectArt) {
                val count=compose.onAllNodesWithTag(photoTag,useUnmergedTree=true).fetchSemanticsNodes().size
                assertEquals("PROFILE_CENTER_V2_ART_MISSING scope=$scope actual=$count",1,count)
                val image=compose.onNodeWithTag(photoTag,useUnmergedTree=true).assertIsDisplayed()
                    .assertHasNoClickAction().assertWidthIsEqualTo(64.dp).assertHeightIsEqualTo(36.dp)
                val motif=compose.onNodeWithTag(motifTag,useUnmergedTree=true).assertIsDisplayed()
                    .assertHasNoClickAction().assertWidthIsEqualTo(12.dp).assertHeightIsEqualTo(36.dp)
                val ib=image.getUnclippedBoundsInRoot(); val mb=motif.getUnclippedBoundsInRoot()
                assertTrue("Header art never overlaps real text",headingBounds.right<=ib.left && ib.right<=mb.left)
                assertEquals(ib.top.value,mb.top.value,1f)
                assertArtPixels(image,requireNotNull(decoded))
            } else {
                compose.onNodeWithTag(photoTag,useUnmergedTree=true).assertDoesNotExist()
                compose.onNodeWithTag(motifTag,useUnmergedTree=true).assertDoesNotExist()
            }
            if(profile) action.performScrollTo()
            action.assertIsDisplayed().performTouchInput { click(center) }
            compose.runOnIdle { assertEquals(1,clicked) }
            println("PROFILE_CENTER_V2_PASS scope=$scope expectedArt=${if(expectArt) 1 else 0}")
        } finally {
            if(expectArt) DikoraAssetBitmapCache.drop(cacheKey)
        }
    }

    private fun assertArtPixels(node:SemanticsNodeInteraction, reference:Bitmap) {
        val bounds=node.fetchSemanticsNode().boundsInWindow
        compose.runOnIdle {
            val view=compose.activity.window.decorView
            val origin=IntArray(2);view.getLocationInWindow(origin)
            val actual=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(actual))
                val colors=mutableSetOf<Int>()
                var matching=0
                for(u in listOf(.2f,.35f,.5f,.65f,.8f)) for(v in listOf(.2f,.35f,.5f,.65f,.8f)) {
                    val x=(bounds.left+bounds.width*u-origin[0]).toInt()
                    val y=(bounds.top+bounds.height*v-origin[1]).toInt()
                    assertTrue(x in 0 until actual.width && y in 0 until actual.height)
                    val observed=actual.getPixel(x,y); colors.add(observed)
                    val expected=reference.getPixel((reference.width*u).toInt(),(reference.height*v).toInt())
                    val difference=listOf(16,8,0).sumOf { shift -> abs(((observed shr shift) and 255)-((expected shr shift) and 255)) }
                    if(difference<=96) matching++
                }
                assertTrue("Actual art is not a flat fallback",colors.size>=8)
                assertTrue("Actual art matches bundled original colors",matching>=18)
            } finally { actual.recycle() }
        }
        println("PROFILE_CENTER_V2_ART_PIXELS_OK")
    }
}
