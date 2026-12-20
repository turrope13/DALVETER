package ru.dikora.app.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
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
