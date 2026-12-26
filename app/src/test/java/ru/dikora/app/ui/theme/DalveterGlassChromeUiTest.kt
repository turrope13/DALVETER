package ru.dikora.app.ui.theme

import android.app.Application
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw320dp-w320dp-h480dp-mdpi", application = Application::class, fontScale = 2f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DalveterGlassChromeUiTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun chromeKeepsOneRealActionAndOriginalDecorativeChevronSizeAtDoubleFont() {
        var opens = 0
        compose.setContent {
            DikoraTheme(darkTheme = true) {
                Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    DalveterGlassChrome(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .clickable(role = Role.Button) { opens++ }.testTag("glass-action"),
                        glassMode = DalveterGlassFinish.FROST,
                        intensity = 75
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Открыть раздел", modifier = Modifier.weight(1f))
                            DalveterGlassForwardChevron(
                                modifier = Modifier.testTag("glass-chevron"),
                                tint = LocalContentColor.current,
                                backdropColor = MaterialTheme.colorScheme.surface,
                                glassMode = DalveterGlassFinish.CLEAR,
                                intensity = 100
                            )
                        }
                    }
                    DikoraForwardChevron(Modifier.testTag("existing-chevron"), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    DalveterGlassForwardChevron(
                        modifier = Modifier.testTag("solid-chevron"),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        glassMode = DalveterGlassFinish.OFF
                    )
                }
            }
        }
        compose.onAllNodes(hasClickAction()).assertCountEquals(1)
        for (tag in listOf("glass-chevron", "existing-chevron", "solid-chevron")) {
            compose.onNodeWithTag(tag, useUnmergedTree = true)
                .assertIsDisplayed()
                .assertWidthIsEqualTo(30.dp).assertHeightIsEqualTo(30.dp)
                .assertHasNoClickAction()
        }
        val text = compose.onNodeWithText("Открыть раздел", useUnmergedTree = true).assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        text.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { action -> assertTrue(action(layouts)) }
        assertEquals(2f, layouts.single().layoutInput.density.fontScale, 0f)
        assertTrue(!layouts.single().didOverflowHeight && !layouts.single().multiParagraph.didExceedMaxLines && (0 until layouts.single().lineCount).none(layouts.single()::isLineEllipsized))
        compose.onNodeWithTag("glass-action").assertIsDisplayed().assertHasClickAction()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).performClick()
        compose.runOnIdle { assertEquals(1, opens) }
    }

    @Test
    fun solidFallbackProvidesReadableLocalInkAndDoesNotStrengthenDisabledInk() {
        val gray = Color(0xFF777777)
        val disabled = Color.White.copy(alpha = 0.38f)
        var repairedInk = Color.Unspecified
        var disabledInk = Color.Unspecified
        compose.setContent {
            DikoraTheme(darkTheme = true) {
                Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    DalveterGlassChrome(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = gray,
                        contentColor = gray,
                        outlineColor = gray,
                        glassMode = DalveterGlassFinish.CLEAR,
                        intensity = 100
                    ) {
                        val ink = LocalContentColor.current
                        SideEffect { repairedInk = ink }
                        Text("Читаемый резервный текст", Modifier.padding(12.dp))
                    }
                    DalveterGlassChrome(
                        modifier = Modifier.fillMaxWidth(),
                        contentColor = disabled,
                        glassMode = DalveterGlassFinish.CLEAR,
                        intensity = 100
                    ) {
                        val ink = LocalContentColor.current
                        SideEffect { disabledInk = ink }
                        Text("Неактивный пример", Modifier.padding(12.dp))
                    }
                }
            }
        }
        compose.onNodeWithText("Читаемый резервный текст").assertIsDisplayed().assertHasNoClickAction()
        compose.onNodeWithText("Неактивный пример").assertIsDisplayed().assertHasNoClickAction()
        compose.onAllNodes(hasClickAction()).assertCountEquals(0)
        compose.runOnIdle {
            assertEquals(Color.Black, repairedInk)
            assertEquals(disabled, disabledInk)
        }
    }
}
