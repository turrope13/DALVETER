package ru.dikora.app.data.connect

import java.io.File
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.StandardOpenOption

/** Enforce the limit during reading, not only from a prior filesystem length. */
internal fun readBoundedConnect(input: InputStream, min: Int, max: Int): ByteArray {
    require(min in 1..max && max <= 4096)
    val buffer = ByteArray(max + 1)
    try {
        var used = 0
        while (used < buffer.size) {
            val n = input.read(buffer, used, buffer.size - used)
            if (n == -1) break
            require(n in 1..(buffer.size - used)) { "Источник возвращает недопустимое число байтов" }
            used += n
        }
        require(used in min..max) { "Недопустимый размер файла настроек или профиля" }
        return buffer.copyOf(used)
    } finally { buffer.fill(0) }
}

internal fun readBoundedConnectFile(file: File, min: Int, max: Int): ByteArray {
    val path = file.toPath()
    require(Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) { "Ожидается обычный файл" }
    return Files.newInputStream(path, StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS).use {
        readBoundedConnect(it, min, max)
    }
}
