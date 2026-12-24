package ru.dikora.app.ui.map

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

/** Synthetic tile identities and real cooperative cancellation, no Android/SQLite/network. */
class RasterStartCancellationTest {
    private val target = OnlineMapProjection.Location(12.5,179.75)
    private val initial = OnlineTileCoordinates(4,2,6)
    private val targetTile = OnlineTileCoordinates.fromLocation(target.latitude,target.longitude,4)

    @Test fun cancelDuringSuccessfulTargetReadNeverReturnsCameraStart() = runBlocking {
        var publications = 0
        var probes = 0
        val child = launch(start = CoroutineStart.UNDISPATCHED) {
            chooseRasterStart(listOf(4),initial,target,4) {
                probes++
                currentCoroutineContext().cancel()
                true // a synchronous reader can finish after cancellation
            }
            publications++
        }
        child.join()
        assertTrue(child.isCancelled)
        assertEquals(1,probes)
        assertEquals(0,publications)
    }

    @Test fun cancelDuringMissingTargetReadDoesNotProbeFallbackOrPublish() = runBlocking {
        val attempts = mutableListOf<OnlineTileCoordinates>()
        var publications = 0
        val child = launch(start = CoroutineStart.UNDISPATCHED) {
            chooseRasterStart(listOf(4),initial,target,4) { tile ->
                attempts.add(tile)
                if (tile == targetTile) {
                    currentCoroutineContext().cancel()
                    false
                } else true
            }
            publications++
        }
        child.join()
        assertEquals(listOf(targetTile),attempts)
        assertEquals(0,publications)
    }

    @Test fun cancellationBeforeStartNeverQueriesTile() = runBlocking {
        var probes = 0
        var publications = 0
        val child = launch(start = CoroutineStart.UNDISPATCHED) {
            currentCoroutineContext().cancel()
            chooseRasterStart(listOf(4),initial,target,4) { probes++; true }
            publications++
        }
        child.join()
        assertEquals(0,probes)
        assertEquals(0,publications)
    }

    @Test fun cancelDuringFallbackReadNeverReturnsCameraStart() = runBlocking {
        var probes = 0
        var publications = 0
        val child = launch(start = CoroutineStart.UNDISPATCHED) {
            chooseRasterStart(listOf(4),initial,null,4) {
                probes++
                currentCoroutineContext().cancel()
                true
            }
            publications++
        }
        child.join()
        assertEquals(1,probes)
        assertEquals(0,publications)
    }

    @Test fun healthyTargetAndExplicitFallbackKeepOriginalSelectionLogic() = runBlocking {
        val targetResult = chooseRasterStart(listOf(4),initial,target,4) { it == targetTile }
        assertEquals(RasterStart(4,target,false),targetResult)
        val attempts = mutableListOf<OnlineTileCoordinates>()
        val fallback = requireNotNull(chooseRasterStart(listOf(4),initial,target,4) {
            attempts.add(it); it == initial
        })
        assertEquals(listOf(targetTile,initial),attempts)
        assertTrue(fallback.fallback)
        assertEquals(initial,OnlineTileCoordinates.fromLocation(fallback.center.latitude,fallback.center.longitude,fallback.zoom))
        assertNull(chooseRasterStart(listOf(4),initial,target,4) { false })
    }

    @Test fun selectedOfflineFailureNeverEnablesNetworkEvenWithConsent() {
        val unavailable = MapBasemapAvailability.Unavailable("synthetic missing")
        val online = MapBasemapAvailability.Available("synthetic online",false)
        val failedFile = mapSourceBlockReason(MapSourceReadState.READY,true,MapSourceReadState.FAILED)
        assertNotNull(failedFile)
        assertEquals(MapSourceSlot.UNAVAILABLE,selectMapSource(unavailable,online,true,failedFile,true))
        assertEquals(MapSourceSlot.UNAVAILABLE,selectMapSource(unavailable,online,true,null,true))
        // Only explicit deselection permits the separately consented online source.
        assertEquals(MapSourceSlot.ONLINE,selectMapSource(unavailable,online,true,null,false))
    }
}
