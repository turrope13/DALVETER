package ru.dikora.app.data.core
fun main() {
    var count=0
    fun test(name:String, block:()->Boolean) { check(block()) {name};println("PASS $name");count++ }
    test("zero") { parseFieldMoneyKopecks("0")==0L }
    test("comma") { parseFieldMoneyKopecks("12,34")==1234L }
    test("dot") { parseFieldMoneyKopecks("12.34")==1234L }
    test("single digit cents") { parseFieldMoneyKopecks(" 7,5 ")==750L }
    test("exact cent") { parseFieldMoneyKopecks("0,01")==1L }
    test("maximum") { parseFieldMoneyKopecks("999999999,99")==99999999999L }
    test("negative") { parseFieldMoneyKopecks("-1")==null }
    test("fraction too long") { parseFieldMoneyKopecks("0.001")==null }
    test("scientific notation") { parseFieldMoneyKopecks("1e2")==null }
    test("empty") { parseFieldMoneyKopecks("")==null }
    test("overflow input") { parseFieldMoneyKopecks("99999999999999999999")==null }
    test("sum exact") { estimateFieldBudget(1000,listOf(1,2,3,4,5))==FieldBudgetEstimate(15,985,0) }
    test("overspend") { estimateFieldBudget(10,listOf(1,2,3,4,5))==FieldBudgetEstimate(15,0,5) }
    test("equal") { estimateFieldBudget(15,listOf(1,2,3,4,5))==FieldBudgetEstimate(15,0,0) }
    test("large sum") { estimateFieldBudget(0,List(5){100000000000L})?.totalKopecks==500000000000L }
    test("negative category") { estimateFieldBudget(0,listOf(0,0,0,0,-1))==null }
    test("wrong number of categories") { estimateFieldBudget(0,listOf(0,0))==null }
    test("invalid budget") { estimateFieldBudget(-1,List(5){0})==null }
    test("invalid category bound") { estimateFieldBudget(0,List(5){Long.MAX_VALUE})==null }
    test("format exact") { formatFieldMoney(1234)=="12,34 ₽" && formatFieldMoney(1)=="0,01 ₽" }
    fun group(base:Long,reserve:Int,people:Int,budget:Long=0) = estimateFieldGroupBudget(budget,listOf(base,0,0,0,0),reserve,people)
    test("group budget zero") { group(0,100,100)?.totalKopecks==0L }
    test("group reserve rounds up exactly") { group(1,1,1)?.reserveKopecks==1L }
    test("group reserve exact") { group(1000,25,2)?.reserveKopecks==250L }
    test("group no reserve") { group(123,0,2)?.totalKopecks==123L }
    test("group equal division") { group(120,0,3)?.let{it.lowerShareKopecks==40L && it.higherShareCount==0 && it.higherShareKopecks==40L}==true }
    test("group cent remainder") { group(100,0,3)?.let{it.lowerShareKopecks==33L && it.higherShareKopecks==34L && it.higherShareCount==1}==true }
    test("group fewer cents than people") { group(1,0,100)?.let{it.lowerShareKopecks==0L && it.higherShareCount==1}==true }
    test("group reserve causes overrun") { group(100,20,1,110)?.overrunKopecks==10L }
    test("group positive balance") { group(100,20,2,150)?.remainingKopecks==30L }
    test("group invalid reserve") { group(100,-1,1)==null && group(100,101,1)==null }
    test("group invalid people") { group(100,0,0)==null && group(100,0,101)==null }
    test("group invalid costs") { group(-1,0,1)==null && group(Long.MAX_VALUE,0,1)==null }
    test("group maximum bounded total") { estimateFieldGroupBudget(100000000000L,List(5){100000000000L},100,100)?.totalKopecks==1000000000000L }
    test("group invariant all cents distributed") { (1..100).all { people -> (0..100).all { cents -> group(cents.toLong(),17,people)?.let { it.lowerShareKopecks*(people-it.higherShareCount)+it.higherShareKopecks*it.higherShareCount==it.totalKopecks }==true } } }
    fun battery(m:String,v:String)=fieldBatteryCapacityWh(m.toBigDecimal(),v.toBigDecimal())
    test("battery 10000 mAh at 3.7 V is 37 Wh") { battery("10000","3.7")?.compareTo("37".toBigDecimal())==0 }
    test("battery voltage cannot be omitted or zero") { battery("10000","0")==null }
    test("battery negative charge rejected") { battery("-1","3.7")==null }
    test("battery voltage bound enforced") { battery("10000","1001")==null }
    test("battery energy bound enforced") { battery("10000000","1000")==null }
    test("battery minimum accepted") { battery("1","0.1")?.compareTo("0.0001".toBigDecimal())==0 }
    test("battery precision conservatively rounded") { battery("1.123456","0.123456")?.compareTo("0.000138".toBigDecimal())==0 }
    test("battery conversion integrates with power budget") { battery("20000","3.7")?.let{estimateFieldPower(it,"10".toBigDecimal(),80)}?.runtimeHours?.compareTo("5.92".toBigDecimal())==0 }
    test("battery exact maximum energy") { battery("100000000","10")?.compareTo("1000000".toBigDecimal())==0 }
    test("battery unsupported precision rejected") { battery("1.1234567","3.7")==null }
    test("travel boundary and ceiling") {
        estimateFieldTravel("0.000001".toBigDecimal(), "300".toBigDecimal(), 0) == FieldTravelEstimate(1, 1)
    }
    test("travel rejects excess precision and negative scale") {
        estimateFieldTravel("0.0000001".toBigDecimal(), "1".toBigDecimal(), 0) == null &&
            estimateFieldTravel("1E+1".toBigDecimal(), "1".toBigDecimal(), 0) == null
    }
    test("fuel rate endpoints") {
        estimateFieldFuel("0".toBigDecimal(), "0.000001".toBigDecimal(), 100) != null &&
            estimateFieldFuel("1".toBigDecimal(), "0".toBigDecimal(), 0) == null
    }
    test("supplies available zero versus absent") {
        val zero = estimateFieldSupplies("24".toBigDecimal(), 1, "1".toBigDecimal(), "0".toBigDecimal(), 0)
        val absent = estimateFieldSupplies("24".toBigDecimal(), 1, "1".toBigDecimal(), null, 0)
        zero?.deficit?.compareTo("1".toBigDecimal()) == 0 && absent?.deficit == null
    }
    test("supplies reject invalid availability precision") {
        estimateFieldSupplies("24".toBigDecimal(), 1, "1".toBigDecimal(), "1.0000000".toBigDecimal(), 0) == null
    }
    test("route rejects nonfinite geometry") {
        estimateFieldRouteBudget(Double.NaN, "1".toBigDecimal(), "10".toBigDecimal(), 0, null, 0) == null &&
            estimateFieldRouteBudget(Double.POSITIVE_INFINITY, "1".toBigDecimal(), "10".toBigDecimal(), 0, null, 0) == null
    }
    test("return budget rejects overflow and impossible estimate") {
        compareFieldReturnBudget(FieldTravelEstimate(0, Long.MAX_VALUE), 1, 1) == null &&
            compareTripToPlan(FieldTravelEstimate(2, 1), 5) == null
    }
    test("money exact maximum and just beyond") {
        parseFieldMoneyKopecks("1000000000,00") == 100000000000L &&
            parseFieldMoneyKopecks("1000000000,01") == null
    }
    test("expedition rates accept consistent Russian grouping") {
        listOf("12 500,50", "12\u00A0500,50", "12\u202F500.50").all {
            ru.dikora.app.data.planner.parseExpeditionRate(it)?.compareTo("12500.50".toBigDecimal()) == 0
        } && ru.dikora.app.data.planner.parseExpeditionRate("1 000 000") == "1000000".toBigDecimal()
    }
    test("expedition rates reject invalid grouping precision and range") {
        listOf("12 50,50", "1 000\u00A0000", "0 123", "1 000 001", "12 000,12345", "1\t000", "1e3").all {
            ru.dikora.app.data.planner.parseExpeditionRate(it) == null
        }
    }
    test("grouped expedition rates integrate with resource totals and stock") {
        val rate = ru.dikora.app.data.planner.parseExpeditionRate("12 500,50")
        val estimate = ru.dikora.app.data.planner.estimateExpeditionResources(1440, 2, null, null, rate, 10)
        val stock = ru.dikora.app.data.planner.compareExpeditionStock(estimate?.budget, "30000".toBigDecimal())
        estimate?.budget?.compareTo("27501.10".toBigDecimal()) == 0 &&
            stock?.surplus?.compareTo("2498.90".toBigDecimal()) == 0
    }
    println("TOTAL $count passed")
}
