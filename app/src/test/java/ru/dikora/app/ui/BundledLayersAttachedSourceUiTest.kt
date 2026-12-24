package ru.dikora.app.ui

import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToKeyAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mapsforge.map.android.view.MapView
import org.mapsforge.map.layer.renderer.TileRendererLayer
import org.mapsforge.map.reader.MapFile
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.BuildConfig
import ru.dikora.app.data.InternalPlacePhotoStorage
import ru.dikora.app.data.LocalPlaceRepository
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.PlaceVisitStore
import ru.dikora.app.data.map.BundledChukotkaPilot
import ru.dikora.app.data.map.OfflineMapCatalog
import ru.dikora.app.ui.screens.PlacesScreen
import ru.dikora.app.ui.theme.DikoraTheme
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption
import java.security.MessageDigest
import kotlin.math.abs

/**
 * A real provider / mounted-layer prerequisite, not a render, touch, or catalog-import test.
 * Only the Layers dialog's current-source line is under contract.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w480dp-h1050dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BundledLayersAttachedSourceUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun layersReportsAttachedAnadyrInsteadOfParentCatalogPrompt() {
        val context = compose.activity.applicationContext
        val sample = BundledChukotkaPilot.Sample.ANADYR
        val prefs = context.getSharedPreferences("map_network", 0)
        val catalog = OfflineMapCatalog(context)
        val fixture = context.cacheDir.resolve("dv-chukotka-pilot").resolve(sample.filename)
        val networkBefore = prefs.all.toMap()
        val catalogBefore = prerequisite("CLEAN_FIXTURE") {
            check(BuildConfig.DEBUG && BuildConfig.APPLICATION_ID == "ru.dikora.app.acceptancepilot")
            check(sample.id == "anadyr" && sample.bytes == BYTES && sample.sha256 == SHA)
            check(networkBefore.isEmpty() && !Files.exists(fixture.toPath(), LinkOption.NOFOLLOW_LINKS))
            runBlocking { catalog.snapshot() }.also {
                check(it.entries.isEmpty() && it.requestedActiveMapId == null && it.activeMap == null)
            }
        }
        prerequisite("STARTER_OVERVIEW") {
            compose.setContent {
                DikoraTheme(darkTheme = false) {
                    // Do not supply fake availability or override either provider.
                    PlacesScreen(
                        repository = LocalPlaceRepository(LocalStore(context), InternalPlacePhotoStorage(context)),
                        historySource = { flowOf(emptyList()) },
                        placeVisitStore = PlaceVisitStore(context),
                        onOpenOuting = {},
                        networkMapsEnabled = false,
                        homeRegionId = "RU-CHU",
                    )
                }
            }
            val overview = hasText("Обзор · не для навигации · Natural Earth")
            compose.waitUntil(10_000) { count(overview) == 1 }
            check(attached(sample) == null)
        }
        prerequisite("SELECT_SAMPLE_ACTION") {
            val offer = hasText("Дороги: Анадырь") and hasClickAction()
            compose.waitUntil(10_000) { count(offer) == 1 }
            compose.onNode(offer).performScrollTo().assertIsDisplayed()
            clickSemanticsOnce(offer)
        }

        val toolbar = hasContentDescription("Слои карты") and hasClickAction()
        val inDialog = hasAnyAncestor(isDialog())
        val heading = inDialog and hasText("Доступные слои")
        val before = prerequisite("ATTACHED_BEFORE") {
            // Return to index zero before measuring; no scroll between the before/after attachment proofs.
            val list = hasScrollToKeyAction()
            compose.waitUntil(10_000) { count(list) == 1 }
            compose.onNode(list).performScrollToIndex(0)
            try {
                compose.waitUntil(10_000) { count(toolbar) == 1 && attached(sample) != null }
            } catch (timeout: androidx.compose.ui.test.ComposeTimeoutException) {
                val toolbarCount = count(toolbar)
                val attachedNow = attached(sample) != null
                val viewCount = compose.runOnUiThread {
                    var n = 0
                    fun walk(v: View) {
                        if (v is org.mapsforge.map.view.MapView && v.isAttachedToWindow && v.isShown && v.width > 0 && v.height > 0) n++
                        if (v is android.view.ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
                    }
                    walk(compose.activity.window.decorView)
                    n
                }
                throw AssertionError(
                    "ATTACHED_BEFORE timeout: toolbarCount=$toolbarCount attached=$attachedNow visibleMapViews=$viewCount",
                    timeout,
                )
            }
            compose.onNode(toolbar).assertIsDisplayed()
            check(count(heading) == 0 && pinnedCache(fixture))
            checkNotNull(attached(sample))
        }
        prerequisite("LAYERS_DIALOG_ACTION") {
            clickSemanticsOnce(toolbar)
            compose.waitUntil(10_000) { count(heading) == 1 }
            compose.onNode(heading).assertIsDisplayed()
        }

        val sourceRow = inDialog and SemanticsMatcher("current source, not a configured-source row") { node ->
            currentSourceLines(node).isNotEmpty()
        }
        val source = prerequisite("CURRENT_SOURCE_ROW") {
            // Do not merge away duplicate text nodes or take a row from another dialog.
            check(compose.onAllNodes(isDialog(), useUnmergedTree = true).fetchSemanticsNodes().size == 1)
            val rows = compose.onAllNodes(sourceRow, useUnmergedTree = true).fetchSemanticsNodes()
            val line = currentSourceLines(rows.single()).single()
            compose.onNode(sourceRow, useUnmergedTree = true).assertIsDisplayed()
            line
        }
        prerequisite("ATTACHED_AFTER") {
            val after = checkNotNull(attached(sample))
            check(before.view === after.view && before.layer === after.layer && before.store === after.store)
            check(pinnedCache(fixture))
        }
        prerequisite("NO_CONSENT_OR_IMPORT_CHANGE") {
            check(networkBefore == prefs.all.toMap())
            check(catalogBefore == runBlocking { catalog.snapshot() })
        }

        // Do not inspect other dialog rows for the import prompt. The configured
        // installed-map slot may legitimately remain unset while the pilot owns the current source.
        val expectedTitle = source.contains(sample.title)
        val expectedCredit = source.contains(BundledChukotkaPilot.ATTRIBUTION)
        val exactParentPrompt = source == BASELINE_PARENT_SOURCE
        val exact = source == "$SOURCE Офлайн-пилот · ${sample.title} · ${BundledChukotkaPilot.ATTRIBUTION}"
        val outcome = if (exact) "PASS_CURRENT_SOURCE" else "FAIL_CURRENT_SOURCE"
        val proof = "$PREFIX outcome=$outcome mounted_before=1 mounted_after_same=1 " +
            "current_row=1 exact_current=${bit(exact)} anadyr=${bit(expectedTitle)} osm_credit=${bit(expectedCredit)} " +
            "exact_parent_import=${bit(exactParentPrompt)} network_unchanged=1 catalog_unchanged=1"
        if (outcome != "PASS_CURRENT_SOURCE") throw AssertionError(proof)
        println(proof)
    }

    private fun currentSourceLines(node: SemanticsNode): List<String> =
        if (SemanticsProperties.Text in node.config) node.config[SemanticsProperties.Text].map { it.text }
            .filter { it.startsWith(SOURCE) } else emptyList()

    private fun clickSemanticsOnce(target: SemanticsMatcher) {
        var handled = false
        compose.onNode(target).performSemanticsAction(SemanticsActions.OnClick) { handled = it() }
        check(handled)
    }

    private fun count(matcher: SemanticsMatcher): Int = compose.onAllNodes(matcher).fetchSemanticsNodes().size

    private class Attachment(val view: MapView, val layer: TileRendererLayer, val store: MapFile)

    private fun attached(sample: BundledChukotkaPilot.Sample): Attachment? = compose.runOnUiThread {
        val views = ArrayList<MapView>()
        fun walk(v: View) {
            if (v is MapView && v.isAttachedToWindow && v.isShown && v.width > 0 && v.height > 0) views.add(v)
            if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
        }
        walk(compose.activity.window.decorView)
        val view = views.singleOrNull() ?: return@runOnUiThread null
        val layer = view.layerManager.layers.filterIsInstance<TileRendererLayer>().singleOrNull()
            ?: return@runOnUiThread null
        if (!layer.isVisible) return@runOnUiThread null
        val store = layer.mapDataStore as? MapFile ?: return@runOnUiThread null
        val bounds = store.boundingBox()
        val expected = sample.bounds
        val position = view.model.mapViewPosition.mapPosition ?: return@runOnUiThread null
        if (store.mapFileInfo.fileSize != BYTES.toLong() || !near(bounds.minLatitude, expected.south) ||
            !near(bounds.minLongitude, expected.west) || !near(bounds.maxLatitude, expected.north) ||
            !near(bounds.maxLongitude, expected.east) || position.zoomLevel.toInt() != 16 ||
            !near(position.latLong.latitude, sample.center.latitude) ||
            !near(position.latLong.longitude, sample.center.longitude)) return@runOnUiThread null
        Attachment(view, layer, store)
    }

    private fun pinnedCache(file: File): Boolean {
        if (!Files.isRegularFile(file.toPath(), LinkOption.NOFOLLOW_LINKS) || file.length() != BYTES.toLong())
            return false
        val data = file.inputStream().use { it.readNBytes(BYTES + 1) }
        return data.size == BYTES && MessageDigest.getInstance("SHA-256").digest(data)
            .joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') } == SHA
    }

    private fun near(a: Double, b: Double): Boolean = abs(a - b) < 0.00001
    private fun bit(value: Boolean): Int = if (value) 1 else 0

    private inline fun <T> prerequisite(phase: String, action: () -> T): T = try {
        action()
    } catch (_: AssertionError) {
        throw AssertionError("$PREFIX outcome=BLOCKED phase=$phase")
    } catch (_: Exception) {
        throw AssertionError("$PREFIX outcome=BLOCKED phase=$phase")
    }

    private companion object {
        const val PREFIX = "DV_BUNDLED_LAYERS_ATTACHED_SOURCE_V2"
        const val SOURCE = "Источник:"
        // Exact legacy display for a clean catalog, not a match on part of the wording.
        const val BASELINE_PARENT_SOURCE = "$SOURCE Сначала импортируйте, проверьте и активируйте локальный файл Mapsforge .map."
        const val BYTES = 39353
        const val SHA = "b9f78fa3b7d7a6dd7e72f1d4af9675949fbba0288dfd132cd24d219046438ecc"
    }
}
