package ru.dikora.app.data.ai

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.json.JSONObject

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class R59IndexTest {
    @Test fun activeTitlesAndEvidence() {
        val raw = java.io.File("src/main/assets/knowledge/catalog-v1.json").readText()
        val cards = readR59(raw)
        val rows = JSONObject(raw).getJSONArray("articles")
        check(wantsR59Overview("Расскажи про удод"))
        check(r59Overview(checkNotNull(cards["удод"])).contains("Аннотация"))
        var count = 0
        var tax = 0
        var regional = 0
        for (i in 0 until rows.length()) {
            val a = rows.getJSONObject(i)
            val card = cards[r59Key(a.getString("title"))]
            if (a.optBoolean("isArchived")) { check(card == null); continue }
            check(card != null && card[0] == a.getString("id") && card[3].startsWith("https://"))
            val q = "Где встречается " + a.getString("title") + "?"
            check(cards[r59Key(q)] == card)
            check(r59PublicPrompt(card) != q)
            val answer = r59Details(q, card)
            if (card.size == 8) {
                regional++
                check(answer.contains(a.getString("regionalNotes")))
                check(answer.contains("https://api.gbif.org/v1/occurrence/search?"))
                check(!r59Details("Научное название " + card[1], card).contains("Источник наблюдений"))
            } else check(answer.contains("Нет подтверждённых примеров"))
            count++
            if (card[2].startsWith("Научное название:")) tax++
        }
        check(count == 999 && tax == 822 && regional == 385)
        check(cards[r59Key("Расскажи про рысь?")]?.first() == "mammal-eurasian-lynx")
        check(cards[r59Key("Можно ли есть неизвестный гриб?")] == null)
        check(labCard("Какой штраф за наблюдение за животными?") == null)
        check(labCard("План маршрута и рысь") == null)
        check(labCard("Как планировать маршрут?")?.first() == "guide-first-outing")
        check(r59PublicPrompt(checkNotNull(labCard("Как одеваться слоями?"))) == "Зачем слои одежды?")
        println("R59 Android JSON PASS: $count active, $tax taxonomy, $regional regional")
    }
}