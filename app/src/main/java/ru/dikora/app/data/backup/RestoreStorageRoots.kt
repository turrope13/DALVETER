package ru.dikora.app.data.backup

import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path

/** Resolve existing directories to real paths, including aliases in ancestor components. */
internal fun checkedRestoreRoot(directory: File): Path {
    val path = directory.toPath()
    require(Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)) { "Restore root must be an existing directory" }
    return path.toRealPath()
}

/**
 * Journal, snapshot and reference trees must not overlap. This protects against
 * accidental shared/nested roots, not malicious concurrent filesystem changes.
 * Caller still owns private directory permissions and exclusive isolation.
 */
internal fun requireDisjointRestoreRoots(vararg roots: Path) {
    for (i in roots.indices) {
        for (j in i + 1 until roots.size) {
            require(!roots[i].startsWith(roots[j]) && !roots[j].startsWith(roots[i])) {
                "Restore storage roots must be independent"
            }
        }
    }
}

/** Conservative identity check for private directories during read-only verification.
 * File keys can be unavailable on some filesystems; metadata is not an isolation barrier. */
internal fun restoreAttributes(path: Path): java.nio.file.attribute.BasicFileAttributes =
    Files.readAttributes(path, java.nio.file.attribute.BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)

internal fun sameRestoreDirectory(before: java.nio.file.attribute.BasicFileAttributes,
                                  after: java.nio.file.attribute.BasicFileAttributes): Boolean =
    before.isDirectory && after.isDirectory && before.fileKey() == after.fileKey() &&
        before.lastModifiedTime() == after.lastModifiedTime()

internal fun sameRestoreFile(before: java.nio.file.attribute.BasicFileAttributes,
                             after: java.nio.file.attribute.BasicFileAttributes): Boolean =
    before.isRegularFile && after.isRegularFile && before.fileKey() == after.fileKey() &&
        before.size() == after.size() && before.lastModifiedTime() == after.lastModifiedTime()

/** Distinguish proven absence from denied access or an indeterminate filesystem result.
 * Files.exists() returning false is not evidence that recovery can be abandoned.
 */
internal data class RestoreJournalPaths(val base: Boolean, val backup: Boolean, val pending: Boolean) {
    val anyPresent: Boolean get() = base || backup || pending
}

internal fun inspectRestoreJournalPaths(
    root: Path,
    attributes: (Path) -> java.nio.file.attribute.BasicFileAttributes = ::restoreAttributes
): RestoreJournalPaths {
    fun present(path: Path, directory: Boolean): Boolean {
        val value = try {
            attributes(path)
        } catch (_: java.nio.file.NoSuchFileException) {
            return false
        }
        if (directory && !value.isDirectory || !directory && !value.isRegularFile)
            throw java.io.IOException("Invalid restore journal path")
        return true
    }
    if (!present(root, true)) return RestoreJournalPaths(false, false, false)
    val base = root.resolve("restore-operation.state")
    return RestoreJournalPaths(
        present(base, false),
        present(root.resolve("restore-operation.state.bak"), false),
        present(root.resolve("restore-operation.state.new"), false)
    )
}
