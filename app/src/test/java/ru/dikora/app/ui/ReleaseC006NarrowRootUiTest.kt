package ru.dikora.app.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.BuildConfig
import ru.dikora.app.DikoraApp

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReleaseC006NarrowRootUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    @Config(qualifiers = "ru-rRU-sw320dp-w320dp-h844dp-mdpi", fontScale = 2f)
    fun compactActualGroundsKeepLegalUncertaintyAndSourcesVisibleWithoutDisclosure() {
        assumeTrue(BuildConfig.DALVETER_RELEASE_NEXT)
        val opened = mutableListOf<String>()
        val record = object : UriHandler {
            override fun openUri(uri: String) { opened.add(uri) }
        }
        compose.setContent {
            CompositionLocalProvider(LocalUriHandler provides record) { DikoraApp() }
        }
        compose.onNodeWithTag("release-v102-tab-MAP").performClick().assertIsSelected()
        compose.onNodeWithContentDescription("Обзор Северной Евразии").assertExists()
        compose.onNodeWithText("Выбрать хозяйство или угодье")
            .performScrollTo().assertIsDisplayed().assertHasClickAction().assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithTag("v1-grounds-search").assertIsDisplayed().performTextInput("Кожинское")
        compose.onNodeWithTag("v1-ground-kozhinskoe").assertIsDisplayed().performClick()
        val legal = compose.onNodeWithText(
            "Данные опубликованы хозяйством. Статус угодий в государственном реестре не подтверждён. Перед выездом уточните разрешения, границы и условия."
        )
        legal.assertExists().performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Офис, не граница угодья", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Архивная цена", substring = true).assertExists()
        compose.onNodeWithText("Открыть сайт хозяйства").performScrollTo().assertIsDisplayed().assertHasClickAction()
        compose.runOnIdle { assertTrue(opened.isEmpty()) }
        compose.onNodeWithTag("v1-ground-open-map").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithText("Офис · не границы угодья").assertExists()
        compose.onNodeWithContentDescription("Обзор Северной Евразии").assertExists()
        compose.onNodeWithText("Офлайн-обзор").assertExists()
        compose.runOnIdle { assertTrue(opened.isEmpty()) }
    }

    @Test fun swissCommunityRowGeometryAndLocalPublicationTruth() {
        assumeTrue(BuildConfig.DALVETER_RELEASE_NEXT)
        val opened = mutableListOf<String>()
        val record = object : UriHandler {
            override fun openUri(uri: String) { opened.add(uri) }
        }
        compose.setContent {
            CompositionLocalProvider(LocalUriHandler provides record) { DikoraApp() }
        }
        compose.onNodeWithTag("release-v102-tab-COMMUNITY").performClick().assertIsSelected()
        compose.waitUntil(20_000) {
            compose.onAllNodesWithTag("community-swiss-row-publications").fetchSemanticsNodes().size == 1
        }
        compose.onNodeWithText("Локальная подготовка · сетевые функции не подключены").assertExists()
        val row = compose.onNodeWithTag("community-swiss-row-publications").performScrollTo()
            .assertIsDisplayed().assertHasClickAction().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
        val bounds = row.getUnclippedBoundsInRoot()
        assertTrue(bounds.left >= 0.dp && bounds.right <= 390.dp)
        row.performClick()
        compose.waitUntil(20_000) {
            compose.onAllNodesWithText("Подтверждённых публикаций нет").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Подтверждённых публикаций нет").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Локальные черновики не считаются опубликованными.").assertExists()
        compose.runOnIdle { assertTrue(opened.isEmpty()) }
    }
}
