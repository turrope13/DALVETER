package ru.dikora.app.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.knowledge.HUNTING_NO_NOTICE
import ru.dikora.app.data.knowledge.HUNTING_RULES_CAUTION
import ru.dikora.app.data.knowledge.KnowledgeArticle
import ru.dikora.app.data.knowledge.KnowledgeCategory
import ru.dikora.app.data.knowledge.KnowledgeSourceStatus
import ru.dikora.app.ui.screens.ReleaseV1FishingRules
import ru.dikora.app.ui.screens.ReleaseV1HuntingRules

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class,
    qualifiers = "ru-rRU-sw320dp-w320dp-h640dp-mdpi", fontScale = 2.0f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReleaseV1RulesAccessibilityUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun assertActualConfiguration() {
        val configuration = compose.activity.resources.configuration
        assertEquals(320, configuration.screenWidthDp)
        assertEquals(2.0f, configuration.fontScale, 0.001f)
    }

    private fun synthetic(category: KnowledgeCategory) = KnowledgeArticle(
        id = "synthetic-ui-${category.name}", title = "Тестовая карточка", category = category,
        summary = "Тест", body = "Тест", imageAssetPath = null, regionalNotes = "",
        seasonalNotes = "", sourceTitle = "Тестовый источник, не реальные сведения",
        sourceUrl = null, sourceStatus = KnowledgeSourceStatus.REFERENCE, verifiedAt = null,
        isOfflineAvailable = true, catalogRevision = 59,
    )

    private val heading = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)

    private fun SemanticsNodeInteraction.visibleTarget(): SemanticsNodeInteraction =
        performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp).assertHasClickAction()

    @Test fun huntingRulesExposeHeadingsWarningsAnd48dpTargetsAtActual320dp200Percent() {
        assertActualConfiguration()
        compose.setContent {
            MaterialTheme {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    ReleaseV1HuntingRules(synthetic(KnowledgeCategory.MAMMALS), profileRegionId = "RU-AMU")
                }
            }
        }
        compose.onNodeWithText("Сроки и правила охоты").performScrollTo().assertIsDisplayed().assert(heading)
        compose.onNodeWithText(HUNTING_NO_NOTICE).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(HUNTING_RULES_CAUTION).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Что проверить").performScrollTo().assertIsDisplayed().assert(heading)
        compose.onNodeWithText("Официальный портал правовой информации").visibleTarget()
        compose.onNodeWithText("Амурская область").visibleTarget().performClick()
        compose.onNodeWithText("Выбрать регион").assertExists()
        compose.onNodeWithText("Закрыть").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
            .assertHasClickAction().performClick()
        compose.onNodeWithText("Амурская область").assertExists()
        compose.onNodeWithText(HUNTING_NO_NOTICE).assertExists()
    }

    @Test fun fishingRulesExposeHeadingsPickerAndNoPermissionAtActual320dp200Percent() {
        assertActualConfiguration()
        compose.setContent {
            MaterialTheme {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    ReleaseV1FishingRules(synthetic(KnowledgeCategory.FISH))
                }
            }
        }
        compose.onNodeWithText("Рыбалка: сроки и правила").performScrollTo().assertIsDisplayed().assert(heading)
        compose.onNodeWithText("Сначала выберите территорию. Даты не определяются по ареалу рыб.").assertExists()
        compose.onNodeWithTag("v1-fishing-place-open").visibleTarget().performClick()
        compose.onNodeWithTag("v1-fishing-place-next").visibleTarget().performClick()
        compose.onNodeWithTag("v1-fishing-place-prev").visibleTarget().performClick()
        compose.onNodeWithTag("v1-fishing-place-close").visibleTarget().performClick()
        compose.onNodeWithTag("v1-fishing-place-open").visibleTarget().performClick()
        compose.onNodeWithTag("v1-fishing-place-search").performScrollTo().performTextInput("Амурская")
        compose.onNodeWithTag("v1-fishing-place-RU-AMU").visibleTarget().performClick()
        compose.onNodeWithText("Сроки для выбранного вида и региона не подтверждены. Это не означает, что лов разрешён.")
            .performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Памятка Росрыболовства").visibleTarget()
        compose.onNodeWithText("Сбросить выбор").visibleTarget().performClick()
        compose.onNodeWithText("Выбрать регион или водоём").assertExists()
    }
}
