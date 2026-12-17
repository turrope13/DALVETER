package ru.dikora.app.ui.map

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import java.io.DataOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.mapsforge.map.android.view.MapView
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.map.OfflineMapCatalogEntry
import ru.dikora.app.data.map.OfflineMapState
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w480dp-h800dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MapsforgeRendererLifetimeTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    @get:Rule val scratch = TemporaryFolder()

    @Test fun activatingAndSwitchingOfflineMapsLeavesTheirMountedScaleBarDrawable() {
        val chosen = mutableStateOf<MapsforgeBasemapProvider?>(null)
        val first = provider("synthetic-a")
        val second = provider("synthetic-b")
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                Box(Modifier.size(320.dp)) {
                    val provider: MapBasemapProvider? = chosen.value
                    if (provider != null) provider.Content(
                        request = MapViewRequest(emptyList()),
                        modifier = Modifier,
                        onPlaceSelected = {},
                        onViewportChanged = {},
                        onRendererError = {}
                    )
                }
            }
        }
        compose.runOnIdle { chosen.value = first }
        compose.waitForIdle()
        val firstView = compose.runOnIdle { findAndDrawVisibleScale() }
        compose.runOnIdle { chosen.value = second }
        compose.waitForIdle()
        compose.runOnIdle { assertNotSame(firstView, findAndDrawVisibleScale()) }
        compose.runOnIdle { chosen.value = null }
        compose.waitForIdle()
    }

    private fun findAndDrawVisibleScale(): MapView {
        val view = requireNotNull(findMapView(compose.activity.window.decorView)) { "No mounted Mapsforge MapView" }
        assertTrue("Mapsforge scale should stay visible while the view is mounted", view.mapScaleBar.isVisible)
        val frame = Bitmap.createBitmap(320, 320, Bitmap.Config.ARGB_8888)
        try {
            view.draw(Canvas(frame))
        } finally {
            frame.recycle()
        }
        return view
    }

    private fun findMapView(view: View): MapView? {
        if (view is MapView) return view
        if (view is ViewGroup) repeat(view.childCount) { i ->
            findMapView(view.getChildAt(i))?.let { return it }
        }
        return null
    }

    /** Complete minimal empty v5 subfile; no geographical data, source metadata or external input. */
    private fun provider(id: String): MapsforgeBasemapProvider {
        val file: File = scratch.newFile("$id.map")
        DataOutputStream(file.outputStream()).use { out ->
            out.write("mapsforge binary OSM".toByteArray(StandardCharsets.US_ASCII))
            out.writeInt(72) // Bytes following this length field through the header end.
            out.writeInt(5)
            out.writeLong(104)
            out.writeLong(1_600_000_000_000)
            for (value in listOf(0, 0, 1_000_000, 1_000_000)) out.writeInt(value)
            out.writeShort(256)
            out.writeByte(8); out.write("Mercator".toByteArray(StandardCharsets.US_ASCII))
            out.writeByte(0)
            out.writeShort(0); out.writeShort(0)
            out.writeByte(1)
            out.write(byteArrayOf(0, 0, 0))
            out.writeLong(96); out.writeLong(8)
            out.write(byteArrayOf(0, 0, 0, 0, 5, 0, 0, 0))
        }
        check(file.length() == 104L)
        return MapsforgeBasemapProvider(
            OfflineMapCatalogEntry(id, "$id.map", file.length(), "", 0, OfflineMapState.RENDER_VERIFIED),
            file
        )
    }
}
