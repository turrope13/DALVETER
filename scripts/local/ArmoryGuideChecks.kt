package ru.dikora.app.data.armory

fun main() {
    var count=0
    fun test(name:String, block:()->Unit){block();count++;println("PASS $name")}
    test("unique articles and official HTTPS links") {
        check(armoryGuide.size==9 && armoryGuide.map { it.id }.distinct().size==9)
        check(armoryGuide.mapNotNull { it.source }.all { java.net.URI(it).scheme=="https" })
    }
    test("empty search and topics") {
        check(searchArmoryGuide("",ArmoryGuideTopic.ALL)==armoryGuide)
        for(topic in ArmoryGuideTopic.entries.filter { it!=ArmoryGuideTopic.ALL }) check(searchArmoryGuide("",topic).all { it.topic==topic } && searchArmoryGuide("",topic).isNotEmpty())
    }
    test("normalized words and case") {
        check(searchArmoryGuide("  ПОСТОРОННИХ  ДЕТЕЙ ",ArmoryGuideTopic.ALL).any { it.id=="access" })
        check(searchArmoryGuide("несет",ArmoryGuideTopic.SAFETY).any { it.id=="storage" })
    }
    test("unknown and oversize search") {
        check(searchArmoryGuide("неизвестный термин xyz",ArmoryGuideTopic.ALL).isEmpty())
        check(searchArmoryGuide("а".repeat(121),ArmoryGuideTopic.ALL).isEmpty())
    }
    test("all checklist subsets") {
        val checks=ArmorySafetyCheck.entries
        for(mask in 0 until (1 shl checks.size)) {
            val selected=checks.filterIndexed { index,_ -> mask and (1 shl index) != 0 }.toSet()
            check(armorySafetyReview(selected)==(Integer.bitCount(mask) to checks.size))
        }
    }
    println("Armory guide: $count scenarios passed")
}
