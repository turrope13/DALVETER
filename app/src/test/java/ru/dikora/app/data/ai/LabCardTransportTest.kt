package ru.dikora.app.data.ai

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class LabCardTransportTest {
    @Test fun russianCardSelectionAfterAndroidJsonRoundTrip() {
        val questions = listOf("Какое научное название у окуня?", "Зачем слои одежды?", "Как планировать маршрут?", "Как наблюдать за животными?")
        val ids = listOf("fish-perch-eu","gear-layering","guide-first-outing","guide-leave-no-trace")
        questions.forEachIndexed { index, q ->
            val raw = org.json.JSONObject().put("question", q).toString()
            check(labCard(org.json.JSONObject(raw).getString("question"))?.first() == ids[index])
        }
        for (q in listOf("Как приготовить суп?", "План маршрута и слои одежды", "Гриб съедобен?", "Цена билета?")) check(labCard(q) == null)
    }
}
