package ru.dikora.app.ui

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowToast
import ru.dikora.app.DikoraApp
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.backup.LocalRestoreWriteBarrier

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WelcomeSaveFeedbackTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>(effectContext = StandardTestDispatcher())

    @Test
    fun blockedGuestSaveStaysOnWelcomeWithReadableRetryThenConfirmedSaveOpensHome() {
        val store = LocalStore(ApplicationProvider.getApplicationContext<Context>())
        val guestLabel = "Продолжить как гость"
        val inline = "Не удалось начать работу: запись настроек временно заблокирована. Повторите попытку."
        val previousToast = "Запись настроек временно заблокирована."
        assertFalse(store.hasCompletedWelcome)
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                DikoraApp()
            }
        }
        compose.waitUntil(15_000) {
            compose.onAllNodesWithText(guestLabel).fetchSemanticsNodes().isNotEmpty()
        }
        val guest = compose.onNodeWithText(guestLabel)
        checkNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use {
            guest.performScrollTo().assertIsEnabled().performClick()
            compose.waitUntil(15_000) {
                ShadowToast.getTextOfLatestToast() == previousToast ||
                    compose.onAllNodesWithText(inline).fetchSemanticsNodes().isNotEmpty()
            }
            assertFalse(store.hasCompletedWelcome)
            val status = SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)
            compose.onNode(hasText(inline) and status).assertIsDisplayed()
            guest.assertIsEnabled()
        }
        guest.performScrollTo().performClick()
        compose.waitUntil(15_000) {
            store.hasCompletedWelcome &&
                compose.onAllNodesWithText("Куда сегодня", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(store.hasCompletedWelcome)
        compose.onNodeWithText(inline).assertDoesNotExist()
        compose.onNodeWithText(guestLabel).assertDoesNotExist()
    }
}
