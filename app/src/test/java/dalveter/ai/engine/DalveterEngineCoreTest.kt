package dalveter.ai.engine

import java.io.ByteArrayInputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.fail
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Coverage for the `dalveter.ai.engine` core (previously 0 tests):
 * GGUF header sanity, model routing policy, resource gates, read-approval gate,
 * generation request validation and the verified catalog evidence rules.
 */
class DalveterEngineCoreTest {

    // ---------- GgufProbe ----------

    private fun ggufBytes(
        magic: ByteArray = byteArrayOf(71, 71, 85, 70), // "GGUF"
        version: Int = 3,
        tensors: Long = 10,
        metadata: Long = 5,
        total: Int = 64,
    ): ByteArray {
        val header = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
        header.put(magic).putInt(version).putLong(tensors).putLong(metadata)
        return header.array() + ByteArray(total - 24)
    }

    private fun backendFailure(block: () -> Unit): BackendFailure {
        val thrown = runCatching(block).exceptionOrNull()
        assertTrue("expected BackendFailure, got $thrown", thrown is BackendFailure)
        return thrown as BackendFailure
    }

    @Test
    fun ggufHeaderParsesSupportedVersions() {
        for (version in listOf(2, 3)) {
            val header = GgufProbe.inspect(ByteArrayInputStream(ggufBytes(version = version)), 64L)
            assertEquals(GgufHeader(version, 10L, 5L), header)
        }
    }

    @Test
    fun ggufProbeRejectsShortFiles() {
        val failure = backendFailure { GgufProbe.inspect(ByteArrayInputStream(ggufBytes()), 23L) }
        assertEquals(ErrorCode.MODEL_INVALID, failure.code)
    }

    @Test
    fun ggufProbeRejectsBadMagicAndVersions() {
        val badMagic = backendFailure {
            GgufProbe.inspect(ByteArrayInputStream(ggufBytes(magic = byteArrayOf(80, 75, 3, 4))), 64L)
        }
        assertEquals(ErrorCode.MODEL_INVALID, badMagic.code)
        val oldVersion = backendFailure { GgufProbe.inspect(ByteArrayInputStream(ggufBytes(version = 1)), 64L) }
        assertEquals(ErrorCode.MODEL_INVALID, oldVersion.code)
        val futureVersion = backendFailure { GgufProbe.inspect(ByteArrayInputStream(ggufBytes(version = 4)), 64L) }
        assertEquals(ErrorCode.MODEL_INVALID, futureVersion.code)
    }

    @Test
    fun ggufProbeRejectsImpossibleCounts() {
        val noTensors = backendFailure { GgufProbe.inspect(ByteArrayInputStream(ggufBytes(tensors = 0)), 64L) }
        assertEquals(ErrorCode.MODEL_INVALID, noTensors.code)
        val tooMany = backendFailure { GgufProbe.inspect(ByteArrayInputStream(ggufBytes(metadata = 2_000_000)), 64L) }
        assertEquals(ErrorCode.MODEL_INVALID, tooMany.code)
    }

    @Test
    fun ggufProbeRejectsTruncatedStreams() {
        val truncated: InputStream = object : InputStream() {
            private var reads = 0
            override fun read(): Int = if (reads++ < 10) 0 else -1
            override fun read(b: ByteArray, off: Int, len: Int): Int {
                val n = minOf(len, 10 - reads)
                if (n <= 0) return -1
                reads += n
                b.fill(0, off, off + n)
                return n
            }
        }
        val failure = backendFailure { GgufProbe.inspect(truncated, 64L) }
        assertEquals(ErrorCode.MODEL_INVALID, failure.code)
    }

    // ---------- Model / Device invariants ----------

    private fun model(
        id: String = "qwen-3.5-0.8b",
        capabilities: Set<Capability> = setOf(Capability.TEXT),
        peakMiB: Long = 900,
        priority: Int = 1,
        installed: Boolean = true,
        integrity: Boolean = true,
        license: Boolean = true,
        runtime: Boolean = true,
    ) = Model(id, capabilities, peakMiB, priority, installed, integrity, license, runtime)

