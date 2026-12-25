package ru.dikora.app.ui

import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.DikoraApp
import ru.dikora.app.data.LocalStore
import ru.dikora.app.ui.theme.DikoraTheme
import kotlin.math.abs

/** Conservative semantics/line-box measurements for selected Home controls, not a device or accessibility certification. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w840dp-h1200dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomeMeasuredGeometryTest {
    @get:Rule val compose = createComposeRule()

    @Test fun homeLightGeometry() = home(dark = false)
    @Test fun homeDarkGeometry() = home(dark = true)

    @Test fun syntheticComposeFixturesDistinguishOverlapGapAndSmallTarget() {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 1f)) {
                DikoraTheme(darkTheme = false) {
                    Box(Modifier.size(240.dp, 170.dp)) {
                        Text("Контур AAA")
                        Text("Контур BBB", Modifier.offset(x = 10.dp, y = 2.dp))
                        Text("Контур CCC", Modifier.offset(x = 0.dp, y = 60.dp))
                        Box(Modifier.offset(y = 105.dp).size(32.dp, 34.dp).testTag("small-hit").clickable {})
                        Box(Modifier.offset(x = 82.dp, y = 105.dp).size(48.dp).testTag("min-hit").clickable {})
                    }
                }
            }
        }
        val a = localText("Контур AAA")
        val b = localText("Контур BBB")
        val c = localText("Контур CCC")
        assertTrue("Expected overlapping line boxes", compareTextPeers(a, b)?.overlap == true)
        assertFalse("Separated line boxes must not be flagged", compareTextPeers(a, c)!!.overlap)
        assertTrue("Separated controls have a real positive gap", compareTextPeers(a, c)!!.gapDp > 0f)
        assertTrue(isSmall(fullBounds(compose.onNodeWithTag("small-hit").fetchSemanticsNode())!!))
        assertFalse(isSmall(fullBounds(compose.onNodeWithTag("min-hit").fetchSemanticsNode())!!))
    }

    @Test fun geometryRejectsHiddenAncestorDifferentGroupAndDecorativeOverlay() {
        val rect = Rect(5f, 5f, 60f, 25f)
        val a = TextPeer(1, 10, emptyList(), true, false, listOf(rect))
        val b = a.copy(id = 2)
        assertTrue(compareTextPeers(a, b)?.overlap == true)
        assertNull(compareTextPeers(a, b.copy(ancestors = listOf(a.id))))
        assertNull(compareTextPeers(a, b.copy(group = 11)))
        assertNull(compareTextPeers(a, b.copy(fullyVisible = false)))
        assertNull(compareTextPeers(a, b.copy(decorative = true)))
        val contact = b.copy(lines = listOf(Rect(5f, 25f, 60f, 45f)))
        assertFalse(compareTextPeers(a, contact)!!.overlap)
        assertEquals(0f, compareTextPeers(a, contact)!!.gapDp, 0.01f)
    }

    private data class Frame(val w: Int, val h: Int, val font: Float)
    private val frames = listOf(Frame(360, 760, 1f), Frame(360, 760, 2f), Frame(760, 360, 1f), Frame(760, 360, 2f))

    private fun home(dark: Boolean) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = LocalStore(context)
        val previousWelcome = store.hasCompletedWelcome
        val previousTheme = store.isDarkTheme
        store.hasCompletedWelcome = true
        store.isDarkTheme = dark
        val current = mutableStateOf(frames.first())
        try {
            compose.setContent {
                val frame = current.value
                val config = Configuration(LocalConfiguration.current).apply {
                    orientation = if (frame.w < frame.h) Configuration.ORIENTATION_PORTRAIT else Configuration.ORIENTATION_LANDSCAPE
                    screenWidthDp = frame.w
                    screenHeightDp = frame.h
                    smallestScreenWidthDp = minOf(frame.w, frame.h)
                    fontScale = frame.font
                }
                CompositionLocalProvider(LocalDensity provides Density(1f, frame.font), LocalConfiguration provides config) {
                    Box(Modifier.size(frame.w.dp, frame.h.dp).testTag("home-geometry-viewport")) {
                        DikoraApp()
                    }
                }
            }
            compose.waitUntil(15_000) { compose.onAllNodesWithTag("home-journal-CREATE").fetchSemanticsNodes().isNotEmpty() }
            val list = compose.onNodeWithTag("home-journal-CREATE")
            for (frame in frames) {
                compose.runOnIdle { current.value = frame }
                compose.waitForIdle()
                list.performScrollToIndex(0)
                compose.waitForIdle()
                compose.onNodeWithTag("home-geometry-viewport")
                    .assertWidthIsEqualTo(frame.w.dp).assertHeightIsEqualTo(frame.h.dp)
                val menu = anchor("Открыть меню")
                val overview = anchor("Уведомления и обзор")
                val overlap = overlaps(menu, overview)
                val headerGap = minGap(menu, overview) ?: error("Header controls did not share a row")
                assertFalse("Header controls overlap", overlap)
                val first = firstViewportDiagnostics()
                // Keep measurement of previous actions after their deliberate move to details.
                compose.onNode(hasContentDescription("Уведомления и обзор") and hasClickAction()).performClick()
                val detailed = compose.onNodeWithTag("home-detailed-overview")
                compose.waitUntil(15_000) { compose.onAllNodesWithTag("home-detailed-overview").fetchSemanticsNodes().size == 1 }
                if (frame == frames.first()) assertHomeToolDisclosure(detailed)
                val query = auditCard(detailed, "Поиск по приложению", "Места, знания, планы и записи")
                val field = auditCard(detailed, "Полевой режим", "Инструменты выезда")
                println("HOME_GEOMETRY\t${if (dark) "dark" else "light"}\t${frame.w}x${frame.h}\t${(frame.font * 100).toInt()}" +
                    "\tanchors=${menu.width}x${menu.height},${overview.width}x${overview.height}" +
                    "\theaderGap=$headerGap\tvisibleActions=${first.fullActions}\tclippedOrNested=${first.excludedActions}" +
                    "\tbelow48Info=${first.smallActions}\tgapBelow8Info=${first.closePairs}" +
                    "\tsearchGap=${query.gapDp}\tfieldGap=${field.gapDp}\townedTextOverlap=0")
                detailed.performScrollToIndex(0)
                compose.onNode(hasContentDescription("Назад") and hasClickAction()).assertIsDisplayed().performClick()
                compose.waitUntil(15_000) { compose.onAllNodesWithTag("home-journal-CREATE").fetchSemanticsNodes().size == 1 }
            }
        } finally {
            store.isDarkTheme = previousTheme
            store.hasCompletedWelcome = previousWelcome
        }
    }

    private fun assertHomeToolDisclosure(list: SemanticsNodeInteraction) {
        for ((tag, label) in listOf("map" to "Карта", "weather" to "Погода", "field" to "Полевой режим")) {
            val primary = hasTestTag("home-primary-$tag")
            list.performScrollToNode(primary)
            compose.onNode(primary and hasText(label) and hasClickAction()).assertIsDisplayed()
        }
        val toggle = hasTestTag("home-all-tools")
        list.performScrollToNode(toggle)
        compose.onNodeWithText("Создать маршрут").assertDoesNotExist()
        compose.onNode(toggle and hasText("Все инструменты")).performScrollTo().performClick()
        val createRoute = hasText("Создать маршрут") and hasClickAction()
        list.performScrollToNode(createRoute)
        compose.onNode(createRoute).performScrollTo().assertIsDisplayed()
        list.performScrollToNode(toggle)
        compose.onNode(toggle and hasText("Свернуть инструменты")).performScrollTo().performClick()
        compose.onNodeWithText("Создать маршрут").assertDoesNotExist()
    }

    private fun anchor(description: String): Rect {
        val target = compose.onNode(hasContentDescription(description) and hasClickAction()).assertIsDisplayed()
        val bounds = fullBounds(target.fetchSemanticsNode()) ?: error("Clipped header action: $description")
        assertFalse("$description has a measured layout smaller than 48dp", isSmall(bounds))
        return bounds
    }

    private data class VisibleActions(val fullActions: Int, val excludedActions: Int, val smallActions: Int, val closePairs: Int)
    private fun firstViewportDiagnostics(): VisibleActions {
        val actionable = compose.onAllNodes(hasClickAction()).fetchSemanticsNodes()
        val eligible = actionable.filter { node ->
            node.config.getOrNull(SemanticsProperties.Disabled) == null &&
                ancestors(node).none { it.config.getOrNull(SemanticsActions.OnClick) != null }
        }
        val bounds = eligible.mapNotNull(::fullBounds)
        val close = bounds.indices.sumOf { i ->
            (i + 1 until bounds.size).count { j ->
                // Neighbor separation is advisory, not a WCAG or Android hit-slop test.
                minGap(bounds[i], bounds[j])?.let { it in 0f..7.99f } == true
            }
        }
        return VisibleActions(bounds.size, actionable.size - bounds.size, bounds.count(::isSmall), close)
    }

    private fun auditCard(list: SemanticsNodeInteraction, title: String, subtitle: String): PeerResult {
        list.performScrollToNode(hasText(title))
        val target = compose.onNode(hasText(title) and hasClickAction()).performScrollTo().assertIsDisplayed()
        val targetNode = target.fetchSemanticsNode()
        val targetBounds = fullBounds(targetNode) ?: error("Curated card is partially hidden: $title")
        assertFalse("Curated card target is smaller than 48dp: $title", isSmall(targetBounds))
        val a = localText(title, sameCard = targetBounds)
        val b = localText(subtitle, sameCard = targetBounds)
        val result = compareTextPeers(a, b) ?: error("Curated labels of $title were not independent visible peers")
        assertFalse("Owned title and subtitle line boxes overlap: $title / $subtitle", result.overlap)
        return result
    }

    private fun localText(text: String, sameCard: Rect? = null): TextPeer {
        val candidates = compose.onAllNodes(hasText(text) and SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),
            useUnmergedTree = true).fetchSemanticsNodes().filter { node ->
            // Skip merged containers, their ancestors, clipping and unrelated overlay content.
            node.children.isEmpty() && fullBounds(node)?.let { sameCard == null || inside(it, sameCard) } == true
        }
        val n = candidates.singleOrNull() ?: error("Expected one independent visible leaf for $text, got ${candidates.size}")
        val chain = ancestors(n)
        val measured = mutableListOf<TextLayoutResult>()
        compose.runOnIdle { n.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(measured) }
        val layout = measured.singleOrNull() ?: error("Text has no unique line geometry: $text")
        val nodeBox = fullBounds(n) ?: error("Text became clipped: $text")
        val lines = (0 until layout.lineCount).mapNotNull { i ->
            val r = Rect(nodeBox.left + layout.getLineLeft(i), nodeBox.top + layout.getLineTop(i),
                nodeBox.left + layout.getLineRight(i), nodeBox.top + layout.getLineBottom(i))
            r.takeIf { it.width > 0 && it.height > 0 }
        }
        assertTrue("No line boxes for $text", lines.isNotEmpty())
        return TextPeer(n.id, chain.firstOrNull { it.config.getOrNull(SemanticsActions.OnClick) != null }?.id ?: 0,
            chain.map { it.id }, true, false, lines)
    }
}

private const val LAYOUT_EPS_DP = 1f
private fun ancestors(node: SemanticsNode): List<SemanticsNode> = generateSequence(node.parent) { it.parent }.toList()
private fun inside(inner: Rect, outer: Rect) = inner.left >= outer.left - LAYOUT_EPS_DP &&
    inner.top >= outer.top - LAYOUT_EPS_DP && inner.right <= outer.right + LAYOUT_EPS_DP &&
    inner.bottom <= outer.bottom + LAYOUT_EPS_DP

/** Clipping is detected by comparing clipped semantics bounds against measured layout size and position. */
private fun fullBounds(node: SemanticsNode): Rect? {
    val clipped = node.boundsInRoot
    val origin = node.positionInRoot
    if (clipped.isEmpty || abs(clipped.left - origin.x) > LAYOUT_EPS_DP ||
        abs(clipped.top - origin.y) > LAYOUT_EPS_DP ||
        abs(clipped.width - node.size.width) > LAYOUT_EPS_DP || abs(clipped.height - node.size.height) > LAYOUT_EPS_DP) return null
    return clipped
}

