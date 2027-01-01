package ru.dikora.app.ui

import android.app.Application
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityOptionsCompat
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.BuildConfig
import ru.dikora.app.DikoraApp

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=Application::class,qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class V368SettingsBackupExportUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    @Test fun settingsOpensExportOnlyAndCancelledSafNeverWritesOrRestores() {
        assertTrue(BuildConfig.DALVETER_RELEASE_NEXT)
        val picker=object:ActivityResultRegistry(),ActivityResultRegistryOwner {
            override val activityResultRegistry:ActivityResultRegistry get()=this
            var requests=0; var code=-1
            override fun <I,O> onLaunch(requestCode:Int,contract:ActivityResultContract<I,O>,input:I,options:ActivityOptionsCompat?) {
                assertTrue(contract is ActivityResultContracts.CreateDocument)
                assertTrue(input.toString().startsWith("DALVETER-")); requests++; code=requestCode
            }
        }
        compose.setContent { CompositionLocalProvider(LocalActivityResultRegistryOwner provides picker) { DikoraApp() } }
        compose.onNodeWithTag("release-v102-tab-SETTINGS").performClick().assertIsSelected()
        compose.onNodeWithTag("v102-settings-backup").assertExists().performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithText("Создать копию").assertExists()
        compose.onNodeWithText("Проверить архив").assertDoesNotExist()
        compose.onNodeWithText("Восстановить из архива (временно отключено)").assertIsNotEnabled().assertHasNoClickAction()
        compose.onNodeWithText("Создать копию").performScrollTo().performClick()
        compose.waitUntil(20_000){compose.onAllNodesWithText("Выбрать место").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText("Состав локального архива").assertExists()
        compose.onNodeWithText("Выбрать место").performClick()
        compose.runOnIdle { assertEquals(1,picker.requests); assertTrue(picker.code>=0) }
        compose.onNodeWithTag("release-v102-tab-MAP").assertIsNotEnabled()
        compose.runOnIdle { assertTrue(picker.dispatchResult<Uri?>(picker.code,null)) }
        compose.onNodeWithText("Создание отменено.",substring=true).assertExists()
        compose.onNodeWithText("Архив проверен до записи",substring=true).assertDoesNotExist()
        compose.onNodeWithTag("release-v102-tab-MAP").assertIsEnabled()
        compose.onNodeWithContentDescription("Назад").performScrollTo().performClick()
        compose.onNodeWithTag("v102-settings-screen").assertExists()
        compose.onNodeWithTag("v102-settings-licenses").assertExists()
    }
}
