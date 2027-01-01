package ru.dikora.app.ui.screens

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class, qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale=1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class V388NewsSourceRowErrorUiTest {
    @get:Rule val compose=createComposeRule()
    @Test fun failedSourceStaysWithNewsAndClearsOnRetryOrRegionChange() {
        var region by mutableStateOf<String?>("RU-AST")
        var fail=true
        val attempts=mutableListOf<String>()
        val item="astrakhan-checks"
        val errorTag="news-source-error-$item"
        val rowTag="release-v2-news-$item"
        val sourceTag="$rowTag-source"
        compose.setContent {
            DikoraTheme(darkTheme=false) {
                ReleaseV2HomeScreen(openNewsUrl={ attempts+=it; if(fail) error("synthetic failure") },newsRegionId=region)
            }
        }
        compose.onNodeWithTag(sourceTag).performScrollTo().performClick()
        compose.onNodeWithTag(errorTag,useUnmergedTree=true).assertExists()
        compose.onNode(hasTestTag(errorTag) and hasAnyAncestor(hasTestTag(rowTag)),useUnmergedTree=true).assertExists()
        assertEquals(1,attempts.size)
        compose.runOnIdle { fail=false }
        compose.onNodeWithTag(sourceTag).performScrollTo().performClick()
        compose.onNodeWithTag(errorTag,useUnmergedTree=true).assertDoesNotExist()
        assertEquals(List(2){releaseV2OfficialNews.single{it.id==item}.url},attempts)
        compose.runOnIdle { fail=true }
        compose.onNodeWithTag(sourceTag).performScrollTo().performClick()
        compose.onNodeWithTag(errorTag,useUnmergedTree=true).assertExists()
        compose.runOnIdle { region="RU-MOS" }
        compose.onNodeWithTag(errorTag,useUnmergedTree=true).assertDoesNotExist()
        compose.onNodeWithTag(rowTag).assertDoesNotExist()
        compose.onNodeWithTag("release-v2-news-digital-atlas").assertExists()
        compose.onNodeWithTag("release-v2-news-federal-fishing-compliance").assertExists()
        compose.onNodeWithTag("release-v2-news-moscow-oblast-waterways").assertExists()
        assertEquals(List(3){releaseV2OfficialNews.single{it.id==item}.url},attempts)
    }
}
