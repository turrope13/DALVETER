package ru.dikora.app.ui.theme

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.data.appearance.AppearanceGlassMode
import ru.dikora.app.data.appearance.AppearanceMotion
import ru.dikora.app.data.appearance.AppearanceSettings
import kotlin.math.roundToInt

/** Actual draw-only native motif, synthetic fixture, no portrait/photo claim or map. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], qualifiers="ru-rRU-sw320dp-w320dp-h760dp-mdpi", fontScale=2f, application=Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DalveterV2PresentationUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()

    @Test fun nativeOrnamentChangesOnlyDecorativePixelsAndPreservesTouchAndOffFallback() {
        val setting=mutableStateOf(AppearanceSettings(basePalette=AppearanceBasePalette.LAKE_V2,
            glassMode=AppearanceGlassMode.OFF,motion=AppearanceMotion.OFF))
        var clicks=0
        var width=0; var height=0; var font=0f; var density=0f
        compose.setContent {
            val configuration=LocalConfiguration.current
            val display=LocalDensity.current
            SideEffect { width=configuration.screenWidthDp; height=configuration.screenHeightDp; font=display.fontScale; density=display.density }
            DikoraAppearanceTheme(true,setting.value) {
                val current=setting.value
                val colors=MaterialTheme.colorScheme
                val tokens=resolveDalveterV2Presentation(current,colors)
                Column {
                    Box(Modifier.size(160.dp,48.dp).background(colors.surface).testTag("motif-slot")) {
                        DalveterV2DecorativeMotif(Modifier.size(160.dp,48.dp),current,colors)
                    }
                    Box(Modifier.size(160.dp,64.dp).dalveterV2PanelChrome(tokens,RoundedCornerShape(12.dp))
                        .testTag("decor-action").clickable { clicks++ }) {
                        Text("Открыть",color=colors.onSurface)
                    }
                }
            }
        }
        compose.runOnIdle { assertEquals(320,width); assertEquals(760,height); assertEquals(2f,font,0f); assertEquals(1f,density,0f) }
        val slot=compose.onNodeWithTag("motif-slot").assertIsDisplayed().assertHasNoClickAction()
            .assertWidthIsEqualTo(160.dp).assertHeightIsEqualTo(48.dp)
        val button=compose.onNodeWithTag("decor-action").assertIsDisplayed().assertHasClickAction()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        val oldButton=button.getUnclippedBoundsInRoot()
        val oldSlot=slot.getUnclippedBoundsInRoot()
        fun pixels(): IntArray {
            compose.waitForIdle()
            val bounds=slot.fetchSemanticsNode().boundsInWindow
            return compose.runOnIdle {
                val view=compose.activity.window.decorView
                check(view.isAttachedToWindow && view.isLaidOut && view.width>0 && view.height>0)
                val origin=IntArray(2);view.getLocationInWindow(origin)
                val left=(bounds.left-origin[0]).roundToInt()
                val top=(bounds.top-origin[1]).roundToInt()
                check(left>=0 && top>=0 && left+160<=view.width && top+48<=view.height)
                val frame=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
                try {
                    view.draw(Canvas(frame))
                    IntArray(160*48).also { frame.getPixels(it,0,160,left,top,160,48) }
                } finally { frame.recycle() }
            }
        }
        val off=pixels()
        compose.runOnIdle { setting.value=setting.value.copy(glassMode=AppearanceGlassMode.CLEAR,glassIntensity=100) }
        val on=pixels()
        assertTrue("Motif did not render",off.indices.count { off[it]!=on[it] }>50)
        assertEquals(oldSlot,slot.getUnclippedBoundsInRoot())
        assertEquals(oldButton,button.getUnclippedBoundsInRoot())
        compose.onNodeWithText("Открыть").assertIsDisplayed()
        button.performTouchInput { click(center) }
        compose.runOnIdle { assertEquals(1,clicks);setting.value=setting.value.copy(glassIntensity=0) }
        assertArrayEquals(off,pixels())
        assertEquals(oldButton,button.getUnclippedBoundsInRoot())
    }
}
