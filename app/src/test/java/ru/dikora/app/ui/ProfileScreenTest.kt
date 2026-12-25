package ru.dikora.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.ui.screens.BackupCenterScreen
import ru.dikora.app.ui.screens.ProfileScreen
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ProfileScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun themeRowIsAToggleAndProfileShortcutsHaveDistinctDestinations() {
        val opened = mutableListOf<String>()
        compose.setContent {
            var darkTheme by remember { mutableStateOf(false) }
            DikoraTheme(darkTheme = darkTheme) {
                ProfileScreen(
                    darkTheme = darkTheme,
                    onDarkThemeChange = { darkTheme = it },
                    onOpenCommunity = { opened.add("profile") },
                    onOpenControlCenter = { opened.add("settings") },
                    onOpenOfflineCenter = { opened.add("offline") },
                    onOpenBackupCenter = { opened.add("backup") }
                )
            }
        }

        val theme = compose.onNodeWithText("Тёмная тема")
        theme.performScrollTo().assertIsOff().performClick()
        theme.assertIsOn()
        listOf("Мой профиль", "Центр управления", "Офлайн-центр", "Резервное копирование").forEach { label ->
            compose.onNodeWithText(label).performScrollTo().performClick()
        }
        compose.runOnIdle {
            assertEquals(listOf("profile", "settings", "offline", "backup"), opened)
        }
    }


    @Test
    @Config(qualifiers = "w320dp-h760dp-port-mdpi")
    fun compactProfileKeepsLongWordsAndEveryPrimaryTargetReachableAtDoubleFont() = verifyCompactProfile(320)

    @Test
    @Config(qualifiers = "w360dp-h760dp-port-mdpi")
    fun profileAt360KeepsLongWordsAndEveryPrimaryTargetReachableAtDoubleFont() = verifyCompactProfile(360)

    private fun verifyCompactProfile(width: Int) {
        val opened = mutableListOf<String>()
        var themeChanges = 0
        compose.setContent {
            var dark by remember { mutableStateOf(false) }
            CompositionLocalProvider(LocalDensity provides Density(1f, 2f)) {
                DikoraTheme(darkTheme = dark) {
                    Box(Modifier.width(width.dp).testTag("profile-compact-viewport")) {
                        ProfileScreen(
                            darkTheme = dark,
                            onDarkThemeChange = { dark = it; themeChanges++ },
                            onOpenCommunity = { opened.add("profile") },
                            onOpenControlCenter = { opened.add("settings") },
                            onOpenOfflineCenter = { opened.add("offline") },
                            onOpenBackupCenter = { opened.add("backup") },
                            onOpenAppearance = { opened.add("appearance") },
                        )
                    }
                }
            }
        }
        compose.onNodeWithTag("profile-compact-viewport").assertWidthIsEqualTo(width.dp)
        fun layoutOf(label: String): TextLayoutResult {
            val result = mutableListOf<TextLayoutResult>()
            compose.onNodeWithText(label, useUnmergedTree = true).performScrollTo()
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { action ->
                    assertTrue(action(result))
                }
            return result.single()
        }
        assertEquals("The decorative header mark must not split the title", 1, layoutOf("Профиль").lineCount)
        val longTitle = layoutOf("Резервное копирование")
        val wordStart = "Резервное копирование".indexOf("копирование")
        assertTrue("Long title must wrap at the word boundary rather than split a word",
            (0 until longTitle.lineCount).any { line ->
                longTitle.getLineStart(line) <= wordStart &&
                    longTitle.getLineEnd(line, visibleEnd = true) >= "Резервное копирование".length
            })
        val theme = compose.onNodeWithText("Тёмная тема").performScrollTo()
            .assertHeightIsAtLeast(80.dp).assertWidthIsAtLeast(48.dp)
        theme.assertIsOff().performClick().assertIsOn()
        listOf("Мой профиль", "Центр управления", "Офлайн-центр", "Резервное копирование", "Оформление").forEach { label ->
            compose.onNodeWithText(label).performScrollTo().assertIsDisplayed()
                .assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp).performClick()
        }
        compose.runOnIdle {
            assertEquals(1, themeChanges)
            assertEquals(listOf("profile", "settings", "offline", "backup", "appearance"), opened)
        }
    }

    @Test
    @Config(qualifiers = "w320dp-h470dp-port-mdpi")
    fun backupCenterDisclosesPersonalGpsExclusionBeforeCreateAtLargeFont() {
        compose.setContent {
            val current = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(current.density, fontScale = 2f)) {
                DikoraTheme(darkTheme = false) { BackupCenterScreen(onBack = {}) }
            }
        }

        val warning = compose.onNodeWithText(
            "Личные GPS‑треки в этот архив не входят. Экспортируйте точки нужных треков в GPX и проверьте файлы."
        ).performScrollTo().assertIsDisplayed()
        val action = compose.onNodeWithText("Создать копию")
        assertTrue(warning.getUnclippedBoundsInRoot().bottom <= action.getUnclippedBoundsInRoot().top)

        val layouts = mutableListOf<TextLayoutResult>()
        warning.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { action ->
            assertTrue(action(layouts))
        }
        assertTrue("GPX disclosure must wrap rather than clip at 200%", layouts.isNotEmpty() &&
            layouts.none { it.hasVisualOverflow })
    }

    @Test
    fun backupCenterOpensWithArchiveActionsAndBack() {
        var backCount = 0
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                BackupCenterScreen(onBack = { backCount++ })
            }
        }

        compose.onNodeWithText("Создать копию").assertExists()
        compose.onNodeWithText("Проверить архив").assertExists()
        compose.onNodeWithContentDescription("Назад").performClick()
        compose.runOnIdle { assertEquals(1, backCount) }
    }
}
