package ru.dikora.app.ui.map

import android.app.Application
import android.Manifest
import android.content.pm.PackageManager
import android.net.http.HttpResponseCache
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Implements
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Resetter
import android.database.sqlite.SQLiteDatabase
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode
import ru.dikora.app.data.PlaceCoordinates
import ru.dikora.app.ui.theme.DikoraTheme
import java.io.*
import java.lang.reflect.Proxy
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.Collections
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

// Natural Earth public domain, general overview only. Test resources are not shipped in the APK.
private const val SIZE = 3186688L
private const val SHA = "e57cccee65c6609ff2882a37b3da9945cba87b8db0e8b1325e47945fcaa8b1d9"
private val gate = AtomicBoolean(false)
private fun ByteArray.hex() = joinToString("") { (it.toInt() and 255).toString(16).padStart(2,'0') }
private fun fileHash(file: File): String {
    val digest=MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input -> val buf=ByteArray(32768); while(true){val n=input.read(buf);if(n<0)break;require(n>0);digest.update(buf,0,n)} }
    return digest.digest().hex()
}
private suspend fun copyPinned(input: InputStream, dir: File): File = input.use { source ->
    require(dir.isDirectory && dir.canonicalFile == dir.absoluteFile && !Files.isSymbolicLink(dir.toPath()))
    require(dir.usableSpace >= SIZE + 1048576L)
    val part=File(dir,"c005.part"); val target=File(dir,"c005.mbtiles")
    require(listOf(part,target,File(dir,"c005.mbtiles-wal"),File(dir,"c005.mbtiles-shm"),File(dir,"c005.mbtiles-journal")).none { Files.exists(it.toPath(),java.nio.file.LinkOption.NOFOLLOW_LINKS) })
    // Ownership is established by createNewFile before cleanup or mutation.
    require(part.createNewFile())
    var moved=false
    try {
        val digest=MessageDigest.getInstance("SHA-256");var total=0L
        FileOutputStream(part).use { out -> val buf=ByteArray(32768);while(true){currentCoroutineContext().ensureActive();val n=source.read(buf);if(n<0)break;require(n>0);total+=n;require(total<=SIZE);digest.update(buf,0,n);out.write(buf,0,n)};require(total==SIZE);require(digest.digest().hex()==SHA);out.fd.sync() }
        currentCoroutineContext().ensureActive()
        require(!Files.exists(target.toPath(),java.nio.file.LinkOption.NOFOLLOW_LINKS))
        Files.move(part.toPath(),target.toPath(),StandardCopyOption.ATOMIC_MOVE);moved=true
        require(target.length()==SIZE && fileHash(target)==SHA)
        val signature=ByteArray(16);DataInputStream(target.inputStream()).use{it.readFully(signature)}
        require(signature.contentEquals("SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)))
        target
    }catch(t:Throwable){part.delete();if(moved)target.delete();throw t}
}
private fun verify(db:SQLiteDatabase):MbTilesReader {
    require(db.isReadOnly)
    db.rawQuery("PRAGMA quick_check",null).use{require(it.moveToFirst()&&it.getString(0)=="ok"&&!it.moveToNext())}
    fun meta(key:String)=db.rawQuery(RasterSql.META,arrayOf(key)).use{require(it.moveToFirst()&&!it.isNull(0));val value=it.getString(0);require(!it.moveToNext());value}
    require(meta("format")=="png" && meta("scheme")=="tms")
    db.rawQuery("SELECT zoom_level,count(*),count(DISTINCT tile_column||':'||tile_row) FROM tiles GROUP BY zoom_level ORDER BY zoom_level",null).use{ c-> for(z in 0..5){require(c.moveToNext()&&c.getInt(0)==z&&c.getLong(1)==(1L shl (2*z))&&c.getLong(1)==c.getLong(2))};require(!c.moveToNext()) }
    db.rawQuery("SELECT count(*) FROM tiles WHERE typeof(zoom_level)!='integer' OR zoom_level NOT BETWEEN 0 AND 5 OR typeof(tile_column)!='integer' OR typeof(tile_row)!='integer' OR tile_column NOT BETWEEN 0 AND (1 << zoom_level)-1 OR tile_row NOT BETWEEN 0 AND (1 << zoom_level)-1 OR typeof(tile_data)!='blob' OR length(tile_data) NOT BETWEEN 1 AND 15157",null).use{require(it.moveToFirst()&&it.getLong(0)==0L)}
    return MbTilesReader(db).also{require(it.levels==(0..5).toList());require(it.credit.contains("Natural Earth",ignoreCase=true))}
}
private fun openDb(file:File)=SQLiteDatabase.openDatabase(file.path,null,SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS,android.database.DatabaseErrorHandler{})
private object BlockedProvider:MapBasemapProvider {
    override val availability=MapBasemapAvailability.Unavailable("Тест: сеть заблокирована")
    @Composable override fun Content(request:MapViewRequest,modifier:Modifier,onPlaceSelected:(String)->Unit,onMeasureTap:(PlaceCoordinates)->Unit,onViewportChanged:(MapViewport)->Unit,onRendererError:(String)->Unit){error("Online provider must not be used by fixture")}
}
private data class View(val reader:MbTilesReader,val center:OnlineMapProjection.Location,val zoom:Int)
@Composable private fun OverviewFixture(dir:File, source:()->InputStream, opens:AtomicInteger, active:AtomicInteger, onlineProvider:MapBasemapProvider=BlockedProvider){
    var ticket by remember{mutableStateOf<Int?>(null)}; var epoch by remember{mutableIntStateOf(0)}; var view by remember{mutableStateOf<View?>(null)}; var failed by remember{mutableStateOf(false)}
    fun close(){view=null; ticket=null}
    BackHandler(enabled=ticket!=null){close()}
    LaunchedEffect(ticket){
        val id=ticket?:return@LaunchedEffect
        try {
            withContext(Dispatchers.IO){
                check(gate.compareAndSet(false,true)); active.incrementAndGet()
                try {
                    opens.incrementAndGet(); val file=copyPinned(source(),dir)
                    try {
                        openDb(file).use{db -> val reader=verify(db); val center=OnlineMapProjection.Location(61.0,96.0); val startTile=OnlineTileCoordinates.fromLocation(center.latitude,center.longitude,3)
                            decodeRasterTile(reader.load(startTile)).recycle(); currentCoroutineContext().ensureActive()
                            withContext(Dispatchers.Main){if(ticket!=id)throw CancellationException();view=View(reader,center,3)}; awaitCancellation()
                        }
                    } finally {file.delete()}
                } finally {active.decrementAndGet();gate.set(false)}
            }
        } catch(c:CancellationException){throw c} catch(e:Exception){if(ticket==id){failed=true;close()}}
    }
    Column(Modifier.fillMaxSize()){
        if(ticket==null){
            if(failed)Text("Расширенный обзор недоступен. Обычная карта сохранена.",Modifier.testTag("c005-error"))
            OutlinedButton(onClick={if(ticket==null&&!gate.get()){failed=false;view=null;ticket=++epoch}},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).testTag("c005-open")){Text("Расширенный обзор")}
            Box(Modifier.weight(1f)){V1FieldMapScreen(onOpenGrounds={},onlineProvider=onlineProvider)}
        }else{
            Text("Natural Earth · общественное достояние · 1:50 млн · не для навигации"); Text("Нет дорог, троп и границ. www.naturalearthdata.com/about/terms-of-use/")
            TextButton(onClick=::close,modifier=Modifier.heightIn(min=48.dp).testTag("c005-close")){Text("К обычной карте")}
            val session=view
            if(session==null)LinearProgressIndicator(Modifier.fillMaxWidth()) else key(session){var center by remember{mutableStateOf(session.center)};var zoom by remember{mutableIntStateOf(session.zoom)}
                Box(Modifier.weight(1f).fillMaxWidth().testTag("c005-local")){OnlineRasterSurface(center.latitude,center.longitude,zoom,Modifier.fillMaxSize(),points=emptyList(),userPosition=null,local=session.reader,onZoomChanged={zoom=it.coerceIn(0,5)},onCenterChanged={lat,lon->center=OnlineMapProjection.Location(lat,lon)})}
            }
        }
    }
}
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=Application::class,qualifiers="w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class C005OverviewFixtureTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    @get:Rule val folder=TemporaryFolder()
    private fun source():InputStream {
        // Split solely for transport. The copy validates the exact concatenated original.
        val inputs=mutableListOf<InputStream>()
        try { for(i in 0..5)inputs+=requireNotNull(javaClass.getResourceAsStream("/c005/C004-overview.part-${i.toString().padStart(2,'0')}")); return SequenceInputStream(Collections.enumeration(inputs)) }
        catch(t:Throwable){inputs.forEach{runCatching{it.close()}};throw t}
    }
    @Test fun exactPinnedCopyReadOnlySQLiteAndAndroidDecoder()=runBlocking {
        val dir=folder.newFolder().canonicalFile
        val file=copyPinned(source(),dir)
        try {
            assertEquals(SIZE,file.length());assertEquals(SHA,fileHash(file))
            openDb(file).use{db -> val reader=verify(db);assertTrue(db.isReadOnly);assertTrue(runCatching{db.execSQL("CREATE TABLE fixture_write(x INTEGER)")}.isFailure)
                for(z in 0..5){val edge=(1 shl z)-1;for(tile in setOf(OnlineTileCoordinates(z,0,0),OnlineTileCoordinates(z,edge,edge))){val image=decodeRasterTile(reader.load(tile));try{assertEquals(256,image.width);assertEquals(256,image.height)}finally{image.recycle()}}}
                assertEquals(5,nextRasterLevel(5,true,reader.levels));assertEquals(0,nextRasterLevel(0,false,reader.levels));assertTrue(runCatching{reader.load(OnlineTileCoordinates(6,0,0))}.exceptionOrNull() is OnlineTileMissingException)
            }; assertEquals(SHA,fileHash(file))
        }finally{assertTrue(file.delete())};assertTrue(dir.listFiles().orEmpty().isEmpty())
    }
    @Test fun starterThenExplicitLocalViewBackAndCleanup() {
        val dir=folder.newFolder().canonicalFile;val opens=AtomicInteger();val active=AtomicInteger()
        compose.setContent{DikoraTheme(darkTheme=false){OverviewFixture(dir,::source,opens,active)}}
        compose.onNodeWithContentDescription("Обзор Северной Евразии").assertIsDisplayed();assertEquals(0,opens.get());assertEquals(0,active.get())
        compose.onNodeWithTag("c005-open").assertHeightIsAtLeast(48.dp).performClick()
        compose.waitUntil(20_000){compose.onAllNodesWithTag("c005-local").fetchSemanticsNodes().isNotEmpty()};assertEquals(1,opens.get());assertEquals(1,active.get())
        compose.onNodeWithContentDescription("Офлайн-карта MBTiles. Масштаб 3. Сохранённых точек в слое: 0").assertIsDisplayed()
        compose.onNodeWithText("Natural Earth · общественное достояние · 1:50 млн · не для навигации").assertIsDisplayed()
        repeat(2){compose.onNodeWithContentDescription("Приблизить карту").performClick()}
        compose.onNodeWithContentDescription("Офлайн-карта MBTiles. Масштаб 5. Сохранённых точек в слое: 0").assertIsDisplayed();compose.onNodeWithContentDescription("Приблизить карту").assertIsNotEnabled()
        compose.runOnIdle{compose.activity.onBackPressedDispatcher.onBackPressed()};compose.onNodeWithContentDescription("Обзор Северной Евразии").assertIsDisplayed();compose.waitUntil(10_000){active.get()==0};assertTrue(dir.listFiles().orEmpty().isEmpty());assertEquals(1,opens.get())
        compose.onNodeWithTag("c005-open").performClick();compose.waitUntil(20_000){compose.onAllNodesWithTag("c005-local").fetchSemanticsNodes().isNotEmpty()};compose.onNodeWithTag("c005-close").performClick();compose.waitUntil(10_000){active.get()==0};assertEquals(2,opens.get());assertTrue(dir.listFiles().orEmpty().isEmpty())
    }
    @Test fun truncatedInputReturnsActualStarterNoPartialFileNoAutoRetry() {
        val dir=folder.newFolder().canonicalFile;val opens=AtomicInteger();val active=AtomicInteger()
        compose.setContent{DikoraTheme(darkTheme=false){OverviewFixture(dir,{ByteArrayInputStream(byteArrayOf(1,2,3))},opens,active)}}
        compose.onNodeWithTag("c005-open").performClick();compose.waitUntil(20_000){compose.onAllNodesWithTag("c005-error").fetchSemanticsNodes().isNotEmpty()};compose.onNodeWithContentDescription("Обзор Северной Евразии").assertIsDisplayed();compose.onNodeWithTag("c005-local").assertDoesNotExist();compose.waitUntil(10_000){active.get()==0};assertTrue(dir.listFiles().orEmpty().isEmpty());assertEquals(1,opens.get())
    }
}

