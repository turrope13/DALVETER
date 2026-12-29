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
        compose.onNodeWithTag("v1-ground-back").performScrollTo().performClick()
        compose.onNodeWithTag("v1-grounds-search").performTextClearance()
        compose.onNodeWithTag("v1-grounds-search").performTextInput("Л-Транс")
        compose.onNodeWithText("Путёвка на птицу для охотников не из Питкярантского района", substring = true).assertExists()
        compose.onNodeWithTag("v1-ground-l-trans-karelia").performClick()
        compose.onAllNodesWithText("Прайс 2026–2027; с НДС", substring = true).assertCountEquals(2)
        compose.onNodeWithTag("v1-ground-open-map").assertDoesNotExist()

    }

    @Test fun assetFactsRemainPartialAndInvalidSchemaFailsClosed() {
        val catalog = HuntingGroundCatalog.load(ApplicationProvider.getApplicationContext<Context>())
        assertEquals(28, catalog.entries.size)
        assertEquals(27, catalog.entries.map { it.region }.distinct().size)
        assertEquals(45, catalog.entries.sumOf { it.contacts.size })
        assertEquals(53, catalog.entries.sumOf { it.prices.size })
        val obdyr = catalog.entries.single { it.id == "obdyr-komi" }
        assertEquals(3, obdyr.contacts.size)
        assertEquals(3, obdyr.prices.size)
        assertEquals("FROM", obdyr.prices.last().qualifier)
        val altai = catalog.entries.single { it.id == "zateryannyi-kumir-altai" }
        assertEquals("TEXT_ONLY", altai.locationStatus)
        assertNull(altai.coordinates)
        assertEquals("UNCONFIRMED", altai.registryStatus)
        assertEquals(190000, altai.prices.single().amountRub)
        assertEquals("FROM", altai.prices.single().qualifier)
        val karelia = catalog.entries.single { it.id == "l-trans-karelia" }
        assertEquals(listOf(1000, 10000), karelia.prices.map { it.amountRub })
        assertEquals(listOf("сутки", "сезон"), karelia.prices.map { it.unit })
        assertTrue(karelia.prices.all { it.period == "Прайс 2026–2027; с НДС" })
        assertEquals("TEXT_ONLY", karelia.locationStatus)
        val bober = catalog.entries.single { it.id == "bober-bashkortostan" }
        assertEquals(listOf(600, 3000), bober.prices.map { it.amountRub })
        assertEquals(listOf("два дня подряд", "сезон"), bober.prices.map { it.unit })
        assertTrue(bober.prices.all { it.label.contains("без обслуживания") })
        val voronezh = catalog.entries.single { it.id == "vroooir-voronezh" }
        assertEquals(listOf(500, 1500), voronezh.prices.map { it.amountRub })
        assertTrue(voronezh.prices.all { it.unit == "день / одно хозяйство" })
        assertTrue(voronezh.prices.all { it.period.contains("17.10.2026–31.01.2027") })
        assertEquals("HISTORICAL", catalog.entries.single { it.id == "novosergievskoe" }.prices.single().qualifier)
        assertTrue(catalog.entries.filter { it.id != "kozhinskoe" }.all { it.coordinates == null })

        assertTrue(catalog.entries.all { it.registryStatus == "UNCONFIRMED" })
        assertEquals(listOf("kozhinskoe"), catalog.entries.filter { it.coordinates != null }.map { it.id })
        assertEquals("HISTORICAL", catalog.entries.first { it.id == "kozhinskoe" }.prices.single().qualifier)
        assertTrue(catalog.entries.all { it.contacts.isNotEmpty() && it.sourceUrls.isNotEmpty() })
        assertTrue(HuntingGroundCatalog.parse("""{"schemaVersion":2,"coverageStatus":"PARTIAL","entries":[]}""").isFailure)
        assertTrue(HuntingGroundCatalog.parse("""{"schemaVersion":1,"coverageStatus":"PARTIAL","entries":[{}]}""").isFailure)
    }
}
