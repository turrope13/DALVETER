package ru.dikora.app.data.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OfflineTaxonRoutingTest {
    @Test fun exactSpecies() {
        assertEquals("щука", taxonQuery("Латинское название щуки?"))
        assertEquals("esox lucius", taxonQuery("/вид   Esox lucius"))
        assertEquals("окунь речной", taxonQuery("Научное название окуня"))
    }

    @Test fun noAccidentalCommands() {
        assertNull(taxonQuery("где найти щуку?"))
        assertNull(taxonQuery("/видео"))
        assertNull(taxonQuery("/онлайн согласен /вид щука"))
    }
}
