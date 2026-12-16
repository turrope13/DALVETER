package ru.dikora.app.data.ai
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
fun main() {
    val dir = Files.createTempDirectory("dalveter-header-check").toFile()
    var passed=0
    fun checkCase(name:String, block:()->Boolean) { check(block()) { name }; println("PASS $name"); passed++ }
    fun header(version:Int=3,tensors:Long=1,metadata:Long=0) = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN).put(byteArrayOf(71,71,85,70)).putInt(version).putLong(tensors).putLong(metadata).array()
    val file=dir.resolve("test.gguf")
    try {
        checkCase("absent rejected") {!verifyModelHeader(file)}
        val sample = header()
        val sha = java.security.MessageDigest.getInstance("SHA-256").digest(sample)
            .joinToString("") { "%02x".format(it.toInt() and 255) }
        checkCase("full digest verified") { verifyModelContent(sample.inputStream(), sample.size.toLong(), sha) }
        checkCase("digest cancelled before reading") {
            val stream = sample.inputStream()
            val error = runCatching {
                verifyModelContent(stream, sample.size.toLong(), sha) {
                    throw java.util.concurrent.CancellationException()
                }
            }.exceptionOrNull()
            error is java.util.concurrent.CancellationException && stream.available() == sample.size
        }
        checkCase("digest cancelled after reading") {
            val stream = sample.inputStream()
            runCatching {
                verifyModelContent(stream, sample.size.toLong(), sha) {
                    if (stream.available() == 0) throw java.util.concurrent.CancellationException()
                }
            }.exceptionOrNull() is java.util.concurrent.CancellationException
        }
        file.writeBytes(header());checkCase("v3 header accepted") {verifyModelHeader(file)}
        file.writeBytes(header(2));checkCase("v2 header accepted") {verifyModelHeader(file)}
        file.writeBytes(header(1));checkCase("v1 rejected") {!verifyModelHeader(file)}
        file.writeBytes(header(4));checkCase("future unsupported rejected") {!verifyModelHeader(file)}
        file.writeBytes(header().copyOf(4));checkCase("magic only rejected") {!verifyModelHeader(file)}
        file.writeBytes(header(tensors=0));checkCase("no tensors rejected") {!verifyModelHeader(file)}
        file.writeBytes(header(tensors=1000001));checkCase("excessive tensors rejected") {!verifyModelHeader(file)}
        file.writeBytes(header(metadata=-1));checkCase("negative metadata rejected") {!verifyModelHeader(file)}
        file.writeBytes(header(metadata=1000001));checkCase("excessive metadata rejected") {!verifyModelHeader(file)}
        file.writeBytes(header().also { it[0]=0 });checkCase("incorrect signature rejected") {!verifyModelHeader(file)}
        file.writeBytes(header());val link=Files.createSymbolicLink(dir.resolve("link.gguf").toPath(),file.toPath()).toFile()
        checkCase("symlink rejected") {!verifyModelHeader(link)}
    } finally { dir.deleteRecursively() }
    println("TOTAL $passed passed")
}
