package ru.dikora.app.data.map

import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE

fun main() {
    var passed = 0
    var failures = 0
    fun checkCase(name: String, body: () -> Unit) {
        try { body(); println("PASS $name"); passed++ }
        catch (failure: Exception) { println("FAIL $name: $failure"); failures++ }
    }
    fun fixture(body: (promote: () -> Unit, checkBytes: () -> Unit) -> Unit) {
        val dir = Files.createTempDirectory("map-import-finalize").toFile()
        try {
            val tmp = dir.resolve("candidate.tmp")
            val owned = dir.resolve("candidate.map")
            val expected = byteArrayOf(11, 33, 55)
            tmp.writeBytes(expected)
            body({ Files.move(tmp.toPath(), owned.toPath(), ATOMIC_MOVE); Unit },
                { check(!tmp.exists()); check(owned.isFile && owned.readBytes().contentEquals(expected)) })
        } finally { dir.deleteRecursively() }
    }
    checkCase("index failure before commit preserves promoted bytes with recovery guidance") {
        fixture { promote, checkBytes ->
            val failure = runCatching { commitPromotedMapImport(promote, { throw IOException("full") },
                { MapImportIndexReceipt.MISSING }) }.exceptionOrNull()
            checkBytes()
            check(failure?.message?.contains("поиск карт для восстановления") == true)
        }
    }
    checkCase("exception after index commit is verified by readback and bytes retained") {
        fixture { promote, checkBytes ->
            var indexed = false
            commitPromotedMapImport(promote, { indexed = true; throw IOException("late") },
                { if (indexed) MapImportIndexReceipt.PRESENT else MapImportIndexReceipt.MISSING })
            check(indexed)
            checkBytes()
        }
    }
    checkCase("unreadable index preserves bytes and requests review not reimport") {
        fixture { promote, checkBytes ->
            val failure = runCatching { commitPromotedMapImport(promote, { throw IOException("write") },
                { throw IOException("read") }) }.exceptionOrNull()
            checkBytes()
            check(failure?.message?.contains("не подтверждена") == true)
            check(failure?.cause?.suppressed?.single()?.message == "read")
        }
    }
    checkCase("promotion failure never writes the index") {
        var writes = 0
        var reads = 0
        check(runCatching { commitPromotedMapImport({ throw IOException("promotion") }, { writes++ },
            { reads++; MapImportIndexReceipt.PRESENT }) }.isFailure)
        check(writes == 0 && reads == 0)
    }
    checkCase("ordinary success retains promoted bytes without a retry") {
        fixture { promote, checkBytes ->
            var writes = 0
            commitPromotedMapImport(promote, { writes++ }, { error("unneeded") })
            check(writes == 1)
            checkBytes()
        }
    }
    println("Map import commit: $passed passed, $failures failed")
    check(failures == 0)
}
