package ru.dikora.app.ui

import android.app.Application
import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.gear.ReleaseV1PreparationStore
import ru.dikora.app.ui.screens.ReleaseV1PreparationScreen

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReleaseV1PreparationUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun addCheckReopenAndDeleteAreVisible() {
        val app = RuntimeEnvironment.getApplication()
        val prefs = app.getSharedPreferences("dikora_v1_preparation", Context.MODE_PRIVATE)
        assertTrue(prefs.edit().clear().commit())
        val generation = mutableIntStateOf(0)
        fun waitText(text: String) = compose.waitUntil(20_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().size == 1 }
        try {
            compose.setContent { MaterialTheme { key(generation.intValue) { ReleaseV1PreparationScreen() } } }
            waitText("Взято 0 из 0")
            compose.onNodeWithText("Что взять?").performTextInput("Фонарь")
            compose.onNodeWithText("Добавить").performClick()
            waitText("Взято 0 из 1")
            compose.onNodeWithText("Фонарь").assertIsOff().performClick()
            waitText("Взято 1 из 1")
            compose.onNodeWithText("Фонарь").assertIsOn()
            assertTrue(ReleaseV1PreparationStore(app).load().getOrThrow().single().taken)
            compose.runOnIdle { generation.intValue++ }
            waitText("Взято 1 из 1")
            compose.onNodeWithText("Фонарь").assertIsOn()
            compose.onNodeWithContentDescription("Удалить Фонарь").performClick()
            waitText("Взято 0 из 0")
            assertTrue(ReleaseV1PreparationStore(app).load().getOrThrow().isEmpty())
        } finally { assertTrue(prefs.edit().clear().commit()) }
    }

    @Test fun renameMarkedItemAndReopenPreservesProgressAndOrder() {
        val app = RuntimeEnvironment.getApplication()
        val prefs = app.getSharedPreferences("dikora_v1_preparation", Context.MODE_PRIVATE)
        assertTrue(prefs.edit().clear().commit())
        val store = ReleaseV1PreparationStore(app)
        val generation = mutableIntStateOf(0)
        try {
            val first = store.add("Термос").getOrThrow().single()
            val second = store.add("Карта").getOrThrow().last()
            store.setTaken(first.id, true).getOrThrow()
            val expected = listOf(first.copy(title = "Термос с водой", taken = true), second)
            compose.setContent { MaterialTheme { key(generation.intValue) { ReleaseV1PreparationScreen() } } }
            val tag = "v129-preparation-rename-${first.id}"
            compose.waitUntil(20_000) { compose.onAllNodesWithText("Взято 1 из 2").fetchSemanticsNodes().size == 1 }
            compose.onNodeWithTag("v1-preparation-scroll").performScrollToNode(hasTestTag(tag))
            compose.onNodeWithTag(tag).assertIsEnabled().performClick()
            compose.onNodeWithTag("v129-preparation-rename-input").performTextReplacement("Термос с водой")
            compose.onNodeWithTag("v129-preparation-rename-save").assertIsEnabled().performClick()
            compose.waitUntil(20_000) { compose.onAllNodesWithTag("v129-preparation-rename-input").fetchSemanticsNodes().isEmpty() }
            assertTrue(store.load().getOrThrow() == expected)
            compose.runOnIdle { generation.intValue++ }
            compose.waitUntil(20_000) { compose.onAllNodesWithText("Взято 1 из 2").fetchSemanticsNodes().size == 1 }
            compose.onNodeWithTag("v1-preparation-scroll").performScrollToNode(hasText("Термос с водой"))
            compose.onNodeWithText("Термос с водой").assertIsOn()
            assertTrue(ReleaseV1PreparationStore(app).load().getOrThrow() == expected)
        } finally { assertTrue(prefs.edit().clear().commit()) }
    }

    @Test fun renameConflictKeepsDraftAndRequiresExplicitRefresh() {
        val app = RuntimeEnvironment.getApplication()
        val prefs = app.getSharedPreferences("dikora_v1_preparation", Context.MODE_PRIVATE)
        assertTrue(prefs.edit().clear().commit())
        val store = ReleaseV1PreparationStore(app)
        try {
            val initial = store.load()
            assertTrue(initial.getOrThrow().isEmpty())
            compose.setContent { MaterialTheme { ReleaseV1PreparationScreen() } }
            try {
                compose.waitUntil(20_000) { compose.onAllNodesWithText("Взято 0 из 0").fetchSemanticsNodes().size == 1 }
            } catch (timeout: ComposeTimeoutException) {
                fun count(probe: () -> Int): String = runCatching { probe().toString() }
                    .getOrElse { it.javaClass.simpleName }
                fun textCount(value: String, unmerged: Boolean = false): String =
                    count { compose.onAllNodesWithText(value, useUnmergedTree = unmerged).fetchSemanticsNodes().size }
                fun tagCount(value: String): String =
                    count { compose.onAllNodesWithTag(value, useUnmergedTree = true).fetchSemanticsNodes().size }
                val storageProbe = java.util.concurrent.FutureTask<String> {
                    store.load().fold({ "success size=${it.size}" }, { "failure ${it.javaClass.simpleName}" })
                }
                Thread(storageProbe, "v129-diagnostic-load").apply { isDaemon = true; start() }
                val after = runCatching {
                    storageProbe.get(2, java.util.concurrent.TimeUnit.SECONDS)
                }.getOrElse { it.javaClass.simpleName }
                storageProbe.cancel(true)
                val details = listOf(
                    "initial=success size=0", "after=$after",
                    "clock=${compose.mainClock.currentTime}", "autoAdvance=${compose.mainClock.autoAdvance}",
                    "roots=${count { compose.onAllNodes(isRoot(), useUnmergedTree = true).fetchSemanticsNodes().size }}",
                    "scroll=${tagCount("v1-preparation-scroll")}", "input=${tagCount("v1-preparation-title-input")}",
                    "heading=${textCount("Подготовка")}", "progressMerged=${textCount("Взято 0 из 0")}",
                    "progressUnmerged=${textCount("Взято 0 из 0", true)}",
                    "add=${textCount("Добавить")}", "refresh=${textCount("Обновить список")}",
                    "readError=${textCount("Не удалось прочитать список. Исходные данные не изменены.")}",
                    "busyIndicator=${count { compose.onAllNodes(SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.ProgressBarRangeInfo), useUnmergedTree = true).fetchSemanticsNodes().size }}",
                ).joinToString(" ")
                throw AssertionError("V129_INIT_DIAG $details", timeout)
            }
            compose.onNodeWithTag("v1-preparation-title-input").assertIsEnabled().performTextInput("Вода")
            compose.onNodeWithText("Добавить").assertIsEnabled().performClick()
            compose.waitUntil(20_000) { compose.onAllNodesWithText("Взято 0 из 1").fetchSemanticsNodes().size == 1 }
            val item = store.load().getOrThrow().single()
            assertTrue(item.title == "Вода" && !item.taken)
            val tag = "v129-preparation-rename-${item.id}"
            compose.onNodeWithTag("v1-preparation-scroll").performScrollToNode(hasTestTag(tag))
            compose.onNodeWithTag(tag).assertIsEnabled().performClick()
            compose.onNodeWithTag("v129-preparation-rename-input").performTextReplacement("Мой черновик")
            val expected = store.rename(item.id, item.title, "Изменено в другом окне").getOrThrow()
            compose.onNodeWithTag("v129-preparation-rename-save").assertIsEnabled().performClick()
            compose.waitUntil(20_000) { compose.onAllNodesWithTag("v129-preparation-rename-refresh").fetchSemanticsNodes().size == 1 }
            compose.onNodeWithTag("v129-preparation-rename-input").assertTextContains("Мой черновик")
            compose.onNodeWithTag("v129-preparation-rename-save").assertIsNotEnabled()
            compose.onNodeWithTag("v129-preparation-rename-refresh").performClick()
            compose.waitUntil(20_000) { compose.onAllNodesWithText("Название изменилось или вещь удалена. Закройте окно и откройте нужную вещь заново.").fetchSemanticsNodes().size == 1 }
            compose.onNodeWithTag("v129-preparation-rename-input").assertTextContains("Мой черновик")
            compose.onNodeWithTag("v129-preparation-rename-save").assertIsNotEnabled()
            compose.onNodeWithTag("v129-preparation-rename-cancel").performClick()
            assertTrue(store.load().getOrThrow() == expected)
        } finally { assertTrue(prefs.edit().clear().commit()) }
    }
}