    private val roomy = Device(availableMiB = 8192, reserveMiB = 512)
    private val tight = Device(availableMiB = 900, reserveMiB = 512)

    @Test(expected = IllegalArgumentException::class)
    fun modelRejectsBlankId() {
        model(id = "  ")
    }

    @Test(expected = IllegalArgumentException::class)
    fun modelRejectsEmptyCapabilities() {
        model(capabilities = emptySet())
    }

    @Test(expected = IllegalArgumentException::class)
    fun modelRejectsPriorityOutsideOneToThree() {
        model(priority = 4)
    }

    @Test
    fun deviceBudgetNeverGoesNegative() {
        assertEquals(7680L, roomy.budgetMiB)
        val overcommitted = Device(availableMiB = 100, reserveMiB = 512)
        assertEquals(0L, overcommitted.budgetMiB)
    }

    // ---------- ModelRouter ----------

    @Test
    fun routerPrefersHigherPriorityThenSmallerThenId() {
        val models = listOf(
            model(id = "m-medium", priority = 2, peakMiB = 1200),
            model(id = "m-big", priority = 3, peakMiB = 2000),
            model(id = "m-small-b", priority = 3, peakMiB = 1500),
            model(id = "m-small-a", priority = 3, peakMiB = 1500),
        )
        val route = ModelRouter(models).select(Request(Capability.TEXT), roomy)
        assertEquals(Route.Local("m-small-a"), route) // p3 wins; tie on bytes → lowest id
    }

    @Test
    fun routerRequiresAllFourVerificationFlags() {
        val base = model(id = "m1")
        val incomplete = listOf(
            base.copy(integrityVerified = false),
            base.copy(licenseReviewed = false),
            base.copy(runtimeVerified = false),
            base.copy(installed = false),
        )
        for (candidate in incomplete) {
            val route = ModelRouter(listOf(candidate)).select(Request(Capability.TEXT), roomy)
            val reason = when (route) {
                is Route.KnowledgeOnly -> route.reason
                is Route.Unavailable -> route.reason
                is Route.Local -> fail("unverified model must not route locally: $candidate")
            }
            assertEquals("no_verified_compatible_model", reason)
        }
        assertEquals(Route.Local("m1"), ModelRouter(listOf(base)).select(Request(Capability.TEXT), roomy))
    }

    @Test
    fun routerRespectsCapabilityAndBudget() {
        val vision = model(id = "vision", capabilities = setOf(Capability.TEXT, Capability.IMAGE), peakMiB = 800)
        val router = ModelRouter(listOf(vision))
        assertEquals(Route.Local("vision"), router.select(Request(Capability.IMAGE), roomy))
        // Budget smaller than the model → no local route.
        val smallBudget = Device(availableMiB = 700, reserveMiB = 512)
        val fallback = router.select(Request(Capability.IMAGE), smallBudget) as Route.Unavailable
        assertEquals("no_verified_compatible_model", fallback.reason)
    }

    @Test
    fun routerTextFallsBackToKnowledgeAndImageDoesNot() {
        val router = ModelRouter(emptyList())
        val text = router.select(Request(Capability.TEXT), roomy)
        assertTrue(text is Route.KnowledgeOnly)
        val image = router.select(Request(Capability.IMAGE), roomy)
        assertTrue(image is Route.Unavailable)
    }

    @Test
    fun routerLowMemoryBlocksEverything() {
        val lowMem = Device(availableMiB = 8192, reserveMiB = 512, lowMemory = true)
        val router = ModelRouter(listOf(model()))
        assertEquals("low_memory", (router.select(Request(Capability.TEXT), lowMem) as Route.KnowledgeOnly).reason)
        assertEquals("low_memory", (router.select(Request(Capability.IMAGE), lowMem) as Route.Unavailable).reason)
    }

