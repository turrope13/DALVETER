package ru.dikora.app.ui

import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeTimeoutException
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
            // Keep every original prerequisite, timeout and ordering; collect only
            // sanitized counts/booleans when one fails. No second click or retry.
            var checkpoint = "LIST_WAIT"
            try {
                val list = hasScrollToKeyAction()
                compose.waitUntil(10_000) { count(list) == 1 }
                checkpoint = "LIST_SCROLL"
                compose.onNode(list).performScrollToIndex(0)
                checkpoint = "WAIT_ATTACHMENT"
                compose.waitUntil(10_000) { count(toolbar) == 1 && attached(sample) != null }
                checkpoint = "TOOLBAR_DISPLAY"
                compose.onNode(toolbar).assertIsDisplayed()
                checkpoint = "DIALOG_AND_CACHE"
                check(count(heading) == 0 && pinnedCache(fixture))
                checkpoint = "ATTACHMENT_FINAL"
                checkNotNull(attached(sample))
            } catch (failure: ComposeTimeoutException) {
                throw attachmentDiagnostic(checkpoint, failure, sample, toolbar, heading, fixture)
            } catch (failure: AssertionError) {
                throw attachmentDiagnostic(checkpoint, failure, sample, toolbar, heading, fixture)
            } catch (failure: Exception) {
                throw attachmentDiagnostic(checkpoint, failure, sample, toolbar, heading, fixture)
            }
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

    // Repeat the exact attachment predicates only after failure, with safe facts.
    private fun attachmentProbe(sample: BundledChukotkaPilot.Sample): String = compose.runOnUiThread {
        val views = ArrayList<MapView>()
        var allMapViews = 0
        var attachedMapViews = 0
        fun walk(v: View) {
            if (v is MapView) {
                allMapViews++
                if (v.isAttachedToWindow) attachedMapViews++
                if (v.isAttachedToWindow && v.isShown && v.width > 0 && v.height > 0) views.add(v)
            }
            if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
        }
        walk(compose.activity.window.decorView)
        val counts = "all_map_views=$allMapViews attached_map_views=$attachedMapViews visible_map_views=${views.size}"
        val view = views.singleOrNull() ?: return@runOnUiThread "$counts reason=VIEW_COUNT"
        val layers = view.layerManager.layers.filterIsInstance<TileRendererLayer>()
        val layerCount = "$counts renderer_layers=${layers.size}"
        val layer = layers.singleOrNull() ?: return@runOnUiThread "$layerCount reason=LAYER_COUNT"
        if (!layer.isVisible) return@runOnUiThread "$layerCount reason=LAYER_HIDDEN"
        val store = layer.mapDataStore as? MapFile ?: return@runOnUiThread "$layerCount reason=STORE_TYPE"
        val bounds = store.boundingBox()
        val expected = sample.bounds
        val position = view.model.mapViewPosition.mapPosition
            ?: return@runOnUiThread "$layerCount reason=NO_POSITION"
        val sizeMatches = store.mapFileInfo.fileSize == BYTES.toLong()
        val boundsMatch = near(bounds.minLatitude, expected.south) && near(bounds.minLongitude, expected.west) &&
            near(bounds.maxLatitude, expected.north) && near(bounds.maxLongitude, expected.east)
        val zoomMatches = position.zoomLevel.toInt() == 16
        val latitudeMatches = near(position.latLong.latitude, sample.center.latitude)
        val longitudeMatches = near(position.latLong.longitude, sample.center.longitude)
        val flags = "$layerCount file_size=${bit(sizeMatches)} bounds=${bit(boundsMatch)} " +
            "zoom=${bit(zoomMatches)} latitude=${bit(latitudeMatches)} longitude=${bit(longitudeMatches)}"
        if (!sizeMatches || !boundsMatch || !zoomMatches || !latitudeMatches || !longitudeMatches) {
            return@runOnUiThread "$flags reason=METADATA_OR_CAMERA"
        }
        "$flags reason=ATTACHED"
    }

    // Never propagate arbitrary exception text (paths/semantics may hold private details).
    // These fixed fields retain the failed checkpoint and exact original exception type.
    private class DiagnosticFailure(val facts: String) : AssertionError(facts)

    private fun <T> safeFact(action: () -> T): String = try {
        action().toString()
    } catch (failure: ComposeTimeoutException) {
        "unavailable_${failure.javaClass.simpleName}"
    } catch (failure: AssertionError) {
        "unavailable_${failure.javaClass.simpleName}"
    } catch (failure: Exception) {
        "unavailable_${failure.javaClass.simpleName}"
    }

    private fun attachmentDiagnostic(
        checkpoint: String,
        cause: Throwable,
        sample: BundledChukotkaPilot.Sample,
        toolbar: SemanticsMatcher,
        heading: SemanticsMatcher,
        fixture: File,
    ): DiagnosticFailure {
        val semanticNodes = try {
            compose.onAllNodes(SemanticsMatcher("diagnostic visible tree") { true }).fetchSemanticsNodes()
        } catch (_: ComposeTimeoutException) {
            null
        } catch (_: AssertionError) {
            null
        } catch (_: Exception) {
            null
        }
        fun diagnosticCount(matcher: SemanticsMatcher): String =
            semanticNodes?.count(matcher::matches)?.toString() ?: "unavailable_SemanticsSnapshot"
        val fields = listOf(
            "checkpoint=$checkpoint",
            "cause_type=${cause.javaClass.simpleName}",
            "list_count=${diagnosticCount(hasScrollToKeyAction())}",
            "toolbar_count=${diagnosticCount(toolbar)}",
            "dialog_heading_count=${diagnosticCount(heading)}",
            "overview_count=${diagnosticCount(hasText("Обзор · не для навигации · Natural Earth"))}",
            "offer_count=${diagnosticCount(hasText("Дороги: Анадырь") and hasClickAction())}",
            "preview_title_count=${diagnosticCount(hasText("${sample.title} · дороги на тестовом участке"))}",
            "opening_count=${diagnosticCount(hasText("Открываем подробный слой…"))}",
            "unavailable_count=${diagnosticCount(hasText("Подробный слой недоступен"))}",
            "return_count=${diagnosticCount(hasText("Вернуться к обзорной карте") and hasClickAction())}",
            "cache_pinned=${safeFact { bit(pinnedCache(fixture)) }}",
            safeFact { attachmentProbe(sample) }.let { if (it.startsWith("unavailable_")) "attachment_probe=$it" else it },
        )
        return DiagnosticFailure(fields.joinToString(" "))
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
    } catch (failure: DiagnosticFailure) {
        throw AssertionError("$PREFIX outcome=BLOCKED phase=$phase ${failure.facts}")
    } catch (failure: ComposeTimeoutException) {
        throw AssertionError("$PREFIX outcome=BLOCKED phase=$phase cause_type=${failure.javaClass.simpleName}")
    } catch (failure: AssertionError) {
        throw AssertionError("$PREFIX outcome=BLOCKED phase=$phase cause_type=${failure.javaClass.simpleName}")
    } catch (failure: Exception) {
        throw AssertionError("$PREFIX outcome=BLOCKED phase=$phase cause_type=${failure.javaClass.simpleName}")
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
