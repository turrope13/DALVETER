package ru.dikora.app.ui

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.*
import ru.dikora.app.ui.screens.MoreHubScreen
import ru.dikora.app.ui.theme.DalveterVisualGrammar
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import ru.dikora.app.ui.theme.LocalDalveterVisualGrammar

/** Actual More component only. Synthetic callbacks record no data and open no modules.
 * Separate from the immutable genuine-root six-band and 320/200 contracts. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi",fontScale=1f,application=Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SwissMoreSectionPhotoFallbackComponentUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val callbacks=mutableListOf<String>()
    private val button=SemanticsMatcher.expectValue(SemanticsProperties.Role,Role.Button)
    private val root="dalveter-hub-more"
    private val sections=listOf("activities","knowledge","community","profile","data","settings")
    private val titles=listOf("Все разделы","Справочник","Поиск по приложению","Черновики и публикации","Личный профиль","Офлайн-центр","Резервное копирование","Центр управления")
    private val permissions=arrayOf(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION,
        Manifest.permission.INTERNET,Manifest.permission.POST_NOTIFICATIONS)
    private val normal=AppearanceSettings(basePalette=AppearanceBasePalette.SWISS,density=AppearanceDensity.COMFORTABLE)
    @Test fun darkPreservesActualMoreRowsWithoutNewBands() = fallback("dark",normal,true,DalveterVisualGrammar.SWISS)
    @Test fun customPreservesActualMoreRowsWithoutNewBands() = fallback("custom",normal.copy(accentHex="#1565C0",navigationAccentHex="#147D64"),false,DalveterVisualGrammar.SWISS)
    @Test fun compactPreservesActualMoreRowsWithoutNewBands() = fallback("compact",normal.copy(density=AppearanceDensity.COMPACT),false,DalveterVisualGrammar.SWISS)
    @Test fun legacyPreservesActualMoreRowsWithoutNewBands() = fallback("legacy",normal.copy(basePalette=AppearanceBasePalette.TAIGA_V2),false,DalveterVisualGrammar.LEGACY)
    @Test fun filteredMoreHidesBandsAndClearRestoresThem() {
        render(normal,false,DalveterVisualGrammar.SWISS)
        requireBands(false)
        val search=compose.onNodeWithTag("$root-search").performScrollTo().assertIsDisplayed()
        search.performTextReplacement("Резервное копирование")
        compose.waitForIdle()
        requireBands(false)
        val actual=card("Резервное копирование").performScrollTo().assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).assertHasClickAction()
        for(title in titles.filter{it!="Резервное копирование"})compose.onAllNodes(cardMatcher(title)).assertCountEquals(0)
        actual.assertIsEnabled()
        search.performTextReplacement("Создание и проверка архивов")
        compose.waitForIdle()
        card("Резервное копирование").performScrollTo().assertIsDisplayed().assertIsEnabled().assertHasClickAction().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        for(title in titles.filter{it!="Резервное копирование"})compose.onAllNodes(cardMatcher(title)).assertCountEquals(0)
        requireBands(false)
        assertTrue(callbacks.isEmpty())
        compose.onNodeWithTag("$root-clear-search").performScrollTo().assertIsDisplayed().performTouchInput{click(center)}
        compose.waitForIdle()
        requireBands(false)
        for(title in titles) {
            val node=card(title).performScrollTo().assertIsDisplayed().assertIsEnabled().assertHasClickAction()
                .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            val actual=node.getBoundsInRoot();val full=node.getUnclippedBoundsInRoot()
            assertEquals((actual.right-actual.left).value,(full.right-full.left).value,1f)
            assertEquals((actual.bottom-actual.top).value,(full.bottom-full.top).value,1f)
        }
        card("Все разделы").performScrollTo().assertIsDisplayed().performTouchInput{click(center)}
        assertEquals(listOf("catalog"),callbacks)
        assertPermissions()
        println("MORE_SECTION_PHOTO_COMPONENT_FALLBACK case=filtered bands=0 restored=0 controls=8 actualComponent=1 root=0 callback=1 metadataSearch=1")
    }
    private fun render(settings:AppearanceSettings,dark:Boolean,grammar:DalveterVisualGrammar) {
        shadowOf(RuntimeEnvironment.getApplication()).denyPermissions(*permissions)
        fun record(key:String):()->Unit={callbacks.add(key)}
        compose.setContent {
            DikoraAppearanceTheme(darkTheme=dark,appearance=settings) {
                CompositionLocalProvider(LocalDalveterVisualGrammar provides grammar) {
                    Box(Modifier.size(390.dp,844.dp)) {
                        MoreHubScreen(onOpenProfile=record("profile"),onOpenSearch=record("search"),
                            onOpenCommunity=record("community"),onOpenControlCenter=record("control"),
                            onOpenOfflineCenter=record("offline"),onOpenBackupCenter=record("backup"),
                            onOpenCatalog=record("catalog"),onOpenKnowledge=record("knowledge"))
                    }
                }
            }
        }
        compose.waitForIdle()
        assertPermissions()
    }
    private fun assertPermissions() {
        val context=compose.activity.applicationContext
        permissions.forEach{assertEquals(PackageManager.PERMISSION_DENIED,context.checkSelfPermission(it))}
    }
    private fun requireBands(present:Boolean) {
        for(key in sections)compose.onAllNodesWithTag("more-section-photo-$key",useUnmergedTree=true).assertCountEquals(if(present)1 else 0)
        compose.onAllNodesWithTag("more-section-photo-caption",useUnmergedTree=true).assertCountEquals(if(present)1 else 0)
    }
    private fun cardMatcher(title:String)=button and hasText(title) and hasClickAction() and hasAnyAncestor(hasTestTag(root))
    private fun card(title:String)=compose.onNode(cardMatcher(title))
    private fun fallback(slug:String,settings:AppearanceSettings,dark:Boolean,grammar:DalveterVisualGrammar) {
        render(settings,dark,grammar)
        requireBands(false)
        for(title in titles) {
            val node=card(title).performScrollTo().assertIsDisplayed().assertIsEnabled().assertHasClickAction()
                .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            val actual=node.getBoundsInRoot();val full=node.getUnclippedBoundsInRoot()
            assertEquals((actual.right-actual.left).value,(full.right-full.left).value,1f)
            assertEquals((actual.bottom-actual.top).value,(full.bottom-full.top).value,1f)
        }
        assertTrue(callbacks.isEmpty())
        card("Все разделы").performScrollTo().assertIsDisplayed().performTouchInput{click(center)}
        assertEquals(listOf("catalog"),callbacks)
        requireBands(false)
        assertPermissions()
        println("MORE_SECTION_PHOTO_COMPONENT_FALLBACK case=$slug bands=0 restored=0 controls=8 actualComponent=1 root=0 callback=1")
    }
}
