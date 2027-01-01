package ru.dikora.app.data.backup

import android.app.Activity
import android.app.Instrumentation
import android.os.Build
import android.os.Bundle
import android.os.ParcelFileDescriptor
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.concurrent.CancellationException

class FreshBackupDescriptorInstrumentation : Instrumentation() {
    override fun onCreate(arguments: Bundle?) { super.onCreate(arguments); start() }
    override fun onStart() {
        super.onStart()
        val result = Bundle()
        val root = File(targetContext.cacheDir, "fresh-backup-device-${UUID.randomUUID()}")
        try {
            check(Build.VERSION.SDK_INT == 35)
            check(root.mkdir())
            try {
                fun fresh() = File.createTempFile("proof-", ".zip", root)
                fun open(f: File) = openFreshBackupDescriptor({ ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_WRITE) })
                val a = fresh()
                open(a).use { it.write("archive".toByteArray()) }
                check(a.readText() == "archive")
                val old = a.readBytes()
                check(runCatching { open(a).close() }.exceptionOrNull() is IOException)
                check(a.readBytes().contentEquals(old))
                val b = fresh()
                open(b).use { out -> b.writeText("foreign"); out.write("archive".toByteArray()) }
                check(b.readText() == "foreignarchive")
                val c = fresh().apply { writeText("existing") }
                check(runCatching { open(c).close() }.exceptionOrNull() is IOException)
                check(c.readText() == "existing")
                val pipe = ParcelFileDescriptor.createPipe()
                try {
                    check(runCatching { openFreshBackupDescriptor({ pipe[1] }).close() }.exceptionOrNull() is IOException)
                } finally {
                    runCatching { pipe[0].close() }
                    runCatching { pipe[1].close() }
                }
                var opens = 0
                check(runCatching { openFreshBackupDescriptor({ opens++; null }) { throw CancellationException("cancelled") } }.exceptionOrNull() is CancellationException)
                check(opens == 0)
            } finally { check(root.deleteRecursively()) }
            result.putString("stream", "\nV382_FRESH_FD_ANDROID15_GREEN exact4 realKernelAppend1 noUserData1 noRestore1\n")
            finish(Activity.RESULT_OK, result)
        } catch (t: Throwable) {
            result.putString("stream", "\nV382_FRESH_FD_FAIL ${t.stackTraceToString()}\n")
            finish(Activity.RESULT_CANCELED, result)
        }
    }
}
