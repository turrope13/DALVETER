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
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.roundToInt
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.*
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import ru.dikora.app.ui.theme.resolveDalveterAppearanceScheme

/** Actual hub components with synthetic callback counters. Compare the rendered
 * surfaces against the already approved Home's own chrome resolver, not a mock. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="ru-rRU-w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DalveterHubHomeStyleUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private var calls=0

    @Test fun toolsMarbleUsesApprovedHomeSurfaceAndMeasuredTitle() =
        verify("tools",AppearanceBasePalette.MARBLE_V2,false)
    @Test fun moreTaigaUsesApprovedHomeSurfaceAndMeasuredTitle() =
        verify("more",AppearanceBasePalette.TAIGA_V2,true)
    @Test fun outingV2CentersCopyWithoutChangingPrimaryAction() =
        verify("outing",AppearanceBasePalette.AURORA_V2,true)
    @Test @Config(qualifiers="ru-rRU-w320dp-h760dp-mdpi")
    fun doubleFontStillHasCompleteSingleColumnAndIndependentActions() {
        render("tools",AppearanceBasePalette.TAIGA_V2,true,2f,320,760)
        val a=card("dalveter-hub-section-0-action-0").performScrollTo().assertIsDisplayed()
        val left=a.getUnclippedBoundsInRoot()
        textProof("Карта и места",2f);textProof("Точки и маршруты",2f)
        val b=card("dalveter-hub-section-0-action-1").performScrollTo().assertIsDisplayed()
        val right=b.getUnclippedBoundsInRoot()
        textProof("Офлайн-карты",2f);textProof("Пакеты территорий и состояние данных",2f)
        assertEquals(left.left.value,right.left.value,1f)
        assertEquals(left.right.value,right.right.value,1f)
        b.performTouchInput { click(center) }
        compose.runOnIdle { assertEquals(1,calls) }
        println("HUB_HOME_STYLE_CONTROL_PASS case=large")
    }

    private fun render(slug:String,palette:AppearanceBasePalette,dark:Boolean,font:Float=1f,width:Int=390,height:Int=844):AppearanceSettings {
        val callback:()->Unit={calls++}
        val settings=AppearanceSettings(basePalette=palette,cardShape=AppearanceCardShape.ROUNDED,
            density=AppearanceDensity.COMPACT,glassMode=AppearanceGlassMode.FROST,glassIntensity=65,
            iconStyle=AppearanceIconStyle.OUTLINE,motion=AppearanceMotion.OFF)
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f,font)) {
                DikoraAppearanceTheme(darkTheme=dark,appearance=settings) {
                    Box(Modifier.size(width.dp,height.dp)) {
                        when(slug) {
                            "tools" -> ToolsHubScreen(callback,callback,callback,callback,callback,callback,callback,
                                onOpenFieldMode=callback,onOpenPlaces=callback)
                            "more" -> MoreHubScreen(callback,callback,callback,callback,callback,callback,callback,onOpenKnowledge=callback)
                            else -> OutingHubScreen(callback,callback,callback,callback,callback,callback,callback,callback)
                        }
                    }
                }
            }
        }
        compose.runOnIdle { assertEquals(0,calls) }
        return settings
    }

    private fun verify(slug:String,palette:AppearanceBasePalette,dark:Boolean) {
        val settings=render(slug,palette,dark)
        val base=if(slug=="more") "dalveter-hub-section-1-action-" else "dalveter-hub-section-0-action-"
        val labels=when(slug) {
            "tools" -> listOf("Карта и места","Точки и маршруты","Офлайн-карты","Пакеты территорий и состояние данных")
            "more" -> listOf("Справочник","Природа и полезные знания","Поиск по приложению","Найти материалы и личные записи")
            else -> listOf("Мои планы","Планировщик и чек-листы","Создать план","Подготовка следующей поездки")
        }
        val a=card(base+"0").performScrollTo().assertIsDisplayed()
        val b=card(base+"1").assertIsDisplayed()
        val l=a.getUnclippedBoundsInRoot();val r=b.getUnclippedBoundsInRoot()
        assertEquals((l.right-l.left).value,(r.right-r.left).value,1f)
        assertEquals((l.bottom-l.top).value,(r.bottom-r.top).value,1f)
        assertEquals(l.top.value,r.top.value,1f)
        assertEquals(6f,(r.left-l.right).value,1f)
        for(tag in listOf(base+"0",base+"1")) {
            val icon=compose.onNodeWithTag("$tag-icon",useUnmergedTree=true).assertHasNoClickAction()
                .assertWidthIsEqualTo(44.dp).assertHeightIsEqualTo(44.dp).getUnclippedBoundsInRoot()
            val arrow=compose.onNodeWithTag("$tag-arrow",useUnmergedTree=true).assertHasNoClickAction()
                .assertWidthIsEqualTo(44.dp).assertHeightIsEqualTo(44.dp).getUnclippedBoundsInRoot()
            assertEquals((icon.top.value+icon.bottom.value)/2f,(arrow.top.value+arrow.bottom.value)/2f,1f)
        }
        val proofs=labels.map{ textProof(it,1f) }
        val colors=resolveDalveterAppearanceScheme(settings,dark)
        val proof=surfaceProof(a, if(slug=="outing") b else null, colors,settings)
        val centerDelta=proofs.maxOf{it.centerDelta}
        val baseline=abs(proofs[1].firstBaseline-proofs[3].firstBaseline)
        // Clicking an already existing target is confined to this local fixture.
        b.performTouchInput{ click(center) }
        compose.runOnIdle { assertEquals(1,calls) }
        println("HUB_HOME_STYLE_CONTROLS_OK case=$slug")
        assertTrue("HUB_HOME_STYLE_MEASURED_REJECTED case=$slug surfaceDelta=${proof} centerDelta=$centerDelta subtitleDelta=$baseline",
            proof<=8 && centerDelta<=1.5f && baseline<=1f)
        // Metadata is only an additional post-geometry check, never the RED cause.
        for(i in listOf(0,2)) {
            assertEquals(TextAlign.Center,proofs[i].layout.layoutInput.style.textAlign)
            assertEquals(18.sp,proofs[i].layout.layoutInput.style.fontSize)
            assertEquals(24.sp,proofs[i].layout.layoutInput.style.lineHeight)
        }
        for(i in listOf(1,3)) {
            assertEquals(TextAlign.Center,proofs[i].layout.layoutInput.style.textAlign)
            assertEquals(13.sp,proofs[i].layout.layoutInput.style.fontSize)
            assertEquals(17.sp,proofs[i].layout.layoutInput.style.lineHeight)
        }
        println("HUB_HOME_STYLE_PASS case=$slug")
    }

    private fun card(tag:String)=compose.onNodeWithTag(tag).assertHasClickAction()
        .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
    private data class TextProof(val centerDelta:Float,val firstBaseline:Float,val layout:TextLayoutResult)
    private fun textProof(value:String,font:Float):TextProof {
        val node=compose.onNode(hasText(value) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),useUnmergedTree=true)
            .assertIsDisplayed()
        val layouts=mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(layouts))}
        val l=layouts.single()
        assertEquals(font,l.layoutInput.density.fontScale,0f)
        assertEquals(value,l.layoutInput.text.text)
        assertFalse(l.didOverflowHeight || l.didOverflowWidth || (0 until l.lineCount).any(l::isLineEllipsized))
        assertEquals(value.length,l.getLineEnd(l.lineCount-1,visibleEnd=true))
        val n=node.fetchSemanticsNode()
        val target=n.positionInRoot.x+n.size.width/2f
        val delta=(0 until l.lineCount).maxOf{i->
            abs(target-(n.positionInRoot.x+(l.getLineLeft(i)+l.getLineRight(i))/2f))
        }
        return TextProof(delta,n.positionInRoot.y+l.getLineBaseline(0),l)
    }

    private fun surfaceProof(card:SemanticsNodeInteraction,primary:SemanticsNodeInteraction?,
                             colors:androidx.compose.material3.ColorScheme,settings:AppearanceSettings):Int {
        val bounds=card.fetchSemanticsNode().boundsInWindow
        val primaryBounds=primary?.fetchSemanticsNode()?.boundsInWindow
        val chrome=homeDashboardChromeTokens(colors,settings.glassMode,settings.glassIntensity)
        var maxDelta=0
        compose.runOnIdle {
            val view=compose.activity.window.decorView
            val origin=IntArray(2);view.getLocationInWindow(origin)
            val actual=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(actual))
                fun contrast(a:Color,b:Color):Float {
                    val x=a.luminance();val y=b.luminance()
                    return (maxOf(x,y)+.05f)/(minOf(x,y)+.05f)
                }
                fun rgb(a:Int,b:Int,t:Float):Int {
                    var c=0xff000000.toInt()
                    for(shift in listOf(16,8,0)){
                        val x=(a shr shift) and 255;val y=(b shr shift) and 255
                        c=c or ((x+(y-x)*t).roundToInt().coerceIn(0,255) shl shift)
                    }
                    return c
                }
                fun delta(a:Int,b:Int)=listOf(16,8,0).sumOf{shift->abs(((a shr shift) and 255)-((b shr shift) and 255))}
                // The first 9px are inside the card but outside its 12dp content.
                // All samples are away from rounded corner, border and glyphs.
                for (f in listOf(.40f,.60f,.80f)) {
                    val x=(bounds.left-origin[0]+9f).roundToInt()
                    val y=(bounds.top-origin[1]+bounds.height*f).roundToInt()
                    assertTrue(x in 0 until actual.width && y in 0 until actual.height)
                    val at=((y+0.5f+origin[1]-bounds.top)/bounds.height).coerceIn(0f,1f)
                    val expected=if(at<=.34f)rgb(chrome.top.toArgb(),chrome.center.toArgb(),at/.34f)
                        else rgb(chrome.center.toArgb(),chrome.bottom.toArgb(),(at-.34f)/.66f)
                    val pixel=actual.getPixel(x,y)
                    maxDelta=maxOf(maxDelta,delta(pixel,expected))
                    assertTrue("Real text role contrast against actual card surface",contrast(colors.onSurface,Color(pixel))>=4.5f)
                    assertTrue("Real secondary role contrast against actual card surface",contrast(colors.onSurfaceVariant,Color(pixel))>=4.5f)
                }
                primaryBounds?.let {
                    val x=(it.center.x-origin[0]).roundToInt()
                    val y=(it.bottom-origin[1]-5f).roundToInt()
                    assertTrue(x in 0 until actual.width && y in 0 until actual.height)
                    assertEquals(colors.primary.toArgb(),actual.getPixel(x,y))
                }
            } finally {actual.recycle()}
        }
        return maxDelta
    }
}
