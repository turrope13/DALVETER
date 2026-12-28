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
        var count = 0
        var tax = 0
        for (i in 0 until rows.length()) {
            val a = rows.getJSONObject(i)
            val card = cards[r59Key(a.getString("title"))]
            if (a.optBoolean("isArchived")) { check(card == null); continue }
            check(card != null && card[0] == a.getString("id") && card[3].startsWith("https://"))
            count++
            if (card[2].startsWith("Научное название:")) tax++
        }
        check(count == 999 && tax == 822)
        check(cards[r59Key("Расскажи про рысь?")]?.first() == "mammal-eurasian-lynx")
        check(cards[r59Key("Можно ли есть неизвестный гриб?")] == null)
        println("R59 Android JSON PASS: $count active, $tax taxonomy")
    }
}