package ru.dikora.app.ui.screens

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.ui.theme.DikoraTheme

/** Actual consent dialog. Callbacks are synthetic counters, never a transport or model. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=Application::class,qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PcServerDisclosureUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()

    @Test fun normalExplicitApprovalOnly()=exercise("allow",390)
    @Test @Config(qualifiers="ru-rRU-sw320dp-w320dp-h760dp-mdpi",fontScale=2f)
    fun enlargedOfflineDoesNotApprove()=exercise("offline",320)
    @Test @Config(qualifiers="ru-rRU-sw320dp-w320dp-h760dp-mdpi",fontScale=2f)
    fun enlargedCancelDoesNotApprove()=exercise("cancel",320)

    private fun exercise(choice:String,width:Int) {
        var approved=0;var offline=0;var cancelled=0
        compose.setContent {
            var shown by remember { mutableStateOf(true) }
            DikoraTheme(darkTheme=false) {
                if(shown) PcServerDisclosureDialog(
                    onAccept={approved++;shown=false},
                    onOffline={offline++;shown=false},
                    onDismiss={cancelled++;shown=false}
                )
            }
        }
        compose.onNodeWithText("Ответ через сервер ПК").assertIsDisplayed()
        val disclosure=listOf(
            "Текущий вопрос будет отправлен на сервер DALVETER (ПК) через интернет. Сервис туннеля также может видеть текст запроса.",
            "История, записи модулей и данные профиля не отправляются. Не вводи личные или чувствительные данные.",
            "Разрешение действует до выхода из помощника или отключения в его настройках. Можно ответить офлайн."
        )
        disclosure.forEach { compose.onNodeWithText(it).performScrollTo().assertIsDisplayed() }
        val confirm=compose.onNodeWithTag("dv_ai_pc_allow").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        val off=compose.onNodeWithTag("dv_ai_pc_offline").performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        val cancel=compose.onNodeWithText("Отмена").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        compose.runOnIdle{assertEquals(listOf(0,0,0),listOf(approved,offline,cancelled))}
        when(choice){
            "allow"->confirm.performClick()
            "offline"->off.performClick()
            else->cancel.performClick()
        }
        compose.onNodeWithText("Ответ через сервер ПК").assertDoesNotExist()
        val expected=when(choice){"allow"->listOf(1,0,0);"offline"->listOf(0,1,0);else->listOf(0,0,1)}
        compose.runOnIdle{assertEquals(expected,listOf(approved,offline,cancelled))}
        println("PC_UI_DISCLOSURE_PASS choice=$choice width=$width callbacks=${expected.joinToString(",")} noNetwork1")
    }
}
