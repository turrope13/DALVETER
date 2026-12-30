package ru.dikora.app.ui

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.grounds.HuntingGround
import ru.dikora.app.data.grounds.HuntingGroundCatalog
import ru.dikora.app.ui.screens.ReleaseV1HuntingGroundsScreen
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReleaseV124GroundEvidenceUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun quotedPricePreviewIncludesExactPeriodAndCheckedAt() {
        val ground = entry("l-trans-karelia")
        val price = ground.prices.first { it.qualifier != "HISTORICAL" }
        val opened = mutableListOf<String>()
        content(opened)
        search(ground.name)
        compose.onNodeWithTag("v1-ground-${ground.id}").assertIsDisplayed()
        // Strict RED: previously list amount showed no period or checked-at evidence.
        compose.onNodeWithTag("v124-ground-preview-evidence-${ground.id}", useUnmergedTree = true)
            .assertExists().assertTextEquals("Период: ${price.period} · проверено ${price.checkedAt}")
        compose.runOnIdle { assertTrue(opened.isEmpty()) }
    }

    @Test
    @Config(qualifiers = "ru-rRU-sw320dp-w320dp-h844dp-mdpi", fontScale = 2f)
    fun contactPriceAndOfficeEvidenceResolveToExactSourceWithoutAutoOpening() {
        val ground = entry("kozhinskoe")
        val sourceOrder = listOf(ground.website) + ground.sourceUrls.filter { it != ground.website }
        val contact = ground.contacts.single()
        val price = ground.prices.single()
        val point = requireNotNull(ground.coordinates)
        fun sourceNumber(url: String) = sourceOrder.indexOf(url).also { assertTrue(it >= 0) } + 1
        val opened = mutableListOf<String>()
        content(opened)
        search(ground.name)
        compose.onNodeWithTag("v1-ground-${ground.id}").performClick()
        compose.onNodeWithText("Офис, не граница угодья", substring = true).assertExists()
        // Strict RED: exact office provenance and checked date were not associated with point.
        compose.onNodeWithTag("v124-ground-office-evidence").assertExists().performScrollTo()
            .assertIsDisplayed().assertTextEquals("Проверено ${point.checkedAt} · источник ${sourceNumber(point.sourceUrl)}")
        compose.onNodeWithTag("v124-ground-price-evidence-0").performScrollTo().assertIsDisplayed()
            .assertTextEquals("${price.period} · проверено ${price.checkedAt} · источник ${sourceNumber(price.sourceUrl)}")
        compose.onNodeWithTag("v124-ground-contact-evidence-0", useUnmergedTree = true)
            .performScrollTo().assertIsDisplayed().assertTextEquals("Источник ${sourceNumber(contact.sourceUrl)}")
        compose.runOnIdle { assertTrue(opened.isEmpty()) }
        // Every source button remains explicit, accessible and opens the exact stored URL.
        listOf(contact.sourceUrl, price.sourceUrl, ground.website).distinct().forEach { url ->
            compose.onNodeWithTag("v124-ground-source-${sourceNumber(url)}").performScrollTo()
                .assertIsDisplayed().assertHasClickAction().assertHeightIsAtLeast(48.dp).performClick()
        }
        compose.runOnIdle { assertEquals(listOf(contact.sourceUrl, price.sourceUrl, ground.website).distinct(), opened) }
    }

    @Test fun textOnlyGroundRetainsNoMapActionAndStableBackSearch() {
        val ground = entry("tiss")
        assertNull(ground.coordinates)
        val opened = mutableListOf<String>()
        content(opened)
        search(ground.name)
        compose.onNodeWithTag("v1-ground-${ground.id}").performClick()
        compose.onNodeWithText("Точные координаты не подтверждены", substring = true).assertExists()
        compose.onNodeWithTag("v1-ground-open-map").assertDoesNotExist()
        compose.onNodeWithTag("v1-ground-back").performScrollTo().performClick()
        compose.onNodeWithTag("v1-grounds-search").assertTextContains(ground.name)
        compose.onNodeWithTag("v1-ground-${ground.id}").assertExists()
        compose.runOnIdle { assertTrue(opened.isEmpty()) }
    }

    private fun entry(id: String): HuntingGround =
        HuntingGroundCatalog.load(ApplicationProvider.getApplicationContext<Context>()).entries.single { it.id == id }

    private fun content(opened: MutableList<String>) {
        val record = object : UriHandler {
            override fun openUri(uri: String) { opened.add(uri) }
        }
        compose.setContent {
            CompositionLocalProvider(LocalUriHandler provides record) {
                DikoraTheme(darkTheme = false) { ReleaseV1HuntingGroundsScreen(onOpenMap = { _, _ -> error("Unexpected map action") }) }
            }
        }
    }

    private fun search(query: String) {
        compose.onNodeWithTag("v1-grounds-search").performTextInput(query)
    }
}
