package ru.dikora.app.ui.map

import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.system.measureNanoTime
import ru.dikora.app.data.map.copyMapCandidate

/** Run in a separate JVM against the same source subset before and after the patch. */
fun main() {
    val source = File("app/src/debug/assets/map/chukotka-pilot/anadyr-roads-pilot.map")
    val bytes = source.readBytes()
    var receipt = ""
    var camera = overviewCamera(2f, .5f, .5f)
    repeat(6) { run ->
        val copyTime = measureNanoTime {
            repeat(10) {
                val out = ByteArrayOutputStream()
                receipt = copyMapCandidate(bytes.inputStream(), out, 100000L, 100000L, bytes.size.toLong()).sha256
                check(out.toByteArray().contentEquals(bytes))
            }
        }
        val panTime = measureNanoTime {
            repeat(10000) {
                val factor = if (it % 2 == 0) 1.01f else 1f / 1.01f
                val dx = if (it % 2 == 0) 1f else -1f
                camera = overviewPanned(overviewZoomed(camera, factor, .58f, .48f), dx / 320f, 0f)
            }
        }
        if (run > 0) println("copy_us=${copyTime / 10000} math_ns=${panTime / 10000}")
    }
    println("source=${bytes.size} sha256=$receipt scale=${camera.scale}")
}
