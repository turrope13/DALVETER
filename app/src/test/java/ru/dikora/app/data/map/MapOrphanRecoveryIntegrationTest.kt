package ru.dikora.app.data.map

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MapOrphanRecoveryIntegrationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val root = File(context.filesDir, "offline-map-catalog").apply { mkdirs() }
    private fun orphan() = File(root, "${UUID.randomUUID()}.map").apply {
        writeBytes("mapsforge binary OSM".toByteArray(Charsets.US_ASCII) + ByteArray(100))
    }

    @Test fun recoveredEntrySurvivesReopeningWithoutActivation() = runBlocking {
        val file = orphan()
        val bytes = file.readBytes()
        val catalog = OfflineMapCatalog(context)
        val candidate = catalog.scanRecoveryCandidates().candidates.single { it.id == file.nameWithoutExtension }
        val recovered = catalog.recoverCandidate(candidate)
        assertEquals(OfflineMapState.CANDIDATE, recovered.state)
        val reopened = OfflineMapCatalog(context)
        assertEquals(recovered, reopened.snapshot().entries.single { it.id == recovered.id })
        assertNull(reopened.snapshot().activeMap)
        assertNull(reopened.fileFor(recovered.id))
        assertTrue(reopened.scanRecoveryCandidates().candidates.none { it.id == recovered.id })
        assertTrue(runCatching { reopened.recoverCandidate(candidate) }.isFailure)
        assertArrayEquals(bytes, file.readBytes())
    }

    @Test fun corruptedIndexIsNotReplacedByRecovery() = runBlocking {
        val file = orphan()
        val catalog = OfflineMapCatalog(context)
        val candidate = catalog.scanRecoveryCandidates().candidates.single { it.id == file.nameWithoutExtension }
        val index = File(root, "catalog.properties").apply { writeText("count=invalid\n") }
        val before = index.readBytes()
        assertTrue(runCatching { catalog.scanRecoveryCandidates() }.isFailure)
        assertTrue(runCatching { catalog.recoverCandidate(candidate) }.isFailure)
        assertArrayEquals(before, index.readBytes())
        assertTrue(file.isFile)
    }
}
