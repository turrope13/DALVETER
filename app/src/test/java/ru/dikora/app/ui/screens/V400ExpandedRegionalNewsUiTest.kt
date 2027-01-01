package ru.dikora.app.ui.screens

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class, qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale=1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class V400ExpandedRegionalNewsUiTest {
    @get:Rule val compose=createComposeRule()
    @Test fun newRegionNewsRemainsAfterFederalAndProposalNotCurrentLaw() {
        var region by mutableStateOf<String?>("RU-SE")
        val opened=mutableListOf<String>()
        compose.setContent {
            DikoraTheme(darkTheme=false) {
                ReleaseV2HomeScreen(newsRegionId=region,openNewsUrl={opened+=it})
            }
        }
        val federal=compose.onNodeWithTag("v145-news-row-digital-atlas",useUnmergedTree=true)
        val regional=compose.onNodeWithTag("v145-news-row-north-ossetia-fishing-signs",useUnmergedTree=true)
        federal.assertExists();regional.assertExists()
        assertTrue(federal.getUnclippedBoundsInRoot().top < regional.getUnclippedBoundsInRoot().top)
        compose.onNodeWithTag("release-v2-news-winter-travel-road-report").assertExists()
        compose.onNodeWithTag("release-v2-news-amur-water-safety-proposal").assertDoesNotExist()
        compose.runOnIdle { region="RU-AMU" }
        compose.onNodeWithTag("release-v2-news-north-ossetia-fishing-signs").assertDoesNotExist()
        val proposal=compose.onNodeWithTag("v145-news-row-amur-water-safety-proposal")
        proposal.performScrollTo().performClick()
        compose.onNodeWithText("Проект · не действующая норма").assertExists()
        compose.onNodeWithText("не следует считать вступившими в силу",substring=true).assertExists()
        compose.onNodeWithTag("release-v2-news-amur-water-safety-proposal-source").performScrollTo().performClick()
        assertEquals(listOf(releaseV2OfficialNews.single{it.id=="amur-water-safety-proposal"}.url),opened)
        compose.runOnIdle { region="RU-KL" }
        compose.onNodeWithTag("release-v2-news-amur-water-safety-proposal").assertDoesNotExist()
        compose.onNodeWithTag("release-v2-news-kalmykia-winter-family-safety").assertExists()
    }
}
