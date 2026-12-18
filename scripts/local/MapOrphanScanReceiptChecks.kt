package ru.dikora.app.data.map

import java.nio.file.Files
import java.nio.file.attribute.BasicFileAttributes
import java.nio.file.attribute.FileTime
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.util.UUID

fun main() {
    val directory = Files.createTempDirectory("offline-recovery-receipt").toFile()
    try {
        val bytes = MAPSFORGE_MAGIC.toByteArray(Charsets.US_ASCII) + ByteArray(6)
        val id = UUID.randomUUID().toString()
        val file = directory.resolve("$id.map")
        file.writeBytes(bytes)
        val original = MapOrphanRecovery.scan(directory, emptySet()).candidates.single()
        check(MapOrphanRecovery.inspect(directory, original).byteCount == bytes.size.toLong())
        println("PASS unchanged reviewed file")
        val oldTime = Files.getLastModifiedTime(file.toPath())
        val updated = bytes.copyOf().apply { this[lastIndex] = 1 }
        file.writeBytes(updated)
        Files.setLastModifiedTime(file.toPath(), FileTime.fromMillis(oldTime.toMillis() + 20_000))
        var failures = 0
        fun rejected(name: String, test: () -> Any?) {
            val failure = runCatching(test).exceptionOrNull()
            if (failure?.message?.contains("Повторите поиск") == true) println("PASS $name")
            else { println("FAIL $name ($failure)"); failures++ }
        }
        rejected("same-size edit invalidates the old scan receipt") { MapOrphanRecovery.inspect(directory, original) }
        check(updated.contentEquals(file.readBytes()))
        val fresh = MapOrphanRecovery.scan(directory, emptySet()).candidates.single()
        check(MapOrphanRecovery.inspect(directory, fresh).byteCount == updated.size.toLong())
        println("PASS fresh rescan admits the updated file")
        val beforeReplace = Files.readAttributes(file.toPath(), BasicFileAttributes::class.java, NOFOLLOW_LINKS)
        val replacement = directory.resolve("temporary-map")
        replacement.writeBytes(bytes)
        Files.setLastModifiedTime(replacement.toPath(), beforeReplace.lastModifiedTime())
        Files.move(replacement.toPath(), file.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
        val afterReplace = Files.readAttributes(file.toPath(), BasicFileAttributes::class.java, NOFOLLOW_LINKS)
        if (beforeReplace.fileKey() != null && beforeReplace.fileKey() != afterReplace.fileKey()) {
            check(beforeReplace.lastModifiedTime() == afterReplace.lastModifiedTime())
            rejected("different file key rejects same-length replacement even at preserved mtime") {
                MapOrphanRecovery.inspect(directory, fresh)
            }
        } else println("SKIP filesystem supplies no distinct file key")
        val current = MapOrphanRecovery.scan(directory, emptySet()).candidates.single()
        file.delete()
        rejected("removed reviewed file gives rescan guidance") { MapOrphanRecovery.inspect(directory, current) }
        check(!file.exists())
        check(failures == 0) { "$failures recovery assertions failed" }
    } finally {
        directory.deleteRecursively()
    }
}
