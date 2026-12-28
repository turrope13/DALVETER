package ru.dikora.app.ui.screens

import org.junit.Assert.*
import org.junit.Test
import ru.dikora.app.data.weather.MetPilotCity
import java.util.concurrent.atomic.AtomicBoolean

class MetCityLiveAccessTest {
    @Test fun reevaluatesLifecycleGrantAndConnectivityAcrossBoundaries() {
        val inUse = AtomicBoolean(true)
        val consent = AtomicBoolean(true)
        val online = AtomicBoolean(true)
        val access = metCityLiveAccess(inUse::get, consent::get, online::get)
        val city = MetPilotCity.MOSCOW.location()
        assertTrue(access().allowsDispatch(city))
        online.set(false)
        assertFalse(access().allowsDispatch(city))
        online.set(true)
        assertTrue(access().allowsDispatch(city))
        consent.set(false)
        assertFalse(access().allowsDispatch(city))
        consent.set(true)
        inUse.set(false)
        assertFalse(access().allowsDispatch(city))
        inUse.set(true)
        assertTrue(access().allowsDispatch(city))
    }
}
