package ru.dikora.app.ui

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityOptionsCompat
import androidx.test.core.app.ApplicationProvider
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.AppearanceBasePalette
import ru.dikora.app.data.appearance.AppearanceGlassMode
import ru.dikora.app.data.appearance.AppearanceMotion
import ru.dikora.app.data.appearance.AppearanceSettings
import ru.dikora.app.ui.screens.BackupCenterScreen
import ru.dikora.app.ui.theme.DalveterVisualGrammar
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import ru.dikora.app.ui.theme.LocalDalveterVisualGrammar

/** Actual backup detail screen, synthetic empty application only. No create/export, picker,
 * import, archive validation, restore, map or private record reads are invoked. The reference
 * 16-offline.svg supplies the canonical 31sp/780 title hierarchy, not additional data actions.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi",application=Application::class,fontScale=1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SwissBackupGuestUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()

    @Test fun swissBackupUsesApprovedTitleWithoutStartingArchiveOperation()=verify("normal",390,1f,true,true)
    @Test fun swissBackupTitleIsIndependentOfGlassEffects()=verify("off",390,1f,true,true,AppearanceGlassMode.OFF)
    @Test @Config(qualifiers="ru-rRU-sw320dp-w320dp-h760dp-mdpi",fontScale=2f)
    fun enlargedBackupPreservesAllReadOnlyGuestControls()=verify("large",320,2f,true,false)
    @Test fun legacyBackupPreservesOriginalTitleAndGuestControls()=verify("legacy",390,1f,false,false)

    private fun verify(scope:String,width:Int,font:Float,swiss:Boolean,requireEditorial:Boolean,glass:AppearanceGlassMode=AppearanceGlassMode.FROST) {
        val app=ApplicationProvider.getApplicationContext<Application>()
        val picker=NeverLaunchPicker()
        val backs=AtomicInteger()
        assertEmptyGuestDocuments(app)
        val externalActivityBefore=shadowOf(app).peekNextStartedActivity()
        val appearance=AppearanceSettings(basePalette=if(swiss) AppearanceBasePalette.SWISS else AppearanceBasePalette.PEARL,
            glassMode=glass,motion=AppearanceMotion.OFF)
        var actualWidth=0;var actualFont=0f;var actualDensity=0f
        compose.setContent {
            val config=LocalConfiguration.current;val density=LocalDensity.current
            SideEffect { actualWidth=config.screenWidthDp;actualFont=density.fontScale;actualDensity=density.density }
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides picker) {
                DikoraAppearanceTheme(darkTheme=false,appearance=appearance) {
                    CompositionLocalProvider(LocalDalveterVisualGrammar provides if(swiss) DalveterVisualGrammar.SWISS else DalveterVisualGrammar.LEGACY) {
                        BackupCenterScreen(onBack={backs.incrementAndGet()})
                    }
                }
            }
        }
        compose.runOnIdle {
            assertEquals(width,actualWidth);assertEquals(font,actualFont,0f);assertEquals(1f,actualDensity,0f)
        }
        // Observe actual product actions, never activate either archive button or disabled restore.
        readable("Архив частичный. Содержимое можно проверить перед сохранением. Встроенный каталог и внешний прогноз погоды в архив не входят.")
        readable("Личные GPS‑треки в этот архив не входят. Экспортируйте точки нужных треков в GPX и проверьте файлы.")
        readable("Храните архив в защищённом месте. В нём могут быть координаты, контакты, заметки и фотографии. Место сохранения выбираете вы.")
        observeAction("Создать копию")
        observeAction("Проверить архив")
        val restore="Восстановить из архива (временно отключено)"
        compose.onNodeWithText(restore).performScrollTo().assertIsDisplayed().assertIsNotEnabled().assertHasNoClickAction()
        readable(restore)
        readable("Восстановление временно недоступно. Даже успешно проверенный архив не означает, что восстановление данных уже поддерживается.")
        readable("Резервная копия создаётся локально и сохраняется только в выбранное вами место.")
        compose.onNodeWithText("Вернуться к составу копии").assertDoesNotExist()
        compose.onNodeWithText("Операции в этой сессии").assertDoesNotExist()
        compose.onNodeWithText("Проверьте состав перед сохранением.").assertDoesNotExist()
        // The only actual tap is the existing in-app Back control; the test callback is inert.
        compose.onNodeWithContentDescription("Назад").performScrollTo().assertIsDisplayed().assertHasClickAction()
            .assertIsEnabled().performTouchInput { click(center) }
        readable("Создание и проверка архива данных",diagnosticScope=scope)
        val title=readable("Резервное копирование",requireComplete=!requireEditorial,diagnosticScope=scope,diagnosticField="title")
        compose.runOnIdle {
            assertEquals(1,backs.get());assertEquals(0,picker.launches.get())
            assertSame("No external activity launch",externalActivityBefore,shadowOf(app).peekNextStartedActivity())
            assertEmptyGuestDocuments(app)
        }
        println("SWISS_BACKUP_CONTROLS_OK scope=$scope create=observed verify=observed restore=disabled picker=0 back=1 externalLaunch=0")
        // The title may wrap, especially at 200%; readable() already proves full text without clipping.
        if(requireEditorial) {
            val styled=title.layoutInput.style.fontSize==31.sp && title.layoutInput.style.fontWeight==FontWeight(780)
            val complete=completeText("Резервное копирование",title)
            assertTrue("SWISS_BACKUP_TITLE_REQUIRED scope=$scope styled=$styled complete=$complete",styled&&complete)
        } else {
            if(!swiss) {
                assertEquals(22.sp,title.layoutInput.style.fontSize)
                assertEquals(FontWeight.Bold,title.layoutInput.style.fontWeight)
            }
            println("SWISS_BACKUP_FALLBACK_OK scope=$scope")
        }
    }

    private fun readable(value:String,requireComplete:Boolean=true,diagnosticScope:String?=null,diagnosticField:String="subtitle"):TextLayoutResult {
        val node=compose.onNode(hasText(value) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),useUnmergedTree=true)
            .performScrollTo().assertIsDisplayed()
        val layouts=mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(layouts))}
        val layout=layouts.single()
        assertEquals(value,layout.layoutInput.text.text)
        if(diagnosticScope!=null) {
            println("SWISS_BACKUP_${if(diagnosticField=="title")"TITLE" else "SUBTITLE"}_DIAG scope=$diagnosticScope width=${layout.size.width} height=${layout.size.height} maxWidth=${layout.layoutInput.constraints.maxWidth} maxHeight=${layout.layoutInput.constraints.maxHeight} lines=${layout.lineCount} end=${layout.getLineEnd(layout.lineCount-1,visibleEnd=true)} expected=${value.length} overflowW=${layout.didOverflowWidth} overflowH=${layout.didOverflowHeight} complete=${completeText(value,layout)}")
        }
        if(requireComplete) assertTrue("Full visible guest text",completeText(value,layout))
        return layout
    }

    private fun completeText(value:String,layout:TextLayoutResult):Boolean =
        !layout.didOverflowHeight&&!layout.didOverflowWidth&&!layout.multiParagraph.didExceedMaxLines&&
            layout.lineCount>0&&layout.getLineEnd(layout.lineCount-1,visibleEnd=true)==value.length

    private fun observeAction(value:String) {
        val action=compose.onNodeWithText(value).performScrollTo().assertIsDisplayed().assertIsEnabled().assertHasClickAction()
        val node=action.fetchSemanticsNode();val bounds=node.touchBoundsInRoot
        val minimum=with(node.layoutInfo.density){48.dp.toPx()}
        assertTrue("Archive action touch width",bounds.width>=minimum)
        assertTrue("Archive action touch height",bounds.height>=minimum)
    }

    /** Presence-only guard in the isolated Robolectric Application; never read stored values. */
    private fun assertEmptyGuestDocuments(context:Context) {
        for((namespace,key) in listOf("dikora_local" to "journal_entries","dikora_local" to "saved_places",
            "dikora_planner" to "plans_v1","dikora_gear" to "snapshot_v1","dikora_safety" to "safety_v1",
            "dikora_community" to "community_v1","dikora_knowledge_catalog" to "catalog_v1",
            "dikora_knowledge_personal" to "personal_v1","dikora_ai" to "ai_snapshot_v1")) {
            assertFalse("No guest document may be created",context.getSharedPreferences(namespace,Context.MODE_PRIVATE).contains(key))
        }
        val db=context.getDatabasePath("dikora_journal.db")
        assertTrue("No journal files or sidecars",listOf("","-wal","-shm","-journal").none { File(db.path+it).exists() })
        assertTrue("No archive file in the empty guest private root",context.filesDir.listFiles().orEmpty().none { it.extension.equals("zip",ignoreCase=true) })
        assertTrue("No model or media directory",listOf("ai_models","journal_photos","places/photos","gear_photos","weather/photos","community_media")
            .none { File(context.filesDir,it).exists() })
    }

    private class NeverLaunchPicker:ActivityResultRegistry(),ActivityResultRegistryOwner {
        override val activityResultRegistry:ActivityResultRegistry get()=this
        val launches=AtomicInteger()
        override fun <I,O> onLaunch(requestCode:Int,contract:ActivityResultContract<I,O>,input:I,options:ActivityOptionsCompat?) {
            launches.incrementAndGet()
            error("This guest fixture must never launch a document picker")
        }
    }
}
