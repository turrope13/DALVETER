package ru.dikora.app.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.view.View
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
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
import org.robolectric.shadows.ShadowDialog
import ru.dikora.app.data.appearance.*
import ru.dikora.app.ui.screens.AppearanceScreen
import ru.dikora.app.ui.screens.dalveterReadyAppearanceSettings
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import ru.dikora.app.ui.theme.resolveDalveterAppearanceScheme

/** Genuine native Compose frames of the production Appearance form using synthetic V2 confirmed values
 * and the real palette/badge resolver. No app data, Preference writes, actual save,
 * network, map, personal data or stitched/mock images. Cancellation is tested, not a save. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class,
    qualifiers = "ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale = 1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DalveterV2AppearancePreviewCaptureTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val submissions = mutableListOf<AppearanceSettings>()
    @Test fun taigaV2ApprovedDarkPreview() = preview(1,"taiga-v2","Тайга V2",true)
    @Test fun marbleV2ApprovedLightPreview() = preview(2,"marble-v2","Мрамор V2",false)
    @Test fun auroraV2ApprovedDarkPreview() = preview(3,"aurora-v2","Северное сияние V2",true)
    @Test fun graphiteV2ApprovedDarkPreview() = preview(4,"graphite-v2","Графит V2",true)
    @Test fun woodV2ApprovedDarkPreview() = preview(5,"wood-v2","Дерево V2",true)
    @Test fun lakeV2ApprovedDarkPreview() = preview(6,"lake-v2","Озеро V2",true)
    @Test fun stoneV2ApprovedDarkPreview() = preview(7,"stone-v2","Горный камень V2",true)
    private fun node(tag:String) = compose.onNodeWithTag(tag)
    private fun choose(tag:String) { node(tag).performScrollTo().assertIsEnabled().performTouchInput { click(center) }.assertIsSelected() }
    private fun preview(index:Int, key:String, title:String, night:Boolean) {
        val config = compose.activity.resources.configuration
        assertEquals(390,config.screenWidthDp); assertEquals(844,config.screenHeightDp); assertEquals(1f,config.fontScale,0f)
        val current = dalveterReadyAppearanceSettings().toMap().getValue(key)
        assertEquals(AppearanceGlassMode.FROST,current.glassMode)
        assertNull(current.accentHex)
        compose.activityRule.scenario.onActivity { it.enableEdgeToEdge() }
        compose.setContent {
            DikoraAppearanceTheme(night,current) {
                Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background,contentColor=MaterialTheme.colorScheme.onBackground) {
                    AppearanceScreen(current=current,previewScheme=::resolveDalveterAppearanceScheme,onApply={ submissions.add(it) },onBack={})
                }
            }
        }
        node("dalveter-appearance").assertIsDisplayed()
        choose("appearance-ready-pearl")
        choose("appearance-ready-$key")
        node("appearance-hue").performScrollTo().assertIsEnabled().performSemanticsAction(SemanticsActions.SetProgress) { assertTrue(it(210f)) }
        compose.onNodeWithText("Оттенок для выбора: 210°").assertIsDisplayed()
        choose("appearance-accent-default")
        choose("appearance-pack-ROUNDED")
        choose("appearance-badge-RELIEF")
        choose("appearance-nav-accent-custom")
        node("appearance-nav-hex").performScrollTo().performTextReplacement("#168C85")
        choose("appearance-motion-REDUCED")
        node("appearance-jump-to-save").performScrollTo().assertIsEnabled().performTouchInput { click(center) }
        compose.waitUntil(20_000) { compose.onAllNodes(hasTestTag("appearance-apply")).fetchSemanticsNodes().size==1 }
        node("appearance-apply").assertIsDisplayed().assertIsEnabled()
        compose.onNodeWithText(if(night) "Тёмная тема" else "Светлая тема").performScrollTo().assertIsDisplayed().assertHasNoClickAction()
        // Both actual sample cards exist; require visible instances, rather than a fixed offscreen match.
        for (label in listOf("Пример карточки","Значки главной","Навигация","Анимации: Меньше движения")) {
            val nodes=compose.onAllNodesWithText(label)
            assertTrue("Actual visible preview label missing: $label",(0 until nodes.fetchSemanticsNodes().size).any { nodes[it].isDisplayed() })
        }
        val filename="v2-appearance-0$index-${key.removeSuffix("-v2")}-${if(night) "dark" else "light"}"
        capture(filename,current,night)
        node("appearance-apply").performScrollTo().assertIsEnabled().performTouchInput { click(center) }
        node("appearance-confirm").assertIsDisplayed().assertIsEnabled()
        val labels=listOf("Основа: $title","Акцент: Стандартный","Значки: Скруглённые","Значки главной: Объёмные декоративные","Стекло: Матовое стекло, 65%","Карточки: Более округлые","Плотность: Компактная","Цвет навигации: #168C85","Анимации: Меньше движения")
        labels.forEach { label -> compose.onNode(hasText(label) and hasAnyAncestor(hasTestTag("appearance-confirm-body"))).performScrollTo().assertIsDisplayed() }
        node("appearance-cancel-confirm").assertIsDisplayed().performTouchInput { click(center) }
        node("appearance-confirm").assertDoesNotExist()
        compose.runOnIdle { assertTrue(submissions.isEmpty()) }
        println("V2_APPEARANCE_PREVIEW_CAPTURE_VERIFIED index=$index night=${if(night) 1 else 0}")
    }
    private fun capture(name:String,current:AppearanceSettings,night:Boolean) {
        compose.waitForIdle()
        compose.runOnIdle {
            assertTrue(submissions.isEmpty())
            val view=compose.activity.window.decorView
            check(view.isAttachedToWindow && view.width==390 && view.height==844)
            val scheme=resolveDalveterAppearanceScheme(current,night)
            val bitmap=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(bitmap))
                assertActualThemeCaptureRaster(bitmap,scheme.background.toArgb(),scheme.onBackground.toArgb())
                val sampledColors=mutableSetOf<Int>()
                for(y in 20 until bitmap.height step 20) for(x in 20 until bitmap.width step 20) sampledColors.add(bitmap.getPixel(x,y))
                check(sampledColors.size>=6)
                // No mock/composite, only measured parent decor. Even full suite without artifact dir verifies raster.
                System.getProperty("dalveter.previewDir")?.let { output ->
                    val directory=File(output); check(directory.isDirectory)
                    Files.newOutputStream(File(directory,"$name.png").toPath(),StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE).use {
                        check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it))
                    }
                }
            } finally { bitmap.recycle() }
        }
    }
}
