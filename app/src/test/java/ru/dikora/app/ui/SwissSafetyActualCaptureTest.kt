package ru.dikora.app.ui

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityOptionsCompat
import androidx.test.core.app.ApplicationProvider
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardOpenOption
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlin.math.abs
import org.junit.After
import org.junit.Assert.*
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
import ru.dikora.app.ui.theme.DalveterVisualGrammar
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import ru.dikora.app.ui.theme.DikoraAssetBitmapCache
import ru.dikora.app.ui.theme.LocalDalveterVisualGrammar

/** Actual accepted Safety screen, empty synthetic guest with no personal plan, contact,
 * coordinate, user text or external actions. Capture the native frame without adding
 * or replacing any pixels. The only photo is the existing original stone atlas image. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi",application=Application::class,fontScale=1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SwissSafetyActualCaptureTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val artPath="images/dalveter/themes-v2/stone.webp"
    @After fun clearBundledPhotoFixture() { DikoraAssetBitmapCache.drop(DikoraAssetBitmapCache.key(artPath,384)) }

    @Test fun actualEmptySwissSafetyGuestNativeFrame() {
        val app=ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS) // Robolectric shadow only.
        val snapshot=SafetySnapshot(plans=emptyList(),contacts=emptyList())
        assertTrue(snapshot.plans.isEmpty()&&snapshot.contacts.isEmpty())
        assertEmptyGuestDocuments(app)
        val writes=AtomicInteger();val backs=AtomicInteger();val blockedLaunches=AtomicInteger()
        val picker=NeverLaunchPicker(blockedLaunches)
        val repository=SafetyRepository(object:SafetyStorage {
            override fun load()=SafetyLoadResult.Success(snapshot)
            override fun update(transform:(SafetySnapshot)->SafetySnapshot):SafetyWriteResult {
                writes.incrementAndGet();error("Capture never changes synthetic or private data")
            }
        })
        val scheduler=SafetyReminderScheduler(app)
        val alarms=app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val activityLaunchBefore=shadowOf(app).peekNextStartedActivity()
        fun privacyGuard() {
            assertEquals(snapshot,(repository.load() as SafetyLoadResult.Success).snapshot)
            assertTrue(snapshot.plans.isEmpty()&&snapshot.contacts.isEmpty())
            assertEquals(0,writes.get());assertEquals(0,backs.get());assertEquals(0,blockedLaunches.get())
            assertFalse(scheduler.runtimeNotificationPermissionGranted())
            assertTrue(shadowOf(alarms).scheduledAlarms.isEmpty())
            assertSame("No external activity launch",activityLaunchBefore,shadowOf(app).peekNextStartedActivity())
            assertEmptyGuestDocuments(app)
        }
        privacyGuard()
        val ref=requireNotNull(runBlocking {
            withContext(Dispatchers.IO) {
                val digest=app.assets.open(artPath).use { stream ->
                    MessageDigest.getInstance("SHA-256").digest(stream.readBytes()).joinToString(""){ "%02x".format(it) }
                }
                assertEquals("a0c3298529584aa557602aad968bd24826fb745604a7b88420ea7a8a2804afe4",digest)
                DikoraAssetBitmapCache.prefetch(app,artPath,384)
            }
        })
        var width=0;var height=0;var font=0f;var density=0f
        val appearance=AppearanceSettings(basePalette=AppearanceBasePalette.SWISS,glassMode=AppearanceGlassMode.OFF,motion=AppearanceMotion.OFF)
        compose.setContent {
            val config=LocalConfiguration.current;val d=LocalDensity.current
            SideEffect { width=config.screenWidthDp;height=config.screenHeightDp;font=d.fontScale;density=d.density }
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides picker) {
                DikoraAppearanceTheme(darkTheme=false,appearance=appearance) {
                    CompositionLocalProvider(LocalDalveterVisualGrammar provides DalveterVisualGrammar.SWISS) {
                        SafetyScreen(repository,scheduler,onBack={backs.incrementAndGet()})
                    }
                }
            }
        }
        compose.waitUntil(20_000){
            compose.onAllNodesWithText("Планов пока нет").fetchSemanticsNodes().size==1 &&
                compose.onAllNodesWithText(SafetyReminderState.NO_ACTIVE_DEADLINE.label).fetchSemanticsNodes().size==1
        }
        compose.waitForIdle()
        compose.runOnIdle {
            assertEquals(390,width);assertEquals(844,height);assertEquals(1f,font,0f);assertEquals(1f,density,0f)
            privacyGuard()
        }
        // Do not scroll, tap, fabricate or relabel anything before the single initial screenshot.
        compose.onNodeWithTag("swiss-safety-header",useUnmergedTree=true).assertIsDisplayed()
        compose.onNodeWithTag("swiss-safety-back").assertIsDisplayed().assertHasClickAction()
        compose.onNodeWithText("Безопасность").assertIsDisplayed()
        compose.onNodeWithText("Личная безопасность · хранится на устройстве").assertIsDisplayed()
        compose.onNodeWithTag("swiss-safety-section-plans").assertIsSelected()
        for(tag in listOf("contacts","checklists","guides")) compose.onNodeWithTag("swiss-safety-section-$tag").assertExists().assertHasClickAction()
        compose.onNodeWithText("Создать план безопасности").assertIsEnabled().assertHasClickAction()
        compose.onNodeWithText("Планов пока нет").assertExists()
        compose.onNodeWithText(SafetyReminderState.SCHEDULED_INEXACTLY.label).assertDoesNotExist()
        compose.onNodeWithText("Контрольное время сохранено в плане; его можно проверить вручную.",substring=true).assertDoesNotExist()
        compose.onNodeWithText("Экстренная связь 112 — открыть телефон").assertHasClickAction() // Never click.
        val photo=compose.onNodeWithTag("swiss-safety-photo",useUnmergedTree=true).assertIsDisplayed()
            .assertWidthIsEqualTo(390.dp).assertHeightIsEqualTo(154.dp).assertHasNoClickAction()
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription).not())
        val b=photo.fetchSemanticsNode().boundsInWindow
        val warning=compose.onNodeWithText("Локальные напоминания могут работать без интернета",substring=true)
            .assertIsDisplayed().fetchSemanticsNode().boundsInWindow
        assertTrue("Photo does not overlap safety warning",b.bottom<=warning.top)
        compose.runOnIdle {
            privacyGuard()
            val view=compose.activity.window.decorView
            assertTrue(view.isAttachedToWindow&&view.isLaidOut&&view.width==390&&view.height==844)
            val origin=IntArray(2);view.getLocationInWindow(origin)
            val frame=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(frame))
                // Same native crop witness and original 29/36 + 12-colour threshold as the accepted Safety green.
                val scale=maxOf(b.width/ref.width,b.height/ref.height)
                val cw=b.width/scale;val ch=b.height/scale
                val left=(ref.width-cw)/2f;val top=(ref.height-ch)/2f
                val colors=mutableSetOf<Int>();var matching=0
                val samples=listOf(.15f,.3f,.45f,.6f,.75f,.9f)
                for(u in samples) for(v in samples) {
                    val x=(b.left+b.width*u-origin[0]).toInt()
                    val y=(b.top+b.height*v-origin[1]).toInt()
                    assertTrue(x in 0 until frame.width&&y in 0 until frame.height)
                    val value=frame.getPixel(x,y)
                    assertEquals(255,android.graphics.Color.alpha(value));colors.add(value)
                    val expected=ref.getPixel((left+cw*u).toInt().coerceIn(0,ref.width-1),
                        (top+ch*v).toInt().coerceIn(0,ref.height-1))
                    val distance=listOf(16,8,0).sumOf { shift -> abs(((value shr shift) and 255)-((expected shr shift) and 255)) }
                    if(distance<=80)matching++
                }
                assertTrue("Real opaque stone atlas photo",matching>=29&&colors.size>=12)
                println("SWISS_SAFETY_CAPTURE_NATIVE_PHOTO_OK samples=36 matched=$matching colors=${colors.size}")
                privacyGuard()
                val target=File(requireNotNull(System.getProperty("dalveter.previewDir")))
                check(target.isDirectory&&target.listFiles()?.isEmpty()==true)
                Files.newOutputStream(File(target,"swiss-safety-guest.png").toPath(),
                    StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE).use { check(frame.compress(Bitmap.CompressFormat.PNG,100,it)) }
            } finally { frame.recycle() }
            privacyGuard()
        }
        println("SWISS_SAFETY_CAPTURE_VERIFIED plans=0 contacts=0 writes=0 launches=0 back=0 alarms=0 permissionDenied=true")
    }

    private fun assertEmptyGuestDocuments(context:Context) {
        // Presence-only checks of the isolated synthetic Application, never record reads.
        for((namespace,key) in listOf("dikora_local" to "journal_entries","dikora_local" to "saved_places",
            "dikora_planner" to "plans_v1","dikora_gear" to "snapshot_v1","dikora_safety" to "safety_v1",
            "dikora_community" to "community_v1","dikora_knowledge_catalog" to "catalog_v1",
            "dikora_knowledge_personal" to "personal_v1","dikora_ai" to "ai_snapshot_v1")) {
            assertFalse(context.getSharedPreferences(namespace,Context.MODE_PRIVATE).contains(key))
        }
        val db=context.getDatabasePath("dikora_journal.db")
        assertTrue(listOf("","-wal","-shm","-journal").none { File(db.path+it).exists() })
        assertTrue(listOf("ai_models","journal_photos","places/photos","gear_photos","weather/photos","community_media")
            .none { File(context.filesDir,it).exists() })
    }

    private class NeverLaunchPicker(private val launches:AtomicInteger):ActivityResultRegistry(),ActivityResultRegistryOwner {
        override val activityResultRegistry:ActivityResultRegistry get()=this
        override fun <I,O> onLaunch(requestCode:Int,contract:ActivityResultContract<I,O>,input:I,options:ActivityOptionsCompat?) {
            launches.incrementAndGet();error("No permission/settings/document launcher in capture")
        }
    }
}
