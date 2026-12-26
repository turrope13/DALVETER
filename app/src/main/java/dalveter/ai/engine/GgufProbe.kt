package dalveter.ai.engine
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
/** Header sanity only; never grants trust or proves architecture compatibility. */
data class GgufHeader(val version: Int, val tensorCount: Long, val metadataCount: Long)
object GgufProbe {
    fun inspect(input: InputStream, bytes: Long): GgufHeader {
        if (bytes < 24) throw BackendFailure(ErrorCode.MODEL_INVALID)
        val header = ByteArray(24)
        var offset = 0
        while (offset < header.size) {
            val remaining = header.size - offset
            val n = input.read(header, offset, remaining)
            if (n <= 0 || n > remaining) throw BackendFailure(ErrorCode.MODEL_INVALID)
            offset += n
        }
        if (!header.copyOfRange(0,4).contentEquals(byteArrayOf(71,71,85,70))) throw BackendFailure(ErrorCode.MODEL_INVALID)
        val b = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
        b.position(4)
        val version = b.int; val tensors = b.long; val metadata = b.long
        if (version !in 2..3 || tensors !in 1..1_000_000 || metadata !in 0..1_000_000) throw BackendFailure(ErrorCode.MODEL_INVALID)
        return GgufHeader(version,tensors,metadata)
    }
}
