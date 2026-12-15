package ru.dikora.app.ui.map

import android.database.sqlite.SQLiteDatabase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MbTilesReaderTest {
    @get:Rule val folder = TemporaryFolder()

    // A temporary schema exercises SQLite queries only. No geographic coverage is claimed.
    private fun read(format: String, scheme: String, checkReader: (MbTilesReader) -> Unit) {
        val file = folder.newFile()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL("CREATE TABLE metadata(name TEXT, value TEXT)")
            db.execSQL("INSERT INTO metadata VALUES('format',?), ('scheme',?)", arrayOf(format, scheme))
            db.execSQL("CREATE TABLE tiles(zoom_level INTEGER, tile_column INTEGER, tile_row INTEGER, tile_data BLOB)")
            db.execSQL("INSERT INTO tiles VALUES(3, 5, 1, X'89504E47'), (3, 6, 1, zeroblob(1048577))")
        }
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use {
            checkReader(MbTilesReader(it))
        }
    }

    @Test fun tmsIsInvertedAndSizeIsBounded() = read("png", "tms") { source ->
        assertEquals(OnlineTileCoordinates(3, 5, 6), source.initial)
        runBlocking {
            assertArrayEquals(byteArrayOf(0x89.toByte(), 80, 78, 71), source.load(source.initial))
            for (x in listOf(4, 6)) {
                val failure = runCatching { source.load(OnlineTileCoordinates(3, x, 6)) }.exceptionOrNull()
                assertTrue(failure is OnlineTileMissingException)
            }
        }
    }

    @Test fun cacheCleanupKeepsActiveFilesAndUnrelatedData() {
        val cache = folder.newFolder()
        val a = RasterSessions.open(cache)
        val old = a.parentFile!!.resolve("dv-raster-473.mbtiles").apply { createNewFile() }
        val other = a.parentFile!!.resolve("personal.mbtiles").apply { createNewFile() }
        val b = RasterSessions.open(cache)
        try {
            assertTrue(a.isFile && b.isFile && other.isFile)
            assertFalse(old.exists())
        } finally {
            RasterSessions.close(a)
            RasterSessions.close(b)
        }
        assertFalse(a.exists() || b.exists())
        assertTrue(other.exists())
    }

    @Test fun xyzKeepsRow() = read("webp", "xyz") {
        assertEquals(OnlineTileCoordinates(3, 5, 1), it.initial)
    }

    @Test fun vectorAndUnknownSchemeAreRejected() {
        for ((format, scheme) in listOf("pbf" to "tms", "png" to "other")) {
            val problem = runCatching { read(format, scheme) {} }.exceptionOrNull()
            assertTrue(problem is IllegalArgumentException || problem is IllegalStateException)
        }
    }
}
