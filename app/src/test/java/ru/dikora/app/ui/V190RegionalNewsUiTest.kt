package ru.dikora.app.ui

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.DikoraApp
import ru.dikora.app.ui.screens.ReleaseV2HomeScreen

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-w390dp-h844dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class V190RegionalNewsUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun seedRegion(id: String) {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        assertTrue(ctx.getSharedPreferences("dikora_local", Context.MODE_PRIVATE).edit()
            .putString("home_region_id_v1", id).putBoolean("welcome_complete", true).commit())
    }

    private fun present(id: String): Boolean =
        compose.onAllNodesWithTag("v145-news-row-$id", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    @Test fun noProfileRegionShowsFederalOnlyWithoutForeignRegionalNews() {
        compose.setContent { MaterialTheme { ReleaseV2HomeScreen() } }
        assertTrue(present("digital-atlas"))
        assertTrue("V190_NO_REGION_FOREIGN_HIDDEN",
            !present("astrakhan-checks") && !present("far-east-rules") && !present("hunt-legal-education"))
    }

    @Test fun actualAstrakhanProfileShowsFederalBeforeMatchingRegionalItem() {
        seedRegion("RU-AST")
        compose.setContent { DikoraApp() }
        val federal = compose.onNodeWithTag("v145-news-row-digital-atlas", useUnmergedTree = true)
        val regional = compose.onNodeWithTag("v145-news-row-astrakhan-checks", useUnmergedTree = true)
        federal.assertExists(); regional.assertExists()
        assertTrue("V190_FEDERAL_BEFORE_REGION", federal.getUnclippedBoundsInRoot().top < regional.getUnclippedBoundsInRoot().top)
    }

    @Test fun actualTatarstanProfileDoesNotMixAstrakhanOrFarEast() {
        seedRegion("RU-TA")
        compose.setContent { DikoraApp() }
        assertTrue(present("digital-atlas"))
        assertTrue(present("hunt-legal-education"))
        assertTrue("V190_TATARSTAN_FOREIGN_HIDDEN", !present("astrakhan-checks") && !present("far-east-rules"))
    }
}
