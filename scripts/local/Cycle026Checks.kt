package ru.dikora.app.data.ai

import ru.dikora.app.data.core.*

internal fun cycle026Checks(test: (String, () -> Unit) -> Unit) {
    data class Row(val id: String, val label: String, val active: Boolean = false)
    val a = Row("a", "Озеро Ёлки", true)
    val b = Row("b", "Речной поход")
    fun review(vararg rows: Row) = reviewOfflineRecords(rows.toList(), Row::id)
    test("026 empty snapshot") { check(review().records.isEmpty() && !review().hasIssues) }
    test("026 identity preserves encounter order") { check(review(b,a).records == listOf(b,a)) }
    test("026 exact duplicates collapse") { check(review(a,a).records == listOf(a) && !review(a,a).hasIssues) }
    test("026 conflicts exclude both") { val r=review(a,a.copy(label="Иное"),b); check(r.records==listOf(b) && r.conflictCount==1) }
    test("026 conflicts cannot reappear") { check(review(a,a.copy(active=false),a).records.isEmpty()) }
    test("026 blank identity excluded") { val r=review(a,Row(" ","Нет")); check(r.records==listOf(a) && r.blankCount==1) }
    test("026 different identities independent") { check(review(a,b.copy(label=a.label)).records.size==2) }
    test("026 one active record") { check(uniqueActiveRecord(listOf(a,b),Row::active)==a) }
    test("026 multiple active records no arbitrary selection") { check(uniqueActiveRecord(listOf(a,b.copy(active=true)),Row::active)==null) }
    test("026 zero active records") { check(uniqueActiveRecord(listOf(b),Row::active)==null) }
    fun filter(q: String) = filterOfflineOverview(listOf(a,b), q) { sequenceOf(it.label, if(it.active) "Активный" else "Завершённый") }
    test("026 summary normalizes Russian yo") { check(filter("елки")==listOf(a)) }
    test("026 summary terms across fields") { check(filter("активный озеро")==listOf(a)) }
    test("026 summary does not combine unrelated rows") { check(filter("река озеро").isEmpty()) }
    test("026 blank query retains summary") { check(filter(" ")==listOf(a,b)) }
    test("026 oversized query rejected") { check(filter("а".repeat(257)).isEmpty()) }
    test("026 punctuation-only query rejected") { check(filter("!!!").isEmpty()) }
    test("026 bounded large review") { val rows=(1..10000).map { Row(it.toString(),"Объект") }; check(reviewOfflineRecords(rows+rows,Row::id).records.size==10000) }
    test("026 full new question not a follow-up") { check(!AiFollowUpPolicy.isFollowUp("Где тихий берег?")) }
    test("026 standalone greeting does not inherit") { check(!AiFollowUpPolicy.isFollowUp("Привет")) }
    test("026 explicit pronoun recognized") { check(AiFollowUpPolicy.isFollowUp("А как там?")) }
    test("026 explicit continuation recognized") { check(AiFollowUpPolicy.isFollowUp("Подробнее")) }
    test("026 uses nearest user turn only") { check(AiFollowUpPolicy.previousTopic("Подробнее",listOf("Щука","Палатка"))=="Палатка") }
    test("026 no stale topic across unresolved follow-up") { check(AiFollowUpPolicy.previousTopic("Подробнее",listOf("Щука","А там?"))==null) }
    test("026 duplicate question not inherited") { check(AiFollowUpPolicy.previousTopic("Подробнее",listOf("Подробнее"))==null) }
    test("026 no history is safe") { check(AiFollowUpPolicy.previousTopic("Подробнее",emptyList())==null) }
    test("026 prior turn redaction") { check(AiFollowUpPolicy.previousTopic("Подробнее",listOf("Палатка password=secret123"))?.contains("secret123")==false) }
    val manager=DialogueContextManager()
    val history=listOf(AiMessage(role=AiMessageRole.USER,text="Щука"),AiMessage(role=AiMessageRole.ASSISTANT,text="Палатка"))
    test("026 generated assistant text cannot set topic") { check(manager.enrichQueryWithContext("Подробнее",history).contains("щук",true)) }
    test("026 new topic overrides pronoun") { check(manager.enrichQueryWithContext("А как там с погодой?",history)=="А как там с погодой?") }
    test("026 explicit gear overrides prior species") { check(manager.enrichQueryWithContext("А эта палатка?",history)=="А эта палатка?") }
    test("026 unrelated short question has general intent") { check(AiIntentRecognizer.recognize("Привет",history).first==AiIntent.GENERAL_DIALOGUE) }
    test("026 follow-up intent preserves nearest fishing topic") { check(AiIntentRecognizer.recognize("Подробнее",history).first==AiIntent.FISHING_ADVICE) }
    test("026 weather priority remains explicit") { check(AiIntentRecognizer.recognize("А там прогноз?",history).first==AiIntent.WEATHER_ANALYSIS) }
    test("026 explicit safety priority remains") { check(AiIntentRecognizer.recognize("Что делать при укусе?",history).first==AiIntent.SAFETY_ADVICE) }
    val launch = AiLaunchContext(AiModule.MAP, "place-a")
    fun route(q: String, mode: AiMode=AiMode.LOCAL, previous: List<String> = emptyList()) = AiTopicRouting.resolve(q, mode, launch, previous)
    test("026 explicit weather overrides launched map") { check(route("А там прогноз?").module==AiModule.WEATHER) }
    test("026 explicit selected mode wins") { check(route("Погода",AiMode.GEAR).module==AiModule.GEAR) }
    test("026 follow-up reads prior gear module") { val r=route("Подробнее",previous=listOf("Снаряжение","Палатка")); check(r.module==AiModule.GEAR && r.inherited && !r.query.contains("Снаряжение")) }
    test("026 explicit species prevents old gear context") { val r=route("А как там с щукой?",previous=listOf("Палатка")); check(r.module==AiModule.KNOWLEDGE && !r.inherited) }
    test("026 prior unrelated greeting is not a topic") { val r=route("Подробнее",previous=listOf("Привет")); check(r.module==AiModule.MAP && !r.inherited) }
    test("026 data mode does not silently use launch") { check(route("Привет",AiMode.DATA).module==null) }
    test("026 explicit mode does not import history") { val r=route("Подробнее",AiMode.SAFETY,listOf("Палатка")); check(r.module==AiModule.SAFETY && !r.inherited) }
    test("026 follow-up prior weather intent") { check(AiIntentRecognizer.recognize("Подробнее",listOf(AiMessage(role=AiMessageRole.USER,text="Прогноз погоды"))).first==AiIntent.WEATHER_ANALYSIS) }
    test("026 show more continuation") { check(AiFollowUpPolicy.isFollowUp("Покажи ещё")) }

    test("026 existing lure pronoun regression") { check(manager.enrichQueryWithContext("какие блесны для неё подходят?", history).contains("щук", true)) }
    test("026 route preserves referenced fishing species") { val r=route("какие блесны для неё подходят?",previous=listOf("Щука")); check(r.inherited && r.query.contains("Щука")) }
    test("027 route topic overrides inherited gear") { val r=route("А как там с маршрутом?",previous=listOf("Палатка"));check(r.module==AiModule.MAP && !r.inherited) }
    test("027 offline maps inflection recognized") { check(AiTopicRouting.topicModule("Проверить офлайн-карты")==AiModule.MAP) }
    test("027 GPX and MBTiles recognized") { check(AiTopicRouting.topicModule("Импорт GPX")==AiModule.MAP && AiTopicRouting.topicModule("MBTiles")==AiModule.MAP) }
    test("027 weather still explicit") { check(AiTopicRouting.topicModule("Прогноз погоды на маршруте")==AiModule.WEATHER) }
    test("027 plan still explicit") { check(AiTopicRouting.topicModule("План маршрута")==AiModule.PLANNER) }
    test("027 route words do not match substrings") { check(!AiTopicRouting.requiresRouteOrMapFile("электрек")) }
    test("027 ordinary saved place not route geometry request") { check(!AiTopicRouting.requiresRouteOrMapFile("Избранное место")) }
    test("026 gear object demonstrative is not a fishing reference") { check(!AiFollowUpPolicy.hasObjectReference("А эта палатка?")) }

    test("026 species inflection compatibility") { val e=AiEntityExtractor.extract("собери снасти на щуку и судака зимой"); check("щук" in e.species && "судак" in e.species && e.season=="зима" && e.wantsAction) }
    test("026 ordinary words are not species") { check(AiEntityExtractor.extract("Есть сомнение в выборе").species.isEmpty()) }
    test("026 salmon does not become moose") { check(AiEntityExtractor.extract("Лосось").species.none { it in setOf("лос", "лось") }) }

    test("026 salmon and moose intent separated") { check(AiIntentRecognizer.recognize("Лосось",emptyList()).first==AiIntent.FISHING_ADVICE && AiIntentRecognizer.recognize("Лоси",emptyList()).first==AiIntent.HUNTING_ADVICE) }

}

fun main() {
    var passed=0
    var failed=0
    cycle026Checks { name, block ->
        try { block(); println("PASS $name"); passed++ }
        catch (e: Throwable) { println("FAIL $name: ${e.message}"); failed++ }
    }
    println("$passed scenarios passed, $failed failed")
    check(failed==0)
}
