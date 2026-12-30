package ru.dikora.app.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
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
import ru.dikora.app.data.knowledge.KnowledgeArticle
import ru.dikora.app.data.knowledge.KnowledgeCategory
import ru.dikora.app.data.knowledge.KnowledgeSourceStatus
import ru.dikora.app.ui.screens.ReleaseV1FishingRules
import ru.dikora.app.ui.screens.releaseV1FishingBasinReferenceForPlace
import ru.dikora.app.ui.screens.releaseV1FishingBasinSources
import ru.dikora.app.ui.screens.releaseV1FishingRulesForPlace

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "ru-rRU-w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReleaseV1FishingBasinReferenceUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val references = linkedMapOf(
        "RU-NEN" to ("Северный" to "https://fish.gov.ru/wp-content/uploads/2025/11/severnye.pdf"),
        "RU-YAN" to ("Западно-Сибирский" to "https://fish.gov.ru/wp-content/uploads/2025/11/zs.pdf"),
        "RU-IN" to ("Волжско-Каспийский" to "https://fish.gov.ru/wp-content/uploads/2025/11/vk.pdf"),
    )

    @Test fun regionHintsReuseDirectorySourcesWithoutCreatingRules() {
        assertEquals(8, releaseV1FishingBasinSources.size)
        references.forEach { (region, expected) ->
            val item = releaseV1FishingBasinReferenceForPlace(region)
            assertEquals(expected.first, item?.label)
            assertEquals(expected.second, item?.url)
            assertTrue(releaseV1FishingBasinSources.any { it == item })
            assertTrue(releaseV1FishingRulesForPlace("fish-pike", region).isEmpty())
            assertTrue(releaseV1FishingRulesForPlace("synthetic-ui-fish", region).isEmpty())
        }
        listOf(null, "RU-AMU", "RU-MOW", "unknown").forEach {
            assertNull(releaseV1FishingBasinReferenceForPlace(it))
        }
    }

    @Test fun unknownWarningRemainsAndOnlyExplicitClickOpensReference() {
        val article = KnowledgeArticle(
            id = "synthetic-ui-fish", title = "Тестовая карточка", category = KnowledgeCategory.FISH,
            summary = "Тест", body = "Тест", imageAssetPath = null, regionalNotes = "",
            seasonalNotes = "", sourceTitle = "Тестовый источник, не реальные сведения",
            sourceUrl = null, sourceStatus = KnowledgeSourceStatus.REFERENCE, verifiedAt = null,
            isOfflineAvailable = true, catalogRevision = 59,
        )
        val region = mutableStateOf("RU-NEN")
        val opened = mutableListOf<String>()
        val record = object : UriHandler {
            override fun openUri(uri: String) { opened.add(uri) }
        }
        compose.setContent {
            CompositionLocalProvider(LocalUriHandler provides record) {
                MaterialTheme {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                        ReleaseV1FishingRules(article, profileRegionId = region.value)
                    }
                }
            }
        }
        val warning = "Сроки для выбранного вида и региона не подтверждены. Это не означает, что лов разрешён."
        val expectedOpened = mutableListOf<String>()
        references.forEach { (id, expected) ->
            compose.runOnIdle { region.value = id; assertEquals(expectedOpened, opened) }
            compose.onNodeWithText(warning).performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Применимость к конкретному водоёму и действующая редакция не подтверждены.", substring = true)
                .performScrollTo().assertIsDisplayed()
            val button = compose.onNodeWithTag("v1-fishing-basin-source-hint")
            button.performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
                .assertTextContains(expected.first, substring = true)
            compose.runOnIdle { assertEquals(expectedOpened, opened) }
            button.performClick()
            expectedOpened.add(expected.second)
            compose.runOnIdle { assertEquals(expectedOpened, opened) }
            compose.onNodeWithText(warning).assertExists()
            compose.onNodeWithText("Период по источнику:", substring = true).assertDoesNotExist()
        }
        compose.onNodeWithText("Сбросить выбор").performScrollTo().performClick()
        compose.onNodeWithTag("v1-fishing-basin-source-hint").assertDoesNotExist()
        compose.onNodeWithText("Выбрать регион или водоём").assertExists()
        compose.runOnIdle { assertEquals(expectedOpened, opened) }
        compose.runOnIdle { region.value = "RU-AMU" }
        compose.onNodeWithText(warning).assertExists()
        compose.onNodeWithTag("v1-fishing-basin-source-hint").assertDoesNotExist()
        compose.runOnIdle { assertEquals(expectedOpened, opened) }
    }
}
