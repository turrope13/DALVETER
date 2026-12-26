package ru.dikora.app.ui

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import java.util.concurrent.atomic.AtomicInteger
import org.robolectric.RuntimeEnvironment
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
import ru.dikora.app.data.safety.*
import ru.dikora.app.ui.screens.SafetyScreen
import ru.dikora.app.ui.theme.DikoraAppearanceTheme

/** Actual passive guide cards in an isolated empty SafetyScreen. No emergency
 * call, notification permission, settings, contacts, plan, or scheduler action. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class, qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale=1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SafetyV2GuidesPresentationUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()

    @Test fun taigaDarkGuidesHaveSeparateMotifs390() =
        verify(AppearanceBasePalette.TAIGA_V2,true,AppearanceGlassMode.FROST,65,390,844,1f,true)
    @Test fun marbleLightGuidesHaveSeparateMotifs390() =
        verify(AppearanceBasePalette.MARBLE_V2,false,AppearanceGlassMode.FROST,65,390,844,1f,true)
    @Test fun guidesLegacyNoDecor390() =
        verify(AppearanceBasePalette.PEARL,false,AppearanceGlassMode.FROST,65,390,844,1f,false)
    @Test fun guidesOffNoDecor390() =
        verify(AppearanceBasePalette.TAIGA_V2,true,AppearanceGlassMode.OFF,65,390,844,1f,false)
    @Test fun guidesZeroNoDecor390() =
        verify(AppearanceBasePalette.TAIGA_V2,true,AppearanceGlassMode.FROST,0,390,844,1f,false)
    @Test @Config(qualifiers="ru-rRU-sw320dp-w320dp-h760dp-mdpi",fontScale=2f)
    fun guidesEnlargedNoDecor320() =
        verify(AppearanceBasePalette.TAIGA_V2,true,AppearanceGlassMode.FROST,65,320,760,2f,false)
    @Test @Config(qualifiers="ru-rRU-sw390dp-w844dp-h390dp-land-mdpi",fontScale=1f)
    fun guidesLandscapeNoDecor844() =
        verify(AppearanceBasePalette.TAIGA_V2,true,AppearanceGlassMode.FROST,65,844,390,1f,false)

    private val disclaimer="Краткие общие ориентиры, не медицинская инструкция. При угрозе жизни, ухудшении состояния или сомнениях обращайся в местную экстренную службу и следуй указаниям специалистов."
    private val emergency="Экстренная связь 112 — открыть телефон"
    private val guides = listOf(
        "Потерялся в лесу или незнакомой местности" to "Остановись в безопасном месте, оцени обстановку и постарайся связаться с доверенным лицом или местной экстренной службой. Не продолжай путь наугад. Береги заряд телефона и сообщи ориентиры, если можешь.",
        "Переохлаждение" to "Перейди в укрытие от ветра и влаги, попроси помощи и свяжись с экстренной службой при ухудшении состояния. Не оставляй человека одного; следуй указаниям диспетчера или медицинского специалиста.",
        "Перегрев" to "Прекрати нагрузку, перейди в более прохладное место и попроси помощи. При спутанности сознания, обмороке или быстром ухудшении немедленно обратись в экстренную службу и выполняй указания диспетчера.",
        "Гроза и ухудшение погоды" to "Прекрати деятельность на воде и открытых возвышенных местах, ищи безопасное укрытие. Держись подальше от воды и отдельных высоких объектов. Следуй местным предупреждениям и не выходи до улучшения условий.",
        "Травма" to "Обеспечь безопасность места, оцени необходимость срочной помощи и свяжись с местной экстренной службой при угрозе жизни или серьёзной травме. Не перемещай пострадавшего, если это может ухудшить состояние, кроме непосредственной опасности.",
        "Опасность на воде и льду" to "Не выходи на сомнительный лёд и не рискуй, пытаясь спасать человека самостоятельно. Позови помощь и вызови местную экстренную службу; следуй указаниям диспетчера. На воде используй подходящий спасательный жилет."
    )

    private fun verify(palette:AppearanceBasePalette,dark:Boolean,glass:AppearanceGlassMode,
        intensity:Int,width:Int,height:Int,font:Float,decor:Boolean) {
        val context=ApplicationProvider.getApplicationContext<Context>()
        assertTrue("Synthetic generic Application required",
            context.javaClass==Application::class.java && context===RuntimeEnvironment.getApplication())
        val writes=AtomicInteger()
        val storage=object:SafetyStorage {
            override fun load()=SafetyLoadResult.Success(SafetySnapshot(plans=emptyList(),contacts=emptyList(),checklists=emptyList()))
            override fun update(transform:(SafetySnapshot)->SafetySnapshot):SafetyWriteResult {
                writes.incrementAndGet();error("Guide styling must not write safety data")
            }
        }
        val repository=SafetyRepository(storage)
        var actualWidth=0;var actualHeight=0;var actualFont=0f;var actualDensity=0f;var surface=0
        compose.setContent {
            val config=LocalConfiguration.current;val density=LocalDensity.current
            SideEffect { actualWidth=config.screenWidthDp;actualHeight=config.screenHeightDp;actualFont=density.fontScale;actualDensity=density.density }
            DikoraAppearanceTheme(darkTheme=dark, appearance=AppearanceSettings(basePalette=palette,glassMode=glass,
                glassIntensity=intensity,motion=AppearanceMotion.OFF)) {
                val bg=MaterialTheme.colorScheme.surface.toArgb()
                SideEffect { surface=bg }
                SafetyScreen(repository,SafetyReminderScheduler(context),onBack={})
            }
        }
        compose.runOnIdle { assertEquals(width,actualWidth);assertEquals(height,actualHeight);assertEquals(font,actualFont,0f);assertEquals(1f,actualDensity,0f) }
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("Создать план безопасности").fetchSemanticsNodes().isNotEmpty()
        }
        // Never invoke the system dial action; prove the actual control exists
        // and retains its enabled 48dp target. The two section chips are the only clicks.
        assertEmergencyControl()
        section("Памятки").performClick().assertIsSelected()
        assertComplete(disclaimer,font)
        for ((title,body) in guides) {
            assertComplete(title,font)
            assertComplete(body,font)
        }
        // Preserve the original plans return affordance before the feature witness.
        section("Планы").performClick().assertIsSelected()
        assertEmergencyControl()
        section("Памятки").performClick().assertIsSelected()
        assertComplete(disclaimer,font)
        assertEquals("Safety guides must never write storage",0,writes.get())
        println("SAFETY_V2_GUIDES_ORIGINAL_CONTROLS_OK width=$width height=$height font=$font")
        val prefix="dv_safety_guide_v2_motif_"
        if (!decor) {
            for (i in guides.indices) compose.onNodeWithTag(prefix+i,useUnmergedTree=true).assertDoesNotExist()
            assertEquals(0,writes.get())
            println("SAFETY_V2_GUIDES_CONTROL_OK width=$width height=$height font=$font")
            return
        }
        assertEquals("SAFETY_V2_GUIDE_MOTIFS_REQUIRED",6,
            guides.indices.count { i -> compose.onAllNodesWithTag(prefix+i,useUnmergedTree=true).fetchSemanticsNodes().size==1 })
        for ((i,guide) in guides.withIndex()) {
            val slot=compose.onNodeWithTag(prefix+i,useUnmergedTree=true).performScrollTo().assertIsDisplayed().assertHasNoClickAction()
            slot.assertHeightIsEqualTo(12.dp).assertWidthIsAtLeast(260.dp)
            val bounds=slot.getUnclippedBoundsInRoot();val visible=slot.getBoundsInRoot()
            assertEquals(bounds.left.value,visible.left.value,1f);assertEquals(bounds.top.value,visible.top.value,1f)
            assertEquals(bounds.right.value,visible.right.value,1f);assertEquals(bounds.bottom.value,visible.bottom.value,1f)
            val body=compose.onNodeWithText(guide.second,useUnmergedTree=true).getUnclippedBoundsInRoot()
            val title=compose.onNodeWithText(guide.first,useUnmergedTree=true).getUnclippedBoundsInRoot()
            assertTrue("SAFETY_V2_GUIDE_MOTIF_AFTER_TEXT",title.bottom<=body.top && body.bottom<=bounds.top)
            val changed=assertNativeMotifPixels(slot,surface)
            println("SAFETY_V2_GUIDE_MOTIF_NATIVE_OK index=$i changed=$changed")
        }
        section("Планы").performClick().assertIsSelected()
        assertEmergencyControl()
        assertEquals(0,writes.get())
        println("SAFETY_V2_GUIDES_NATIVE_OK count=6 width=$width height=$height font=$font")
    }

    private fun section(label:String)=compose.onNode(hasText(label) and hasClickAction())
        .performScrollTo().assertIsDisplayed().assertIsEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)

    private fun assertEmergencyControl() {
        compose.onNode(hasText(emergency) and hasClickAction()).assertExists().assertIsEnabled()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        // No performClick/semantics invocation on emergency or reminder controls.
    }

    private fun assertComplete(text:String,font:Float) {
        val node=compose.onNodeWithText(text,useUnmergedTree=true).performScrollTo().assertIsDisplayed()
            .assertHasNoClickAction()
        val results=mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { action->assertTrue(action(results)) }
        val result=results.single()
        assertEquals(text,result.layoutInput.text.text)
        assertEquals(font,result.layoutInput.density.fontScale,0f)
        assertTrue("SAFETY_GUIDE_FULL_TEXT",result.lineCount>0 && !result.didOverflowHeight &&
            (0 until result.lineCount).none(result::isLineEllipsized))
        assertEquals(text.length,result.getLineEnd(result.lineCount-1,visibleEnd=true))
        for (i in 0 until result.lineCount) {
            val l=result.getLineLeft(i);val r=result.getLineRight(i);val t=result.getLineTop(i);val b=result.getLineBottom(i)
            assertTrue("SAFETY_GUIDE_LINE_CONTAINMENT",listOf(l,r,t,b).all{it.isFinite()} &&
                l>=-1f && t>=-1f && r<=result.size.width+1f && b<=result.size.height+1f && r>=l && b>=t)
        }
    }

    /** In-memory crop of actual activity decor, not a reconstruction or screenshot
     * artifact. Dedicated slot is painted with the real opaque theme surface,
     * so non-background pixels here must come from the draw-only motif. */
    private fun assertNativeMotifPixels(slot:SemanticsNodeInteraction,surface:Int):Int {
        compose.waitForIdle()
        val bounds=slot.fetchSemanticsNode().boundsInWindow
        return compose.runOnIdle {
            val view=compose.activity.window.decorView
            assertTrue(view.isAttachedToWindow && view.isLaidOut && view.width==390 && view.height==844)
            val origin=IntArray(2);view.getLocationInWindow(origin)
            val left=(bounds.left-origin[0]).roundToInt(); val top=(bounds.top-origin[1]).roundToInt()
            val w=bounds.width.roundToInt();val h=bounds.height.roundToInt()
            assertTrue(w in 260..390 && h==12 && left>=0 && top>=0 && left+w<=view.width && top+h<=view.height)
            val frame=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(frame))
                val pixels=IntArray(w*h);frame.getPixels(pixels,0,w,left,top,w,h)
                assertTrue(pixels.all{android.graphics.Color.alpha(it)==255})
                fun distance(a:Int,b:Int)=maxOf(abs(android.graphics.Color.red(a)-android.graphics.Color.red(b)),
                    abs(android.graphics.Color.green(a)-android.graphics.Color.green(b)),abs(android.graphics.Color.blue(a)-android.graphics.Color.blue(b)))
                val changed=pixels.count{distance(it,surface)>1}
                assertTrue("SAFETY_V2_MOTIF_REAL_PIXELS",changed>=24 && changed<pixels.size/2)
                changed
            } finally { frame.recycle() }
        }
    }
}
