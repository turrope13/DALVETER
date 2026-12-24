package ru.dikora.app.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToKeyAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import java.lang.reflect.Proxy
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.InternalPlacePhotoStorage
import ru.dikora.app.data.LocalPlaceRepository
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.PlaceVisitStore
import ru.dikora.app.ui.map.MapBasemapAvailability
import ru.dikora.app.ui.map.MapBasemapProvider
import ru.dikora.app.ui.screens.LocalMapToolbarTouchDiagnostics
import ru.dikora.app.ui.screens.MapToolbarTouchDiagnostics
import ru.dikora.app.ui.screens.PlacesScreen
import ru.dikora.app.ui.theme.DikoraTheme

// Companion only. Pointer observers can affect hit testing. Compare with both unchanged controls.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w480dp-h1050dp-mdpi")
class StarterMapTargetPointerProbeTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun defaultTargetProbe() = probe("default")

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun nativeTargetProbe() = probe("native")

    private class Counts {
        var down = 0
        var up = 0
        var insideDown = 0
        var insideUp = 0
        var untranslated = 0

        fun record(event: PointerEvent, coordinates: LayoutCoordinates?, target: Rect?) {
            for (p in event.changes) {
                if (p.pressed == p.previousPressed) continue
                if (p.pressed) down++ else up++
                if (coordinates == null || !coordinates.isAttached || target == null) {
                    untranslated++
                } else if (target.contains(coordinates.localToRoot(p.position))) {
                    if (p.pressed) insideDown++ else insideUp++
                }
            }
        }

        fun fields(prefix: String) = "${prefix}Down=$down ${prefix}Up=$up " +
            "${prefix}InsideDown=$insideDown ${prefix}InsideUp=$insideUp ${prefix}Untranslated=$untranslated"
    }

    private class PassCounts {
        var down = 0
        var up = 0
        var consumedDown = 0
        var consumedUp = 0
        var consumedMove = 0

        fun record(event: PointerEvent) {
            for (p in event.changes) {
                if (p.pressed && !p.previousPressed) {
                    down++
                    if (p.isConsumed) consumedDown++
                } else if (!p.pressed && p.previousPressed) {
                    up++
                    if (p.isConsumed) consumedUp++
                } else if (p.pressed && p.previousPressed && p.position != p.previousPosition && p.isConsumed) {
                    consumedMove++
                }
            }
        }

        fun fields(prefix: String) = "${prefix}Down=$down ${prefix}Up=$up " +
            "${prefix}ConsumedDown=$consumedDown ${prefix}ConsumedUp=$consumedUp ${prefix}ConsumedMove=$consumedMove"
    }

    private fun probe(mode: String) {
        val context = compose.activity.applicationContext
        val onlineCalls = AtomicInteger()
        val initial = Counts()
        val finalPass = Counts()
        var layout: LayoutCoordinates? = null
        var searchTouch: Rect? = null
        val rootMain = PassCounts()
        val rootFinal = PassCounts()
        val targetInitial = PassCounts()
        val targetMain = PassCounts()
        val targetFinal = PassCounts()
        var searchClicks = 0
        var openedTransitions = 0
        var catalogClicks = 0
        var layerClicks = 0
        val diagnostics = MapToolbarTouchDiagnostics(
            searchModifier = Modifier.pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        targetInitial.record(awaitPointerEvent(PointerEventPass.Initial))
                        targetMain.record(awaitPointerEvent(PointerEventPass.Main))
                        targetFinal.record(awaitPointerEvent(PointerEventPass.Final))
                    }
                }
            },
            onSearchClick = { before, after ->
                searchClicks++
                if (!before && after) openedTransitions++
            },
            onOtherClick = { name ->
                when (name) {
                    "catalog" -> catalogClicks++
                    "layers" -> layerClicks++
                }
            },
        )
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                Box(
                    Modifier.fillMaxSize().onGloballyPositioned { layout = it }.pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                initial.record(awaitPointerEvent(PointerEventPass.Initial), layout, searchTouch)
                                rootMain.record(awaitPointerEvent(PointerEventPass.Main))
                                val event = awaitPointerEvent(PointerEventPass.Final)
                                finalPass.record(event, layout, searchTouch)
                                rootFinal.record(event)
                            }
                        }
                    },
                    propagateMinConstraints = true,
                ) {
                    CompositionLocalProvider(LocalMapToolbarTouchDiagnostics provides diagnostics) {
                        PlacesScreen(
                            repository = LocalPlaceRepository(LocalStore(context), InternalPlacePhotoStorage(context)),
                            historySource = { flowOf(emptyList()) },
                            placeVisitStore = PlaceVisitStore(context),
                            onOpenOuting = {},
                            onlineBasemapProvider = fakeOnlineProvider(onlineCalls),
                        )
                    }
                }
            }
        }
        val imageLabel = "Береговая линия и крупные озёра Северной Евразии"
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasContentDescription(imageLabel)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription(imageLabel).assertIsDisplayed()
        compose.onNodeWithText("Обзор · не для навигации · Natural Earth").assertIsDisplayed()
        compose.onNodeWithText("Онлайн-карта передаёт серверу IP-адрес и область просмотра.").assertIsDisplayed()

        val toolbarSearch = compose.onNodeWithContentDescription("Поиск населённого пункта")
        val node = toolbarSearch.assertIsDisplayed().fetchSemanticsNode()
        compose.runOnIdle {
            check(layout?.isAttached == true && SemanticsActions.OnClick in node.config)
            // Compare root-space positions only with the clickable node's touch target, not its glyph/window bounds.
            searchTouch = node.touchBoundsInRoot.also { check(it.width > 0f && it.height > 0f) }
        }
        val query = hasTestTag("bundled-place-query")
        fun queryOpen() = compose.onAllNodes(query).fetchSemanticsNodes().isNotEmpty()
        fun dialog(title: String) = compose.onAllNodes(hasText(title)).fetchSemanticsNodes().isNotEmpty()
        fun emit(phase: String) {
            val lists = compose.onAllNodes(hasScrollToKeyAction()).fetchSemanticsNodes()
            val keyed = lists.any { it.config[SemanticsProperties.IndexForKey]("bundled-place-search") >= 0 }
            val catalog = dialog("Локальный каталог карт")
            val layers = dialog("Доступные слои")
            val field = queryOpen()
            compose.runOnIdle {
                println("MAP-TARGET mode=$mode phase=$phase ${initial.fields("i")} ${finalPass.fields("f")} " +
                    "${rootMain.fields("rm")} ${rootFinal.fields("rf")} ${targetInitial.fields("ti")} " +
                    "${targetMain.fields("tm")} ${targetFinal.fields("tf")} clicks=$searchClicks " +
                    "opened=$openedTransitions catalogClicks=$catalogClicks layerClicks=$layerClicks " +
                    "searchKey=$keyed query=$field catalog=$catalog layers=$layers")
            }
        }
        check(!queryOpen() && !dialog("Локальный каталог карт") && !dialog("Доступные слои"))
        try {
            toolbarSearch.performClick()
            compose.waitUntil(5_000) { queryOpen() }
        } catch (original: ComposeTimeoutException) {
            runCatching { emit("touch-timeout") }.onFailure { original.addSuppressed(it) }
            runCatching {
                toolbarSearch.performSemanticsAction(SemanticsActions.OnClick)
                compose.waitUntil(5_000) { queryOpen() }
                emit("semantic-control")
            }.onFailure { original.addSuppressed(it) }
            throw original
        }
        emit("touch-opened")
        compose.runOnIdle {
            check(searchClicks == 1 && openedTransitions == 1 && catalogClicks == 0 && layerClicks == 0)
        }
    }

    // Match OfflineMapSourceRetryUiTest: avoid differing @Composable override ABIs.
    private fun fakeOnlineProvider(calls: AtomicInteger): MapBasemapProvider =
        Proxy.newProxyInstance(MapBasemapProvider::class.java.classLoader, arrayOf(MapBasemapProvider::class.java)) { proxy, method, args ->
            when (method.name) {
                "getAvailability" -> MapBasemapAvailability.Available("SYNTHETIC_ONLINE", false)
                "Content" -> { calls.incrementAndGet(); null }
                "equals" -> proxy === args?.firstOrNull()
                "hashCode" -> System.identityHashCode(proxy)
                "toString" -> "SYNTHETIC_ONLINE"
                else -> error("Unexpected provider method: ${method.name}")
            }
        } as MapBasemapProvider
}
