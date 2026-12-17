package ru.dikora.app.data.map

import android.content.Context
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import ru.dikora.app.data.PlaceCoordinates

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RouteJsonEncodingTest {
    private val context = RuntimeEnvironment.getApplication()
    private val source = RouteStore(context.getSharedPreferences("route-bom-source", Context.MODE_PRIVATE))
    private val target = RouteStore(context.getSharedPreferences("route-bom-target", Context.MODE_PRIVATE))
    private val bom = byteArrayOf(0xef.toByte(), 0xbb.toByte(), 0xbf.toByte())
    private val route = SavedRoute("route", "Лес 🧭", listOf(RouteStop("s", "Ручей", PlaceCoordinates(53.0, 40.0))), false)

    @Test fun editorSignatureKeepsExportPreviewAndAdditiveImportCompatible() {
        source.save(route).getOrThrow()
        val clean = source.exportRouteTransferSnapshot().getOrThrow().toString().toByteArray()
        val selected = bom + clean
        val before = selected.copyOf()
        val parsed = decodeRouteImportSnapshot(selected)
        assertEquals(1, target.previewImport(parsed).getOrThrow().newRoutes)
        assertTrue(target.load().getOrThrow().isEmpty())
        target.mergeImport(parsed, emptySet()).getOrThrow()
        assertEquals(listOf(route), target.load().getOrThrow())
        assertArrayEquals(before, selected)
    }

    @Test fun malformedBytesTellUserToResaveAsUtf8WithoutChangingStoredRoutes() {
        target.save(route).getOrThrow()
        val rejected = runCatching { decodeRouteImportSnapshot(bom + byteArrayOf(0xc3.toByte(), 0x28)) }.exceptionOrNull()
        assertTrue(rejected?.message.orEmpty().contains("UTF-8"))
        assertEquals(listOf(route), target.load().getOrThrow())
    }

    @Test fun aSignatureDoesNotBypassDuplicateKeysOrPermitSecondSignature() {
        val duplicate = """{"schemaVersion":1,"schemaVersion":1,"library":{"version":1,"routes":[]},"planLinks":{}}""".toByteArray()
        val clean = """{"schemaVersion":1,"library":{"version":1,"routes":[]},"planLinks":{}}""".toByteArray()
        assertTrue(runCatching { decodeRouteImportSnapshot(bom + duplicate) }.isFailure)
        assertTrue(runCatching { decodeRouteImportSnapshot(bom + bom + clean) }.isFailure)
        assertTrue(target.load().getOrThrow().isEmpty())
    }
}
