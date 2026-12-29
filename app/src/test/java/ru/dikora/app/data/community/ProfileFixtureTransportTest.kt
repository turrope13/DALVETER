package ru.dikora.app.data.community

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
class ProfileFixtureTransportTest {
    private val token="x".repeat(43)
    private val bearer="Bearer $token"
    private fun reply(code:Int,json:String)=FixtureProfileReply(code,json.toByteArray())
    private suspend fun failure(reason:String,block:suspend ()->Unit){
        val error=runCatching{block()}.exceptionOrNull() as? ProfileFailure ?: throw AssertionError("Expected profile failure")
        assertEquals(reason,error.reason)
    }
    private fun readOk()=reply(200,"""{"ok":true,"rev":0,"displayName":"Synthetic","bio":""}""")
    @Test fun noConsentNoSendAndRevokedResponseNotPublished()=runBlocking {
        var allow=false;var calls=0
        val post=ProfileFixturePost({allow},{calls++;allow=false;readOk()})
        failure("denied"){post.post("/v1/read",bearer,JSONObject())};assertEquals(0,calls)
        allow=true
        failure("denied"){post.post("/v1/read",bearer,JSONObject())};assertEquals(1,calls)
    }
    @Test fun routeAuthAndOnlyExpectedPayload()=runBlocking {
        var calls=0
        val post=ProfileFixturePost({true},{calls++;readOk()})
        for(path in listOf("https://unit.invalid/v1/read","/v1/read?x=1","/v1/read/","/v1/../v1/read"))
            failure("schema"){post.post(path,bearer,JSONObject())}
        failure("schema"){post.post("/v1/read",null,JSONObject())}
        failure("schema"){post.post("/v1/read",bearer+"\n",JSONObject())}
        failure("schema"){post.post("/v1/login",bearer,JSONObject().put("login","synthetic@example.org").put("password","synthetic-fixture"))}
        failure("schema"){post.post("/v1/save",bearer,JSONObject().put("rev",0).put("displayName","a").put("bio","b").put("region","private"))}
        failure("schema"){post.post("/v1/save",bearer,JSONObject().put("rev",-1).put("displayName","a").put("bio","b"))}
        failure("schema"){post.post("/v1/save",bearer,JSONObject().put("rev",0).put("displayName","a").put("bio","x".repeat(9000)))}
        assertEquals(0,calls)
        assertEquals(0,post.post("/v1/read",bearer,JSONObject()).getInt("rev"));assertEquals(1,calls)
    }
    @Test fun malformedBytesDuplicateKeysWrongStatusAndOversizeRejected()=runBlocking {
        val bad=listOf(
            reply(200,"""{"ok":true,"ok":true}"""),
            reply(200,"""{"ok":true} {"ok":true}"""),
            reply(200,"""{"ok":true,"rev":1.0}"""),
            reply(200,"""{"ok":true,"rev":{"x":0}}"""),
            reply(302,"""{"ok":true}"""),
            reply(200,"""{"ok":false,"reason":"denied"}"""),
            reply(401,"""{"ok":false,"reason":"storage"}"""),
            reply(200,"x".repeat(8193)),
            FixtureProfileReply(200,byteArrayOf(123,34,0xc0.toByte(),34,125)))
        for(r in bad)failure("schema"){ProfileFixturePost({true},{r}).post("/v1/read",bearer,JSONObject())}
    }
    @Test fun timeoutAndCancellationDoNotRetryNorExposeRawFailure()=runBlocking {
        var calls=0
        val slow=ProfileFixturePost({true},{calls++;delay(1000);readOk()},50)
        failure("deadline"){slow.post("/v1/read",bearer,JSONObject())};assertEquals(1,calls)
        val canceled=ProfileFixturePost({true},{throw CancellationException()})
        assertTrue(runCatching{canceled.post("/v1/read",bearer,JSONObject())}.exceptionOrNull() is CancellationException)
        failure("storage"){ProfileFixturePost({true},{throw IllegalStateException("synthetic-sensitive")}).post("/v1/read",bearer,JSONObject())}
        failure("storage"){ProfileFixturePost({true},{throw ProfileFailure("synthetic-sensitive")}).post("/v1/read",bearer,JSONObject())}
    }
    @Test fun guestConsentScopeAndLogoutNoReplayWithSyntheticAccount()=runBlocking {
        var calls=0;var revoked=false;var rev=0L
        val client=ProfileClient(ProfileFixturePost({true},{q->
            calls++
            when(q.path){
                "/v1/register" -> {assertNull(q.authorization);reply(202,"""{"ok":true}""")}
                "/v1/login" -> {assertNull(q.authorization);reply(200,"""{"ok":true,"token":"$token","expires":2000000000}""")}
                "/v1/read" -> {assertTrue(bearer==q.authorization);if(revoked)reply(401,"""{"ok":false,"reason":"denied"}""") else reply(200,"""{"ok":true,"rev":$rev,"displayName":"Synthetic","bio":""}""")}
                "/v1/save" -> {assertTrue(bearer==q.authorization);assertEquals(setOf("rev","displayName","bio"),JSONObject(q.bytes.toString(Charsets.UTF_8)).keys().asSequence().toSet());rev++;reply(200,"""{"ok":true,"rev":$rev,"displayName":"Synthetic","bio":""}""")}
                "/v1/logout" -> {assertTrue(bearer==q.authorization);revoked=true;reply(200,"""{"ok":true}""")}
                else -> throw AssertionError("Unexpected fixture route")
            }
        }))
        client.register("synthetic@example.org","synthetic-fixture")
        val active=client.login("synthetic@example.org","synthetic-fixture")
        val base=active.read();val guest=CommunityProfile(displayName="Synthetic",region="private")
        assertTrue(runCatching{active.confirm(base,guest,false)}.exceptionOrNull() is IllegalArgumentException)
        val grant=active.confirm(base,guest,true);active.upload(grant)
        assertTrue(runCatching{active.upload(grant)}.exceptionOrNull() is IllegalArgumentException)
        active.logout();assertNull(client.current());assertTrue(revoked)
        failure("stale"){active.read()};assertEquals(5,calls)
    }
    @Test fun exactStatusSchemaAndServerReasonsNoAutomaticRepeat()=runBlocking {
        var calls=0
        var response=reply(409,"""{"ok":false,"reason":"conflict"}""")
        val post=ProfileFixturePost({true},{calls++;response})
        val body=JSONObject().put("rev",0).put("displayName","Synthetic").put("bio","")
        assertEquals("conflict",post.post("/v1/save",bearer,body).getString("reason"));assertEquals(1,calls)
        response=reply(429,"""{"ok":false,"reason":"busy"}""")
        assertEquals("busy",post.post("/v1/save",bearer,body).getString("reason"));assertEquals(2,calls)
        response=reply(503,"""{"ok":false,"reason":"synthetic-sensitive-$token"}""")
        failure("schema"){post.post("/v1/save",bearer,body)};assertEquals(3,calls)
        response=reply(200,"""{"ok":true}""")
        failure("schema"){ProfileClient(post).register("synthetic@example.org","synthetic-fixture")};assertEquals(4,calls)
        response=reply(202,"""{"ok":true,"private":"synthetic-sensitive"}""")
        failure("schema"){ProfileClient(post).register("synthetic@example.org","synthetic-fixture")};assertEquals(5,calls)
        response=reply(202,"""{"ok":true}""")
        ProfileClient(post).register("synthetic@example.org","synthetic-fixture");assertEquals(6,calls)
    }
    @Test fun wrongLoginOrReadResponseNeverCreatesOrPublishesSession()=runBlocking {
        var response=reply(200,"""{"ok":true,"token":"synthetic-sensitive","expires":2000000000}""")
        val client=ProfileClient(ProfileFixturePost({true},{response}))
        failure("schema"){client.login("synthetic@example.org","synthetic-fixture")};assertNull(client.current())
        response=reply(200,"""{"ok":true,"token":"$token","expires":2000000000}""")
        val session=client.login("synthetic@example.org","synthetic-fixture")
        response=reply(200,"""{"ok":true,"rev":0,"displayName":"Synthetic","bio":"","token":"$token"}""")
        failure("schema"){session.read()};assertNull(client.current())
        response=reply(429,"""{"ok":false,"reason":"busy"}""")
        failure("busy"){session.read()};assertNull(client.current())
    }
}
