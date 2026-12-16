package ru.dikora.app.ui.screens

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ControlCenterThemeAccessibilityTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun settingsThemeIsOneLabeledSwitchWithOneActionAtDefaultFont() = verifySwitch(1f)

    @Test
    fun settingsThemeLabelRemainsActionableAtDoubleFont() = verifySwitch(2f)

    private fun verifySwitch(fontScale: Float) {
        val changes = mutableListOf<Boolean>()
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                var darkTheme by remember { mutableStateOf(false) }
                DikoraTheme(darkTheme = darkTheme) {
                    PersonalControlCenterScreen(
                        darkTheme = darkTheme,
                        onDarkThemeChange = { changes.add(it); darkTheme = it },
                        version = "1.1.0",
                        moduleInfo = emptyList(),
                        storeStates = emptyList(),
                        onOpenModule = {},
                        onOpenCommunityPrivacy = {},
                        onBack = {}
                    )
                }
            }
        }

        compose.onNodeWithText("Настройки").performScrollTo().performClick()
        compose.onNodeWithText("Настройки приложения").assertExists()
        val role = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch)
        compose.onAllNodes(role, useUnmergedTree = true).assertCountEquals(1)
        val label = hasContentDescription("Тема оформления")
        val light = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Светлая")
        val dark = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Тёмная")
        val setting = compose.onNode(label and role)
        setting.performScrollTo().assertIsDisplayed().assertIsOff()
        compose.onNode(label and role and light).assertExists()
        setting.performClick().assertIsOn()
        compose.onNode(label and role and dark).assertExists()
        compose.onAllNodes(label).assertCountEquals(1)
        compose.onAllNodes(hasText("Тема оформления")).assertCountEquals(0)
        compose.runOnIdle { assertEquals(listOf(true), changes) }
    }
}
