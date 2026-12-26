package ru.dikora.app.ui

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.*
import ru.dikora.app.data.safety.*
import ru.dikora.app.ui.screens.SafetyScreen
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import ru.dikora.app.ui.theme.DikoraAssetBitmapCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlin.math.abs
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicInteger

/** Actual SafetyScreen with existing permission-denial fixture and synthetic
 * plan only. No contact data, phone launch, external messages or permission request. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi",application=Application::class,fontScale=1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SwissSafetyPresentationUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val artPath="images/dalveter/themes-v2/stone.webp"
    @After fun clearBundledPhotoFixture() { DikoraAssetBitmapCache.drop(DikoraAssetBitmapCache.key(artPath,384)) }
    @Test fun swissSafetyKeepsRealControlsAndNativePhoto()=verify(390,1f)
    @Test @Config(qualifiers="ru-rRU-sw320dp-w320dp-h760dp-mdpi",fontScale=2f)
    fun swissSafetyDoubleTextKeepsWarningAndControlsWithoutPhoto()=verify(320,2f)

    private fun verify(width:Int,font:Float) {
        val app=ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val plan=SafetyPlan(id="denied-fixture",title="Проверочный план",type=SafetyTripType.HIKE,
            returnAt=System.currentTimeMillis()+90*60_000L)
        val saved=SafetySnapshot(plans=listOf(plan))
        val writes=AtomicInteger();val backs=AtomicInteger()
        val repository=SafetyRepository(object:SafetyStorage {
            override fun load()=SafetyLoadResult.Success(saved)
            override fun update(transform:(SafetySnapshot)->SafetySnapshot):SafetyWriteResult {
                writes.incrementAndGet();error("Synthetic display/navigation must not modify data")
            }
        })
        val appearance=AppearanceSettings(basePalette=AppearanceBasePalette.SWISS,glassMode=AppearanceGlassMode.OFF)
        val reference=if(font==1f) requireNotNull(runBlocking {
            withContext(Dispatchers.IO) {
                val digest=app.assets.open(artPath).use { stream ->
                    MessageDigest.getInstance("SHA-256").digest(stream.readBytes()).joinToString(""){ "%02x".format(it) }
                }
                assertEquals("a0c3298529584aa557602aad968bd24826fb745604a7b88420ea7a8a2804afe4",digest)
                DikoraAssetBitmapCache.prefetch(app,artPath,384)
            }
        }) else null
        val activityLaunchBefore=shadowOf(app).peekNextStartedActivity()
        var actualWidth=0;var actualFont=0f;var actualDensity=0f
        compose.setContent {
            val configuration=LocalConfiguration.current
            val density=LocalDensity.current
            SideEffect { actualWidth=configuration.screenWidthDp;actualFont=density.fontScale;actualDensity=density.density }
            CompositionLocalProvider(LocalDensity provides Density(1f,font)) {
                DikoraAppearanceTheme(darkTheme=false,appearance=appearance) {
                    SafetyScreen(repository,SafetyReminderScheduler(app),onBack={backs.incrementAndGet()})
                }
            }
        }
        val recovery="Открыть настройки уведомлений Android"
        compose.waitUntil(15_000){compose.onAllNodesWithText(recovery).fetchSemanticsNodes().isNotEmpty()}
        compose.runOnIdle {
            assertEquals(width,actualWidth);assertEquals(font,actualFont,0f);assertEquals(1f,actualDensity,0f)
        }
        compose.onNodeWithText(recovery).assertIsEnabled().assertHasClickAction()
        compose.onNodeWithText("Напоминания заблокированы Android. Не рассчитывай на уведомление.",substring=true).assertExists()
        compose.onNodeWithText("Контрольное время сохранено в плане; его можно проверить вручную.",substring=true).assertExists()
        compose.onNodeWithText("Локальные напоминания могут работать без интернета",substring=true).assertExists()
        compose.onNodeWithText("Экстренная связь 112 — открыть телефон").assertHasClickAction()
        compose.onNodeWithText(SafetyReminderState.SCHEDULED_INEXACTLY.label).assertDoesNotExist()
        // Actual existing section controls, never tap the external phone/settings actions.
        selectSection("Контакты")
        compose.onNodeWithText("Добавить контакт").assertIsEnabled()
        compose.onNodeWithText("Контактов пока нет").assertExists()
        compose.onNodeWithText("Вызов не выполняется автоматически.",substring=true).assertExists()
        selectSection("Чек-листы")
        compose.onNodeWithText("Общий чек-лист безопасности для всех поездок.",substring=true).assertExists()
        compose.onNodeWithText("Добавить недостающие резервные пункты").assertIsEnabled().assertHasClickAction()
        compose.onNodeWithText("Восстановить стандартные").assertIsEnabled().assertHasClickAction()
        compose.onNodeWithText(SafetyChecklistKind.BEFORE_DEPARTURE.label).assertExists()
        selectSection("Памятки")
        compose.onNodeWithText("Краткие общие ориентиры, не медицинская инструкция.",substring=true).assertExists()
        compose.onNodeWithText("Потерялся в лесу или незнакомой местности").assertExists()
        selectSection("Планы")
        compose.onNodeWithText(recovery).assertIsEnabled()
        assertEquals(saved,(repository.load() as SafetyLoadResult.Success).snapshot)
        assertFalse(SafetyReminderScheduler(app).runtimeNotificationPermissionGranted())
        assertEquals(0,writes.get());assertEquals(0,backs.get())
        val alarms=app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        assertTrue(shadowOf(alarms).scheduledAlarms.isEmpty())
        assertSame("No external activity was launched",activityLaunchBefore,shadowOf(app).peekNextStartedActivity())
        println("SWISS_SAFETY_CONTROLS_OK width=$width font=$font sections=4 denied=true writes=0 backs=0 alarms=0 externalLaunch=0")
        val markers=compose.onAllNodesWithTag("swiss-safety-header",useUnmergedTree=true).fetchSemanticsNodes().size
        assertEquals("SWISS_SAFETY_LAYOUT_REQUIRED width=$width font=$font actual=$markers",1,markers)
        compose.onNodeWithTag("swiss-safety-back").assertIsDisplayed().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            .assertHasClickAction()
        compose.onNodeWithText("Безопасность").assertIsDisplayed()
        compose.onNodeWithText("Личная безопасность · хранится на устройстве").assertIsDisplayed()
        val art="swiss-safety-photo"
        if(font==1f) {
            val photo=compose.onNodeWithTag(art,useUnmergedTree=true).assertIsDisplayed().assertHasNoClickAction()
                .assertHeightIsEqualTo(154.dp)
            val photoBounds=photo.fetchSemanticsNode().boundsInWindow
            val warn=compose.onNodeWithText("Локальные напоминания могут работать без интернета",substring=true)
                .assertIsDisplayed().fetchSemanticsNode().boundsInWindow
            assertTrue("Editorial photo never under warning",photoBounds.bottom<=warn.top)
            nativePhoto(photo,requireNotNull(reference))
        } else compose.onNodeWithTag(art,useUnmergedTree=true).assertDoesNotExist()
        // The large-font warning is intentionally its own bounded scroll. All real
        // controls remain reachable, but phone/settings must not be invoked.
        compose.onNodeWithText(recovery).performScrollTo().assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).assertHasClickAction()
        compose.onNodeWithText("Экстренная связь 112 — открыть телефон").performScrollTo().assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).assertHasClickAction()
        compose.onNodeWithText("Настроить напоминания").performScrollTo().assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).performTouchInput { click(center) }
        compose.onNodeWithText("Локальные напоминания").assertIsDisplayed()
        compose.onNodeWithText("Позже").performClick()
        compose.onNodeWithText("Локальные напоминания").assertDoesNotExist()
        compose.onNodeWithTag("swiss-safety-back").performTouchInput { click(center) }
        compose.runOnIdle { assertEquals(1,backs.get());assertEquals(0,writes.get()) }
        assertTrue(shadowOf(alarms).scheduledAlarms.isEmpty())
        assertFalse(SafetyReminderScheduler(app).runtimeNotificationPermissionGranted())
        assertEquals(saved,(repository.load() as SafetyLoadResult.Success).snapshot)
        assertSame("No external activity was launched",activityLaunchBefore,shadowOf(app).peekNextStartedActivity())
    }

    /** Tap only in-app section chips; never touch emergency call, export or settings actions. */
    private fun selectSection(title:String) {
        require(title in setOf("Планы","Контакты","Чек-листы","Памятки"))
        compose.onNodeWithText(title).performScrollTo().assertIsDisplayed().assertIsEnabled().assertHasClickAction()
            .performTouchInput { click(center) }
        compose.onNodeWithText(title).assertIsSelected()
    }

    private fun nativePhoto(node:SemanticsNodeInteraction,ref:Bitmap) {
        val b=node.fetchSemanticsNode().boundsInWindow
        compose.runOnIdle {
            val view=compose.activity.window.decorView
            val origin=IntArray(2);view.getLocationInWindow(origin)
            val frame=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(frame))
                val scale=maxOf(b.width/ref.width,b.height/ref.height)
                val cw=b.width/scale;val ch=b.height/scale
                val left=(ref.width-cw)/2f;val top=(ref.height-ch)/2f
                val colors=mutableSetOf<Int>();var matching=0
                val samples=listOf(.15f,.3f,.45f,.6f,.75f,.9f)
                for(u in samples) for(v in samples) {
                    val x=(b.left+b.width*u-origin[0]).toInt()
                    val y=(b.top+b.height*v-origin[1]).toInt()
                    assertTrue(x in 0 until frame.width && y in 0 until frame.height)
                    val value=frame.getPixel(x,y)
                    assertEquals(255,android.graphics.Color.alpha(value))
                    colors.add(value)
                    val expected=ref.getPixel((left+cw*u).toInt().coerceIn(0,ref.width-1),
                        (top+ch*v).toInt().coerceIn(0,ref.height-1))
                    val distance=listOf(16,8,0).sumOf { shift -> abs(((value shr shift) and 255)-((expected shr shift) and 255)) }
                    if(distance<=80)matching++
                }
                assertTrue("Real opaque stone atlas photo",matching>=29 && colors.size>=12)
            } finally { frame.recycle() }
        }
    }
}
