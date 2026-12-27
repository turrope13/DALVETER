package ru.dikora.app.ui

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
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
import ru.dikora.app.ui.screens.PlannerWorkspaceSummaryFrame
import ru.dikora.app.ui.theme.DalveterVisualGrammar
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import ru.dikora.app.ui.theme.LocalDalveterVisualGrammar

/** Actual presentation component only. No repositories or real trips; local
 * toggle callback. Keeps old legacy photo/motif while excluding new Swiss band. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi",fontScale=1f,application=Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SwissPlannerSummaryPhotoFallbackComponentUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private var toggles=0
    private val canonical=AppearanceSettings(basePalette=AppearanceBasePalette.SWISS,density=AppearanceDensity.COMFORTABLE)
    private val permissions=arrayOf(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION,
        Manifest.permission.INTERNET,Manifest.permission.POST_NOTIFICATIONS)
    private val button=SemanticsMatcher.expectValue(SemanticsProperties.Role,Role.Button)

    @Test fun darkPreservesSummaryWithoutSwissPhoto() = verify("dark",canonical,true,DalveterVisualGrammar.SWISS,false)
    @Test fun customPreservesSummaryWithoutSwissPhoto() = verify("custom",canonical.copy(accentHex="#1565C0",navigationAccentHex="#147D64"),false,DalveterVisualGrammar.SWISS,false)
    @Test fun compactPreservesSummaryWithoutSwissPhoto() = verify("compact",canonical.copy(density=AppearanceDensity.COMPACT),false,DalveterVisualGrammar.SWISS,false)
    @Test fun legacyRetainsOriginalPhotoAndMotifWithoutSwissPhoto() = verify("legacy",
        AppearanceSettings(basePalette=AppearanceBasePalette.TAIGA_V2,glassMode=AppearanceGlassMode.CLEAR,
            glassIntensity=100,motion=AppearanceMotion.OFF),true,DalveterVisualGrammar.LEGACY,true)

    private fun verify(slug:String,settings:AppearanceSettings,dark:Boolean,grammar:DalveterVisualGrammar,legacyPhoto:Boolean) {
        shadowOf(RuntimeEnvironment.getApplication()).denyPermissions(*permissions)
        compose.setContent {
            DikoraAppearanceTheme(darkTheme=dark,appearance=settings) {
                CompositionLocalProvider(LocalDalveterVisualGrammar provides grammar) {
                    var expanded by remember { mutableStateOf(false) }
                    Box(Modifier.size(390.dp,844.dp)) {
                        PlannerWorkspaceSummaryFrame(expanded=expanded,onToggle={toggles++;expanded=!expanded}) {
                            Text(if(expanded)"Synthetic expanded" else "Synthetic collapsed")
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
        fun absent() {
            compose.onAllNodesWithTag("planner-swiss-summary-photo",useUnmergedTree=true).assertCountEquals(0)
            compose.onAllNodesWithTag("planner-swiss-summary-photo-caption",useUnmergedTree=true).assertCountEquals(0)
            compose.onAllNodesWithTag("planner-v2-photo",useUnmergedTree=true).assertCountEquals(if(legacyPhoto)1 else 0)
            compose.onAllNodesWithTag("planner-v2-motif",useUnmergedTree=true).assertCountEquals(if(legacyPhoto)1 else 0)
        }
        fun toggle(text:String)=compose.onNode(hasTestTag("planner-summary-toggle") and hasText(text) and hasClickAction() and button)
            .assertIsDisplayed().assertIsEnabled().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
        compose.onNodeWithTag("planner-summary").assertIsDisplayed()
        compose.onNodeWithText("Мои путешествия").assertIsDisplayed()
        absent()
        compose.onNodeWithText("Synthetic collapsed").assertIsDisplayed()
        toggle("Подробнее").performTouchInput{click(center)}
        compose.waitForIdle();absent()
        compose.onNodeWithText("Synthetic expanded").assertIsDisplayed()
        toggle("Свернуть").performTouchInput{click(center)}
        compose.waitForIdle();absent()
        compose.onNodeWithText("Synthetic collapsed").assertIsDisplayed()
        toggle("Подробнее")
        assertEquals(2,toggles)
        val context=compose.activity.applicationContext
        permissions.forEach{assertEquals(PackageManager.PERMISSION_DENIED,context.checkSelfPermission(it))}
        println("PLANNER_SUMMARY_PHOTO_COMPONENT_FALLBACK case=$slug swissPhoto=0 swissCaption=0 legacyPhoto=${if(legacyPhoto)1 else 0} legacyMotif=${if(legacyPhoto)1 else 0} toggles=2 actualComponent=1 root=0")
    }
}
