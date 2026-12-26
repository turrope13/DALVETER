package ru.dikora.app.ui.theme

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import org.robolectric.RobolectricTestRunner
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Design Lab 5/5 — DikoraSwipeCommit: accessible button alternative, gesture
 * commit at threshold, protection against short (accidental) swipes.
 */
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [34], application = android.app.Application::class)
class DikoraSwipeCommitUiTest {

    @get:Rule
    val rule = createComposeRule()

    private fun setCommit(): MutableList<String> {
        val events = mutableListOf<String>()
        rule.setContent {
            MaterialTheme {
                Column(Modifier.fillMaxWidth()) {
                    DikoraSwipeCommit(
                        label = "Удалить место",
                        onCommit = { events += "commit" },
                        commitButtonLabel = "Подтвердить",
                        hint = "Свайпните вправо",
                    )
                }
            }
        }
        rule.waitForIdle()
        return events
    }

    @Test
    fun labelAndAccessibleAlternativeAreVisible() {
        setCommit()
        rule.onNodeWithTag("swipe-commit").assertIsDisplayed()
        rule.onNodeWithTag("swipe-commit-button").assertIsDisplayed()
        rule.onNodeWithText("Подтвердить").assertIsDisplayed()
    }

    @Test
    fun buttonAlternativeCommitsTheSameAction() {
        val events = setCommit()
        rule.onNodeWithTag("swipe-commit-button").performClick()
        rule.waitForIdle()
        assertEquals(listOf("commit"), events)
    }

    @Test
    fun fullSwipeCommits() {
        val events = setCommit()
        rule.onNodeWithTag("swipe-commit").performTouchInput {
            swipeRight(startX = left + 10f, endX = right - 10f, durationMillis = 120)
        }
        rule.waitForIdle()
        assertEquals(listOf("commit"), events)
    }

    @Test
    fun shortDragIsRejectedAndResets() {
        var commits by mutableIntStateOf(0)
        rule.setContent {
            MaterialTheme {
                Column(Modifier.fillMaxWidth()) {
                    DikoraSwipeCommit(
                        label = "Удалить место",
                        onCommit = { commits++ },
                    )
                }
            }
        }
        rule.waitForIdle()
        // Drag only ~15% of the track — must NOT commit (accidental protection).
        rule.onNodeWithTag("swipe-commit").performTouchInput {
            swipeRight(startX = left + 4f, endX = left + width * 0.18f, durationMillis = 60)
        }
        rule.waitForIdle()
        assertEquals(0, commits)
    }
}
