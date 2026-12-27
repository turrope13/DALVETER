package ru.dikora.app.ui.screens

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.*
import ru.dikora.app.data.weather.*
import ru.dikora.app.ui.theme.*

/** Synthetic saved place and fixed UTC/solar date boundary only; no GPS, provider, storage or real user data. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=Application::class,qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi",fontScale=1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DirectAstronomyUtcBoundaryUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()

    @Test fun directMoonUsesCivilUtcWithSavedLongitudeWhileSunUsesSolarDate() {
        val fixed=Instant.parse("2026-03-20T23:30:00Z")
        // Deliberately cross midnight at the synthetic saved longitude, not at Greenwich UTC.
        val latitude=60.0
        val longitude=170.0
        val place=WeatherLocation(id="synthetic-boundary",name="Синтетическое место",
            latitude=latitude,longitude=longitude)
        val utc=ZoneId.of("UTC")
        val civil=fixed.atZone(utc).toLocalDate()
        val solar=requireNotNull(localMeanSolarDate(fixed,longitude))
        assertEquals(LocalDate.of(2026,3,20),civil)
        assertEquals(LocalDate.of(2026,3,21),solar)
        assertNotEquals(civil,solar)
        val nextUtcNoon=civil.plusDays(1).atTime(12,0).atZone(utc).toInstant()
        fun light(at:Instant)=(requireNotNull(estimateMoonIlluminatedFraction(at))*100.0).toInt()
        val currentLight=light(fixed)
        val nextLight=light(nextUtcNoon)
        // The old solar-mode +24h instant has the same phase label, but a different actual illumination.
        val oldWrongLight=light(fixed.plusSeconds(86400L))
        assertEquals(5,currentLight)
        assertEquals(8,nextLight)
        assertEquals(11,oldWrongLight)
        assertNotEquals(nextLight,oldWrongLight)
        val mode=mutableStateOf(AstronomyPanelMode.MOON)
        val fixedClock:()->Instant={ fixed }
        compose.setContent {
            DikoraAppearanceTheme(darkTheme=false,appearance=AppearanceSettings(basePalette=AppearanceBasePalette.SWISS,
                glassMode=AppearanceGlassMode.OFF,glassIntensity=0,motion=AppearanceMotion.OFF)) {
                CompositionLocalProvider(LocalDalveterVisualGrammar provides DalveterVisualGrammar.SWISS) {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=18.dp)) {
                        key(mode.value) {
                            OfflineAstronomyPanel(place,mode.value,nowProvider=fixedClock)
                        }
                    }
                }
            }
        }
        fun visible(text:String) {
            compose.onNodeWithText(text).performScrollTo().assertIsDisplayed()
        }
        visible("Луна · офлайн")
        visible("Часовой пояс · Время UTC")
        visible("Дата · 2026-03-20")
        compose.onNodeWithText("Солнечная дата",substring=true).assertDoesNotExist()
        compose.onNodeWithText("Восход:",substring=true).assertDoesNotExist()
        compose.onNodeWithText("Для восхода и заката нужны координаты сохранённого места",substring=true).assertDoesNotExist()
        visible("Фаза Луны: ${estimateMoonPhase(fixed)?.label ?: "не рассчитана"}")
        visible("Освещённость диска · около $currentLight %")
        compose.onNodeWithText("+1 день").performScrollTo().assertIsEnabled().assertHasClickAction().performClick()
        visible("Дата · 2026-03-21")
        compose.onNodeWithText("Солнечная дата",substring=true).assertDoesNotExist()
        visible("Фаза Луны: ${estimateMoonPhase(nextUtcNoon)?.label ?: "не рассчитана"}")
        visible("Освещённость диска · около $nextLight %")
        compose.onNodeWithText("Освещённость диска · около $oldWrongLight %").assertDoesNotExist()
        compose.onNodeWithText("Сегодня").performScrollTo().assertHasClickAction().performClick()
        visible("Дата · 2026-03-20")
        compose.runOnIdle{mode.value=AstronomyPanelMode.SUN}
        compose.waitForIdle()
        visible("Солнце · офлайн")
        visible("Часовой пояс · Солнечная дата (время UTC)")
        visible("Солнечная дата · 2026-03-21")
        compose.onNodeWithText("Дата · 2026-03-20").assertDoesNotExist()
        compose.onNodeWithText("Фаза Луны:",substring=true).assertDoesNotExist()
        val day=requireNotNull(estimateSolarDay(solar,latitude,longitude))
        assertEquals(DaylightKind.NORMAL,day.kind)
        val fmt=DateTimeFormatter.ofPattern("dd.MM HH:mm XXX",Locale.ROOT).withZone(utc)
        visible("Восход: ${fmt.format(requireNotNull(day.sunrise))}")
        visible("Закат: ${fmt.format(requireNotNull(day.sunset))}")
        println("DIRECT_ASTRONOMY_UTC_BOUNDARY_OK moonUTC=2026-03-20 moonNextUTC=2026-03-21 moonLight=5 nextLight=8 rejectedLegacyLight=11 sunSolar=2026-03-21 actualSunTimes=1 separate=1")
    }
}
