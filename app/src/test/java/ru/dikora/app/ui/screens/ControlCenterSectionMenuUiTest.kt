package ru.dikora.app.ui.screens

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.core.ControlSection
import ru.dikora.app.data.core.controlSectionFromKey
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w360dp-h720dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ControlCenterSectionMenuUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun lastSectionIsVisibleAndRestoresWithoutHorizontalScrollAtDoubleFontSize() {
        val restore = StateRestorationTester(compose)
        restore.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                DikoraTheme(darkTheme = false) {
                    var key by rememberControlCenterSectionKey()
                    val section = controlSectionFromKey(key)
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        ControlCenterSectionMenu(section) { key = it.name }
                        if (section.includes(ControlSection.HELP)) Text("Содержимое помощи")
                        if (section.includes(ControlSection.OVERVIEW)) Text("Содержимое обзора")
                    }
                }
            }
        }
        compose.onNodeWithText("Всё").assertIsSelected()
        compose.onNodeWithText("Мои данные").assertIsDisplayed()
        compose.onNodeWithText("Помощь").assertIsDisplayed().performClick().assertIsSelected()
        compose.onNodeWithText("Содержимое обзора").assertDoesNotExist()
        restore.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Помощь").assertIsSelected()
        compose.onNodeWithText("Содержимое помощи").assertIsDisplayed()
        compose.onNodeWithText("Всё").performClick().assertIsSelected()
        compose.onNodeWithText("Содержимое обзора").assertIsDisplayed()
    }
}
