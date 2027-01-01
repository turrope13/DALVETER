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
class V416MchsMoscowRegionalUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val federalUrl="https://mchs.gov.ru/deyatelnost/press-centr/novosti/1234567"
    private val tatarstanUrl="https://16.mchs.gov.ru/deyatelnost/press-centr/vse-novosti/1234568"
    private val moscowUrl="https://50.mchs.gov.ru/deyatelnost/press-centr/vse-novosti/1234569"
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

    @Test fun moscowOblastRegionalTabRequiresExplicitSelection() {
        val federal=Access(snapshot("Центральная публикация",federalUrl))
        val moscow=Access(snapshot("Публикация Подмосковья",moscowUrl))
        compose.setContent {
            DikoraTheme(darkTheme=false) { MchsNewsHubRoute("RU-MOS",federal,moscow,onBack={}) }
        }
        compose.waitUntil(5_000){federal.fetches.get()==1}
        val regionChip=compose.onNodeWithTag("mchs-news-regional-tab")
        regionChip.assertIsEnabled().assertTextContains("Московская область",substring=true)
        assertEquals(0,moscow.reads.get())
        assertEquals(0,moscow.fetches.get())
        regionChip.performClick()
        compose.waitUntil(5_000){moscow.fetches.get()==1}
        compose.waitUntil(5_000){federal.gate.get()?.invoke()==false}
        compose.onNodeWithTag("mchs-news-publisher").assertTextContains(MchsNewsSource.MOSCOW_OBLAST.publisherName,substring=true)
        compose.onNodeWithTag("mchs-news-item-$moscowUrl").assertExists()
        compose.onNodeWithTag("mchs-news-item-$federalUrl").assertDoesNotExist()
    }

    @Test fun switchingSupportedProfileCancelsOldAndDoesNotFetchNewPublisherUntilClick() {
        val federal=Access(snapshot("Центральная публикация",federalUrl))
        val tatarstan=Access(snapshot("Публикация Татарстана",tatarstanUrl))
        val moscow=Access(snapshot("Публикация Подмосковья",moscowUrl))
        var region by mutableStateOf("RU-TA")
        compose.setContent {
            DikoraTheme(darkTheme=false) {
                MchsNewsHubRoute(region,federal,when(region) {
                    "RU-TA" -> tatarstan
                    "RU-MOS" -> moscow
                    else -> null
                },onBack={})
            }
        }
        compose.waitUntil(5_000){federal.fetches.get()==1}
        compose.onNodeWithTag("mchs-news-regional-tab").performClick()
        compose.waitUntil(5_000){tatarstan.fetches.get()==1}
        compose.runOnIdle { region="RU-MOS" }
        compose.onNodeWithTag("mchs-news-regional-tab").assertTextContains("Московская область",substring=true)
        compose.waitUntil(5_000){tatarstan.gate.get()?.invoke()==false}
        compose.waitUntil(5_000){tatarstan.cancelled.get()==1}
        compose.onNodeWithTag("mchs-news-item-$tatarstanUrl").assertDoesNotExist()
        compose.onNodeWithTag("mchs-news-item-$moscowUrl").assertDoesNotExist()
        compose.runOnIdle { assertEquals(0,moscow.reads.get());assertEquals(0,moscow.fetches.get());assertEquals(1,federal.fetches.get()) }
        compose.onNodeWithTag("mchs-news-regional-tab").performClick()
        compose.waitUntil(5_000){moscow.fetches.get()==1}
        compose.onNodeWithTag("mchs-news-item-$moscowUrl").assertExists()
        compose.runOnIdle { region="RU-TVE" }
        compose.onNodeWithTag("mchs-news-regional-tab").assertIsNotEnabled()
        compose.waitUntil(5_000){moscow.gate.get()?.invoke()==false}
        compose.waitUntil(5_000){moscow.cancelled.get()==1}
        compose.onNodeWithTag("mchs-news-item-$moscowUrl").assertDoesNotExist()
        compose.runOnIdle { assertEquals(1,federal.fetches.get());assertEquals(1,tatarstan.fetches.get());assertEquals(1,moscow.fetches.get()) }
    }

    @Test fun regionalLinkOpensOnlyMatchingConfiguredPublisher() {
        val opened=mutableListOf<String>()
        val rows=MchsNewsSnapshot(listOf(
            MchsNewsCandidate("Допустимая публикация",moscowUrl,1798790400000L),
            MchsNewsCandidate("Другая лента",tatarstanUrl,1798790300000L)),
            1798794000000L,0)
        compose.setContent {
            DikoraTheme(darkTheme=false) {
                MchsNewsScreen(MchsNewsState(rows,MchsNewsStatus.CACHED),false,onRefresh={},onBack={},
                    openSource={opened+=it},source=MchsNewsSource.MOSCOW_OBLAST)
            }
        }
        compose.onNodeWithTag("mchs-news-item-$moscowUrl").performScrollTo().performClick()
        compose.onNodeWithTag("mchs-news-item-$tatarstanUrl").performScrollTo().performClick()
        compose.onNodeWithTag("mchs-news-source-error-$tatarstanUrl",useUnmergedTree=true).assertExists()
        assertEquals(listOf(moscowUrl),opened)
    }
}
