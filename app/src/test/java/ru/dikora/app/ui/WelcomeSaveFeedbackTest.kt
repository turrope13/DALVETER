package ru.dikora.app.ui

import android.content.Context
import android.widget.Toast
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.annotation.Resetter
import java.util.concurrent.atomic.AtomicReference
import ru.dikora.app.DikoraApp
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.backup.LocalRestoreWriteBarrier

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], shadows = [FirstRunToastProbe::class])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WelcomeSaveFeedbackTest {
    @get:Rule
    val compose = createComposeRule()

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
        fun currentGuest() = compose.onNode(
            hasTestTag("dv_welcome_guest") and hasText(guestLabel) and hasClickAction()
        )
        checkNotNull(LocalRestoreWriteBarrier.instance.tryExclusive()).use {
            guest.performScrollTo().assertIsEnabled()
            val previousGuestId = guest.fetchSemanticsNode().id
            guest.performClick()
            compose.waitUntil(15_000) {
                FirstRunToastProbe.latest.get() == previousToast ||
                    compose.onAllNodesWithText(inline).fetchSemanticsNodes().isNotEmpty()
            }
            assertFalse(store.hasCompletedWelcome)
            val status = SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)
            compose.onNode(hasText(inline) and status).assertIsDisplayed()
            // Inserting the inline status can replace the previously selected Compose node.
            val retry = currentGuest().assertIsEnabled()
            println("WELCOME_RETRY_SEMANTICS_REPLACED=" + (retry.fetchSemanticsNode().id != previousGuestId))
        }
        currentGuest().performScrollTo().assertIsEnabled().performClick()
        compose.waitUntil(15_000) {
            store.hasCompletedWelcome &&
                compose.onAllNodesWithText("Куда сегодня", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(store.hasCompletedWelcome)
        compose.onNodeWithText(inline).assertDoesNotExist()
        compose.onNodeWithText(guestLabel).assertDoesNotExist()
    }
}

/** Record the legacy path without depending on Robolectric Compose's IO continuation Looper. */
@Implements(Toast::class)
class FirstRunToastProbe {
    @Implementation
    protected fun __constructor__(context: Context) = Unit

    @Implementation
    protected fun show() = Unit

    companion object {
        val latest = AtomicReference<String?>(null)

        @JvmStatic
        @Implementation
        protected fun makeText(context: Context, text: CharSequence, duration: Int): Toast {
            latest.set(text.toString())
            return Toast(context)
        }

        @JvmStatic
        @Resetter
        fun reset() { latest.set(null) }
    }
}
