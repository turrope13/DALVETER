package ru.dikora.app.ui.map

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import ru.dikora.app.data.map.BundledChukotkaPilot

/** Presentation only: does not select/configure a provider or tell whether tiles have been drawn. */
internal class BundledPilotPresentation {
    // Use instance identity: reopening the same town is a different session.
    class Session(val sample: BundledChukotkaPilot.Sample)

    private data class Current(val session: Session, val owner: Any? = null)
    private var current by mutableStateOf<Current?>(null)

    val currentSource: String
        get() {
            val selected = current ?: return "Обзорная карта · Natural Earth"
            val title = selected.session.sample.title
            return if (selected.owner != null) "Офлайн-пилот · $title · ${BundledChukotkaPilot.ATTRIBUTION}"
            else "Слой ещё не подключён · выбран офлайн-пилот «$title»"
        }

    fun begin(session: Session) {
        current = Current(session)
    }

    fun onLayerAttachment(session: Session, owner: Any, attached: Boolean) {
        val state = current ?: return
        if (state.session !== session) return
        if (attached) {
            if (state.owner !== owner) current = state.copy(owner = owner)
        } else if (state.owner === owner) {
            current = state.copy(owner = null)
        }
    }

    fun end(session: Session) {
        if (current?.session === session) current = null
    }
}
