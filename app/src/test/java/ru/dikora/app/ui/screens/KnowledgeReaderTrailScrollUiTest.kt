package ru.dikora.app.ui.screens

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w360dp-h720dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class KnowledgeReaderTrailScrollUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun previousArticleRestoresItsOwnOffsetAtDoubleFontSize() {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                DikoraTheme(darkTheme = false) {
                    var article by remember { mutableStateOf("article-a") }
                    var offsets by remember { mutableStateOf<List<String>>(emptyList()) }
                    val scroll = rememberKnowledgeReaderTrailScroll(article, offsets)
                    Column {
                        TextButton(onClick = {
                            offsets = saveKnowledgeReaderOffset(offsets, article, scroll.value)
                            article = "article-b"
                        }) { Text("Связанная статья") }
                        TextButton(onClick = {
                            article = "article-a"
                            offsets = retainKnowledgeReaderOffsets(offsets, listOf(article))
                        }) { Text("Назад") }
                        TextButton(onClick = { article = "article-b"; offsets = arrayListOf() }) { Text("Открыть заново") }
                        Text("$article: ${if (scroll.value == 0) "начало" else "прокручено"}")
                        Column(Modifier.height(225.dp).verticalScroll(scroll)) {
                            repeat(24) { Text("$article • абзац $it", modifier = Modifier.height(54.dp)) }
                        }
                    }
                }
            }
        }
        compose.onNodeWithText("article-a • абзац 12").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Связанная статья").performClick()
        compose.onNodeWithText("article-b: начало").assertExists()
        compose.onNodeWithText("article-b • абзац 16").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("article-b: прокручено").assertExists()
        compose.onNodeWithText("Назад").performClick()
        compose.onNodeWithText("article-a • абзац 12").assertIsDisplayed()
        compose.onNodeWithText("Открыть заново").performClick()
        compose.onNodeWithText("article-b: начало").assertExists()
    }

    @Test fun ledgerIsBoundedAndOnlyRetainsLiveTrailOwners() {
        var offsets = arrayListOf<String>()
        repeat(22) { offsets = saveKnowledgeReaderOffset(offsets, "path:$it", it * 20) }
        check(offsets.size == 16 && offsets.first() == "120:path:6")
        check(retainKnowledgeReaderOffsets(offsets, listOf("path:3", "path:7", "path:18")) ==
            arrayListOf("140:path:7", "360:path:18"))
    }
}
