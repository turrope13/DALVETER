package ru.dikora.app.data.weather

import android.content.Context

/** RED seam only: no location access, network, or production callsite. */
internal class GfsRussiaCoverage private constructor() {
    fun contains(latitude: Double, longitude: Double): Boolean = false

    companion object {
        fun load(context: Context): GfsRussiaCoverage? = null
        fun fromVerifiedBytes(bytes: ByteArray): GfsRussiaCoverage? = null
    }
}
