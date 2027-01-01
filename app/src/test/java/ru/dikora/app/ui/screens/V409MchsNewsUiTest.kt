package ru.dikora.app.ui.screens

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import kotlinx.coroutines.awaitCancellation
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.ReleaseV102App
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.news.*
import ru.dikora.app.ui.theme.DikoraTheme
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class, qualifiers="ru-rRU-sw390dp-w390dp-h844dp-mdpi", fontScale=1f)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class V409MchsNewsUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val url = "https://mchs.gov.ru/deyatelnost/press-centr/novosti/1234567"
    private val url2 = "https://mchs.gov.ru/deyatelnost/press-centr/novosti/1234568"
    private val sample = MchsNewsSnapshot(
        listOf(MchsNewsCandidate("Проверка безопасности на водоёме", url, 1798790400000L),
            MchsNewsCandidate("Зимняя памятка", url2, 1798786800000L)), 1798794000000L, 0)
    private val updated = MchsNewsState(sample, MchsNewsStatus.UPDATED)

    @Test fun homeEditorialOrderingRemainsAndFeedOpensOnlyOnClick() {
        var opens = 0
        val region = "RU-SE"
        compose.setContent {
            DikoraTheme(darkTheme=false) {
                ReleaseV2HomeScreen(newsRegionId=region, onOpenMchsNews={opens++})
            }
        }
        val federal=compose.onNodeWithTag("v145-news-row-digital-atlas",useUnmergedTree=true)
        val regional=compose.onNodeWithTag("v145-news-row-north-ossetia-fishing-signs",useUnmergedTree=true)
        val entry=compose.onNodeWithTag("home-open-mchs-news")
        assertTrue(federal.getUnclippedBoundsInRoot().top < regional.getUnclippedBoundsInRoot().top)
        assertTrue(regional.getUnclippedBoundsInRoot().top < entry.getUnclippedBoundsInRoot().top)
        compose.onNodeWithTag("release-v2-news-amur-water-safety-proposal").assertDoesNotExist()
        compose.runOnIdle { assertEquals(0,opens) }
        entry.performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1,opens) }
    }

    @Test fun mountedRootDoesNotReadOrRefreshUntilFeedOpensAndBackCancels() {
        val reads=AtomicInteger()
        val fetches=AtomicInteger()
        val gate=AtomicReference<(() -> Boolean)?>(null)
        val fake=object:MchsNewsAccess {
            override suspend fun readCached():MchsNewsState {
                reads.incrementAndGet()
                return MchsNewsState(sample,MchsNewsStatus.CACHED)
            }
            override suspend fun refreshExplicit(isStillAllowed:()->Boolean):MchsNewsState {
                gate.set(isStillAllowed)
                fetches.incrementAndGet()
                awaitCancellation()
            }
        }
        val context=compose.activity.applicationContext
        val store=LocalStore(context)
        compose.setContent { ReleaseV102App(context,store,mchsNewsAccessOverride=fake) }
        compose.onNodeWithTag("release-v2-home").assertExists()
        compose.runOnIdle { assertEquals(0,reads.get());assertEquals(0,fetches.get()) }
        compose.onNodeWithTag("home-open-mchs-news").performScrollTo().performClick()
        compose.waitUntil(5_000) { fetches.get()==1 }
        compose.onNodeWithTag("mchs-news-screen").assertExists()
        assertEquals(1,reads.get());assertTrue(gate.get()!!.invoke())
        compose.onNodeWithTag("mchs-news-back").performClick()
        compose.onNodeWithTag("release-v2-home").assertExists()
        compose.waitUntil(5_000) { gate.get()?.invoke()==false }
        compose.runOnIdle { assertEquals(1,fetches.get()) }
    }

    @Test fun failedRefreshShowsStoredSnapshotNotSuccessfulCurrentDataAndExplicitSourceOnly() {
        var state by mutableStateOf(updated)
        var fail=true
        val opened=mutableListOf<String>()
        compose.setContent {
            DikoraTheme(darkTheme=false) {
                MchsNewsScreen(state=state,loading=false,onRefresh={},onBack={},
                    openSource={ opened+=it; if(fail) error("test") })
            }
        }
        compose.onNodeWithTag("mchs-news-last-fetch").assertExists()
        compose.onNodeWithTag("mchs-news-status").assertTextContains("Лента получена",substring=true)
        compose.runOnIdle { state=MchsNewsState(sample,MchsNewsStatus.UNAVAILABLE) }
        compose.onNodeWithTag("mchs-news-status").assertTextContains("Сохранённая лента",substring=true)
        compose.onNodeWithTag("mchs-news-item-$url").assertExists()
        compose.onNodeWithTag("mchs-news-item-$url2").assertExists()
        assertTrue(opened.isEmpty())
        compose.onNodeWithTag("mchs-news-item-$url").performScrollTo().performClick()
        compose.onNodeWithTag("mchs-news-source-error-$url",useUnmergedTree=true).assertExists()
        compose.onNodeWithTag("mchs-news-source-error-$url2",useUnmergedTree=true).assertDoesNotExist()
        compose.runOnIdle { fail=false }
        compose.onNodeWithTag("mchs-news-item-$url").performScrollTo().performClick()
        compose.onNodeWithTag("mchs-news-source-error-$url",useUnmergedTree=true).assertDoesNotExist()
        assertEquals(listOf(url,url),opened)
    }

    @Test fun pauseInvalidatesRequestWithoutAutomaticRefreshOnResume() {
        val reads=AtomicInteger()
        val fetches=AtomicInteger()
        val gate=AtomicReference<(() -> Boolean)?>(null)
        val fake=object:MchsNewsAccess {
            override suspend fun readCached():MchsNewsState {
                reads.incrementAndGet()
                return MchsNewsState()
            }
            override suspend fun refreshExplicit(isStillAllowed:()->Boolean):MchsNewsState {
                gate.set(isStillAllowed);fetches.incrementAndGet()
                awaitCancellation()
            }
        }
        compose.setContent {
            DikoraTheme(darkTheme=false) { MchsNewsRoute(fake,onBack={}) }
        }
        compose.waitUntil(5_000) { fetches.get()==1 }
        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        compose.waitUntil(5_000) { gate.get()?.invoke()==false }
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.onNodeWithTag("mchs-news-refresh").assertIsEnabled()
        assertEquals(1,reads.get());assertEquals(1,fetches.get())
        compose.onNodeWithTag("mchs-news-refresh").performClick()
        compose.waitUntil(5_000) { fetches.get()==2 }
    }
}
