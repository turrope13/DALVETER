package ru.dikora.app.ui.screens

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import ru.dikora.app.ui.theme.DalveterVisualGrammar
import ru.dikora.app.ui.theme.LocalDalveterVisualGrammar
import ru.dikora.app.ui.theme.LocalDalveterAppearanceSettings
import ru.dikora.app.ui.theme.resolveDalveterSwissPresentation
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import ru.dikora.app.data.LocalStore
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.appearance.*
import ru.dikora.app.data.weather.*
import ru.dikora.app.ui.theme.DikoraAppearanceTheme
import ru.dikora.app.ui.theme.DikoraAssetBitmapCache

/** Synthetic, read-only empty Weather fixture. Never opens GPS/place/provider controls. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class, qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale=1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WeatherSwissEditorialUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()

    @Test fun canonicalSwissUsesExactBundledEditorialPhoto() =
        verify(AppearanceBasePalette.SWISS,false,AppearanceGlassMode.FROST,65,390,844,1f,true)
    @Test fun canonicalSwissOffStillKeepsCorePhoto() =
        verify(AppearanceBasePalette.SWISS,false,AppearanceGlassMode.OFF,0,390,844,1f,true)
    @Test fun canonicalSwissZeroIntensityStillKeepsCorePhoto() =
        verify(AppearanceBasePalette.SWISS,false,AppearanceGlassMode.FROST,0,390,844,1f,true)
    @Test @Config(qualifiers="ru-rRU-sw320dp-w320dp-h760dp-mdpi",fontScale=2f)
    fun canonicalSwissEnlargedKeepsSafetyControlsWithoutArt() =
        verify(AppearanceBasePalette.SWISS,false,AppearanceGlassMode.OFF,0,320,760,2f,false)
    @Test fun v2TaigaDarkAddsLabeledRealPhotoToEmptyForecastAndHourly() =
        verify(AppearanceBasePalette.TAIGA_V2, true, AppearanceGlassMode.FROST, 65, 390,844,1f,true)
    @Test fun v2MarbleLightAddsLabeledRealPhotoToEmptyForecastAndHourly() =
        verify(AppearanceBasePalette.MARBLE_V2, false, AppearanceGlassMode.FROST, 65,390,844,1f,true)
    @Test fun swissAuroraEditorialPhoto() =
        verify(AppearanceBasePalette.AURORA_V2,true,AppearanceGlassMode.FROST,65,390,844,1f,true)
    private var graphiteDiagnostic = false
    private var graphiteOrdinal = 0
    private var graphiteStage = "before_draws"

    @Test fun swissGraphiteEditorialPhoto() {
        graphiteDiagnostic = true
        try {
            verify(AppearanceBasePalette.GRAPHITE_V2,true,AppearanceGlassMode.FROST,65,390,844,1f,true)
            runCatching { println("GRAPHITE_METHOD_RESULT state=PASS") }
        } catch (original: Throwable) {
            runCatching { graphiteFailure(original) }
            throw original
        } finally {
            graphiteDiagnostic = false
        }
    }

    private fun graphiteDrawMarker(kind: String, phase: String) {
        if (!graphiteDiagnostic) return
        if (phase == "begin") {
            graphiteOrdinal++
            graphiteStage = kind + "_draw"
        } else {
            graphiteStage = "between_draws"
        }
        runCatching {
            val main = android.os.Looper.getMainLooper()
            val tid = Thread.currentThread().id
            val mainTid = main.thread.id
            val sameLooper = if (android.os.Looper.myLooper() === main) 1 else 0
            println("GRAPHITE_DRAW phase=$phase kind=$kind ordinal=$graphiteOrdinal tid=$tid mainTid=$mainTid sameLooper=$sameLooper")
        }
    }

    private fun graphiteFailure(original: Throwable) {
        val known = Regex("""Detected multithreaded access to SnapshotStateObserver: previousThreadId=([0-9]{1,19})\), currentThread=\{id=([0-9]{1,19}), name=[^\r\n]*\}\. Note that observation on multiple threads in layout/draw is not supported\. Make sure your measure/layout/draw for each Owner \(AndroidComposeView\) is executed on the same thread\.""")
        var cursor: Throwable? = original
        repeat(8) {
            val cause = cursor ?: return@repeat
            val match = if (cause is IllegalArgumentException) known.matchEntire(cause.message.orEmpty()) else null
            val previous = match?.groupValues?.get(1)?.toLongOrNull()
            val current = match?.groupValues?.get(2)?.toLongOrNull()
            if (previous != null && current != null && previous != current) {
                println("GRAPHITE_METHOD_RESULT state=FAIL kind=snapshot_multi_thread stage=$graphiteStage previousTid=$previous currentTid=$current")
                return
            }
            cursor = cause.cause
        }
        println("GRAPHITE_METHOD_RESULT state=FAIL kind=other stage=$graphiteStage previousTid=na currentTid=na")
    }
    @Test fun swissWoodEditorialPhoto() =
        verify(AppearanceBasePalette.WOOD_V2,true,AppearanceGlassMode.FROST,65,390,844,1f,true)
    @Test fun swissLakeEditorialPhoto() =
        verify(AppearanceBasePalette.LAKE_V2,true,AppearanceGlassMode.FROST,65,390,844,1f,true)
    @Test fun swissStoneEditorialPhoto() =
        verify(AppearanceBasePalette.STONE_V2,true,AppearanceGlassMode.FROST,65,390,844,1f,true)
    @Test fun legacyPaletteDoesNotGainPhoto() =
        verify(AppearanceBasePalette.PEARL,false,AppearanceGlassMode.FROST,65,390,844,1f,false)
    @Test fun glassOffDoesNotGainPhoto() =
        verify(AppearanceBasePalette.TAIGA_V2,true,AppearanceGlassMode.OFF,65,390,844,1f,false)
    @Test fun zeroIntensityDoesNotGainPhoto() =
        verify(AppearanceBasePalette.TAIGA_V2,true,AppearanceGlassMode.FROST,0,390,844,1f,false)
    @Test @Config(qualifiers="ru-rRU-sw320dp-w320dp-h760dp-mdpi",fontScale=2f)
    fun enlargedTextKeepsControlsWithoutDecor() =
        verify(AppearanceBasePalette.TAIGA_V2,true,AppearanceGlassMode.FROST,65,320,760,2f,false)
    @Test @Config(qualifiers="ru-rRU-sw390dp-w844dp-h390dp-land-mdpi",fontScale=1f)
    fun shortLandscapeKeepsControlsWithoutDecor() =
        verify(AppearanceBasePalette.TAIGA_V2,true,AppearanceGlassMode.FROST,65,844,390,1f,false)
    @Test fun configuredProviderDoesNotGainDecorOrReceiveRequestWithoutPlace() =
        verify(AppearanceBasePalette.TAIGA_V2,true,AppearanceGlassMode.FROST,65,390,844,1f,false,configured=true)

    @Test fun swissRealPointUsesOnlyActualFieldsAndLargeTemperature() {
        compose.setContent {
            DikoraAppearanceTheme(darkTheme=false,appearance=AppearanceSettings(basePalette=AppearanceBasePalette.MARBLE_V2,
                glassMode=AppearanceGlassMode.FROST,glassIntensity=65,motion=AppearanceMotion.OFF)) {
                CompositionLocalProvider(LocalDalveterVisualGrammar provides DalveterVisualGrammar.SWISS) {
                    WeatherForecastPointCard(WeatherForecastPoint(time=1735689600000L,temperatureC=-7.5,
                        windSpeedMps=3.2,windDirectionDegrees=225,humidityPercent=61,pressureHpa=1007.0),fullWidthTemperature=true)
                }
            }
        }
        val temperature=compose.onNodeWithText("-7.5 °C",useUnmergedTree=true).assertIsDisplayed()
        val layouts=mutableListOf<TextLayoutResult>()
        temperature.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(layouts))}
        val l=layouts.single()
        assertTrue(!l.didOverflowHeight && (0 until l.lineCount).none(l::isLineEllipsized))
        assertEquals("-7.5 °C".length,l.getLineEnd(l.lineCount-1,visibleEnd=true))
        for(text in listOf("Ветер: 3.2 м/с · 225°","Влажность: 61%","Давление: 1007 гПа")) {
            compose.onNodeWithText(text,useUnmergedTree=true).assertIsDisplayed()
        }
        compose.onNodeWithText("Облачно").assertDoesNotExist()
        compose.onNodeWithText("Ощущается как:",substring=true).assertDoesNotExist()
        println("WEATHER_SWISS_POINT_ORIGINAL_CONTROLS_OK case=actual synthetic=true")
        assertEquals("WEATHER_SWISS_POINT_REQUIRED case=actual",1,
            compose.onAllNodesWithTag("weather-swiss-real-point",useUnmergedTree=true).fetchSemanticsNodes().size)
        compose.onNodeWithTag("weather-swiss-real-point",useUnmergedTree=true).assertIsDisplayed()
        assertEquals(54.sp,l.layoutInput.style.fontSize);assertEquals(FontWeight.Black,l.layoutInput.style.fontWeight)
        println("WEATHER_SWISS_REAL_POINT_OK")
    }

    @Test fun swissMissingPointNeverInventsMetrics() {
        compose.setContent {
            DikoraAppearanceTheme(darkTheme=true,appearance=AppearanceSettings(basePalette=AppearanceBasePalette.TAIGA_V2,
                glassMode=AppearanceGlassMode.FROST,glassIntensity=65,motion=AppearanceMotion.OFF)) {
                CompositionLocalProvider(LocalDalveterVisualGrammar provides DalveterVisualGrammar.SWISS) {
                    WeatherForecastPointCard(WeatherForecastPoint(time=1735689600000L),fullWidthTemperature=true)
                }
            }
        }
        compose.onNodeWithText("Источник не предоставил значений для этой точки времени.").assertIsDisplayed()
        for(text in listOf("°C","Ветер:","Влажность:","Давление:","Облачно")) {
            compose.onNodeWithText(text,substring=true).assertDoesNotExist()
        }
        println("WEATHER_SWISS_POINT_ORIGINAL_CONTROLS_OK case=missing synthetic=true")
        assertEquals("WEATHER_SWISS_POINT_REQUIRED case=missing",1,
            compose.onAllNodesWithTag("weather-swiss-real-point",useUnmergedTree=true).fetchSemanticsNodes().size)
        compose.onNodeWithTag("weather-swiss-real-point",useUnmergedTree=true).assertIsDisplayed()
        println("WEATHER_SWISS_MISSING_POINT_OK")
    }

    private fun verify(palette: AppearanceBasePalette, dark: Boolean, glass: AppearanceGlassMode, intensity: Int,
        width: Int, height: Int, font: Float, decor: Boolean, configured: Boolean=false) {
        val context=ApplicationProvider.getApplicationContext<Context>()
        val local=context.getSharedPreferences("dikora_local",Context.MODE_PRIVATE)
        val ordinary=context.getSharedPreferences(SharedPreferencesWeatherStorage.PREFERENCES_NAME,Context.MODE_PRIVATE)
        val pilot=context.getSharedPreferences("dalveter_met_city_pilot",Context.MODE_PRIVATE)
        fun assertSyntheticGuest() {
            assertTrue("Synthetic generic Application required",
                context.javaClass==Application::class.java && context===RuntimeEnvironment.getApplication())
            assertFalse("No home region record may exist",local.contains("home_region_id_v1"))
            assertNull("No home region may be resolved",LocalStore(context).homeRegionId)
            assertFalse("Ordinary weather document must be absent",ordinary.contains("weather_v1"))
            assertFalse("Pilot weather document must be absent",pilot.contains("weather_v1"))
        }
        assertSyntheticGuest()
        val writes=AtomicInteger();val requests=AtomicInteger();val mapActions=AtomicInteger()
        val storage=object : WeatherStorage {
            override fun load()=WeatherLoadResult.Success(emptyList(),emptyList())
            override fun update(transform: (WeatherSnapshot)->WeatherSnapshot): WeatherWriteResult {
                writes.incrementAndGet();error("Decor must not write Weather storage")
            }
        }
        val provider = if (configured) object : WeatherForecastProvider {
            override suspend fun fetch(location: WeatherLocation): WeatherForecastResult {
                requests.incrementAndGet();error("No selected synthetic place; no provider request permitted")
            }
        } else NotConfiguredWeatherProvider()
        val repository=WeatherRepository(storage,WeatherPhotoStore(context),provider)
        var actualWidth=0; var actualHeight=0; var actualFont=0f; var ruleColor=0
        val cacheKey=DikoraAssetBitmapCache.key("images/weather_hero.jpg",640)
        DikoraAssetBitmapCache.drop(cacheKey)
        compose.setContent {
            val config=LocalConfiguration.current
            val density=LocalDensity.current
            SideEffect { actualWidth=config.screenWidthDp; actualHeight=config.screenHeightDp; actualFont=density.fontScale }
            DikoraAppearanceTheme(darkTheme=dark, appearance=AppearanceSettings(basePalette=palette,
                glassMode=glass,glassIntensity=intensity,motion=AppearanceMotion.OFF)) {
                CompositionLocalProvider(LocalDalveterVisualGrammar provides DalveterVisualGrammar.SWISS) {
                    val tokens=resolveDalveterSwissPresentation(MaterialTheme.colorScheme,LocalDalveterAppearanceSettings.current)
                    SideEffect { ruleColor=tokens.divider.toArgb() }
                    WeatherScreen(repository,emptyList(),null,emptyList(),emptyList(),onOpenMapPlace={mapActions.incrementAndGet();error("No map action")},onBack={})
                }
            }
        }
        compose.runOnIdle { assertEquals(width,actualWidth); assertEquals(height,actualHeight); assertEquals(font,actualFont,0f) }
        select("now")
        assertDecorAbsent()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Выбрать место").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Выбрать место").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Получить прогноз").assertDoesNotExist()
        assertSyntheticGuest()
        for (section in listOf("forecast","hourly")) {
            select(section)
            val heading=if(section=="forecast") "Прогноз" else "Почасовая погода"
            // Heading is not the selected rail button; use exact heading semantics.
            compose.onNode(hasText(heading) and SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.Heading))
                .performScrollTo().assertIsDisplayed()
            val truth=compose.onNodeWithText("Сохранённые наблюдения пользователя не являются прогнозом.")
                .performScrollTo().assertIsDisplayed()
            val safety=compose.onNodeWithText("Погодные данные не предназначены для решений, связанных с безопасностью. Сверяйся с официальными службами.")
                .performScrollTo().assertIsDisplayed()
            if (!configured) {
                compose.onNodeWithText(WeatherDataStatus.NOT_CONFIGURED.label).performScrollTo().assertIsDisplayed()
            } else {
                compose.onNodeWithText("Выбери место, чтобы проверить доступность источника.").performScrollTo().assertIsDisplayed()
            }
            compose.onNodeWithText("Проверить обновление прогноза").assertDoesNotExist()
            compose.onNodeWithText("Получить прогноз").assertDoesNotExist()
            compose.onNodeWithText(WeatherDataStatus.CURRENT.label).assertDoesNotExist()
            // Original controls and warnings must work before the expected RED assertion.
            assertReadable(truth)
            assertReadable(safety)
            assertSyntheticGuest()
            assertEquals(0,writes.get());assertEquals(0,requests.get());assertEquals(0,mapActions.get())
            val swissExpected=(decor || configured) &&
                (palette==AppearanceBasePalette.SWISS || (glass!=AppearanceGlassMode.OFF && intensity>0)) &&
                width>=360 && height>=640 && font<=1.15f
            // Where no artwork is allowed, prove that original safety control
            // before the new heading assertion (including configured source).
            if (!decor) {
                assertDecorAbsent()
                assertNull("Suppressed photo must not decode",DikoraAssetBitmapCache.get(cacheKey))
            }
            println("WEATHER_SWISS_ORIGINAL_CONTROLS_OK section=$section palette=${palette.name} glass=${glass.name} intensity=$intensity width=$width height=$height font=$font configured=$configured decor=$decor writes=0 requests=0 mapActions=0")
            if (swissExpected) {
                val styled=compose.onNodeWithTag("weather-swiss-heading",useUnmergedTree=true)
                assertEquals("WEATHER_SWISS_HEADING_REQUIRED section=$section",1,
                    compose.onAllNodesWithTag("weather-swiss-heading",useUnmergedTree=true).fetchSemanticsNodes().size)
                styled.performScrollTo().assertIsDisplayed().assertHasNoClickAction()
                val title=compose.onNode(hasText(heading) and SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.Heading),useUnmergedTree=true)
                    .assertIsDisplayed()
                val layouts=mutableListOf<TextLayoutResult>()
                title.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(layouts))}
                val layout=layouts.single()
                assertEquals(FontWeight.ExtraBold,layout.layoutInput.style.fontWeight)
                assertEquals(14.sp,layout.layoutInput.style.fontSize)
                assertTrue(!layout.didOverflowHeight && (0 until layout.lineCount).none(layout::isLineEllipsized))
                assertEquals(heading.length,layout.getLineEnd(layout.lineCount-1,visibleEnd=true))
                val rule=compose.onNodeWithTag("weather-swiss-heading-rule",useUnmergedTree=true)
                    .assertIsDisplayed().assertHasNoClickAction().assertWidthIsAtLeast(260.dp).assertHeightIsEqualTo(1.dp)
                assertNativeRule(rule,ruleColor)
                println("WEATHER_SWISS_HEADING_NATIVE_OK section=$section")
            } else {
                compose.onNodeWithTag("weather-swiss-heading",useUnmergedTree=true).assertDoesNotExist()
                compose.onNodeWithTag("weather-swiss-heading-rule",useUnmergedTree=true).assertDoesNotExist()
            }
            if (!decor) {
                assertDecorAbsent()
                assertNull("Suppressed photo must not decode",DikoraAssetBitmapCache.get(cacheKey))
                println("WEATHER_V2_DECOR_CONTROL_OK section=$section width=$width height=$height font=$font configured=$configured")
                println("WEATHER_SWISS_NO_ART_CONTROL_OK section=$section palette=${palette.name} glass=${glass.name} intensity=$intensity width=$width height=$height font=$font configured=$configured decor=$decor swissHeading=$swissExpected")
                continue
            }
            println("WEATHER_V2_DECOR_ORIGINAL_CONTROLS_OK section=$section")
            assertEquals("WEATHER_V2_DECOR_REQUIRED section=$section",1,
                compose.onAllNodesWithTag("dv_weather_v2_forecast_decor",useUnmergedTree=true).fetchSemanticsNodes().size)
            compose.onNodeWithTag("weather-swiss-photo-panel",useUnmergedTree=true).assertExists().assertHasNoClickAction()
            compose.waitUntil(20_000) {
                DikoraAssetBitmapCache.get(cacheKey)?.let {
                    !it.isRecycled && it.width==344 && it.height==192
                }==true
            }
            // The baseline shared decoder has no READY witness API; the image
            // slot tag alone proves nothing. Require actual cached bitmap and
            // actual Activity decor pixel match, never a fallback or injected image.
            val art=compose.onNodeWithTag("dv_weather_v2_forecast_photo",useUnmergedTree=true)
                .performScrollTo().assertIsDisplayed().assert(hasClickAction().not())
            val caption=compose.onNodeWithText("Иллюстрация · не прогноз",useUnmergedTree=true)
                .performScrollTo().assertIsDisplayed().assert(hasClickAction().not())
            val motifTag=if(palette==AppearanceBasePalette.SWISS) "weather-swiss-photo-divider" else "dv_weather_v2_forecast_motif"
            val motif=compose.onNodeWithTag(motifTag,useUnmergedTree=true)
                .performScrollTo().assertIsDisplayed().assert(hasClickAction().not())
            if (palette==AppearanceBasePalette.SWISS) {
                compose.onNodeWithTag("dv_weather_v2_forecast_motif",useUnmergedTree=true).assertDoesNotExist()
                motif.assertHeightIsEqualTo(1.dp)
            }
            // The complete card fits inside the normal viewport. At the final single
            // scroll position verify actual photo/caption/motif bounds and no overlaps.
            val a=art.getUnclippedBoundsInRoot(); val c=caption.getUnclippedBoundsInRoot()
            val m=motif.getUnclippedBoundsInRoot(); val warn=safety.getUnclippedBoundsInRoot()
            assertTrue("WEATHER_V2_DECOR_AFTER_WARNING",a.top>=warn.bottom)
            assertTrue("WEATHER_V2_DECOR_SEPARATE_SLOTS",a.bottom<=m.top && m.bottom<=c.top)
            assertTrue((a.right-a.left)>=260.dp && (a.bottom-a.top)>=100.dp)
            for(node in listOf(art,caption,motif)) {
                val full=node.getUnclippedBoundsInRoot(); val visible=node.getBoundsInRoot()
                assertEquals((full.right-full.left).value,(visible.right-visible.left).value,1f)
                assertEquals((full.bottom-full.top).value,(visible.bottom-visible.top).value,1f)
            }
            assertReadable(caption)
            assertNativePhotoPixels(art,cacheKey,section)
            assertSyntheticGuest()
            assertEquals(0,writes.get());assertEquals(0,requests.get());assertEquals(0,mapActions.get())
            println("WEATHER_V2_DECOR_REAL_ART_OK section=$section width=$width height=$height font=$font")
        }
        select("now")
        assertDecorAbsent()
        compose.onNodeWithText("Выбрать место").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Получить прогноз").assertDoesNotExist()
        assertSyntheticGuest()
        assertEquals(0,writes.get());assertEquals(0,requests.get());assertEquals(0,mapActions.get())
    }

    private fun assertNativeRule(node:SemanticsNodeInteraction,expected:Int) {
        compose.waitForIdle()
        val bounds=node.fetchSemanticsNode().boundsInWindow
        compose.runOnIdle {
            val view=compose.activity.window.decorView
            val origin=IntArray(2);view.getLocationInWindow(origin)
            val left=(bounds.left-origin[0]).roundToInt();val top=(bounds.top-origin[1]).roundToInt()
            assertTrue(left>=0 && top>=0 && left+bounds.width.roundToInt()<=view.width && top+1<=view.height)
            val frame=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try {
                graphiteDrawMarker("rule", "begin")
                view.draw(Canvas(frame));var match=0
                graphiteDrawMarker("rule", "end")
                for(x in 2 until bounds.width.roundToInt()-2) {
                    val q=frame.getPixel(left+x,top)
                    if(Color.alpha(q)==255 && maxOf(abs(Color.red(q)-Color.red(expected)),abs(Color.green(q)-Color.green(expected)),abs(Color.blue(q)-Color.blue(expected)))<=2)match++
                }
                assertTrue("WEATHER_SWISS_NATIVE_RULE",match*100>=(bounds.width.roundToInt()-4)*90)
            } finally { frame.recycle() }
        }
    }

    private fun assertReadable(node:SemanticsNodeInteraction) {
        node.performScrollTo().assertIsDisplayed()
        val layouts=mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult){assertTrue(it(layouts))}
        val result=layouts.single()
        assertTrue("WEATHER_V2_WARNING_COMPLETE",result.lineCount>0 && !result.didOverflowHeight &&
            (0 until result.lineCount).none(result::isLineEllipsized))
        assertEquals(result.layoutInput.text.length,result.getLineEnd(result.lineCount-1,visibleEnd=true))
    }

    /** In-memory native crop, matched to actual decoded local photo pixels.
     * ContentScale.Crop centered, one fixed ±1px offset only. The sample
     * includes diverse bright and dark groups; a uniform placeholder cannot pass. */
    private fun assertNativePhotoPixels(node:SemanticsNodeInteraction,cacheKey:String,section:String) {
        node.performScrollTo().assertIsDisplayed()
        compose.waitForIdle()
        val bounds=node.fetchSemanticsNode().boundsInWindow
        val evidence=compose.runOnIdle {
            val view=compose.activity.window.decorView
            val bitmap=requireNotNull(DikoraAssetBitmapCache.get(cacheKey))
            assertTrue(!bitmap.isRecycled && bitmap.width==344 && bitmap.height==192)
            val origin=IntArray(2);view.getLocationInWindow(origin)
            val left=(bounds.left-origin[0]).roundToInt();val top=(bounds.top-origin[1]).roundToInt()
            val w=bounds.width.roundToInt();val h=bounds.height.roundToInt()
            assertTrue(view.isAttachedToWindow && view.isLaidOut && view.width==390 && view.height==844 &&
                w in 260..390 && h==155 && left>=1 && top>=1 && left+w<view.width && top+h<view.height)
            val scale=maxOf(w.toFloat()/bitmap.width,h.toFloat()/bitmap.height)
            fun distance(a:Int,b:Int)=maxOf(abs(Color.red(a)-Color.red(b)),abs(Color.green(a)-Color.green(b)),abs(Color.blue(a)-Color.blue(b)))
            fun bright(p:Int)=minOf(Color.red(p),Color.green(p),Color.blue(p))>175
            fun dark(p:Int)=maxOf(Color.red(p),Color.green(p),Color.blue(p))<95
            val samples=mutableListOf<Triple<Int,Int,Int>>()
            val bins=mutableSetOf<Int>()
            for(y in 15 until h-15 step 6) for(x in 15 until w-15 step 6) {
                val sx=((x+0.5f-w/2f)/scale+bitmap.width/2f-0.5f).roundToInt()
                val sy=((y+0.5f-h/2f)/scale+bitmap.height/2f-0.5f).roundToInt()
                if(sx !in 2..bitmap.width-3 || sy !in 2..bitmap.height-3) continue
                val q=bitmap.getPixel(sx,sy)
                if(Color.alpha(q)!=255 || (-1..1).any{dy->(-1..1).any{dx->distance(q,bitmap.getPixel(sx+dx,sy+dy))>25}}) continue
                samples.add(Triple(x,y,q));bins.add((Color.red(q)/32)*64+(Color.green(q)/32)*8+Color.blue(q)/32)
            }
            val brightCount=samples.count{bright(it.third)};val darkCount=samples.count{dark(it.third)}
            val frame=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            try {
                graphiteDrawMarker("photo", "begin")
                view.draw(Canvas(frame))
                graphiteDrawMarker("photo", "end")
                var best=0;var bm=0;var dm=0;var score=-1
                for(dy in -1..1) for(dx in -1..1) {
                    val matches=samples.filter{(x,y,p)->
                        val actual=frame.getPixel(left+x+dx,top+y+dy)
                        Color.alpha(actual)==255 && distance(actual,p)<=38
                    }
                    val b=matches.count{bright(it.third)};val d=matches.count{dark(it.third)}
                    val current=minOf(matches.size*100/samples.size.coerceAtLeast(1),
                        b*100/brightCount.coerceAtLeast(1),d*100/darkCount.coerceAtLeast(1))
                    if(current>score || (current==score && matches.size>best)) {
                        score=current;best=matches.size;bm=b;dm=d
                    }
                }
                listOf(samples.size,bins.size,best,brightCount,bm,darkCount,dm)
            } finally { frame.recycle() }
        }
        val (samples,bins,matched,brightCount,bm)=evidence
        val darkCount=evidence[5];val dm=evidence[6]
        assertTrue("WEATHER_V2_NATIVE_PHOTO_MATCH samples=$samples bins=$bins matched=$matched bright=$brightCount/$bm dark=$darkCount/$dm",
            samples>=100 && bins>=12 && matched*100>=samples*75 &&
                brightCount>=10 && bm*100>=brightCount*60 && darkCount>=10 && dm*100>=darkCount*60)
        println("WEATHER_V2_NATIVE_PHOTO_OK section=$section samples=$samples bins=$bins matched=$matched bright=$brightCount/$bm dark=$darkCount/$dm")
    }

    private fun select(section:String) {
        compose.onNodeWithTag("dv_weather_$section").performScrollTo().assertIsDisplayed()
            .assertIsEnabled().assertHeightIsAtLeast(48.dp).performClick().assertIsSelected()
    }

    private fun assertDecorAbsent() {
        compose.onNodeWithTag("weather-swiss-photo-divider",useUnmergedTree=true).assertDoesNotExist()
        compose.onNodeWithTag("weather-swiss-photo-panel",useUnmergedTree=true).assertDoesNotExist()
        compose.onNodeWithTag("dv_weather_v2_forecast_decor",useUnmergedTree=true).assertDoesNotExist()
        compose.onNodeWithText("Иллюстрация · не прогноз").assertDoesNotExist()
        compose.onNodeWithTag("dv_weather_v2_forecast_motif",useUnmergedTree=true).assertDoesNotExist()
        compose.onNodeWithTag("dv_weather_v2_forecast_photo",useUnmergedTree=true).assertDoesNotExist()
    }
}
