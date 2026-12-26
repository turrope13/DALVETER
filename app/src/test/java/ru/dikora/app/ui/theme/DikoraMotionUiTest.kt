package ru.dikora.app.ui.theme

import android.content.ContentResolver
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** dv-motion: entrance animation settles, stays clickable, honours reduced motion. */
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DikoraMotionUiTest {
    @get:Rule
    val compose = createComposeRule()

    private var savedScale = 1f

    @Before
    fun rememberScale() {
        val resolver = androidx.test.core.app.ApplicationProvider
            .getApplicationContext<android.content.Context>().contentResolver
        savedScale = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    }

    @After
    fun restoreScale() {
        val resolver = androidx.test.core.app.ApplicationProvider
            .getApplicationContext<android.content.Context>().contentResolver
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, savedScale)
    }

    private fun setAnimatorScale(scale: Float): ContentResolver =
        androidx.test.core.app.ApplicationProvider
            .getApplicationContext<android.content.Context>().contentResolver.also {
                Settings.Global.putFloat(it, Settings.Global.ANIMATOR_DURATION_SCALE, scale)
            }

    @Test
    fun entranceSettlesAndKeepsElementClickable() {
        setAnimatorScale(1f)
        var clicked = false
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                Box(
                    Modifier
                        .size(120.dp)
                        .dikoraEntrance(index = 0)
                        .clickable { clicked = true },
                ) {
                    androidx.compose.material3.Text("Быстрое действие")
                }
            }
        }
        // Finite animation must settle under the test clock, then the node is hit-testable.
        compose.waitForIdle()
        compose.onNodeWithText("Быстрое действие").assertIsDisplayed()
        compose.onNodeWithText("Быстрое действие").performClick()
        assertTrue("entrance must not swallow clicks after settling", clicked)
    }

    @Test
    fun reducedMotionShowsContentWithoutTravel() {
        setAnimatorScale(0f)
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                Box(Modifier.size(120.dp).dikoraEntrance(index = 2)) {
                    androidx.compose.material3.Text("Мгновенно")
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Мгновенно").assertIsDisplayed()
    }
}
