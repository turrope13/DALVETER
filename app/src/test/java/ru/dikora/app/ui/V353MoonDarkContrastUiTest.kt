package ru.dikora.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.weather.ApproxMoonPhase
import ru.dikora.app.ui.screens.WeatherMoonCalendarPanel
import java.time.Instant
import java.time.ZoneId

/** Regression for actual API35 V345 dark heading that rendered black on a dark canvas. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], qualifiers="ru-rRU-w390dp-h844dp-mdpi", fontScale=1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class V353MoonDarkContrastUiTest {
    @get:Rule val compose=createComposeRule()
    @Test fun calendarHeadingUsesExplicitReadableDarkInkInsteadOfInheritedBlack() {
        val now=Instant.parse("2027-01-01T04:21:30Z")
        val zone=ZoneId.of("Europe/Kirov")
        compose.setContent {
            MaterialTheme(colorScheme=darkColorScheme()) {
                Surface(Modifier.fillMaxSize(),color=Color(0xFF121212)) {
                    // Simulate the parent content tint that produced the observed dark frame.
                    CompositionLocalProvider(LocalContentColor provides Color.Black) {
                        Column(Modifier.verticalScroll(rememberScrollState())) {
                            WeatherMoonCalendarPanel(now,zone,now.atZone(zone).toLocalDate(),ApproxMoonPhase.LAST_QUARTER,
                                0.45,listOf(zone.id to "Киров"),0,{},{})
                        }
                    }
                }
            }
        }
        val pixels=compose.onNodeWithText("Календарь фаз").performScrollTo().captureToImage().toPixelMap()
        var bright=0
        for(y in 0 until pixels.height) for(x in 0 until pixels.width) {
            val p=pixels[x,y]
            if(p.red>0.60f && p.green>0.60f && p.blue>0.60f && p.alpha>0.8f) bright++
        }
        assertTrue("Dark calendar heading lacks readable light glyph pixels: $bright",bright>=25)
    }
}
