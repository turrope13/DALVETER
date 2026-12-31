package ru.dikora.app.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.DikoraApp
import ru.dikora.app.ui.screens.ReleaseV2HomeScreen
import ru.dikora.app.ui.screens.releaseV2OfficialNews

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-w390dp-h844dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class V145HomeModernUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun activeHomeHasOnlyWeatherAndNewsAndPreparationMovesToMapTools() {
        compose.setContent { DikoraApp() }
        compose.onNodeWithTag("release-v2-home").assertExists()
        assertTrue("V145_HOME_MUST_HIDE_PREPARATION", compose.onAllNodesWithTag("v102-open-preparation").fetchSemanticsNodes().isEmpty())
        compose.onNodeWithTag("release-v102-tab-MAP").performClick().assertIsSelected()
        compose.onNodeWithTag("map-tools-open").performScrollTo().performClick()
        compose.onNodeWithTag("v102-open-preparation").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithTag("v1-preparation-scroll").assertExists()
        compose.onNodeWithText("К инструментам").performClick()
        compose.onNodeWithTag("map-tools-back").assertExists()
        compose.onNodeWithTag("release-v102-tab-HOME").performClick().assertIsSelected()
        compose.onNodeWithTag("release-v2-home").assertExists()
        compose.onNodeWithTag("v102-open-preparation").assertDoesNotExist()
    }

    @Test fun newsRowsOpenLocalDetailsButOnlyExplicitSourceOpensUrl() {
        val opened = mutableListOf<String>()
        compose.setContent { MaterialTheme { ReleaseV2HomeScreen(openNewsUrl = { opened.add(it) }, newsRegionId = "RU-AST") } }
        val news = releaseV2OfficialNews.first()
        val tag = "v145-news-row-${news.id}"
        assertTrue("V145_NEWS_MUST_HAVE_COMPACT_ROW", compose.onAllNodesWithTag(tag).fetchSemanticsNodes().size == 1)
        compose.onNodeWithTag(tag).performScrollTo().assertHeightIsAtLeast(48.dp).assertHasClickAction().performClick()
        compose.onNodeWithText(news.summary).assertExists()
        compose.runOnIdle { assertTrue(opened.isEmpty()) }
        compose.onNodeWithTag("release-v2-news-${news.id}-source").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        compose.runOnIdle { assertEquals(listOf(news.url), opened) }
        compose.onNodeWithTag(tag).performScrollTo().performClick()
        compose.onNodeWithText(news.summary).assertDoesNotExist()
        compose.onNodeWithTag("release-v2-news-snapshot").assertTextContains("не обновляется автоматически", substring = true)
        compose.onNodeWithTag("release-v2-news-hunt-legal-education").assertDoesNotExist()
        compose.onNodeWithTag("release-v2-news-digital-atlas").assertExists()
    }

    @Test @Config(qualifiers = "ru-rRU-w320dp-h640dp-mdpi", fontScale = 2.0f)
    fun compactWeatherUsesExplicitDetailActionWithoutInventingForecast() {
        val config = compose.activity.resources.configuration
        assertEquals(320, config.screenWidthDp)
        assertEquals(2.0f, config.fontScale, 0.001f)
        var opened = 0
        compose.setContent { MaterialTheme { ReleaseV2HomeScreen(onOpenWeather = { opened++ }) } }
        compose.onNodeWithTag("release-v2-weather-status").assertTextEquals("Источник прогноза не подключён")
        compose.onNodeWithTag("release-v2-weather-metrics").assertDoesNotExist()
        assertTrue("V145_WEATHER_MUST_SHOW_DETAIL_LABEL", compose.onAllNodes(hasTestTag("v105-open-weather") and hasText("Подробный прогноз")).fetchSemanticsNodes().size == 1)
        compose.onNodeWithTag("v105-open-weather").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        compose.runOnIdle { assertEquals(1, opened) }
    }
}
