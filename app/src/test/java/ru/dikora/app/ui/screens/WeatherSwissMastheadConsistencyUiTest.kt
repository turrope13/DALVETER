package ru.dikora.app.ui.screens

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.roundToInt
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.appearance.*
import ru.dikora.app.data.weather.*
import ru.dikora.app.ui.theme.DalveterVisualGrammar
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import ru.dikora.app.ui.theme.LocalDalveterVisualGrammar

/** Native 390-point Home masthead parity from accepted reference, not a new navigation route.
 * Actual Weather root and passive guest storage. No home region, coordinates, provider requests or writes. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class, qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale=1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WeatherSwissMastheadConsistencyUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val writes=AtomicInteger()
    private val maps=AtomicInteger()
    private val backs=AtomicInteger()

    @Test fun currentCanonicalMastheadMatchesHomeBrandInkAndFilledSymbol() {
        render()
        verifyOriginalGuestAndBack()
        println("WEATHER_MASTHEAD_ORIGINAL_OK guest=true back=true controls=true writes=0 provider=NotConfigured maps=0")
        val brand=compose.onNodeWithText("DALVETER",useUnmergedTree=true).assertIsDisplayed().assertHasNoClickAction()
        val layouts=mutableListOf<TextLayoutResult>()
        brand.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(layouts))}
        val l=layouts.single()
        val typographic=l.layoutInput.style.fontSize.value in 32f..37f &&
            l.layoutInput.style.fontWeight==FontWeight.Black &&
            l.lineCount==1 && !l.didOverflowHeight && l.getLineEnd(0,visibleEnd=true)==8
        val b=brand.fetchSemanticsNode().boundsInWindow
        val ink=compose.runOnIdle {
            val view=compose.activity.window.decorView
            assertEquals(390,view.width);assertEquals(844,view.height)
            val origin=IntArray(2);view.getLocationInWindow(origin)
            val x=(b.left-origin[0]).roundToInt();val y=(b.top-origin[1]).roundToInt()
            val w=b.width.roundToInt();val h=b.height.roundToInt()
            assertTrue(x>=0&&y>=0&&w>=80&&h>=20&&x+w+58<=390&&y+h+8<=844)
            val frame=Bitmap.createBitmap(390,844,Bitmap.Config.ARGB_8888)
            try{
                view.draw(Canvas(frame))
                fun measure(left:Int,top:Int,right:Int,bottom:Int,hit:(Int)->Boolean):List<Int>{
                    var n=0;var minX=right;var minY=bottom;var maxX=left-1;var maxY=top-1
                    for(yy in top until bottom)for(xx in left until right)
                        if(hit(frame.getPixel(xx,yy))){
                            n++;minX=minOf(minX,xx);minY=minOf(minY,yy);maxX=maxOf(maxX,xx);maxY=maxOf(maxY,yy)
                        }
                    return listOf(n,if(n>0)maxX-minX+1 else 0,if(n>0)maxY-minY+1 else 0)
                }
                val black=measure(x,y,x+w,y+h){
                    android.graphics.Color.alpha(it)==255&&maxOf(android.graphics.Color.red(it),
                        android.graphics.Color.green(it),android.graphics.Color.blue(it))<65
                }
                val mark=measure(x+w,maxOf(0,y-8),x+w+58,y+h+8){
                    android.graphics.Color.alpha(it)==255&&android.graphics.Color.red(it)>175&&
                        android.graphics.Color.green(it)<75&&android.graphics.Color.blue(it)<80
                }
                black+mark
            }finally{frame.recycle()}
        }
        // Accepted Home capture measured 1694 dark /164x22 and 408 red /41x31.
        // Tolerances reject the former narrow, light masthead and outline icon.
        val wordInk=ink[0]>=1450 && ink[1]>=150 && ink[2]>=21
        val filledMark=ink[3]>=350 && ink[4]>=37 && ink[5]>=27
        println("WEATHER_MASTHEAD_MEASURE font100=${(l.layoutInput.style.fontSize.value*100).roundToInt()} weight=${l.layoutInput.style.fontWeight?.weight ?: -1} black=${ink[0]} blackW=${ink[1]} blackH=${ink[2]} red=${ink[3]} redW=${ink[4]} redH=${ink[5]}")
        assertEffects(0)
        assertTrue("WEATHER_MASTHEAD_HOME_BRAND_REQUIRED type=$typographic word=$wordInk symbol=$filledMark",typographic&&wordInk&&filledMark)
    }

    @Test fun canonicalBackActionAndTruthfulGuestControlsRemainReal() {
        render()
        val back=verifyOriginalGuestAndBack()
        back.performClick()
        compose.waitForIdle()
        assertEffects(1)
        println("WEATHER_MASTHEAD_BACK_CONTROL_OK guest=true backCalls=1 writes=0 provider=NotConfigured maps=0")
    }

    private fun verifyOriginalGuestAndBack():SemanticsNodeInteraction {
        val back=compose.onNodeWithContentDescription("Назад").assertIsDisplayed().assertIsEnabled().assertHasClickAction()
        val node=back.fetchSemanticsNode();val min=with(node.layoutInfo.density){48.dp.toPx()}
        assertTrue(node.touchBoundsInRoot.width>=min&&node.touchBoundsInRoot.height>=min)
        compose.onNodeWithText("Погода",useUnmergedTree=true).assertIsDisplayed()
        compose.onNodeWithTag("dv_weather_now").assertIsSelected()
        await(hasText("Выбрать место")).performScrollTo().assertIsDisplayed().assertHasClickAction()
        if(metCityPilotEnabled())await(hasText("Выбери регион в настройках.")).performScrollTo().assertIsDisplayed()
        else await(hasText(WeatherDataStatus.NOT_CONFIGURED.label)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(WeatherDataStatus.CURRENT.label).assertDoesNotExist()
        compose.onNodeWithText("Получить прогноз").assertDoesNotExist()
        compose.onNodeWithText("4 °C").assertDoesNotExist()
        assertEffects(0)
        return back.assertIsDisplayed()
    }

    private fun render(){
        val context=ApplicationProvider.getApplicationContext<Context>()
        val storage=object:WeatherStorage{
            override fun load()=WeatherLoadResult.Success(emptyList(),emptyList(),emptyList())
            override fun update(transform:(WeatherSnapshot)->WeatherSnapshot):WeatherWriteResult{
                writes.incrementAndGet();error("Fixture must never write")
            }
        }
        val repository=WeatherRepository(storage,WeatherPhotoStore(context),NotConfiguredWeatherProvider()){1_700_000_000_000L}
        compose.setContent {
            DikoraAppearanceTheme(darkTheme=false,appearance=AppearanceSettings(basePalette=AppearanceBasePalette.SWISS,
                glassMode=AppearanceGlassMode.OFF,glassIntensity=0,motion=AppearanceMotion.OFF)){
                CompositionLocalProvider(LocalDalveterVisualGrammar provides DalveterVisualGrammar.SWISS){
                    WeatherScreen(repository,emptyList(),null,emptyList(),emptyList(),
                        onOpenMapPlace={maps.incrementAndGet();error("No map action")},onBack={backs.incrementAndGet()})
                }
            }
        }
    }
    private fun assertEffects(expectedBacks:Int){
        val context=ApplicationProvider.getApplicationContext<Context>()
        assertTrue(context.javaClass==Application::class.java&&context===RuntimeEnvironment.getApplication())
        val local=context.getSharedPreferences("dikora_local",Context.MODE_PRIVATE)
        val ordinary=context.getSharedPreferences(SharedPreferencesWeatherStorage.PREFERENCES_NAME,Context.MODE_PRIVATE)
        val pilot=context.getSharedPreferences("dalveter_met_city_pilot",Context.MODE_PRIVATE)
        assertFalse(local.contains("home_region_id_v1"));assertNull(LocalStore(context).homeRegionId)
        assertFalse(ordinary.contains("weather_v1"));assertFalse(pilot.contains("weather_v1"))
        assertEquals(0,writes.get());assertEquals(0,maps.get());assertEquals(expectedBacks,backs.get())
    }
    private fun await(matcher:SemanticsMatcher):SemanticsNodeInteraction {
        compose.waitUntil(20_000){compose.onAllNodes(matcher).fetchSemanticsNodes().size==1}
        return compose.onNode(matcher)
    }
}