// Append to the existing C005OverviewFixtureTest.kt in the same test-only file.
// Imports required (add with other imports):
// android.Manifest
// android.content.pm.PackageManager
// android.net.http.HttpResponseCache
// org.robolectric.RuntimeEnvironment
// org.robolectric.Shadows.shadowOf
// org.robolectric.annotation.Implements
// org.robolectric.annotation.Implementation
// org.robolectric.annotation.Resetter

/** The real OnlineTileClient checks this API before it can create any URL. */
@Implements(HttpResponseCache::class)
class C007RecordingHttpCacheProbe {
    companion object {
        val checks = AtomicInteger()
        val installs = AtomicInteger()
        @JvmStatic @Implementation
        protected fun getInstalled(): HttpResponseCache? {
            checks.incrementAndGet()
            throw IllegalStateException("C007 fixture blocks online cache before URL")
        }
        @JvmStatic @Implementation
        protected fun install(directory: File, maxSize: Long): HttpResponseCache {
            installs.incrementAndGet()
            throw IllegalStateException("C007 fixture blocks online cache install")
        }
        @JvmStatic @Resetter
        fun reset() { checks.set(0); installs.set(0) }
    }
}

/** Positive control for the V1 provider injection; no network implementation. */
private class C007RecordingProvider {
    val calls = AtomicInteger()
    val request = AtomicReference<MapViewRequest?>()
    val adapter: MapBasemapProvider =
        Proxy.newProxyInstance(MapBasemapProvider::class.java.classLoader, arrayOf(MapBasemapProvider::class.java)) { proxy, method, args ->
            when (method.name) {
                "getAvailability" -> MapBasemapAvailability.Available("C007 recording provider", false)
                "Content" -> {
                    request.set(args?.firstOrNull() as MapViewRequest)
                    calls.incrementAndGet()
                    null
                }
                "equals" -> proxy === args?.firstOrNull()
                "hashCode" -> System.identityHashCode(proxy)
                "toString" -> "C007 recording provider"
                else -> error("Unexpected provider method: ${method.name}")
            }
        } as MapBasemapProvider
}
@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [34], application = Application::class,
    qualifiers = "w390dp-h844dp-mdpi",
    shadows = [C007RecordingHttpCacheProbe::class],
)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class C007OverviewNoNetworkTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    @get:Rule val folder = TemporaryFolder()

    private fun source(): InputStream {
        val inputs = mutableListOf<InputStream>()
        try {
            for (i in 0..5) inputs += requireNotNull(javaClass.getResourceAsStream("/c005/C004-overview.part-${i.toString().padStart(2, '0')}"))
            return SequenceInputStream(Collections.enumeration(inputs))
        } catch (problem: Throwable) {
            inputs.forEach { runCatching { it.close() } }
            throw problem
        }
    }

    private fun denyPermissions() {
        val app = RuntimeEnvironment.getApplication()
        val permissions = arrayOf(Manifest.permission.INTERNET, Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        shadowOf(app).denyPermissions(*permissions)
        permissions.forEach { assertEquals(it, PackageManager.PERMISSION_DENIED, app.checkSelfPermission(it)) }
    }

    private fun assertDenied() {
        val app = RuntimeEnvironment.getApplication()
        listOf(Manifest.permission.INTERNET, Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            .forEach { assertEquals(it, PackageManager.PERMISSION_DENIED, app.checkSelfPermission(it)) }
    }

    private fun calibrateProbe() {
        C007RecordingHttpCacheProbe.reset()
        val client = OnlineTileClient(compose.activity.applicationContext)
        // Do not call load unless interception is independently demonstrated.
        assertEquals(1, C007RecordingHttpCacheProbe.checks.get())
        assertEquals(0, C007RecordingHttpCacheProbe.installs.get())
        val problem = runBlocking {
            runCatching { client.load(OnlineTileCoordinates(0, 0, 0)) }.exceptionOrNull()
        }
        assertTrue(problem is IllegalStateException)
        assertEquals("Кеш онлайн-карт недоступен", problem?.message)
        C007RecordingHttpCacheProbe.reset()
    }

    private fun assertNoOnlineBoundary() {
        assertEquals(0, C007RecordingHttpCacheProbe.checks.get())
        assertEquals(0, C007RecordingHttpCacheProbe.installs.get())
    }

    @Test fun firstOpenAndExplicitLocalOverviewWithDeniedPermissions() {
        denyPermissions()
        calibrateProbe()
        val app = compose.activity.applicationContext
        val prefs = app.getSharedPreferences("map_network", 0)
        val before = prefs.all.toMap()
        val cache = File(app.cacheDir, "online-map-http")
        val hadCache = cache.exists()
        val dir = folder.newFolder().canonicalFile
        val opens = AtomicInteger()
        val active = AtomicInteger()
        val provider = C007RecordingProvider()
        compose.setContent {
            DikoraTheme(darkTheme = false) { OverviewFixture(dir, ::source, opens, active, provider.adapter) }
        }
        compose.onNodeWithContentDescription("Обзор Северной Евразии").assertIsDisplayed()
        compose.onNodeWithText("Офлайн-обзор · Natural Earth · не для навигации").assertIsDisplayed()
        assertEquals(0, opens.get())
        assertEquals(0, provider.calls.get())
        assertNull(provider.request.get())
        assertNoOnlineBoundary()
        repeat(2) {
            compose.onNodeWithTag("c005-open").performClick()
            compose.waitUntil(20_000) { compose.onAllNodesWithTag("c005-local").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithContentDescription("Офлайн-карта MBTiles. Масштаб 3. Сохранённых точек в слое: 0").assertIsDisplayed()
            compose.onNodeWithContentDescription("Приблизить карту").performClick()
            compose.onNodeWithContentDescription("Офлайн-карта MBTiles. Масштаб 4. Сохранённых точек в слое: 0").assertIsDisplayed()
            assertNoOnlineBoundary()
            compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
            compose.onNodeWithContentDescription("Обзор Северной Евразии").assertIsDisplayed()
            compose.waitUntil(10_000) { active.get() == 0 }
            assertTrue(dir.listFiles().orEmpty().isEmpty())
        }
        assertEquals(2, opens.get())
        assertEquals(0, provider.calls.get())
        assertNull(provider.request.get())
        assertNoOnlineBoundary()
        assertDenied()
        assertEquals(before, prefs.all.toMap())
        assertEquals(hadCache, cache.exists())
    }

    @Test fun corruptLocalInputReturnsStarterWithoutOnlineFallback() {
        denyPermissions()
        calibrateProbe()
        val dir = folder.newFolder().canonicalFile
        val opens = AtomicInteger()
        val active = AtomicInteger()
        val provider = C007RecordingProvider()
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                OverviewFixture(dir, { ByteArrayInputStream(byteArrayOf(1, 2, 3)) }, opens, active, provider.adapter)
            }
        }
        compose.onNodeWithTag("c005-open").performClick()
        compose.waitUntil(20_000) { compose.onAllNodesWithTag("c005-error").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Обзор Северной Евразии").assertIsDisplayed()
        compose.onNodeWithTag("c005-local").assertDoesNotExist()
        compose.waitUntil(10_000) { active.get() == 0 }
        assertEquals(1, opens.get())
        assertEquals(0, provider.calls.get())
        assertNull(provider.request.get())
        assertNoOnlineBoundary()
        assertDenied()
        assertTrue(dir.listFiles().orEmpty().isEmpty())
    }

    @Test fun explicitProviderControlIsObservableWithoutActualNetwork() {
        denyPermissions()
        calibrateProbe()
        val provider = C007RecordingProvider()
        compose.setContent {
            DikoraTheme(darkTheme = false) { V1FieldMapScreen(onOpenGrounds = {}, onlineProvider = provider.adapter) }
        }
        compose.onNodeWithContentDescription("Обзор Северной Евразии").assertIsDisplayed()
        assertEquals(0, provider.calls.get())
        assertNull(provider.request.get())
        compose.onNodeWithText("Подробная карта по интернету").performScrollTo().performClick()
        compose.waitUntil(10_000) { provider.calls.get() > 0 }
        compose.onNodeWithText("Отключить онлайн-карту").assertExists()
        assertTrue(provider.calls.get() > 0)
        val request = requireNotNull(provider.request.get())
        assertTrue(request.points.isEmpty())
        assertNull(request.userPosition)
        assertEquals(PlaceCoordinates(61.0, 96.0), request.initialCenter)
        assertEquals(3, request.viewport?.zoom)
        assertNoOnlineBoundary()
        assertDenied()
    }
}
