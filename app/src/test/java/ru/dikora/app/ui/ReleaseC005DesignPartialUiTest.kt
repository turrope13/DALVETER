package ru.dikora.app.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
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
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.PreferenceWriteResult

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class,
    qualifiers = "ru-rRU-sw320dp-w320dp-h844dp-mdpi", fontScale = 2f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReleaseC005DesignPartialUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun enlargedRootSettingsRegionAndLegalNoticeRemainReachable() {
        assumeTrue(BuildConfig.DALVETER_RELEASE_NEXT)
        val context = compose.activity.applicationContext
        val store = LocalStore(context)
        assertEquals(PreferenceWriteResult.CONFIRMED, store.saveHomeRegion(null))
        val opened = mutableListOf<String>()
        val record = object : UriHandler {
            override fun openUri(uri: String) { opened.add(uri) }
        }
        compose.setContent {
            CompositionLocalProvider(LocalUriHandler provides record) { DikoraApp() }
        }
        listOf("HOME", "MAP", "COMMUNITY", "REFERENCE", "SETTINGS").forEach {
            compose.onNodeWithTag("release-v102-tab-$it").assertExists().assertHasClickAction()
        }
        compose.onNodeWithTag("release-v102-tab-SETTINGS").performClick().assertIsSelected()
        compose.onNodeWithTag("v102-settings-screen").assertExists()
        val picker = compose.onNodeWithTag("home-region-picker")
        picker.performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithText("Выберите свой регион").assertExists()
        compose.onNode(hasSetTextAction() and hasText("Поиск региона")).performTextInput("Калининград")
        compose.onNodeWithTag("home-region-RU-KGD")
            .assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()
        compose.waitUntil(20_000) {
            LocalStore(context).homeRegionId == "RU-KGD" &&
                compose.onAllNodesWithText("Калининградская область").fetchSemanticsNodes().isNotEmpty()
        }
        picker.performScrollTo().assertIsDisplayed().assertIsEnabled()
        assertEquals("RU-KGD", LocalStore(context).homeRegionId)

        val warning = "Приложение не определяет правила для конкретного водоёма. Перед выездом проверьте актуальные требования в официальных источниках."
        compose.onNodeWithText(warning).assertDoesNotExist()
        compose.onNodeWithText("Официальные источники по рыболовству").performScrollTo()
            .assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()
        val text = compose.onNode(hasText(warning) and
            SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)
            .performScrollTo().assertIsDisplayed()
        val results = mutableListOf<TextLayoutResult>()
        text.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(results)) }
        val layout = results.single()
        assertEquals(warning, layout.layoutInput.text.text)
        assertFalse(layout.hasVisualOverflow)
        assertEquals(warning.length, layout.getLineEnd(layout.lineCount - 1, visibleEnd = true))
        compose.runOnIdle { assertTrue(opened.isEmpty()) }
        compose.onNodeWithText("Западно-Балтийское территориальное управление").performScrollTo()
            .assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()
        compose.runOnIdle {
            assertEquals(listOf("https://fish.gov.ru/territorial_adm/zapadno-baltijskoe/"), opened)
        }
        compose.onNodeWithTag("v102-settings-appearance").performScrollTo()
            .assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        compose.runOnIdle { assertEquals("RU-KGD", store.homeRegionId) }
    }
}