private fun isSmall(r: Rect) = r.width < 47.5f || r.height < 47.5f
private fun overlaps(a: Rect, b: Rect) = minOf(a.right,b.right) - maxOf(a.left,b.left) > LAYOUT_EPS_DP &&
    minOf(a.bottom,b.bottom) - maxOf(a.top,b.top) > LAYOUT_EPS_DP

private fun minGap(a: Rect, b: Rect): Float? {
    val x = maxOf(b.left - a.right, a.left - b.right)
    val y = maxOf(b.top - a.bottom, a.top - b.bottom)
    return if (x > 0 && y > 0) null else maxOf(0f, x, y)
}

private data class TextPeer(val id: Int, val group: Int, val ancestors: List<Int>, val fullyVisible: Boolean,
    val decorative: Boolean, val lines: List<Rect>)
private data class PeerResult(val overlap: Boolean, val gapDp: Float)

private fun compareTextPeers(a: TextPeer, b: TextPeer): PeerResult? {
    if (!a.fullyVisible || !b.fullyVisible || a.decorative || b.decorative || a.group != b.group ||
        a.id == b.id || a.id in b.ancestors || b.id in a.ancestors) return null
    val pairs = a.lines.flatMap { first -> b.lines.map { second -> first to second } }
    val anyOverlap = pairs.any { (first, second) -> overlaps(first, second) }
    val gap = pairs.mapNotNull { (first, second) -> minGap(first, second) }.minOrNull() ?: 0f
    return PeerResult(anyOverlap, gap)
}
