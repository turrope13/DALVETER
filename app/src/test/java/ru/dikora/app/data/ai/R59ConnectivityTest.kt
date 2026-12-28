package ru.dikora.app.data.ai

import org.junit.Test

class R59ConnectivityTest {
    @Test fun outageAndRecovery() {
        var time = 0L
        val gate = R59Connectivity { time }
        check(gate.begin("fact/1").name == "REQUEST")
        check(gate.begin("fact/2").name == "OFFLINE")
        gate.finish("fact/1", true, false)
        check(gate.begin("fact/1").name == "CACHED")
        check(gate.begin("overview/1").name == "REQUEST")
        gate.finish("overview/1", false, true)
        for (pause in listOf(15000L,30000L,60000L,60000L)) {
            time += pause - 1
            check(gate.begin("overview/1").name == "OFFLINE")
            check(gate.begin("fact/1").name == "CACHED")
            time++
            check(gate.begin("overview/1").name == "REQUEST")
            gate.finish("overview/1", false, true)
        }
        time += 60000
        check(gate.begin("overview/1").name == "REQUEST")
        gate.finish("overview/1", false, false)
        check(gate.begin("overview/1").name == "REQUEST")
        gate.finish("overview/1", true, false)
        time = 600000
        check(gate.begin("fact/1").name == "REQUEST")
    }
}