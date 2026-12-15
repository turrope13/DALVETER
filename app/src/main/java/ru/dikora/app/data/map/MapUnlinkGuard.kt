package ru.dikora.app.data.map

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes

/** Private map directory only; caller holds the catalog lock. Never follow links.
 * Recheck the selected file after committing the index, before unlinking it.
 * Not a defense against arbitrary concurrent writers with access to private storage. */
internal class MapUnlinkGuard(file: File) {
    private val path = file.toPath().toAbsolutePath().normalize()
    private val parent = requireNotNull(path.parent)
    private val directory = attrs(parent).also { require(it.isDirectory) { "Недопустимый каталог карт." } }
    private val original = optional(path).also { require(it == null || it.isRegularFile) { "Недопустимый файл карты." } }

    fun unlink(): Boolean {
        val currentDirectory = attrs(parent)
        if (!currentDirectory.isDirectory || directory.fileKey() != currentDirectory.fileKey() ||
            (directory.fileKey() == null && directory.lastModifiedTime() != currentDirectory.lastModifiedTime()))
            throw IOException("Каталог карт изменился перед удалением.")
        val current = optional(path)
        if (current == null) return true
        if (original == null || !current.isRegularFile || original.fileKey() != current.fileKey() ||
            original.size() != current.size() || original.lastModifiedTime() != current.lastModifiedTime())
            throw IOException("Файл карты изменился перед удалением.")
        return Files.deleteIfExists(path)
    }

    private fun attrs(path: Path) = Files.readAttributes(path, BasicFileAttributes::class.java, NOFOLLOW_LINKS)
    private fun optional(path: Path) = try { attrs(path) } catch (_: NoSuchFileException) { null }
}
