package ru.dikora.app.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.ui.screens.ReleaseV2HomeScreen
import ru.dikora.app.ui.screens.RELEASE_V2_NEWS_CHECKED
import ru.dikora.app.ui.screens.releaseV2OfficialNews

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReleaseV2HomeScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun curatedNewsHasOrderedUniqueTrustedSources() {
        val rows = releaseV2OfficialNews
        assertEquals(15, rows.size)
        assertEquals(rows.size, rows.map { it.id }.distinct().size)
        assertEquals(rows.map { it.publishedOn }.sortedDescending(), rows.map { it.publishedOn })
        assertTrue(rows.all { it.publishedOn <= it.checkedOn && it.url.startsWith("https://") })
        assertTrue(rows.any { it.category.startsWith("Охота") })
        assertTrue(rows.any { it.category.startsWith("Рыбалка") })
        assertTrue(rows.all { java.net.URI(it.url).host.let { host -> host in setOf("fish.gov.ru", "30.rosguard.gov.ru", "epp.genproc.gov.ru", "mintrans.gov.ru", "sktu.fish.gov.ru", "deti.gov.ru", "lena-pillars.ru", "zapovednoe-podlemorye.ru") } })
    }

    @Test fun homeShowsHonestWeatherAndOpensOnlyExplicitSource() {
        val opened = mutableListOf<String>()
        compose.setContent { MaterialTheme { ReleaseV2HomeScreen(openNewsUrl = { opened.add(it) }, newsRegionId = "RU-AST") } }
        compose.onNodeWithTag("release-v2-weather-status").assertTextEquals("Пока нет данных")
        compose.onNodeWithTag("release-v2-news-snapshot").assertTextContains("не обновляется автоматически", substring = true)
        compose.runOnIdle { assertTrue(opened.isEmpty()) }
        compose.onNodeWithTag("release-v2-news-astrakhan-checks-source").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(listOf(releaseV2OfficialNews.first().url), opened) }
    }
}
