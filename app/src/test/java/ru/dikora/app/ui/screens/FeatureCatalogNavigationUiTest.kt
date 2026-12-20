package ru.dikora.app.ui.screens

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import kotlinx.coroutines.launch
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w360dp-h600dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FeatureCatalogNavigationUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun assistantDrawerEntryIsNamedAndRunsOnlyAfterTap() {
        var opens = 0
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                DikoraTheme(darkTheme = false) {
                    val drawer = rememberDrawerState(DrawerValue.Closed)
                    val scope = rememberCoroutineScope()
                    ModalNavigationDrawer(
                        drawerState = drawer,
                        drawerContent = {
                            ModalDrawerSheet {
                                HomeDrawerAssistantEntry { scope.launch { drawer.close(); opens++ } }
                            }
                        },
                    ) { TextButton(onClick = { scope.launch { drawer.open() } }) { Text("Открыть меню") } }
                }
            }
        }
        val assistant = compose.onNode(hasText("ИИ-помощник") and hasClickAction())
        compose.onNodeWithText("Открыть меню").assertIsDisplayed()
        compose.runOnIdle { check(opens == 0) }
        compose.onNodeWithText("Открыть меню").performClick()
        assistant.assertIsDisplayed()
        compose.runOnIdle { check(opens == 0) }
        assistant.performClick()
        compose.runOnIdle { check(opens == 1) }
        assistant.assertIsNotDisplayed()
    }

    @Test fun drawerCatalogueAndFixedBackAreAvailableAtDoubleFontSize() {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                DikoraTheme(darkTheme = false) {
                    var catalogue by remember { mutableStateOf(false) }
                    if (catalogue) {
                        FeatureCatalogChrome(onBack = { catalogue = false }) {
                            repeat(24) { Text("Раздел $it", modifier = Modifier.height(72.dp)) }
                        }
                    } else {
                        Column(Modifier.verticalScroll(rememberScrollState())) {
                            Text("DALVETER", modifier = Modifier.height(115.dp))
                            HomeDrawerCatalogEntry { catalogue = true }
                            repeat(11) { Text("Пункт $it", modifier = Modifier.height(60.dp)) }
                        }
                    }
                }
            }
        }
        compose.onNodeWithText("Все разделы").assertIsDisplayed().performClick()
        compose.onNode(hasText("Все возможности DALVETER") and
            SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)).assertIsDisplayed()
        compose.onNodeWithText("Раздел 23").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Назад").assertIsDisplayed().performClick()
        compose.onNodeWithText("Все разделы").assertIsDisplayed()
    }
}
