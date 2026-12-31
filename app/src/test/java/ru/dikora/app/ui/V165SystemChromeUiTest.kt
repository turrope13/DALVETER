package ru.dikora.app.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.view.WindowCompat
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.ui.theme.DikoraAppearanceTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class V165SystemChromeUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    @Test fun appThemeControlsStatusAndNavigationIconContrast() {
        val dark=mutableStateOf(false)
        compose.setContent {
            DikoraAppearanceTheme(darkTheme=dark.value,appearance=AppearanceSettings()) { Text("DALVETER") }
        }
        fun check(lightBackground:Boolean) {
            compose.runOnIdle {
                val window=compose.activity.window
                val insets=WindowCompat.getInsetsController(window,window.decorView)
                assertEquals("V165 status icons follow app theme",lightBackground,insets.isAppearanceLightStatusBars)
                assertEquals("V165 navigation icons follow app theme",lightBackground,insets.isAppearanceLightNavigationBars)
            }
        }
        check(true)
        compose.runOnIdle { dark.value=true }
        check(false)
        compose.runOnIdle { dark.value=false }
        check(true)
    }
}
