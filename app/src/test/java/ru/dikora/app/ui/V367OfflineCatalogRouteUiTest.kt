package ru.dikora.app.ui

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.app.ActivityOptionsCompat
import java.io.File
import java.lang.reflect.Proxy
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.map.OfflineMapCatalog
import ru.dikora.app.data.map.OfflineMapState
import ru.dikora.app.ui.map.MapBasemapAvailability
import ru.dikora.app.ui.map.MapBasemapProvider
import ru.dikora.app.ui.map.V1FieldMapScreen
import ru.dikora.app.ui.theme.DikoraTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], qualifiers="w480dp-h1050dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class V367OfflineCatalogRouteUiTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val authority="dalveter.test.offline.maps"
    private val uri=Uri.parse("content://$authority/fixture")
    private val onlineCalls=AtomicInteger()

    private fun show(picker: Picker) {
        val online=Proxy.newProxyInstance(MapBasemapProvider::class.java.classLoader,
            arrayOf(MapBasemapProvider::class.java)) { proxy, method, args ->
            when(method.name) {
                "getAvailability" -> MapBasemapAvailability.Available("Synthetic online boundary", false)
                "Content" -> { onlineCalls.incrementAndGet(); null }
                "equals" -> proxy === args?.firstOrNull()
                "hashCode" -> System.identityHashCode(proxy)
                "toString" -> "Synthetic online boundary"
                else -> error("Unexpected provider method: ${method.name}")
            }
        } as MapBasemapProvider
        compose.setContent { CompositionLocalProvider(LocalActivityResultRegistryOwner provides picker) {
            DikoraTheme(darkTheme=false) { V1FieldMapScreen(onOpenGrounds={},onlineProvider=online) }
        } }
    }
    private fun openCatalog() {
        compose.onNodeWithTag("overview-viewport").assertExists()
        compose.onNodeWithTag("v1-offline-maps-open").assertExists("Offline catalog route absent").performScrollTo().performClick()
        compose.onNodeWithTag("v1-offline-catalog").assertExists()
        compose.waitUntil(20_000) { compose.onAllNodes(hasTestTag("v1-offline-import") and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
    }
    @Test fun realSafMapImportVerifiesWithoutAutoActivationAndDeactivationPreservesFile() {
        val ctx=compose.activity.applicationContext
        val catalog=OfflineMapCatalog(ctx)
        val prefs=ctx.getSharedPreferences("map_network",Context.MODE_PRIVATE)
        val oldPrefs=prefs.all.toMap()
        prefs.edit().putBoolean("enabled",true).commit()
        val prefsBefore=prefs.all.toMap()
        assertTrue(runBlocking { catalog.snapshot().entries.isEmpty() })
        val picker=Picker();show(picker);openCatalog()
        val bytes=ctx.assets.open("map/chukotka-pilot/anadyr-roads-pilot.map").use{it.readBytes()}
        assertEquals(39353,bytes.size)
        assertEquals("b9f78fa3b7d7a6dd7e72f1d4af9675949fbba0288dfd132cd24d219046438ecc",
            MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(it.toInt() and 255)})
        val file=File(ctx.cacheDir,"offline-saf-fixture.map").apply{writeBytes(bytes)}
        Robolectric.setupContentProvider(FixtureProvider::class.java,authority).file=file
        try {
            compose.onNodeWithTag("v1-offline-import").performScrollTo().performClick()
            compose.runOnIdle{picker.deliver(uri)}
            compose.waitUntil(20_000) { compose.onAllNodes(hasText("Активировать") and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
            val entry=runBlocking{catalog.snapshot()}.entries.single()
            assertTrue(entry.state in setOf(OfflineMapState.RENDERER_OPENED,OfflineMapState.RENDER_VERIFIED))
            assertNull(runBlocking{catalog.snapshot().requestedActiveMapId})
            compose.onNodeWithTag("v1-offline-activate-${entry.id}").performScrollTo().performClick()
            compose.waitUntil(10_000){compose.onAllNodesWithTag("v1-offline-active-${entry.id}").fetchSemanticsNodes().isNotEmpty()}
            assertEquals(entry.id,runBlocking{catalog.snapshot().requestedActiveMapId})
            compose.onNodeWithTag("v1-offline-deactivate").performScrollTo().performClick()
            compose.waitUntil(10_000){compose.onAllNodesWithTag("v1-offline-active-${entry.id}").fetchSemanticsNodes().isEmpty()}
            assertNull(runBlocking{catalog.snapshot().requestedActiveMapId})
            assertArrayEquals(bytes,runBlocking{catalog.fileFor(entry.id)}!!.readBytes())
            compose.onNodeWithTag("v1-offline-back").performScrollTo().performClick()
            compose.onNodeWithTag("overview-viewport").assertExists()
            assertEquals(0,onlineCalls.get()); assertEquals(prefsBefore,prefs.all)
        } finally {
            runBlocking { catalog.snapshot().entries.forEach{catalog.remove(it.id)} };file.delete()
            if(!oldPrefs.containsKey("enabled")) prefs.edit().remove("enabled").commit()
            else prefs.edit().putBoolean("enabled",oldPrefs["enabled"] as Boolean).commit()
        }
    }
    @Test fun cancelledPickerDoesNotMutateCatalogOrStartNetwork() {
        val ctx=compose.activity.applicationContext;val catalog=OfflineMapCatalog(ctx)
        val before=runBlocking{catalog.snapshot()};val picker=Picker();show(picker);openCatalog()
        compose.onNodeWithTag("v1-offline-import").performScrollTo().performClick()
        compose.runOnIdle{picker.deliver(null)}
        compose.onNodeWithText("Выбор файла отменён.").assertExists()
        assertEquals(before,runBlocking{catalog.snapshot()}); assertEquals(0,onlineCalls.get())
        compose.onNodeWithTag("v1-offline-import").assertIsEnabled()
    }
    class FixtureProvider: ContentProvider() {
        lateinit var file: File
        override fun onCreate()=true
        override fun getType(uri:Uri)="application/octet-stream"
        override fun query(uri:Uri,projection:Array<out String>?,selection:String?,selectionArgs:Array<out String>?,sortOrder:String?):Cursor {
            require(uri.lastPathSegment=="fixture")
            val cols=projection?.map{it}?.toTypedArray() ?: arrayOf(OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE)
            return MatrixCursor(cols).apply{addRow(cols.map{when(it){OpenableColumns.DISPLAY_NAME->"anadyr-test.map";OpenableColumns.SIZE->file.length();else->null}}.toTypedArray())}
        }
        override fun openFile(uri:Uri,mode:String):ParcelFileDescriptor { require(uri.lastPathSegment=="fixture" && mode=="r");return ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY) }
        override fun insert(uri:Uri,values:ContentValues?):Uri?=throw UnsupportedOperationException()
        override fun update(uri:Uri,values:ContentValues?,selection:String?,selectionArgs:Array<out String>?):Int=throw UnsupportedOperationException()
        override fun delete(uri:Uri,selection:String?,selectionArgs:Array<out String>?):Int=throw UnsupportedOperationException()
    }
    private class Picker:ActivityResultRegistry(),ActivityResultRegistryOwner {
        override val activityResultRegistry:ActivityResultRegistry get()=this
        private var request:Int?=null
        override fun <I,O> onLaunch(requestCode:Int,contract:ActivityResultContract<I,O>,input:I,options:ActivityOptionsCompat?){request=requestCode}
        fun deliver(uri:Uri?){val id=requireNotNull(request);request=null;check(dispatchResult(id,uri))}
    }
}
