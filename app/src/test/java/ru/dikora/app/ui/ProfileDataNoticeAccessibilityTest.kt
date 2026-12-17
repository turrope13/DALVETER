package ru.dikora.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.ui.screens.ProfileDataNoticeContent
import ru.dikora.app.ui.screens.ProfileDataNoticeTitle
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h760dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ProfileDataNoticeAccessibilityTest {
    @get:Rule val compose = createComposeRule()

    @Test fun disclosedSectionsAreDiscoverableAsHeadingsAtDoubleFont() {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                DikoraTheme(darkTheme = false) {
                    Column(Modifier.width(280.dp).height(380.dp)) {
                        ProfileDataNoticeTitle()
                        ProfileDataNoticeContent()
                    }
                }
            }
        }
        val heading = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)
        val labels = listOf("На устройстве", "Геолокация и карта", "Помощник и поиск",
            "Подключение к оборудованию", "Передача и резервные копии")
        compose.onNodeWithText("Данные и доступ").assertIsDisplayed()
        for (label in labels) compose.onNodeWithText(label).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Данные и доступ").assert(heading)
        for (label in labels) compose.onNodeWithText(label).assert(heading)
    }
}
