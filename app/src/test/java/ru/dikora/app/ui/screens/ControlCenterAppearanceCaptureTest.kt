package ru.dikora.app.ui.screens

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardOpenOption
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.AppearanceCardShape
import ru.dikora.app.data.appearance.AppearanceDensity
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.data.core.ControlSection
import ru.dikora.app.ui.assertActualThemeCaptureRaster
import ru.dikora.app.ui.theme.resolveDalveterAppearanceScheme
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import ru.dikora.app.ui.theme.DikoraModuleHeader

/** Actual production presentation components in a deliberately marked synthetic host.
 * Does not start PersonalControlCenterScreen: no DB, preferences, integrity diagnostics,
 * permission reads, real profile, repair or archive operations. No clickable test actions. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class,
    qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ControlCenterAppearanceCaptureTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun controlCenterSyntheticLight() = capture(false, "redesign-control-center-synthetic-light")
    @Test fun controlCenterSyntheticDark() = capture(true, "redesign-control-center-synthetic-dark")

    private fun capture(darkTheme: Boolean, name: String) {
        assertEquals(390, compose.activity.resources.configuration.screenWidthDp)
        assertEquals(1f, compose.activity.resources.configuration.fontScale, 0f)
        val appearance = AppearanceSettings(cardShape = AppearanceCardShape.ROUNDED,
            density = AppearanceDensity.COMPACT)
        compose.setContent {
            DikoraAppearanceTheme(darkTheme, appearance) {
                // A background alone leaves black default LocalContentColor in a dark host.
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background,
                    contentColor = MaterialTheme.colorScheme.onBackground) {
                    Column(Modifier.fillMaxSize()
                        .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        DikoraModuleHeader("Центр управления", "Настройки, данные и состояние функций", Icons.Rounded.Settings, onBack = {})
                        Text("ОБРАЗЕЦ ИНТЕРФЕЙСА · БЕЗ ЛИЧНЫХ ДАННЫХ", color = MaterialTheme.colorScheme.onBackground,
                            style = MaterialTheme.typography.labelLarge)
                        ControlCenterSectionMenu(ControlSection.SETTINGS, onSelect = {})
                        CenterSection("Оформление превью") {
                            CenterRow("Форма карточек", "Более округлые", null)
                            CenterRow("Плотность", "Компактная", "Действуют только визуальные параметры")
                        }
                        CenterSection("Синтетическое состояние") {
                            CenterRow("Локальные записи", "Не читались", "В этом образце нет пользовательских записей")
                            CenterRow("Проверка данных", "Не выполнялась", "Это не результат диагностики приложения")
                        }
                    }
                }
            }
        }
        compose.onNodeWithText("ОБРАЗЕЦ ИНТЕРФЕЙСА · БЕЗ ЛИЧНЫХ ДАННЫХ").assertIsDisplayed()
        compose.onNodeWithText("Настройки").assertIsSelected().assertIsDisplayed()
        compose.onNodeWithText("Более округлые").assertIsDisplayed().assertHasNoClickAction()
        compose.onNodeWithText("Компактная").assertIsDisplayed().assertHasNoClickAction()
        compose.onNodeWithText("Не читались").assertIsDisplayed()
        compose.onNodeWithText("Не выполнялась").assertExists()
        check(name in setOf("redesign-control-center-synthetic-light", "redesign-control-center-synthetic-dark"))
        val output = System.getProperty("dalveter.previewDir") ?: return
        val directory = File(output)
        check(directory.isDirectory)
        compose.waitForIdle()
        // Crop the actual production heading, not the white synthetic banner below it.
        val heading = compose.onNodeWithText("Центр управления", useUnmergedTree = true)
            .assertIsDisplayed().fetchSemanticsNode().boundsInWindow
        compose.runOnIdle {
            val view = compose.activity.window.decorView
            check(view.isAttachedToWindow && view.width == 390 && view.height == 844)
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(bitmap))
                val origin = IntArray(2)
                view.getLocationInWindow(origin)
                val bounds = Rect(kotlin.math.floor(heading.left - origin[0]).toInt(),
                    kotlin.math.floor(heading.top - origin[1]).toInt(), kotlin.math.ceil(heading.right - origin[0]).toInt(),
                    kotlin.math.ceil(heading.bottom - origin[1]).toInt())
                val scheme = resolveDalveterAppearanceScheme(appearance, darkTheme)
                assertActualThemeCaptureRaster(bitmap, scheme.background.toArgb(), scheme.onBackground.toArgb(), foregroundBounds = bounds)
                val sampledColors = mutableSetOf<Int>()
                for (y in 20 until bitmap.height step 20) for (x in 20 until bitmap.width step 20) {
                    sampledColors.add(bitmap.getPixel(x, y))
                }
                check(sampledColors.size >= 6) { "Capture has insufficient pixel variation" }
                Files.newOutputStream(File(directory, "$name.png").toPath(),
                    StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE).use {
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                }
            } finally { bitmap.recycle() }
        }
    }
}
