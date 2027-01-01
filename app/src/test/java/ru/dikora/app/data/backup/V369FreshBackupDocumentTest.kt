package ru.dikora.app.data.backup

import android.os.ParcelFileDescriptor
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException
import java.util.concurrent.CancellationException

/** Synthetic local files only. No user archive or document provider touched. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
class V369FreshBackupDocumentTest {
    private fun fresh()=File.createTempFile("new-backup-",".zip",RuntimeEnvironment.getApplication().cacheDir)
    private fun open(file:File)=openFreshBackupDescriptor({ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_WRITE)})

    @Test fun emptyDescriptorAcceptsWriteAndRejectsExistingBytesOnSecondOpen() {
        val file=fresh()
        try {
            val stream=runCatching{open(file)}.getOrNull()
            assertNotNull(stream)
            requireNotNull(stream).use{it.write("archive".toByteArray())}
            assertEquals("archive",file.readText())
            val before=file.readBytes()
            assertTrue(runCatching{open(file).close()}.exceptionOrNull() is IOException)
            assertArrayEquals(before,file.readBytes())
        } finally {file.delete()}
    }

    @Test fun concurrentForeignBytesAreAppendedToRatherThanOverwritten() {
        val file=fresh()
        try {
            val stream=runCatching{open(file)}.getOrNull()
            assertNotNull(stream)
            file.writeText("foreign")
            requireNotNull(stream).use{it.write("archive".toByteArray())}
            assertEquals("foreignarchive",file.readText())
        } finally {file.delete()}
    }

    @Test fun nonemptyAndUnknownSizeRefuseBeforeAnyWrite() {
        val file=fresh().apply{writeText("existing")}
        try {
            assertTrue(runCatching{open(file).close()}.exceptionOrNull() is IOException)
            assertEquals("existing",file.readText())
        } finally {file.delete()}
        val pipe=ParcelFileDescriptor.createPipe()
        try {
            assertTrue(runCatching{openFreshBackupDescriptor({pipe[1]}).close()}.exceptionOrNull() is IOException)
        } finally {runCatching{pipe[0].close()};runCatching{pipe[1].close()}}
    }

    @Test fun cancellationBeforeOpenDoesNotTouchDescriptor() {
        var opens=0
        assertTrue(runCatching{openFreshBackupDescriptor({opens++;null}){throw CancellationException("cancelled")}}.exceptionOrNull() is CancellationException)
        assertEquals(0,opens)
    }
}
