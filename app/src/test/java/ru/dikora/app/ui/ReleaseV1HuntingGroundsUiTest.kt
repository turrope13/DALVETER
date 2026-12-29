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
import ru.dikora.app.data.grounds.HuntingGroundCatalog
import ru.dikora.app.data.grounds.HuntingGroundCoordinates
import ru.dikora.app.ui.screens.ReleaseV1HuntingGroundsScreen

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReleaseV1HuntingGroundsUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun bundledPartialCatalogIsSearchableAndDistinguishesOfficePoint() {
        var selection: Pair<String, HuntingGroundCoordinates>? = null
        compose.setContent {
            MaterialTheme {
                ReleaseV1HuntingGroundsScreen { name, coordinates ->
                    selection = name to coordinates
                }
            }
        }
        compose.onNodeWithTag("v1-grounds-search").performTextInput("Кожинское")
        compose.onNodeWithTag("v1-ground-kozhinskoe").assertIsDisplayed().performClick()
        compose.onNodeWithText("Офис, не граница угодья", substring = true).assertExists()
        compose.onNodeWithText("Архивная цена", substring = true).assertExists()
        compose.onNodeWithTag("v1-ground-open-map").performScrollTo().assertIsDisplayed().performClick()
        compose.runOnIdle {
            assertEquals("Кожинское", selection?.first)
            assertEquals("office", selection?.second?.kind)
        }
        compose.onNodeWithTag("v1-ground-back").performScrollTo().performClick()
        compose.onNodeWithTag("v1-grounds-search").performTextClearance()
        compose.onNodeWithTag("v1-grounds-search").performTextInput("ТИСС")
        compose.onNodeWithTag("v1-ground-tiss").assertIsDisplayed().performClick()
        compose.onNodeWithTag("v1-ground-open-map").assertDoesNotExist()
        compose.onNodeWithText("Точные координаты не подтверждены", substring = true).assertExists()
    }

    @Test fun assetFactsRemainPartialAndInvalidSchemaFailsClosed() {
        val catalog = HuntingGroundCatalog.load(ApplicationProvider.getApplicationContext<Context>())
        assertEquals(6, catalog.entries.size)
        assertEquals(6, catalog.entries.map { it.region }.distinct().size)
        assertTrue(catalog.entries.all { it.registryStatus == "UNCONFIRMED" })
        assertEquals(listOf("kozhinskoe"), catalog.entries.filter { it.coordinates != null }.map { it.id })
        assertEquals("HISTORICAL", catalog.entries.first { it.id == "kozhinskoe" }.prices.single().qualifier)
        assertTrue(catalog.entries.all { it.contacts.isNotEmpty() && it.sourceUrls.isNotEmpty() })
        assertTrue(HuntingGroundCatalog.parse("""{"schemaVersion":2,"coverageStatus":"PARTIAL","entries":[]}""").isFailure)
        assertTrue(HuntingGroundCatalog.parse("""{"schemaVersion":1,"coverageStatus":"PARTIAL","entries":[{}]}""").isFailure)
    }
}
