import ru.dikora.app.data.planner.*
import java.math.BigDecimal
fun main() {
    var count = 0
    fun test(name: String, body: () -> Unit) { body(); count++; println("PASS $name") }
    fun parse(people: String = "2", water: String = "3,5", food: String = "1", cost: String = "100", reserve: String = "10", ws: String = "5", fs: String = "2", bs: String = "500", fixed: String = "50") =
        parseTripResourceProfile(people, water, food, cost, reserve, ws, fs, bs, fixed)
    val p = requireNotNull(parse())
    test("Russian decimals") { check(p.waterRate == BigDecimal("3.5")) }
    test("blank stock unknown") { check(parse(ws = "")!!.waterStock == null) }
    test("explicit zero stock") { check(parse(ws = "0")!!.waterStock == BigDecimal.ZERO) }
    test("invalid stock rejected") { check(parse(ws = "abc") == null) }
    test("negative rate rejected") { check(parse(water = "-1") == null) }
    test("exponent rejected") { check(parse(cost = "1e3") == null) }
    test("people lower bound") { check(parse(people = "0") == null) }
    test("people upper bound") { check(parse(people = "1001") == null) }
    test("reserve upper bound") { check(parse(reserve = "101") == null) }
    test("invalid fixed cost") { check(parse(fixed = "1000001") == null) }
    test("daily and fixed budget plus reserve") { check(estimateTripProfile(1440,p)!!.budget == BigDecimal("275.00")) }
    test("fixed only budget") { check(estimateTripProfile(1440,parse(cost="")!!)!!.budget == BigDecimal("55.00")) }
    test("missing all budget") { check(estimateTripProfile(1440,parse(cost="",fixed="")!!)!!.budget == null) }
    test("water reserve") { check(estimateTripProfile(1440,p)!!.waterLiters == BigDecimal("7.70")) }
    test("duration invalid") { check(estimateTripProfile(0,p) == null) }
    test("fixed cost rounded once") { check(estimateTripProfile(1,parse(people="1",cost="1",fixed="0.0001",reserve="0")!!)!!.budget == BigDecimal("0.01")) }
    test("stock deficit") { check(compareExpeditionStock(estimateTripProfile(1440,p)!!.waterLiters,p.waterStock)!!.deficit == BigDecimal("2.70")) }
    test("invalid constructed profile") { check(!p.copy(participants=0).isValid()) }
    test("invalid constructed decimal") { check(!p.copy(foodStock=BigDecimal("-1")).isValid()) }
    test("blank inputs retain unknown") { val q=parse(water="",food="",cost="",ws="",fs="",bs="",fixed="")!!; check(estimateTripProfile(60,q)!!.waterLiters == null) }
    val large = " ".repeat(100_000)
    test("oversized direct rate") { check(parseExpeditionRate(large + "1") == null) }
    test("oversized digits") { check(parseExpeditionRate("9".repeat(100_000)) == null) }
    test("rate input boundary") { check(parseExpeditionRate(" ".repeat(63) + "1") == BigDecimal.ONE); check(parseExpeditionRate(" ".repeat(64) + "1") == null) }
    test("oversized participant count") { check(parse(people = large + "1") == null) }
    test("oversized reserve") { check(parse(reserve = large + "0") == null) }
    test("oversized optional fields") {
        check(listOf(parse(water=large), parse(food=large), parse(cost=large), parse(ws=large), parse(fs=large), parse(bs=large), parse(fixed=large)).all { it == null })
    }
    test("participant input is never silently truncated") {
        check(boundedExpeditionInput("10000") == "10000")
        check(parse(people = boundedExpeditionInput("10000")) == null)
    }
    test("reserve input is never silently truncated") {
        check(boundedExpeditionInput("1000") == "1000")
        check(parse(reserve = boundedExpeditionInput("1000")) == null)
    }
    test("grouped maximum rate retains all digits") {
        check(parseExpeditionRate(boundedExpeditionInput("1 000 000,0000")) == BigDecimal("1000000.0000"))
        check(parseExpeditionRate(boundedExpeditionInput("1 000 000,00001")) == null)
    }
    test("oversized editor input is bounded but remains invalid") {
        val raw = boundedExpeditionInput("1" + " ".repeat(100_000))
        check(raw.length == MAX_RESOURCE_INPUT_LENGTH + 1)
        check(parseExpeditionRate(raw) == null)
        check(parse(ws = raw) == null)
    }
    println("$count planner resource scenarios passed")
}
