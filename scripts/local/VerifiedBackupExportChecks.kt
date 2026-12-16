package ru.dikora.app.data.backup

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.file.Files
import java.util.concurrent.CancellationException

fun main() {
    var count = 0
    fun test(name: String, block: () -> Unit) { block(); count++; println("PASS $name") }
    val bytes = ByteArray(150_003) { (it % 251).toByte() }
    fun scenario(block: (java.io.File) -> Unit) {
        val root = Files.createTempDirectory("verified-export-check").toFile()
        try {
            block(root)
            check(root.listFiles()?.isEmpty() == true)
        } finally { root.deleteRecursively() }
    }
    test("exact limit and byte evidence") {
        scenario { root ->
            val dest = ByteArrayOutputStream()
            val result = verifiedBackupExport(root, bytes.size.toLong(), { it.write(bytes) },
                { check(it.readBytes().contentEquals(bytes)) }, { dest },
                { ByteArrayInputStream(dest.toByteArray()) })
            check(result.size == bytes.size.toLong())
            check(dest.toByteArray().contentEquals(bytes))
            check(result == backupByteEvidence(ByteArrayInputStream(bytes), bytes.size.toLong()))
        }
    }
    test("limit failure before destination") {
        scenario { root ->
            val error = runCatching { verifiedBackupExport(root, 10, { it.write(bytes) },
                { error("unexpected validation") }, { error("unexpected destination") },
                { error("unexpected readback") }) }.exceptionOrNull()
            check(error is IOException)
        }
    }
    test("cancellation during large write aborts before validation") {
        scenario { root ->
            var creating = false
            var polls = 0
            val cancelled = CancellationException("cancelled")
            val error = runCatching { verifiedBackupExport(root, bytes.size.toLong(), {
                creating = true
                it.write(bytes)
                creating = false
            }, { error("unexpected validation") }, { error("unexpected destination") },
                { error("unexpected readback") },
                { if (creating && ++polls == 3) throw cancelled }) }.exceptionOrNull()
            check(error === cancelled)
        }
    }
    test("caught cancellation poisons staged writer") {
        scenario { root ->
            var creating = false
            var polls = 0
            val cancelled = CancellationException("caught")
            val error = runCatching { verifiedBackupExport(root, bytes.size.toLong(), {
                creating = true
                try { it.write(bytes) } catch (_: CancellationException) { }
                creating = false
            }, { error("unexpected validation") }, { error("unexpected destination") },
                { error("unexpected readback") },
                { if (creating && ++polls == 3) throw cancelled }) }.exceptionOrNull()
            check(error === cancelled)
        }
    }
    test("invalid archive never opens destination") {
        scenario { root ->
            val failure = IOException("validation failed")
            check(runCatching { verifiedBackupExport(root, bytes.size.toLong(), { it.write(bytes) },
                { throw failure }, { error("unexpected destination") },
                { error("unexpected readback") }) }.exceptionOrNull() === failure)
        }
    }
    test("mismatching provider readback fails") {
        scenario { root ->
            check(runCatching { verifiedBackupExport(root, bytes.size.toLong(), { it.write(bytes) },
                {}, { ByteArrayOutputStream() },
                { ByteArrayInputStream(bytes.copyOf().also { it[0] = 9 }) }) }.exceptionOrNull() is IOException)
        }
    }
    test("primary failure retains cleanup failure as suppressed") {
        val root = Files.createTempDirectory("verified-export-cleanup").toFile()
        try {
            val failure = IOException("primary")
            val error = runCatching { verifiedBackupExport(root, bytes.size.toLong(), { it.write(bytes) },
                {
                    val stage = root.listFiles()!!.single()
                    java.io.File(stage, "extra").writeText("blocks cleanup")
                    throw failure
                }, { error("unexpected destination") }, { error("unexpected readback") }) }.exceptionOrNull()
            check(error === failure && failure.suppressed.single() is IOException)
        } finally { root.deleteRecursively() }
    }
    test("cleanup failure after verified copy is not success") {
        val root = Files.createTempDirectory("verified-export-cleanup").toFile()
        try {
            val dest = ByteArrayOutputStream()
            val error = runCatching { verifiedBackupExport(root, bytes.size.toLong(), { it.write(bytes) },
                { java.io.File(root.listFiles()!!.single(), "extra").writeText("blocks cleanup") },
                { dest }, { ByteArrayInputStream(dest.toByteArray()) }) }.exceptionOrNull()
            check(error is IOException)
            check(dest.toByteArray().contentEquals(bytes))
        } finally { root.deleteRecursively() }
    }
    test("caught validation cancellation is still fatal before destination") {
        scenario { root ->
            val failure = CancellationException("validation cancelled")
            var cancel = false
            val error = runCatching {
                verifiedBackupExport(root, bytes.size.toLong(), { it.write(bytes) }, { input ->
                    check(input.read() == bytes[0].toInt())
                    cancel = true
                    check(runCatching { input.read(ByteArray(32)) }.exceptionOrNull() === failure)
                    cancel = false
                }, { error("unexpected destination") }, { error("unexpected readback") },
                    { if (cancel) throw failure })
            }.exceptionOrNull()
            check(error === failure)
        }
    }
    test("validation skip is cancellable") {
        scenario { root ->
            val failure = CancellationException("skip cancelled")
            var cancel = false
            val error = runCatching {
                verifiedBackupExport(root, bytes.size.toLong(), { it.write(bytes) }, { input ->
                    cancel = true
                    try { input.skip(100) } finally { cancel = false }
                }, { error("unexpected destination") }, { error("unexpected readback") },
                    { if (cancel) throw failure })
            }.exceptionOrNull()
            check(error === failure)
        }
    }
    test("unexpected error caught by validator cannot authorize export") {
        scenario { root ->
            val fatal = AssertionError("unexpected validator failure")
            var cancel = false
            val error = runCatching {
                verifiedBackupExport(root, bytes.size.toLong(), { it.write(bytes) }, { input ->
                    cancel = true
                    check(runCatching { input.read() }.exceptionOrNull() === fatal)
                    cancel = false
                }, { error("unexpected destination") }, { error("unexpected readback") },
                    { if (cancel) throw fatal })
            }.exceptionOrNull()
            check(error is IOException)
        }
    }
    test("validation cancellation retains exact error on subsequent reads") {
        scenario { root ->
            val failure = CancellationException("cancel once")
            var cancel = false
            val error = runCatching {
                verifiedBackupExport(root, bytes.size.toLong(), { it.write(bytes) }, { input ->
                    cancel = true
                    check(runCatching { input.read() }.exceptionOrNull() === failure)
                    cancel = false
                    check(runCatching { input.read() }.exceptionOrNull() === failure)
                }, { error("unexpected destination") }, { error("unexpected readback") },
                    { if (cancel) throw failure })
            }.exceptionOrNull()
            check(error === failure)
        }
    }
    test("caught single-byte cancellation retains exact error on write and flush") {
        scenario { root ->
            val cancelled = CancellationException("one byte")
            var cancel = false
            val failure = runCatching {
                verifiedBackupExport(root, 10, { output ->
                    cancel = true
                    check(runCatching { output.write(1) }.exceptionOrNull() === cancelled)
                    cancel = false
                    check(runCatching { output.write(2) }.exceptionOrNull() === cancelled)
                    check(runCatching { output.flush() }.exceptionOrNull() === cancelled)
                }, { error("unexpected validation") }, { error("unexpected destination") },
                    { error("unexpected readback") }, { if (cancel) throw cancelled })
            }.exceptionOrNull()
            check(failure === cancelled)
        }
    }
    test("cancellation during destination copy retains error and cleans staging") {
        scenario { root ->
            val cancelled = CancellationException("destination copy")
            var copying = false
            val failure = runCatching {
                verifiedBackupExport(root, bytes.size.toLong(), { it.write(bytes) }, {},
                    { copying = true; ByteArrayOutputStream() },
                    { error("unexpected readback") }, { if (copying) throw cancelled })
            }.exceptionOrNull()
            check(failure === cancelled)
        }
    }
    test("cancellation during destination readback retains error") {
        scenario { root ->
            val cancelled = CancellationException("readback")
            val dest = ByteArrayOutputStream()
            var reading = false
            val failure = runCatching {
                verifiedBackupExport(root, bytes.size.toLong(), { it.write(bytes) }, {}, { dest },
                    { reading = true; ByteArrayInputStream(dest.toByteArray()) },
                    { if (reading) throw cancelled })
            }.exceptionOrNull()
            check(failure === cancelled)
            check(dest.toByteArray().contentEquals(bytes))
        }
    }
    println("Verified backup export: $count scenarios passed")
}
