package ru.dikora.app.ui.screens

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.knowledge.*
import ru.dikora.app.ui.theme.DikoraTheme

/** Actual reader, synthetic non-actionable articles; no repository, external source opens or user data. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class, qualifiers="ru-rRU-w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class KnowledgeReaderMandatoryCaveatUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun partialExplanationIsVisibleWithoutExpanding() = checkMandatory(
        KnowledgeSourceStatus.PARTIALLY_VERIFIED,
        "Проверена только часть содержания. Область проверки должна быть уточнена в источниках; остальные сведения не считай подтверждёнными."
    )

    @Test fun needsExplanationIsVisibleWithoutExpanding() = checkMandatory(
        KnowledgeSourceStatus.NEEDS_VERIFICATION,
        "Материал не прошёл редакционную проверку. Не используй его как подтверждение биологических, правовых или медицинских фактов."
    )

    @Test fun verifiedRetainsExpandableExplanation() {
        val article = show(KnowledgeSourceStatus.VERIFIED)
        controls(article)
        val explanation = "Материал отмечен как проверенный редактором по указанным источникам. Проверяй указанную дату и область применимости."
        compose.onNodeWithText(explanation,useUnmergedTree=true).assertDoesNotExist()
        compose.onNodeWithText("Подробнее",useUnmergedTree=true).performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithText(explanation,useUnmergedTree=true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Свернуть",useUnmergedTree=true).performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithText(explanation,useUnmergedTree=true).assertDoesNotExist()
        println("KNOWLEDGE_CAVEAT_VERIFIED_CONTROL_OK")
    }

    private fun checkMandatory(status: KnowledgeSourceStatus, explanation: String) {
        val article = show(status)
        controls(article)
        val count = compose.onAllNodesWithText(explanation,useUnmergedTree=true).fetchSemanticsNodes().size
        println("KNOWLEDGE_CAVEAT_MANDATORY_OBSERVED status=${status.name} count=$count")
        assertEquals("KNOWLEDGE_CAVEAT_ONLY_${status.name}",1,count)
        compose.onNodeWithText(explanation,useUnmergedTree=true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Подробнее",useUnmergedTree=true).assertDoesNotExist()
        compose.onNodeWithText("Свернуть",useUnmergedTree=true).assertDoesNotExist()
        println("KNOWLEDGE_CAVEAT_MANDATORY_VISIBLE status=${status.name}")
    }

    private fun controls(article: KnowledgeArticle) {
        compose.onNodeWithText(article.title,useUnmergedTree=true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(article.sourceStatus.label,useUnmergedTree=true).performScrollTo().assertIsDisplayed()
        assertTrue(compose.onAllNodesWithText(requireNotNull(article.category.riskNotice()),useUnmergedTree=true).fetchSemanticsNodes().isNotEmpty())
        compose.onNodeWithText("Что проверяли по источникам",useUnmergedTree=true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(KnowledgeEvidenceKind.TAXONOMY.label,useUnmergedTree=true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(article.body,useUnmergedTree=true).performScrollTo().assertIsDisplayed()
        println("KNOWLEDGE_CAVEAT_CONTROLS_OK status=${article.sourceStatus.name} scope=1 risk=1 body=1")
    }

    private fun show(status: KnowledgeSourceStatus): KnowledgeArticle {
        val article = KnowledgeArticle(
            id="synthetic-caveat-${status.name.lowercase()}", title="Синтетическая карточка", category=KnowledgeCategory.FUNGI,
            summary="Нейтральное описание тестовой записи.", body="Нейтральный тестовый абзац.",
            imageAssetPath=null, regionalNotes="", seasonalNotes="", sourceTitle="Синтетический источник",
            sourceUrl="https://example.invalid/synthetic-source", sourceStatus=status, verifiedAt=null,
            isOfflineAvailable=true, catalogRevision=59,
            evidence=listOf(KnowledgeEvidence(KnowledgeEvidenceKind.TAXONOMY,"2026-12-27","https://example.invalid/synthetic-source"))
        )
        compose.setContent {
            DikoraTheme(darkTheme=false) {
                KnowledgeReader(entry=KnowledgeEntry(article,KnowledgePersonalRecord(article.id)),readerScroll=rememberScrollState(),
                    onAskArticle=null,comparisonSelected=false,comparisonCount=0,onToggleComparison={},onCompare={},
                    textScalePercent=100,onTextScalePercentChange={},recommendations=emptyList(),previousArticle=null,nextArticle=null,
                    personalWarning=null,busy=false,navigationBusy=false,onFavorite={},onOffline={},onSaveNote={_,_->},
                    onAddToCollection={},collectionsEnabled=true,onOpenRelated={},onOpenAdjacent={},onOpenGear={},onOpenPlanner={},
                    onOpenJournal={},onOpenSafety={})
            }
        }
        return article
    }
}
