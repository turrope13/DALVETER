import ru.dikora.app.data.gear.*
import java.time.LocalDate
private fun day(s: String) = LocalDate.parse(s)
private val today = day("2026-12-11")
private fun item(id: String = "a", qty: Int = 2, care: GearCare = GearCare()) = GearItem(id, id, GearCategory.OTHER, GearDirection.UNIVERSAL, null, null, null, null, GearCondition.GOOD, null, qty, "", "", 1, 1, care)
private fun draft(care: GearCare? = null) = GearDraft("a", "a", GearCategory.OTHER, GearDirection.UNIVERSAL, null, "", "", null, GearCondition.GOOD, null, 2, "", "", care = care)
private fun kit(vararg ids: String) = GearKit("kit", "kit", ids.toList(), false)
private var count = 0
private fun scenario(name: String, block: () -> Unit) { block(); count++; println("PASS $name") }
fun main() {
 scenario("legacy fields absent") { check(GearCare.fromStored(null,null,null)==GearCare()) }
 scenario("stored properties roundtrip") { check(GearCare.fromStored(1250L,"2027-01-03","2026-12-20")==GearCare(1250,day("2027-01-03"),day("2026-12-20"))) }
 scenario("invalid stored mass") { for(v in listOf("12",1.5,-1L,100_000_001L)) check(runCatching{GearCare.fromStored(v,null,null)}.isFailure) }
 scenario("zero distinct from missing") { check(GearCare.fromStored(0,null,null).unitGrams==0L) }
 scenario("invalid stored dates") { for(v in listOf("2026-02-29","2026-12-1","",20261211,"0000-01-01")) check(runCatching{GearCare.fromStored(null,v,null)}.isFailure) }
 scenario("leap date") { check(GearCare.fromStored(null,"2028-02-29",null).expiresOn==day("2028-02-29")) }
 scenario("blank fields clear properties") { check(parseGearCare(""," ","")==GearCare()) }
 scenario("invalid form") { check(parseGearCare("1.5","","")==null && parseGearCare("10","2026-13-01","")==null) }
 scenario("legacy edits preserve properties") { val original=item(care=GearCare(150)); check(draft().toItem(original,null).care==original.care) }
 scenario("explicit edit clears properties") { check(draft(GearCare()).toItem(item(care=GearCare(150)),null).care==GearCare()) }
 scenario("packing default mass") { check(estimateGearPack(kit("a"),listOf(item(care=GearCare(250))),emptyMap())!!.completeGrams==250L) }
 scenario("temporary override") { check(estimateGearPack(kit("a"),listOf(item(care=GearCare(250))),mapOf("a" to GearPackInput(2,300)))!!.completeGrams==600L) }
 scenario("explicit unknown override") { check(estimateGearPack(kit("a"),listOf(item(care=GearCare(250))),mapOf("a" to GearPackInput(1,null)))!!.completeGrams==null) }
 scenario("ambiguous inventory mass") { val r=estimateGearPack(kit("a"),listOf(item(care=GearCare(250)),item(care=GearCare(300))),emptyMap())!!; check(r.knownGrams==0L && r.completeGrams==null) }
 scenario("inventory mass uses available quantity") { val r=summarizeGearMass(listOf(item(care=GearCare(250)))); check(r.knownGrams==500L && r.completeGrams==500L) }
 scenario("inventory mass unknown not zero") { val r=summarizeGearMass(listOf(item(care=GearCare(250)),item("b"))); check(r.knownGrams==500L && r.completeGrams==null && r.unresolvedIds==setOf("b")) }
 scenario("inventory mass conflicts") { val r=summarizeGearMass(listOf(item(care=GearCare(250)),item(care=GearCare(300)))); check(r.completeGrams==null && r.unresolvedIds==setOf("a")) }
 scenario("past and today") { check(gearDueStatus(day("2026-12-10"),today,today)==GearDueStatus.PAST); check(gearDueStatus(today,today,today)==GearDueStatus.TODAY) }
 scenario("trip horizon inclusive") { check(gearDueStatus(day("2026-12-15"),today,day("2026-12-15"))==GearDueStatus.UPCOMING) }
 scenario("outside horizon") { check(gearDueStatus(day("2026-12-16"),today,day("2026-12-15"))==GearDueStatus.LATER) }
 scenario("unknown date") { check(gearDueStatus(null,today,today)==GearDueStatus.NOT_SET) }
 println("DALVETER gear care: $count scenarios passed")
}
