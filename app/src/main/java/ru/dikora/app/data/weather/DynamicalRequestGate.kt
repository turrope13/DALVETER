package ru.dikora.app.data.weather

import android.content.Context

internal sealed interface DynamicalAdmission {
    data object Allowed : DynamicalAdmission
    data class Wait(val retryAfterSeconds: Long) : DynamicalAdmission
    data object Unavailable : DynamicalAdmission
}

/** Durable request admission for a public source, isolated from forecasts and GPS. */
internal class DynamicalRequestGate(context: Context) {
    companion object { const val PREFERENCES_NAME="dalveter_dynamical_request_gate" }

    fun reserve(regionId: String, now: Long, check: () -> Unit): DynamicalAdmission {
        check()
        return DynamicalAdmission.Unavailable
    }

    fun defer(regionId: String, now: Long, retryAfterRaw: String?): Boolean = false
}
