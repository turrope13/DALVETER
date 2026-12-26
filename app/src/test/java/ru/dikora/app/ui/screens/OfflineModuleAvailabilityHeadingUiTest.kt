package ru.dikora.app.ui.screens

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.*
import ru.dikora.app.ui.theme.DikoraAppearanceTheme

/** Native isolated production heading + filter only; no OfflineCenterScreen,
 * repo, scans, query, refresh, map, actual data or callback invocation. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale=1f, application=Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OfflineModuleAvailabilityHeadingUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val appearance=mutableStateOf(AppearanceSettings(basePalette=AppearanceBasePalette.TAIGA_V2,
        glassMode=AppearanceGlassMode.OFF,glassIntensity=65,motion=AppearanceMotion.OFF))
    private val onlyLimited=mutableStateOf(false)
    private var toggles=0
    private val title="Доступность модулей"
    private val caption="Статус локального чтения, не интернет-мониторинг"

    @Test fun normalPassiveHeadingAndOriginalFilterAreFullyVisible() {
        host(390,1f)
        originalControls()
        compose.runOnIdle { onlyLimited.value=true }
        originalControls(true)
        println("OFFLINE_HEADING_SEAM_CONTROL_OK case=normal")
    }

    @Test @Config(qualifiers="ru-rRU-sw320dp-w320dp-h760dp-mdpi",fontScale=2f)
    fun enlargedPassiveHeadingAndOriginalFilterAreFullyVisible() {
        host(320,2f)
        originalControls()
        compose.runOnIdle { onlyLimited.value=true }
        originalControls(true)
        println("OFFLINE_HEADING_SEAM_CONTROL_OK case=large")
    }

    private fun host(expectedWidth:Int,expectedFont:Float) {
        var width=0
        var font=0f
        var density=0f
        compose.setContent {
            val configuration=LocalConfiguration.current
            val d=LocalDensity.current
            SideEffect { width=configuration.screenWidthDp; font=d.fontScale; density=d.density }
            DikoraAppearanceTheme(true,appearance.value) {
                Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background) {
                    Column(Modifier.fillMaxSize().padding(horizontal=18.dp)) {
                        OfflineModuleAvailabilityHeading()
                        OfflineModuleAvailabilityFilter(onlyLimited.value) { toggles++ }
                    }
                }
            }
        }
        compose.runOnIdle {
            assertEquals(expectedWidth,width)
            assertEquals(expectedFont,font,0f)
            assertEquals(1f,density,0f)
        }
    }

    private fun originalControls(limited:Boolean=false) {
        compose.onNode(hasText(title) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading),useUnmergedTree=true)
            .assertIsDisplayed().assertHasNoClickAction()
        complete(title)
        complete(caption)
        val label=if(limited) "Показать все модули" else "Только ограничения и ошибки"
        compose.onNode(hasText(label) and hasClickAction()).assertIsDisplayed().assertIsEnabled()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        complete(label)
        compose.runOnIdle { assertEquals(0,toggles) }
    }

    private fun complete(label:String) {
        val node=compose.onNode(hasText(label) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),useUnmergedTree=true)
            .assertIsDisplayed()
        val layouts=mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(layouts)) }
        val text=layouts.single()
        assertEquals(label,text.layoutInput.text.text)
        assertEquals(label.length,text.getLineEnd(text.lineCount-1,visibleEnd=true))
        assertFalse(text.didOverflowHeight || text.multiParagraph.didExceedMaxLines)
        assertFalse((0 until text.lineCount).any(text::isLineEllipsized))
    }
}
