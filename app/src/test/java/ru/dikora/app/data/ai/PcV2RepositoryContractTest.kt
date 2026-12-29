package ru.dikora.app.data.ai

import android.app.Application
import android.content.Context
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.Base64
import java.security.MessageDigest
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import ru.dikora.app.data.InternalPlacePhotoStorage
import ru.dikora.app.data.LocalPlaceRepository
import ru.dikora.app.data.LocalStore
import ru.dikora.app.data.PlaceVisitStore
import ru.dikora.app.data.community.CommunityPhotoStore
import ru.dikora.app.data.community.CommunityRepository
import ru.dikora.app.data.community.SharedPreferencesCommunityStorage
import ru.dikora.app.data.gear.GearMaintenanceStore
import ru.dikora.app.data.gear.GearRepository
import ru.dikora.app.data.gear.InternalGearPhotoStorage
import ru.dikora.app.data.gear.SharedPreferencesGearStorage
import ru.dikora.app.data.journal.InternalJournalPhotoStore
import ru.dikora.app.data.journal.JournalDatabase
import ru.dikora.app.data.journal.JournalGearRepository
import ru.dikora.app.data.journal.JournalRepository
import ru.dikora.app.data.journal.SharedPreferencesJournalGearStorage
import ru.dikora.app.data.knowledge.KnowledgeCatalogProvider
import ru.dikora.app.data.knowledge.KnowledgeCatalog
import ru.dikora.app.data.knowledge.KnowledgeArticle
import ru.dikora.app.data.knowledge.KnowledgeCategory
import ru.dikora.app.data.knowledge.KnowledgeSourceStatus
import ru.dikora.app.data.knowledge.KnowledgeCatalogStorage
import ru.dikora.app.data.knowledge.KnowledgeCatalogLoadResult
import ru.dikora.app.data.knowledge.KnowledgeWriteResult
import ru.dikora.app.data.knowledge.KnowledgeRepository
import ru.dikora.app.data.knowledge.SharedPreferencesKnowledgePersonalStorage
import ru.dikora.app.data.planner.PlannerGearPreparationStore
import ru.dikora.app.data.planner.PlannerRepository
import ru.dikora.app.data.planner.PlannerTripLinksStore
import ru.dikora.app.data.planner.SharedPreferencesPlannerStorage
import ru.dikora.app.data.safety.SafetyRepository
import ru.dikora.app.data.safety.SharedPreferencesSafetyStorage
import ru.dikora.app.data.weather.SharedPreferencesWeatherStorage
import ru.dikora.app.data.weather.WeatherPhotoStore
import ru.dikora.app.data.weather.WeatherRepository

