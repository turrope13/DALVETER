package ru.dikora.app.ui.screens

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w360dp-h720dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class KnowledgeBrowseRecoveryUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun failedPersonalListCanRetryOrReturnToSearchAtTwoHundredPercent() {
        val unavailable = mutableStateOf(true)
        val busy = mutableStateOf(false)
        var cleared = false
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                DikoraTheme(darkTheme = false) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        KnowledgeBrowseRecovery(unavailable.value, busy.value,
                            onRetry = { busy.value = true }, onBrowseCatalogue = { unavailable.value = false },
                            onClearQuery = { cleared = true })
                    }
                }
            }
        }
        compose.onNode(hasText("Личный список не удалось прочитать") and
            SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)).assertIsDisplayed()
        compose.onNodeWithText("Повторить чтение").performScrollTo().performClick().assertIsNotEnabled()
        compose.onNodeWithText("Искать без личного списка").performScrollTo().performClick()
        compose.onNodeWithText("Повторить чтение").assertDoesNotExist()
        compose.onNodeWithText("Очистить только запрос").performScrollTo().performClick()
        compose.runOnIdle { check(cleared) }
    }
}