    @Test
    fun routerModeFilters() {
        val models = listOf(
            model(id = "p1", priority = 1, peakMiB = 500),
            model(id = "p2", priority = 2, peakMiB = 600),
            model(id = "p3", priority = 3, peakMiB = 700),
        )
        val router = ModelRouter(models)
        assertEquals(Route.Local("p1"), router.select(Request(Capability.TEXT, Mode.LITE), roomy))
        assertEquals(Route.Local("p2"), router.select(Request(Capability.TEXT, Mode.SMART), roomy))
        assertEquals(
            Route.Local("p3"),
            router.select(Request(Capability.TEXT, Mode.CUSTOM, customId = "p3"), roomy),
        )
        // CUSTOM without an id is a policy violation, not a lookup miss.
        assertEquals(
            "custom_id_missing",
            (router.select(Request(Capability.TEXT, Mode.CUSTOM), roomy) as Route.KnowledgeOnly).reason,
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun routerRejectsDuplicateModelIds() {
        ModelRouter(listOf(model(id = "dup"), model(id = "dup")))
    }

    // ---------- ResourcePolicy ----------

    private fun snapshot(
        available: Long = 4096,
        threshold: Long = 512,
        lowMemory: Boolean = false,
        thermal: Thermal = Thermal.NORMAL,
        battery: Int? = null,
        charging: Boolean = false,
    ) = ResourceSnapshot(available, threshold, lowMemory, thermal, battery, charging)

    @Test
    fun resourceReserveIsAtLeastFiveTwelveAndQuarterOfAvailable() {
        val reserve1 = ResourcePolicy.device(snapshot(available = 4096, threshold = 512)).reserveMiB
        assertEquals(1024L, reserve1) // max(512, 512, 4096/4)
        val reserve2 = ResourcePolicy.device(snapshot(available = 1024, threshold = 512)).reserveMiB
        assertEquals(512L, reserve2)
        val reserve3 = ResourcePolicy.device(snapshot(available = 8000, threshold = 1024)).reserveMiB
        assertEquals(2000L, reserve3)
    }

    @Test
    fun resourceBlockedOnMemoryThermalAndCriticalBattery() {
        assertTrue(ResourcePolicy.device(snapshot(lowMemory = true)).lowMemory)
        assertTrue(ResourcePolicy.device(snapshot(thermal = Thermal.HOT)).lowMemory)
        assertTrue(ResourcePolicy.device(snapshot(thermal = Thermal.CRITICAL)).lowMemory)
        assertTrue(ResourcePolicy.device(snapshot(battery = 10, charging = false)).lowMemory)
        assertFalse(ResourcePolicy.device(snapshot(battery = 10, charging = true)).lowMemory)
        assertFalse(ResourcePolicy.device(snapshot(battery = 11, charging = false)).lowMemory)
        assertFalse(ResourcePolicy.device(snapshot(thermal = Thermal.WARM)).lowMemory)
        assertFalse(ResourcePolicy.device(snapshot()).lowMemory)
    }

    @Test(expected = IllegalArgumentException::class)
    fun resourceSnapshotRejectsBatteryOutOfRange() {
        ResourceSnapshot(100, 100, false, Thermal.NORMAL, batteryPercent = 101, charging = false)
    }

    // ---------- GenerationRequest / MediaRef / Cancellation ----------

    @Test
    fun requestDefaultsToTextCapability() {
        val plain = GenerationRequest(prompt = "привет")
        assertEquals(Capability.TEXT, plain.capability)
        val withImage = GenerationRequest(prompt = "опиши", media = MediaRef("img-1", Capability.IMAGE))
        assertEquals(Capability.IMAGE, withImage.capability)
    }

    @Test(expected = IllegalArgumentException::class)
    fun requestRejectsBlankPrompt() {
        GenerationRequest(prompt = "   ")
    }

    @Test(expected = IllegalArgumentException::class)
    fun requestRejectsHugePrompt() {
        GenerationRequest(prompt = "x".repeat(16_385))
    }

    @Test(expected = IllegalArgumentException::class)
    fun requestRejectsZeroMaxTokens() {
        GenerationRequest(prompt = "ok", maxOutputTokens = 0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun mediaRefRejectsTextCapability() {
        MediaRef("x", Capability.TEXT)
    }

    @Test(expected = IllegalArgumentException::class)
    fun mediaRefRejectsUnsafeLocalIds() {
        MediaRef("../etc/passwd", Capability.IMAGE)
    }

    @Test
    fun cancellationIsStickyOnceCancelled() {
        val cancellation = Cancellation()
        assertFalse(cancellation.isCancelled)
        cancellation.cancel()
        assertTrue(cancellation.isCancelled)
    }

    // ---------- VerifiedCatalog ----------

    private fun artifact(
        id: String = "qwen-3.5-0.8b",
        sha: String = "a".repeat(64),
        bytes: Long = 1_000,
        backend: Backend = Backend.LLAMA_CPP,
        format: Format = Format.GGUF,
    ) = Artifact(
        modelId = id,
        revision = "rev-1",
        sha256 = sha,
        bytes = bytes,
        source = "https://example.com/models/$id",
        licenseId = "apache-2.0",
        licenseSource = "https://example.com/licenses/$id",
        backend = backend,
        format = format,
        capabilities = setOf(Capability.TEXT),
        estimatedPeakMiB = 900,
        priority = 1,
    )

    @Test(expected = IllegalArgumentException::class)
    fun artifactRejectsNonHttpsSource() {
        artifact().let { base ->
            Artifact(
                base.modelId, base.revision, base.sha256, base.bytes,
                "http://example.com/x", base.licenseId, base.licenseSource,
                base.backend, base.format, base.capabilities, base.estimatedPeakMiB, base.priority,
            )
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun artifactRejectsBackendFormatMismatch() {
        artifact(backend = Backend.LITERT, format = Format.GGUF)
    }

    @Test(expected = IllegalArgumentException::class)
    fun artifactRejectsUppercaseSha() {
        artifact(sha = "A".repeat(64))
    }

    @Test
    fun catalogDerivesTrustFlagsFromEvidence() {
        val a = artifact(id = "m1")
        val catalog = VerifiedCatalog(listOf(a))
        val goodEvidence = mapOf(
            "m1" to Evidence(
                sha256 = a.sha256, bytes = a.bytes, installed = true, licenseReviewed = true,
                testedBackend = a.backend, testedRevision = a.revision, testedCapabilities = a.capabilities,
            ),
        )
        val verified = catalog.models(goodEvidence).single()
        assertTrue(verified.installed)
        assertTrue(verified.integrityVerified)
        assertTrue(verified.licenseReviewed)
        assertTrue(verified.runtimeVerified)

        // Wrong bytes → integrity fails while license review (sha-based) still holds.
        val wrongBytes = goodEvidence.getValue("m1").copy(bytes = a.bytes + 1)
        val bytesFlags = catalog.models(mapOf("m1" to wrongBytes)).single()
        assertFalse(bytesFlags.integrityVerified)
        assertTrue(bytesFlags.licenseReviewed) // sha still matches; only bytes differ
        assertTrue(bytesFlags.installed)
        // Wrong sha → both integrity and license review fail.
        val wrongSha = goodEvidence.getValue("m1").copy(sha256 = "b".repeat(64))
        val shaFlags = catalog.models(mapOf("m1" to wrongSha)).single()
        assertFalse(shaFlags.integrityVerified)
        assertFalse(shaFlags.licenseReviewed)
        assertTrue(shaFlags.installed)

        // No evidence at all → nothing is trusted.
        val bare = catalog.models(emptyMap()).single()
        assertFalse(bare.installed)
        assertFalse(bare.integrityVerified)
        assertFalse(bare.licenseReviewed)
        assertFalse(bare.runtimeVerified)
    }

    @Test
    fun catalogReturnsDefensiveCopies() {
        // Multi-element capability set so to() yields a mutable LinkedHashSet under the hood.
        val a = artifact(id = "m1").copy(capabilities = setOf(Capability.TEXT, Capability.IMAGE))
        val catalog = VerifiedCatalog(listOf(a))
        val first = catalog.artifact("m1")!!
        val second = catalog.artifact("m1")!!
        assertNotSame(first, second) // defensive copy per lookup
        @Suppress("UNCHECKED_CAST")
        (first.capabilities as? MutableSet<Capability>)?.clear() // mutate only the returned copy
        assertEquals(setOf(Capability.TEXT, Capability.IMAGE), catalog.artifact("m1")!!.capabilities)
        assertNull(catalog.artifact("missing"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun catalogRejectsDuplicateModelIds() {
        VerifiedCatalog(listOf(artifact(id = "dup"), artifact(id = "dup")))
    }

    // ---------- ChatTools: ReadGate ----------

    @Test
    fun findArticleValidatesInput() {
        ReadAction.FindArticle("где огонь?")
        ReadAction.FindArticle("x".repeat(512))
        val thrown = runCatching { ReadAction.FindArticle("") }.exceptionOrNull()
        assertTrue("blank query must be rejected", thrown is IllegalArgumentException)
    }

    @Test
    fun readResultValidatesBounds() {
        ReadResult("текст", "source", observedAtEpochSeconds = 1L)
        ReadResult("текст", "source", observedAtEpochSeconds = null)
        val badTime = runCatching { ReadResult("текст", "source", observedAtEpochSeconds = 0L) }.exceptionOrNull()
        assertTrue(badTime is IllegalArgumentException)
        val badSource = runCatching { ReadResult("текст", "  ", null) }.exceptionOrNull()
        assertTrue(badSource is IllegalArgumentException)
    }

    @Test
    fun gateRequiresExplicitConsentAndConsumesApproval() {
        var calls = 0
        val gate = ReadGate { action ->
            calls++
            ReadResult("ok:${action.let { it::class.simpleName }}", "test", null)
        }
        val refused = gate.approve(ReadAction.FindArticle("q"), explicitUserConsent = false)
        assertNull(refused)
        assertNull(gate.execute(ReadApproval(ReadAction.CheckEquipment))) // forged, internal ctor not reachable

        val approval = gate.approve(ReadAction.CheckEquipment, explicitUserConsent = true)!!
        val result = gate.execute(approval)
        assertEquals("ok:CheckEquipment", result!!.text)
        assertEquals(1, calls)
        // One-use: the same approval never executes twice.
        assertNull(gate.execute(approval))
        assertEquals(1, calls)
    }

    @Test
    fun gateRevocationSuppressesPendingApproval() {
        var calls = 0
        val gate = ReadGate {
            calls++
            ReadResult("late", "test", null)
        }
        val approval = gate.approve(ReadAction.ReviewRoute, explicitUserConsent = true)!!
        gate.revoke()
        assertNull(gate.execute(approval))
        assertEquals(0, calls) // revoked before any adapter work started
    }

    @Test
    fun gateReplacingApprovalInvalidatesTheOlderOne() {
        val gate = ReadGate { ReadResult("v", "test", null) }
        val first = gate.approve(ReadAction.CheckEquipment, explicitUserConsent = true)!!
        val second = gate.approve(ReadAction.ReviewRoute, explicitUserConsent = true)!!
        assertNull(gate.execute(first)) // superseded
        assertEquals("v", gate.execute(second)!!.text)
    }

    @Test
    fun gateSwallowsAdapterFailuresButPropagatesCancellation() {
        val failing = ReadGate { throw IllegalStateException("boom") }
        val approval = failing.approve(ReadAction.CheckEquipment, explicitUserConsent = true)!!
        assertNull(failing.execute(approval))

        val cancelled = ReadGate { throw CancellationException("stop") }
        val cancelApproval = cancelled.approve(ReadAction.CheckEquipment, explicitUserConsent = true)!!
        val thrown = runCatching { cancelled.execute(cancelApproval) }.exceptionOrNull()
        assertTrue("CancellationException must propagate", thrown is CancellationException)
    }
}
