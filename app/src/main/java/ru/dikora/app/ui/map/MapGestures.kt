package ru.dikora.app.ui.map

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.positionChanged

/** A fresh accumulator for each touch sequence. Leave single-finger scroll to the parent at home. */
internal suspend fun PointerInputScope.mapGestures(
    allowPan: () -> Boolean,
    transform: (Offset, Offset, Float, Boolean) -> Unit,
) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        var started = false
        var motion = Offset.Zero
        do {
            val event = awaitPointerEvent()
            if (event.changes.any { it.isConsumed }) break
            val pan = event.calculatePan()
            val zoom = event.calculateZoom()
            motion += pan
            if (started || (allowPan() && motion.getDistance() > viewConfiguration.touchSlop) ||
                (event.changes.count { it.pressed && it.previousPressed } >= 2 && (zoom != 1f || pan != Offset.Zero))) {
                val anchor = event.calculateCentroid(useCurrent = false)
                if (anchor != Offset.Unspecified && (zoom != 1f || pan != Offset.Zero)) {
                    transform(anchor, pan, zoom, !started)
                    started = true
                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                }
            }
        } while (event.changes.any { it.pressed })
    }
}
