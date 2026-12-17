package ru.dikora.app.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.junit4.createComposeRule
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.knowledge.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class KnowledgeIdentifierRequestTest {
    @get:Rule val compose = createComposeRule()

    @Test fun changingGroupNeverRendersThePriorGroupsCandidates() {
        fun candidate(id: String, group: KnowledgeCategory): KnowledgeCandidate {
            val article = KnowledgeArticle(id, id, group, "Тест", "Тест", null, "", "", "Тест", null,
                KnowledgeSourceStatus.REFERENCE, null, true, 1)
            return KnowledgeCandidate(KnowledgeEntry(article, KnowledgePersonalRecord(id)), listOf("тест"), emptyList(), false)
        }
        val first = candidate("first", KnowledgeCategory.FISH)
        val second = candidate("second", KnowledgeCategory.BIRDS)
        val entries = listOf(first.entry, second.entry)
        val next = CompletableDeferred<List<KnowledgeCandidate>>()
        val nextSearchStarted = CompletableDeferred<Unit>()
        val rendered = CopyOnWriteArrayList<Pair<KnowledgeCategory, List<KnowledgeCandidate>?>>()
        compose.setContent {
            val desiredGroup = remember { mutableStateOf(KnowledgeCategory.FISH) }
            val group = desiredGroup.value
            val visible = rememberKnowledgeIdentifierCandidates(entries, "тест", group, null) { _, _, requested, _ ->
                if (requested == KnowledgeCategory.FISH) listOf(first) else {
                    nextSearchStarted.complete(Unit)
                    next.await()
                }
            }
            SideEffect { rendered += group to visible }
            Column {
                Button(onClick = { desiredGroup.value = KnowledgeCategory.BIRDS }) { Text("Сменить группу") }
                Text(visible?.joinToString { it.entry.article.id } ?: "Поиск продолжается")
            }
        }
        try {
            compose.waitUntil(5_000L) { rendered.any { it.first == KnowledgeCategory.FISH && it.second == listOf(first) } }
            compose.onNodeWithText("Сменить группу").performClick()
            compose.mainClock.advanceTimeByFrame()
            compose.waitForIdle()
            compose.waitUntil(5_000L) { nextSearchStarted.isCompleted && rendered.any { it.first == KnowledgeCategory.BIRDS } }
            assertTrue("A new group must never display prior candidates: $rendered",
                rendered.filter { it.first == KnowledgeCategory.BIRDS }.all { it.second == null })
            next.complete(listOf(second))
            compose.mainClock.advanceTimeByFrame()
            compose.waitForIdle()
            compose.waitUntil(5_000L) { rendered.any { it.first == KnowledgeCategory.BIRDS && it.second == listOf(second) } }
        } finally {
            next.cancel()
        }
    }
}
