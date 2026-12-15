package dalveter.ai.engine

fun routerTests() {
    var count = 0
    fun expect(label: String, actual: Any?, expected: Any?) {
        check(actual == expected) { "$label: expected $expected, got $actual" }
        count++; println("PASS $label")
    }
    fun model(id: String, memory: Long, rank: Int, caps: Set<Capability> = setOf(Capability.TEXT)) =
        Model(id, caps, memory, rank, true, true, true, true)
    val lite = model("lite", 700, 1)
    val smart = model("smart", 1800, 2, setOf(Capability.TEXT, Capability.IMAGE))
    val pro = model("pro", 3500, 3, setOf(Capability.TEXT, Capability.IMAGE, Capability.AUDIO))
    val r = ModelRouter(listOf(lite, smart, pro))
    val ample = Device(6000, 1000)
    val tight = Device(1600, 500)
    val text = Request(Capability.TEXT)
    val none = Route.KnowledgeOnly("no_verified_compatible_model")
    expect("auto", r.select(text, ample), Route.Local("pro"))
    expect("memory fallback", r.select(text, tight), Route.Local("lite"))
    expect("lite", r.select(text.copy(mode=Mode.LITE), ample), Route.Local("lite"))
    expect("smart", r.select(text.copy(mode=Mode.SMART), ample), Route.Local("smart"))
    expect("custom", r.select(text.copy(mode=Mode.CUSTOM, customId="lite"), ample), Route.Local("lite"))
    expect("custom not installed", r.select(text.copy(mode=Mode.CUSTOM, customId="missing"), ample), none)
    expect("custom missing id", r.select(text.copy(mode=Mode.CUSTOM), ample), Route.KnowledgeOnly("custom_id_missing"))
    expect("image", r.select(Request(Capability.IMAGE), ample), Route.Local("pro"))
    expect("image tight", r.select(Request(Capability.IMAGE), tight), Route.Unavailable("no_verified_compatible_model"))
    expect("audio", r.select(Request(Capability.AUDIO), ample), Route.Local("pro"))
    expect("reserve", r.select(text, Device(500,1000)), none)
    expect("low memory", r.select(text, ample.copy(lowMemory=true)), Route.KnowledgeOnly("low_memory"))
    expect("uninstalled", ModelRouter(listOf(lite.copy(installed=false))).select(text, ample), none)
    expect("unverified checksum", ModelRouter(listOf(lite.copy(integrityVerified=false))).select(text, ample), none)
    expect("unreviewed license", ModelRouter(listOf(lite.copy(licenseReviewed=false))).select(text, ample), none)
    expect("unverified runtime", ModelRouter(listOf(lite.copy(runtimeVerified=false))).select(text, ample), none)
    expect("empty catalog", ModelRouter(emptyList()).select(text, ample), none)
    expect("deterministic tie", ModelRouter(listOf(lite.copy(id="z"),lite.copy(id="a"))).select(text, ample), Route.Local("a"))
    expect("exact budget", r.select(text, Device(1200,500)), Route.Local("lite"))
    expect("duplicate rejected", runCatching { ModelRouter(listOf(lite,lite)) }.isFailure, true)
    println("TOTAL $count passed")
}
