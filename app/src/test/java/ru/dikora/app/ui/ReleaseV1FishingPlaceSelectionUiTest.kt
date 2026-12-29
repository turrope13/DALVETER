package ru.dikora.app.ui

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w390dp-h844dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReleaseV1FishingPlaceSelectionUiTest {
    @get:Rule val compose = createComposeRule()
    @Test fun changingKnownToUnknownRegionRemovesPreviousRule() {
        val article = KnowledgeArticle(id="fish-burbot", title="Налим", category=KnowledgeCategory.FISH,
            summary="Synthetic", body="Synthetic", imageAssetPath=null, regionalNotes="", seasonalNotes="",
            sourceTitle="Synthetic", sourceUrl=null, sourceStatus=KnowledgeSourceStatus.REFERENCE, verifiedAt=null,
            isOfflineAvailable=true, catalogRevision=59)
        compose.setContent { MaterialTheme { Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) { ReleaseV1FishingRules(article) } } }
        compose.onNodeWithText("Выбрать регион или водоём").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("Москва")
        compose.onNode(hasText("Москва") and hasClickAction() and !hasSetTextAction()).performClick()
        compose.onNodeWithText("Период по источнику: 15 декабря — 15 января").assertExists()
        compose.onNode(hasText("Москва") and hasClickAction() and !hasSetTextAction()).performScrollTo().performClick()
        compose.onNode(hasSetTextAction()).performTextInput("Амурская")
        compose.onNode(hasText("Амурская область") and hasClickAction() and !hasSetTextAction()).performClick()
        compose.onNodeWithText("Амурская область", substring=false).assertExists()
        compose.onNodeWithText("Сроки для выбранного вида и региона не подтверждены. Это не означает, что лов разрешён.").assertExists()
        compose.onNodeWithText("Период по источнику: 15 декабря — 15 января").assertDoesNotExist()
        compose.onNodeWithText("Сбросить выбор").performScrollTo().performClick()
        compose.onNodeWithText("Выбрать регион или водоём").assertExists()
    }
}
