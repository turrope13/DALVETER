package ru.dikora.app.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.*
import ru.dikora.app.ui.screens.ProfileScreen
import ru.dikora.app.ui.theme.*
import kotlin.math.abs
import kotlin.math.roundToInt

/** Actual guest ProfileScreen; default empty region slot; all routes are local
 * counters, never a repository/account, phone, location or external action. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=Application::class,qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi",fontScale=1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SwissProfileActualUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val rows=listOf("account","appearance","data-access","control","offline","backup","licenses")
    private val routes=listOf("account","appearance","control","offline","backup")
    private val opened=mutableListOf<String>()
    private var panel=0
    private var neutralAccount=0
    private var accent=0

    @Test fun swissCanonicalLightUsesReferenceFlatProfile()=verify("light",AppearanceBasePalette.SWISS,false,true)
    @Test fun swissCanonicalDarkRetainsReferenceLayout()=verify("dark",AppearanceBasePalette.SWISS,true,true)
    @Test fun swissV2RetainsSelectedPaletteWithReferenceLayout()=verify("v2-stone",AppearanceBasePalette.STONE_V2,true,true)
    @Test @Config(qualifiers="ru-rRU-sw320dp-w320dp-h760dp-mdpi",fontScale=2f)
    fun enlargedSwissKeepsAllOriginalControls()=verify("large",AppearanceBasePalette.SWISS,false,false,320,2f)
    @Test fun explicitLegacyKeepsAllOriginalControls()=verify("legacy",AppearanceBasePalette.PEARL,false,false,grammar=DalveterVisualGrammar.LEGACY)

    private fun verify(scope:String,palette:AppearanceBasePalette,darkInitially:Boolean,positive:Boolean,
        width:Int=390,font:Float=1f,grammar:DalveterVisualGrammar=DalveterVisualGrammar.SWISS) {
        val settings=AppearanceSettings(basePalette=palette,glassMode=if(palette==AppearanceBasePalette.SWISS) AppearanceGlassMode.OFF
            else AppearanceGlassMode.FROST,glassIntensity=65,cardShape=AppearanceCardShape.ROUNDED,
            density=AppearanceDensity.COMPACT,motion=AppearanceMotion.OFF)
        var actualWidth=0;var actualFont=0f
        compose.setContent {
            var dark by remember { mutableStateOf(darkInitially) }
            val config=LocalConfiguration.current;val density=LocalDensity.current
            DikoraAppearanceTheme(dark,settings) {
                CompositionLocalProvider(LocalDalveterVisualGrammar provides grammar) {
                    val colors=MaterialTheme.colorScheme;val swiss=resolveDalveterSwissPresentation(colors,settings)
                    SideEffect {actualWidth=config.screenWidthDp;actualFont=density.fontScale
                        panel=swiss.panel.toArgb();neutralAccount=colors.surfaceContainerHigh.toArgb();accent=swiss.accentText.toArgb()}
                    Box(Modifier.fillMaxSize().background(colors.background)) {
                        ProfileScreen(darkTheme=dark,onDarkThemeChange={dark=it;opened+="theme"},
                            onOpenCommunity={opened+="account"},onOpenControlCenter={opened+="control"},
                            onOpenOfflineCenter={opened+="offline"},onOpenBackupCenter={opened+="backup"},
                            onOpenAppearance={opened+="appearance"})
                    }
                }
            }
        }
        compose.runOnIdle { assertEquals(width,actualWidth);assertEquals(font,actualFont,0f) }
        val hero=compose.onNodeWithTag("profile-hero").performScrollTo().assertIsDisplayed()
        val account=row("account").performScrollTo().assertIsDisplayed().assertHasClickAction()
        assertTrue(hero.getUnclippedBoundsInRoot().left==account.getUnclippedBoundsInRoot().left)
        val headingProof=complete("Профиль",font)
        complete("Личные данные, настройки и резервные копии",font)
        complete("Мой профиль",font)
        complete("Имя, фото, интересы и видимость",font)
        for(key in rows) row(key).performScrollTo().assertIsDisplayed().assertIsEnabled().assertHasClickAction()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        complete("Цвета, стекло, формы, значки, плотность и анимации",font)
        val toggle=compose.onNodeWithTag("profile-theme-toggle").performScrollTo().assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        if(darkInitially)toggle.assertIsOn() else toggle.assertIsOff()
        toggle.performTouchInput{click(center)}
        if(darkInitially)toggle.assertIsOff() else toggle.assertIsOn()
        toggle.performTouchInput{click(center)}
        if(darkInitially)toggle.assertIsOn() else toggle.assertIsOff()
        for(key in routes)row(key).performScrollTo().performTouchInput{click(center)}
        compose.runOnIdle {assertEquals(listOf("theme","theme")+routes,opened)}
        row("data-access").performScrollTo().performTouchInput{click(center)}
        compose.onNodeWithText("На устройстве").assertExists()
        compose.onNode(hasText("Закрыть") and hasAnyAncestor(isDialog())).assertIsDisplayed().performTouchInput{click(center)}
        compose.onNode(isDialog()).assertDoesNotExist()
        row("licenses").performScrollTo().performTouchInput{click(center)}
        compose.onNode(hasText("Лицензии и авторство") and hasAnyAncestor(isDialog())).assertIsDisplayed()
        compose.onNode(hasText("Закрыть") and hasAnyAncestor(isDialog())).assertIsDisplayed().performTouchInput{click(center)}
        compose.onNode(isDialog()).assertDoesNotExist()
        compose.runOnIdle {assertEquals(listOf("theme","theme")+routes,opened)}
        println("SWISS_PROFILE_ACTUAL_CONTROLS_OK scope=$scope")
        if(!positive) {
            if(grammar==DalveterVisualGrammar.LEGACY)compose.onNodeWithTag("profile-swiss",useUnmergedTree=true).assertDoesNotExist()
            if(font>1f)compose.onNodeWithTag("profile-swiss-account-avatar",useUnmergedTree=true).assertDoesNotExist()
            println("SWISS_PROFILE_ACTUAL_FALLBACK_OK scope=$scope")
            return
        }
        hero.performScrollTo()
        val count=compose.onAllNodesWithTag("profile-swiss",useUnmergedTree=true).fetchSemanticsNodes().size
        assertTrue("SWISS_PROFILE_PRESENTATION_REQUIRED scope=$scope actual=$count",count==1)
        assertEquals(31.sp,headingProof.layoutInput.style.fontSize)
        assertEquals(FontWeight.Black,headingProof.layoutInput.style.fontWeight)
        compose.onNodeWithTag("profile-v2-art",useUnmergedTree=true).assertDoesNotExist()
        account.performScrollTo().assertWidthIsEqualTo(354.dp).assertHeightIsAtLeast(120.dp)
        val avatar=compose.onNodeWithTag("profile-swiss-account-avatar",useUnmergedTree=true).assertIsDisplayed()
            .assertHasNoClickAction().assertWidthIsEqualTo(68.dp).assertHeightIsEqualTo(68.dp)
        val ab=avatar.getUnclippedBoundsInRoot()
        val tb=compose.onNodeWithText("Мой профиль",useUnmergedTree=true).assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue(ab.right<=tb.left)
        val card=pixels(account)
        try {
            assertTrue("Actual opaque neutral account card",distance(card.getPixel(3,card.height/2),neutralAccount)<=12)
        } finally {card.recycle()}
        for(key in rows.filter{it!="account"}) {
            val item=row(key).performScrollTo().assertWidthIsEqualTo(354.dp).assertHeightIsAtLeast(48.dp)
            val arrow=compose.onNodeWithTag("profile-row-chevron-$key",useUnmergedTree=true)
                .assertIsDisplayed().assertHasNoClickAction().assertWidthIsEqualTo(24.dp).assertHeightIsEqualTo(24.dp)
            val rendered=pixels(item)
            val icon=pixels(arrow)
            try {
                assertTrue("Actual opaque flat row",distance(rendered.getPixel(3,rendered.height/2),panel)<=12)
                var accentPixels=0
                for(y in 0 until icon.height)for(x in 0 until icon.width)
                    if(distance(icon.getPixel(x,y),accent)<=18)accentPixels++
                assertTrue("Native accent arrow stroke",accentPixels>=6)
                assertTrue("No decorative arrow pill",distance(icon.getPixel(0,0),panel)<=12)
            } finally {rendered.recycle();icon.recycle()}
        }
        println("SWISS_PROFILE_ACTUAL_NATIVE_OK scope=$scope avatar=68 rows=7 actualRoutes=5 writes=0")
    }

    private fun row(key:String)=compose.onNodeWithTag("profile-row-$key")
    private fun complete(label:String,font:Float):TextLayoutResult {
        val n=compose.onNode(hasText(label) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),useUnmergedTree=true)
            .performScrollTo().assertIsDisplayed()
        val rs=mutableListOf<TextLayoutResult>();n.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(rs))}
        val l=rs.single();assertEquals(label,l.layoutInput.text.text);assertEquals(font,l.layoutInput.density.fontScale,0f)
        assertEquals(label.length,l.getLineEnd(l.lineCount-1,visibleEnd=true))
        assertFalse(l.didOverflowHeight || l.multiParagraph.didExceedMaxLines || (0 until l.lineCount).any(l::isLineEllipsized))
        for(i in 0 until l.lineCount) assertTrue(l.getLineLeft(i)>=-1f && l.getLineRight(i)<=l.size.width+1f &&
            l.getLineTop(i)>=-1f && l.getLineBottom(i)<=l.size.height+1f)
        return l
    }
    private fun distance(a:Int,b:Int)=listOf(16,8,0).sumOf{shift->abs(((a shr shift) and 255)-((b shr shift) and 255))}
    private fun pixels(n:SemanticsNodeInteraction):Bitmap {
        n.assertIsDisplayed()
        val b=n.fetchSemanticsNode().boundsInWindow
        val visible=n.getBoundsInRoot();val full=n.getUnclippedBoundsInRoot()
        assertEquals((full.right-full.left).value,(visible.right-visible.left).value,1f)
        assertEquals((full.bottom-full.top).value,(visible.bottom-visible.top).value,1f)
        return compose.runOnIdle {
            val view=compose.activity.window.decorView
            val orig=IntArray(2);view.getLocationInWindow(orig)
            val x=(b.left-orig[0]).roundToInt();val y=(b.top-orig[1]).roundToInt()
            val w=b.width.roundToInt();val h=b.height.roundToInt()
            assertTrue(x>=0 && y>=0 && w>0 && h>0 && x+w<=view.width && y+h<=view.height)
            val frame=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try {
                view.draw(Canvas(frame));Bitmap.createBitmap(frame,x,y,w,h)
            } finally { frame.recycle() }
        }
    }
}
