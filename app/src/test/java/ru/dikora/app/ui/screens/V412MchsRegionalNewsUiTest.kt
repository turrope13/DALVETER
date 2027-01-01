package ru.dikora.app.ui.screens

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import kotlinx.coroutines.awaitCancellation
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.news.*
import ru.dikora.app.ui.theme.DikoraTheme
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class, qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale=1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class V412MchsRegionalNewsUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val federalUrl="https://mchs.gov.ru/deyatelnost/press-centr/novosti/1234567"
    private val regionalUrl="https://16.mchs.gov.ru/deyatelnost/press-centr/vse-novosti/1234568"
    private fun snapshot(title:String,url:String)=MchsNewsSnapshot(
        listOf(MchsNewsCandidate(title,url,1798790400000L)),1798794000000L,0)
    private class Access(private val snapshot:MchsNewsSnapshot):MchsNewsAccess {
        val reads=AtomicInteger()
        val fetches=AtomicInteger()
        val cancelled=AtomicInteger()
        val gate=AtomicReference<(() -> Boolean)?>(null)
        override suspend fun readCached():MchsNewsState {
            reads.incrementAndGet()
            return MchsNewsState(snapshot,MchsNewsStatus.CACHED)
        }
        override suspend fun refreshExplicit(isStillAllowed:()->Boolean):MchsNewsState {
            gate.set(isStillAllowed)
            fetches.incrementAndGet()
            try { awaitCancellation() } finally { cancelled.incrementAndGet() }
        }
    }

    @Test fun regionalTabRefreshesOnlyOnClickAndSeparatesPublisherCachesAndCancellation() {
        val federal=Access(snapshot("Центральная публикация",federalUrl))
        val regional=Access(snapshot("Публикация Татарстана",regionalUrl))
        compose.setContent {
            DikoraTheme(darkTheme=false) {
                MchsNewsHubRoute("RU-TA",federal,regional,onBack={})
            }
        }
        compose.waitUntil(5_000){federal.fetches.get()==1}
        compose.onNodeWithTag("mchs-news-item-$federalUrl").assertExists()
        compose.onNodeWithTag("mchs-news-item-$regionalUrl").assertDoesNotExist()
        assertEquals(0,regional.reads.get())
        assertEquals(0,regional.fetches.get())
        compose.onNodeWithTag("mchs-news-regional-tab").performClick()
        compose.waitUntil(5_000){regional.fetches.get()==1}
        compose.waitUntil(5_000){federal.gate.get()?.invoke()==false}
        compose.onNodeWithTag("mchs-news-item-$federalUrl").assertDoesNotExist()
        compose.onNodeWithTag("mchs-news-item-$regionalUrl").assertExists()
        compose.onNodeWithTag("mchs-news-publisher").assertTextContains(MchsNewsSource.TATARSTAN.publisherName,substring=true)
        assertTrue(regional.gate.get()!!.invoke())
        compose.onNodeWithTag("mchs-news-federal-tab").performClick()
        compose.waitUntil(5_000){federal.fetches.get()==2}
        compose.waitUntil(5_000){regional.gate.get()?.invoke()==false}
        compose.onNodeWithTag("mchs-news-item-$regionalUrl").assertDoesNotExist()
        assertEquals(1,regional.reads.get())
    }

    @Test fun unsupportedProfileDoesNotReadOrRefreshRegionalSourceEvenIfProvidedFake() {
        val federal=Access(snapshot("Центральная публикация",federalUrl))
        val regional=Access(snapshot("Публикация Татарстана",regionalUrl))
        var region by mutableStateOf<String?>("RU-TVE")
        compose.setContent {
            DikoraTheme(darkTheme=false) {
                MchsNewsHubRoute(region,federal,regional,onBack={})
            }
        }
        compose.waitUntil(5_000){federal.fetches.get()==1}
        compose.onNodeWithTag("mchs-news-regional-tab").assertIsNotEnabled()
        compose.onNodeWithTag("mchs-news-regional-unavailable").assertExists()
        compose.runOnIdle { region=null }
        compose.onNodeWithTag("mchs-news-regional-tab").assertIsNotEnabled()
        compose.onNodeWithTag("mchs-news-regional-unavailable").assertTextContains("Выберите регион",substring=true)
        assertEquals(0,regional.reads.get());assertEquals(0,regional.fetches.get())
    }

    @Test fun changingProfileWhileRegionalFeedMountedDoesNotDispatchAnotherRequest() {
        val federal=Access(snapshot("Центральная публикация",federalUrl))
        val regional=Access(snapshot("Публикация Татарстана",regionalUrl))
        var region by mutableStateOf<String?>("RU-TA")
        compose.setContent {
            DikoraTheme(darkTheme=false) { MchsNewsHubRoute(region,federal,regional,onBack={}) }
        }
        compose.waitUntil(5_000){federal.fetches.get()==1}
        compose.onNodeWithTag("mchs-news-regional-tab").performClick()
        compose.waitUntil(5_000){regional.fetches.get()==1}
        compose.runOnIdle { region="RU-TVE" }
        // Synchronize on the actual changed UI before polling the retired request's token.
        compose.onNodeWithTag("mchs-news-regional-tab").assertIsNotEnabled()
        compose.waitUntil(5_000){regional.gate.get()?.invoke()==false}
        compose.waitUntil(5_000){regional.cancelled.get()==1}
        compose.onNodeWithTag("mchs-news-item-$regionalUrl").assertDoesNotExist()
        compose.runOnIdle { assertEquals(1,federal.fetches.get());assertEquals(1,regional.fetches.get()) }
        compose.runOnIdle { region="RU-TA" }
        compose.onNodeWithTag("mchs-news-regional-tab").assertIsEnabled()
        compose.onNodeWithTag("mchs-news-item-$regionalUrl").assertDoesNotExist()
        compose.runOnIdle { assertEquals(1,regional.fetches.get()) }
    }
}