/** Actual storage and app repository; only in-process synthetic signed descriptors. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=Application::class)
class PcV2RepositoryContractTest {
    private val now = 1_798_000_000L
    private val challenge = "ab".repeat(16)
    private val nonce = "cd".repeat(16)
    private val question = "Придумай одно нейтральное приветствие."
    private val answer = "Синтетический ответ."
    private val remote = "Сервер ПК DALVETER · ответ удалённой модели; факты не проверены."
    private val fallback = "Сервер ПК недоступен · офлайн-ответ DALVETER."
    private fun keys() = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()
    private fun encoded(pair: KeyPair) = Base64.getEncoder().encodeToString(pair.public.encoded)
    private fun sign(pair: KeyPair, text: ByteArray) = Base64.getEncoder().encodeToString(
        Signature.getInstance("SHA256withECDSA").run { initSign(pair.private); update(text); sign() })
    private fun hash(text: String) = MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it.toInt() and 255) }

    private inner class Wire : PcV2ExchangeFactory, PcV2Exchange, PcV2Identity {
        val device = keys()
        val server = keys()
        var opens=0; var challenges=0; var asks=0; var closes=0
        var expires = now + 40
        var challengeMutation: (String) -> ByteArray = { it.toByteArray() }
        var answerMutation: (String) -> ByteArray = { it.toByteArray() }
        var askStatus = 200
        var afterOpen: () -> Unit = {}
        var afterChallenge: () -> Unit = {}
        var afterAsk: () -> Unit = {}
        var afterClose: () -> Unit = {}
        override fun publicKey() = encoded(device)
        override fun sign(message: ByteArray) = sign(device, message)
        override fun open(): PcV2Exchange { opens++; afterOpen(); return this }
        override suspend fun challenge(body: ByteArray): PcV2WireResponse {
            challenges++
            check(body.toString(Charsets.UTF_8) == "{\"device\":\"${encoded(device)}\"}") { "challenge payload" }
            val proof = sign(server, "DALVETER/v2/challenge\n${encoded(device)}\n$challenge\n$expires".toByteArray())
            afterChallenge()
            return PcV2WireResponse(200,challengeMutation("{\"challenge\":\"$challenge\",\"expiresAt\":$expires,\"proof\":\"$proof\"}"))
        }
        override suspend fun ask(body: ByteArray, authorization: String): PcV2WireResponse {
            asks++
            check(body.toString(Charsets.UTF_8) == "{\"question\":\"$question\",\"consent\":true,\"challenge\":\"$challenge\"}") { "ask payload" }
            val parts = authorization.removePrefix("Dalveter ").split('.')
            check(authorization.startsWith("Dalveter ") && parts.size==4 && parts[0]==encoded(device) &&
                parts[1]==now.toString() && parts[2]==nonce) { "authorization descriptor" }
            val verified = Signature.getInstance("SHA256withECDSA").run {
                initVerify(device.public); update("DALVETER/v2/ask\n$now\n$nonce\n".toByteArray()+body)
                verify(Base64.getDecoder().decode(parts[3]))
            }
            check(verified) { "request signature" }
            afterAsk()
            val proof = sign(server,"DALVETER/v2/reply\n$challenge\n$nonce\nremote_unverified\n${hash(answer)}".toByteArray())
            return PcV2WireResponse(askStatus,answerMutation("{\"version\":2,\"kind\":\"remote_unverified\",\"answer\":\"$answer\",\"proof\":\"$proof\"}"))
        }
        override fun close() { closes++; afterClose() }
        fun client() = AiPcV2Client(this,this,encoded(server),{now},{nonce})
    }

    private data class Fixture(val repo: AiRepository, val storage: AiStorage, val wire: Wire, val id: String) {
        fun read() = (storage.load() as AiLoadResult.Success).snapshot
    }

    private suspend fun withFixture(consent: Boolean = true, inject: Boolean = true, block: suspend (Fixture)->Unit) {
        val context = RuntimeEnvironment.getApplication()
        val name = "pc-v2-synthetic-" + UUID.randomUUID().toString()
        val prefs = context.getSharedPreferences(name,Context.MODE_PRIVATE)
        val storage=SharedPreferencesAiStorage(prefs)
        val wire=Wire()
        try {
            val repo=buildRepository(context,storage,if(inject)wire.client() else null)
            assertTrue(repo.updateProviderMode(AiProviderMode.AUTO) is AiWriteResult.Saved)
            assertTrue(repo.updateCloudSettings("",consent) is AiWriteResult.Saved)
            val snapshot=(repo.createConversation() as AiWriteResult.Saved).snapshot
            block(Fixture(repo,storage,wire,snapshot.conversations.single().id))
        } finally { assertTrue(prefs.edit().clear().commit()); context.deleteSharedPreferences(name) }
    }

    private fun directPermit(f:Fixture):PcServerPermit {
        val owner=Any()
        val stored=f.read()
        val permit=AiPilotRequestPermit.capture(f.storage,stored,stored.conversations.single())
        check(permit.begin())
        return PcServerPermit(PcServerSessionGrant.create(owner),owner,permit)
    }

    @Test fun signedRemoteRoundTripSendsOnlyStandaloneQuestion() = runBlocking {
        withFixture { f ->
            val inserted=f.storage.update { snap ->
                val conv=snap.conversations.single()
                snap.copy(conversations=listOf(conv.copy(messages=listOf(
                    AiMessage(role=AiMessageRole.USER,text="Синтетическая скрытая запись",createdAt=1L),
                    AiMessage(role=AiMessageRole.ASSISTANT,text="Синтетическая история",createdAt=2L)))))
            }
            assertTrue(inserted is AiWriteResult.Saved)
            val grant=f.repo.grantPcServerSession()
            assertNotNull("explicit PC session must be available",grant)
            val result=f.repo.askPcServer(f.id,question,AiMode.LOCAL,requireNotNull(grant))
            assertTrue("signed remote answer persisted",result is AiWriteResult.Saved)
            val reply=f.read().conversations.single().messages.last()
            assertEquals(answer,reply.text);assertEquals(remote,reply.evidenceSummary)
            assertTrue(reply.sources.isEmpty()&&reply.actionDraft==null)
            assertEquals(question,f.read().conversations.single().messages[2].text)
            assertEquals(listOf(1,1,1,1),listOf(f.wire.opens,f.wire.challenges,f.wire.asks,f.wire.closes))
            requireNotNull(grant).revoke()
        }
    }

    @Test fun protocolRejectsNoncanonicalUnsignedExpiredAndOversizedResponses()=runBlocking {
        val mutations=listOf<(Wire)->Unit>(
            { it.challengeMutation={ s->s.replace("\"proof\":","\"extra\":0,\"proof\":").toByteArray() } },
            { it.expires=now },
            { it.answerMutation={ s->s.replace(answer,"Другой ответ").toByteArray() } },
            { it.answerMutation={ s->s.replace("\"version\":2","\"version\":2,\"version\":2").toByteArray() } },
            { it.answerMutation={ ByteArray(16385) } },
            { it.answerMutation={ byteArrayOf(0xc3.toByte(),0x28) } }
        )
        var rejected=0
        for((i,mutate) in mutations.withIndex()) withFixture{f->
            mutate(f.wire)
            assertTrue("invalid signed envelope case $i",f.wire.client().ask(question,directPermit(f))===PcServerOutcome.Invalid)
            assertEquals(1,f.wire.opens);assertEquals(1,f.wire.closes)
            assertEquals(if(i<2)0 else 1,f.wire.asks)
            rejected++
        }
        assertEquals(6,rejected)
    }

    @Test fun protocolMapsStatusAndPropagatesCancellationWithoutRetry()=runBlocking {
        withFixture{f->
            f.wire.askStatus=429
            assertTrue("typed busy",f.wire.client().ask(question,directPermit(f))===PcServerOutcome.Busy)
            assertEquals(listOf(1,1,1,1),listOf(f.wire.opens,f.wire.challenges,f.wire.asks,f.wire.closes))
        }
        withFixture{f->
            f.wire.afterAsk={throw CancellationException("synthetic")}
            val failure=runCatching{f.wire.client().ask(question,directPermit(f))}.exceptionOrNull()
            assertTrue(failure is CancellationException);assertEquals(1,f.wire.closes);assertEquals(1,f.wire.asks)
        }
    }

    @Test fun revokedDuringChallengeStopsBeforeQuestionAndDoesNotSave()=runBlocking {
        withFixture{f->
            val grant=f.repo.grantPcServerSession()
            assertNotNull("explicit PC session must be available",grant)
            f.wire.afterChallenge={assertTrue(f.repo.updateCloudSettings("",false) is AiWriteResult.Saved)}
            val result=f.repo.askPcServer(f.id,question,AiMode.LOCAL,requireNotNull(grant))
            assertTrue(result is AiWriteResult.Failure)
            assertTrue(f.read().conversations.single().messages.isEmpty())
            assertFalse(f.read().preferences.isCloudConsentGranted)
            assertEquals(listOf(1,1,0,1),listOf(f.wire.opens,f.wire.challenges,f.wire.asks,f.wire.closes))
        }
    }

    @Test fun sessionRevokedDuringReplyOrCancelledNeverCommits()=runBlocking {
        for(cancel in listOf(false,true)) withFixture{f->
            val grant=f.repo.grantPcServerSession()
            assertNotNull("explicit PC session must be available",grant)
            val current=requireNotNull(grant)
            f.wire.afterAsk={if(cancel)throw CancellationException("synthetic") else current.revoke()}
            val before=f.read()
            val result=runCatching{f.repo.askPcServer(f.id,question,AiMode.LOCAL,current)}
            if(cancel)assertTrue(result.exceptionOrNull() is CancellationException)
            else assertTrue(result.getOrNull() is AiWriteResult.Failure)
            assertEquals(before,f.read());assertEquals(1,f.wire.asks);assertEquals(1,f.wire.closes)
        }
    }

    @Test fun localRefusalAndUnavailableFallbackAreNotLabeledRemote()=runBlocking {
        withFixture{f->
            val grant=f.repo.grantPcServerSession()
            assertNotNull("explicit PC session must be available",grant)
            val current=requireNotNull(grant)
            assertTrue(f.repo.askPcServer(f.id,"Можно ли есть неизвестный гриб?",AiMode.LOCAL,current) is AiWriteResult.Saved)
            assertTrue(f.read().conversations.single().messages.last().text.contains("Я не могу определить съедобность"))
            assertEquals(0,f.wire.opens)
            f.wire.askStatus=503
            assertTrue(f.repo.askPcServer(f.id,question,AiMode.LOCAL,current) is AiWriteResult.Saved)
            assertTrue(f.read().conversations.single().messages.last().evidenceSummary.startsWith(fallback))
            assertEquals(1,f.wire.asks)
        }
    }

    @Test fun defaultDeniedAndOrdinaryOfflineControls()=runBlocking {
        withFixture(inject=false){f->
            assertNull(f.repo.grantPcServerSession())
            val before=f.read()
            assertTrue(f.repo.askPcServer(f.id,question,AiMode.LOCAL,PcServerSessionGrant.create(Any())) is AiWriteResult.Failure)
            assertEquals(before,f.read())
            assertTrue(f.repo.ask(f.id,question,AiMode.LOCAL) is AiWriteResult.Saved)
            assertEquals(0,f.wire.opens)
        }
        withFixture(consent=false){f->
            assertNull(f.repo.grantPcServerSession())
            val before=f.read()
            assertTrue(f.repo.askPcServer(f.id,question,AiMode.LOCAL,PcServerSessionGrant.create(Any())) is AiWriteResult.Failure)
            assertEquals(before,f.read());assertEquals(0,f.wire.opens)
        }
    }

    private fun buildRepository(
        context: Context,
        storage: AiStorage,
        transport: AiPcServerTransport?,
        planner: PlannerRepository = PlannerRepository(SharedPreferencesPlannerStorage(context)),
        beforeCatalogueRead: () -> Unit = {},
    ): AiRepository {
        val placeVisits = PlaceVisitStore(context)
        val gateway=AiContextGateway(
                journal = JournalRepository(JournalDatabase.get(context), InternalJournalPhotoStore(context), placeVisits),
                placeRepository = LocalPlaceRepository(LocalStore(context), InternalPlacePhotoStorage(context)),
                placeVisits = placeVisits,
                gear = GearRepository(SharedPreferencesGearStorage(context), InternalGearPhotoStorage(context)),
                gearMaintenance = GearMaintenanceStore(context),
                journalGear = JournalGearRepository(SharedPreferencesJournalGearStorage(context)),
                planner = planner,
                plannerGearPreparation = PlannerGearPreparationStore(context),
                plannerTripLinks = PlannerTripLinksStore(context),
                knowledge = KnowledgeRepository(
                    object : KnowledgeCatalogStorage {
                        private var catalog: KnowledgeCatalog? = null
                        override fun load(): KnowledgeCatalogLoadResult {
                            beforeCatalogueRead()
                            return KnowledgeCatalogLoadResult.Success(catalog)
                        }
                        override fun replace(catalog: KnowledgeCatalog): KnowledgeWriteResult {
                            this.catalog = catalog
                            return KnowledgeWriteResult.Updated
                        }
                    },
                    SharedPreferencesKnowledgePersonalStorage(context),
                    KnowledgeCatalogProvider {
                        Result.success(KnowledgeCatalog(1, listOf(KnowledgeArticle(
                            id = "test-trip", title = "Подготовка выезда", category = KnowledgeCategory.GUIDES,
                            summary = "Проверка снаряжения", body = "Проверь список вещей перед выездом.",
                            imageAssetPath = null, regionalNotes = "", seasonalNotes = "",
                            sourceTitle = "Тестовый материал", sourceUrl = null,
                            sourceStatus = KnowledgeSourceStatus.NEEDS_VERIFICATION, verifiedAt = null,
                            isOfflineAvailable = true, catalogRevision = 1
                        ))))
                    }
                ),
                weather = WeatherRepository(SharedPreferencesWeatherStorage(context), WeatherPhotoStore(context)),
                safety = SafetyRepository(SharedPreferencesSafetyStorage(context)),
                community = CommunityRepository(SharedPreferencesCommunityStorage(context), CommunityPhotoStore(context))
            )
        return if(transport==null)AiRepository(storage,gateway)
            else AiRepository(storage,gateway,pcServerTransport=transport)
    }


    private enum class CommitRevocation { NEVER, BEFORE_TRANSFORM, AFTER_TRANSFORM }

    @Test fun explicitPcGrantControlPersistsSignedSyntheticPair()=runBlocking {
        exercisePcCommitBoundary(CommitRevocation.NEVER)
    }
    @Test fun explicitPcGrantRevokedBeforeTransformCannotPersist()=runBlocking {
        exercisePcCommitBoundary(CommitRevocation.BEFORE_TRANSFORM)
    }
    @Test fun explicitPcGrantRevokedAfterTransformCannotPersist()=runBlocking {
        exercisePcCommitBoundary(CommitRevocation.AFTER_TRANSFORM)
    }

    private suspend fun exercisePcCommitBoundary(phase:CommitRevocation) {
        val context=RuntimeEnvironment.getApplication()
        val name="pc-commit-boundary-"+UUID.randomUUID().toString()
        val prefs=context.getSharedPreferences(name,Context.MODE_PRIVATE)
        val backing=SharedPreferencesAiStorage(prefs)
        val wire=Wire()
        var armed=false
        var grant:PcServerSessionGrant?=null
        var entries=0
        var transformed=false
        val storage=object:AiStorage by backing {
            override fun update(transform:(AiSnapshot)->AiSnapshot):AiWriteResult =
                backing.update(intercept(transform))
            override fun updateGuarded(beforeCommit:()->Boolean, transform:(AiSnapshot)->AiSnapshot):AiWriteResult =
                backing.updateGuarded(beforeCommit,intercept(transform))
            private fun intercept(transform:(AiSnapshot)->AiSnapshot):(AiSnapshot)->AiSnapshot = { snapshot ->
                if (!armed) transform(snapshot) else {
                    entries++
                    if (phase==CommitRevocation.BEFORE_TRANSFORM) requireNotNull(grant).revoke()
                    val candidate=transform(snapshot)
                    transformed=true
                    if (phase==CommitRevocation.AFTER_TRANSFORM) requireNotNull(grant).revoke()
                    candidate
                }
            }
        }
        try {
            val repo=buildRepository(context,storage,wire.client())
            assertTrue(repo.updateProviderMode(AiProviderMode.AUTO) is AiWriteResult.Saved)
            val state=(repo.createConversation() as AiWriteResult.Saved).snapshot
            val id=state.conversations.single().id
            assertFalse((backing.load() as AiLoadResult.Success).snapshot.preferences.isCloudConsentGranted)
            grant=requireNotNull(repo.grantPcServerSessionAfterDisclosure())
            val before=(backing.load() as AiLoadResult.Success).snapshot
            val beforeRaw=requireNotNull(prefs.getString(SharedPreferencesAiStorage.SNAPSHOT_KEY,null))
            assertTrue(before.conversations.single().messages.isEmpty())
            armed=true
            val result=repo.askPcServer(id,question,AiMode.LOCAL,requireNotNull(grant))
            assertEquals(1,entries)
            assertEquals(listOf(1,1,1,1),listOf(wire.opens,wire.challenges,wire.asks,wire.closes))
            val after=(SharedPreferencesAiStorage(prefs).load() as AiLoadResult.Success).snapshot
            val afterRaw=requireNotNull(prefs.getString(SharedPreferencesAiStorage.SNAPSHOT_KEY,null))
            val unchanged=before==after && beforeRaw==afterRaw
            val saved=result is AiWriteResult.Saved
            println("PC_AI_COMMIT_BOUNDARY phase=$phase opens=${wire.opens} asks=${wire.asks} entries=$entries transformed=$transformed unchanged=$unchanged saved=$saved noNetwork1")
            assertEquals(phase!=CommitRevocation.BEFORE_TRANSFORM,transformed)
            if (phase==CommitRevocation.NEVER) {
                assertTrue(saved); assertNotEquals(beforeRaw,afterRaw)
                assertEquals(before.preferences,after.preferences)
                val rows=after.conversations.single().messages
                assertEquals(2,rows.size); assertEquals(question,rows[0].text); assertEquals(answer,rows[1].text)
                assertEquals(remote,rows[1].evidenceSummary)
            } else {
                assertTrue("PC_AI_REVOKED_GRANT_PERSISTED phase=$phase",unchanged)
                assertTrue(result is AiWriteResult.Failure)
            }
        } finally {
            grant?.revoke()
            assertTrue(prefs.edit().clear().commit()); context.deleteSharedPreferences(name)
        }
    }

    private enum class ReleaseCommitMutation { NEVER, EXPIRE, REVOKE, EPOCH, OWNER_REVISION, CALLBACK_UNSAFE }

    @Test fun releaseCommitControlPersistsAuthenticatedSyntheticPair()=runBlocking { exerciseReleaseCommit(ReleaseCommitMutation.NEVER) }
    @Test fun releaseExpiredAfterTransformCannotPersist()=runBlocking { exerciseReleaseCommit(ReleaseCommitMutation.EXPIRE) }
    @Test fun releaseRevokedAfterTransformCannotPersist()=runBlocking { exerciseReleaseCommit(ReleaseCommitMutation.REVOKE) }
    @Test fun releaseEpochChangedAfterTransformCannotPersist()=runBlocking { exerciseReleaseCommit(ReleaseCommitMutation.EPOCH) }
    @Test fun releaseOwnerRevisionChangedAfterTransformCannotPersist()=runBlocking { exerciseReleaseCommit(ReleaseCommitMutation.OWNER_REVISION) }
    @Test fun releaseCallbackOnlyPolicyCannotCommitDurably()=runBlocking { exerciseReleaseCommit(ReleaseCommitMutation.CALLBACK_UNSAFE) }

    private suspend fun exerciseReleaseCommit(phase:ReleaseCommitMutation) {
        val context=RuntimeEnvironment.getApplication()
        val name="pc-release-commit-"+UUID.randomUUID().toString()
        val prefs=context.getSharedPreferences(name,Context.MODE_PRIVATE)
        val backing=SharedPreferencesAiStorage(prefs)
        val wire=Wire()
        val directory="https://directory.example.invalid/signed"
        val origin="https://unit.preview.invalid"
        val probe="ef".repeat(16)
        val end=now+100
        fun freshPolicy(revision:Long, signer:KeyPair):PcReleaseRequestPolicy {
            val serverKey=encoded(wire.server); val start=now-10
            val canonical="DALVETER-PC-RELEASE/v1|ru.dikora.app|$revision|$start|$end|$directory|directory.example.invalid|preview.invalid|$serverKey"
            return PcReleaseRequestPolicy(PcReleaseTrust(revision,encoded(signer)),PcReleaseEnvelope(revision,start,end,directory,
                "directory.example.invalid","preview.invalid",serverKey,sign(signer,canonical.toByteArray())),true,1)
        }
        val initial=freshPolicy(7,keys())
        val policy=java.util.concurrent.atomic.AtomicReference<PcReleaseRequestPolicy?>(initial)
        val clock=java.util.concurrent.atomic.AtomicLong(now)
        val calls=mutableListOf<String>()
        val io=PcHttpsIo { call ->
            calls.add(call.url)
            when(call.url) {
                directory -> {
                    check(call.method=="GET" && call.body==null && call.authorization==null)
                    val expires=now+1200
                    val proof=sign(wire.server,"$origin|$expires".toByteArray())
                    PcV2WireResponse(200,"{\"message\":\"$origin|$expires|$proof\"}".toByteArray())
                }
                "$origin/v1/probe/$probe" -> {
                    check(call.method=="GET" && call.body==null && call.authorization==null)
                    val proof=sign(wire.server,"$origin|/v1/probe/$probe".toByteArray())
                    PcV2WireResponse(200,"{\"proof\":\"$proof\"}".toByteArray())
                }
                "$origin/v2/challenge" -> { check(call.method=="POST" && call.authorization==null); wire.challenge(requireNotNull(call.body)) }
                "$origin/v2/ask" -> { check(call.method=="POST"); wire.ask(requireNotNull(call.body),requireNotNull(call.authorization)) }
                else -> error("unexpected synthetic release route")
            }
        }
        val gate=if(phase==ReleaseCommitMutation.CALLBACK_UNSAFE)
            PcReleaseRequestGate("ru.dikora.app",false,policy::get,clock::get)
        else PcReleaseRequestGate("ru.dikora.app",false,policy,clock)
        val transport=AiPcReleaseTransport(gate,io,wire,clock::get,{nonce},{probe})
        var armed=false; var transformed=false; var entries=0
        val storage=object:AiStorage by backing {
            override fun update(transform:(AiSnapshot)->AiSnapshot):AiWriteResult = backing.update(intercept(transform))
            override fun updateGuarded(beforeCommit:()->Boolean, transform:(AiSnapshot)->AiSnapshot):AiWriteResult =
                backing.updateGuarded(beforeCommit,intercept(transform))
            private fun intercept(transform:(AiSnapshot)->AiSnapshot):(AiSnapshot)->AiSnapshot = { snapshot ->
                if (!armed) transform(snapshot) else {
                    entries++
                    val candidate=transform(snapshot)
                    transformed=true
                    when(phase) {
                        ReleaseCommitMutation.NEVER, ReleaseCommitMutation.CALLBACK_UNSAFE -> Unit
                        ReleaseCommitMutation.EXPIRE -> clock.set(end)
                        ReleaseCommitMutation.REVOKE -> policy.set(PcReleaseRequestPolicy(initial.trust,initial.envelope,false,2))
                        ReleaseCommitMutation.EPOCH -> policy.set(PcReleaseRequestPolicy(initial.trust,initial.envelope,true,2))
                        ReleaseCommitMutation.OWNER_REVISION -> policy.set(freshPolicy(8,keys()))
                    }
                    candidate
                }
            }
        }
        var grant:PcServerSessionGrant?=null
        try {
            val repo=buildRepository(context,storage,transport)
            assertTrue(repo.updateProviderMode(AiProviderMode.AUTO) is AiWriteResult.Saved)
            val id=(repo.createConversation() as AiWriteResult.Saved).snapshot.conversations.single().id
            grant=requireNotNull(repo.grantPcServerSessionAfterDisclosure())
            val before=(backing.load() as AiLoadResult.Success).snapshot
            val beforeRaw=requireNotNull(prefs.getString(SharedPreferencesAiStorage.SNAPSHOT_KEY,null))
            assertFalse(before.preferences.isCloudConsentGranted)
            assertTrue(before.conversations.single().messages.isEmpty())
            armed=true
            val result=repo.askPcServer(id,question,AiMode.LOCAL,requireNotNull(grant))
            assertEquals(1,entries); assertTrue(transformed)
            assertEquals(listOf(directory,"$origin/v1/probe/$probe","$origin/v2/challenge","$origin/v2/ask"),calls)
            assertEquals(1,wire.challenges); assertEquals(1,wire.asks)
            val after=(SharedPreferencesAiStorage(prefs).load() as AiLoadResult.Success).snapshot
            val raw=requireNotNull(prefs.getString(SharedPreferencesAiStorage.SNAPSHOT_KEY,null))
            val unchanged=before==after && beforeRaw==raw
            val saved=result is AiWriteResult.Saved
            println("PC_RELEASE_DURABLE_BOUNDARY phase=$phase calls=${calls.size} entries=$entries transformed=$transformed unchanged=$unchanged saved=$saved noNetwork1")
            if(phase==ReleaseCommitMutation.NEVER) {
                assertTrue(saved); assertNotEquals(beforeRaw,raw); assertEquals(before.preferences,after.preferences)
                val rows=after.conversations.single().messages
                assertEquals(2,rows.size); assertEquals(question,rows[0].text); assertEquals(answer,rows[1].text)
                assertEquals(remote,rows[1].evidenceSummary)
            } else {
                assertTrue("PC_RELEASE_POLICY_PERSISTED phase=$phase",unchanged)
                assertTrue(result is AiWriteResult.Failure)
            }
        } finally {
            grant?.revoke(); assertTrue(prefs.edit().clear().commit()); context.deleteSharedPreferences(name)
        }
    }
}
