package ru.dikora.app.ui.map

import org.junit.Assert.assertEquals
import org.junit.Test
import ru.dikora.app.data.map.BundledChukotkaPilot.ATTRIBUTION
import ru.dikora.app.data.map.BundledChukotkaPilot.Sample

class BundledPilotPresentationTest {
    @Test fun selectionDoesNotReportAnAttachedSourceUntilTheLayerEvent() {
        val state = BundledPilotPresentation()
        val session = BundledPilotPresentation.Session(Sample.ANADYR)
        assertEquals(OVERVIEW, state.currentSource)
        state.begin(session)
        assertEquals(ANADYR_OPENING, state.currentSource)
        state.onLayerAttachment(session, Any(), true)
        assertEquals("Офлайн-пилот · Анадырь · $ATTRIBUTION", state.currentSource)
    }

    @Test fun sameSampleRetryIgnoresAnOldSessionsLateAttachAndClose() {
        val state = BundledPilotPresentation()
        val previous = BundledPilotPresentation.Session(Sample.ANADYR)
        val retry = BundledPilotPresentation.Session(Sample.ANADYR)
        state.begin(previous)
        state.end(previous)
        state.begin(retry)
        state.onLayerAttachment(previous, Any(), true)
        state.end(previous)
        assertEquals(ANADYR_OPENING, state.currentSource)
        state.onLayerAttachment(retry, Any(), true)
        assertEquals("Офлайн-пилот · Анадырь · $ATTRIBUTION", state.currentSource)
    }

    @Test fun lateDetachFromReplacedViewDoesNotEraseCurrentLayer() {
        val state = BundledPilotPresentation()
        val session = BundledPilotPresentation.Session(Sample.ANADYR)
        val olderViewLayer = Any()
        val currentViewLayer = Any()
        state.begin(session)
        state.onLayerAttachment(session, olderViewLayer, true)
        state.onLayerAttachment(session, currentViewLayer, true)
        state.onLayerAttachment(session, olderViewLayer, false)
        assertEquals("Офлайн-пилот · Анадырь · $ATTRIBUTION", state.currentSource)
        state.onLayerAttachment(session, currentViewLayer, false)
        assertEquals(ANADYR_OPENING, state.currentSource)
    }

    @Test fun closedOrDisposedPreviewCannotReturnFromALateLayerEvent() {
        val state = BundledPilotPresentation()
        val session = BundledPilotPresentation.Session(Sample.ANADYR)
        val layer = Any()
        state.begin(session)
        state.onLayerAttachment(session, layer, true)
        state.end(session)
        state.onLayerAttachment(session, layer, true)
        assertEquals(OVERVIEW, state.currentSource)
    }

    @Test fun selectingAnotherTownCannotInheritPriorLayerReadiness() {
        val state = BundledPilotPresentation()
        val anadyr = BundledPilotPresentation.Session(Sample.ANADYR)
        val uelen = BundledPilotPresentation.Session(Sample.UELEN)
        state.begin(anadyr)
        state.onLayerAttachment(anadyr, Any(), true)
        state.begin(uelen)
        state.onLayerAttachment(anadyr, Any(), true)
        assertEquals("Слой ещё не подключён · выбран офлайн-пилот «Уэлен»", state.currentSource)
        state.onLayerAttachment(uelen, Any(), true)
        assertEquals("Офлайн-пилот · Уэлен · $ATTRIBUTION", state.currentSource)
    }

    private companion object {
        const val OVERVIEW = "Обзорная карта · Natural Earth"
        const val ANADYR_OPENING = "Слой ещё не подключён · выбран офлайн-пилот «Анадырь»"
    }
}
