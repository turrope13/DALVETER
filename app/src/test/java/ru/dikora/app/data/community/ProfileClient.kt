package ru.dikora.app.data.community

import org.json.JSONObject

// Implement only inside a trusted test harness. No network endpoint in the app.
fun interface ProfilePost {
    suspend fun post(path: String, authorization: String?, body: JSONObject): JSONObject
}

class ProfileFailure(val reason: String) : Exception(reason)

class ProfileClient(private val transport: ProfilePost) {
    private val lock = Any()
    private var generation = 0L
    private var published: Snapshot? = null
    fun current() = synchronized(lock) { published }
    fun guest() = synchronized(lock) { generation++; published = null }

    private fun valid(condition: Boolean) {
        if (!condition) throw ProfileFailure("schema")
    }
    private fun number(r: JSONObject, key: String): Long {
        val v = r.opt(key)
        valid(v is Int || v is Long)
        return (v as Number).toLong().also { valid(it >= 0) }
    }
    private suspend fun call(action: String, body: JSONObject, token: String? = null): JSONObject {
        val r = transport.post("/v1/$action", token?.let { "Bearer $it" }, body)
        val keys = r.keys().asSequence().toSet()
        valid(r.opt("ok") is Boolean)
        if (!r.getBoolean("ok")) {
            valid(keys == setOf("ok","reason") && r.opt("reason") is String)
            valid(r.getString("reason") in setOf("invalid","busy","denied","storage","conflict","deadline"))
            throw ProfileFailure(r.getString("reason"))
        }
        when (action) {
            "login" -> {
                valid(keys == setOf("ok","token","expires") && r.opt("token") is String)
                valid(r.getString("token").matches(Regex("[A-Za-z0-9_-]{43}")))
                valid(number(r,"expires") > 0)
            }
            "read","save" -> {
                valid(keys == setOf("ok","displayName","bio","rev"))
                number(r,"rev")
                for ((key,max) in listOf("displayName" to 80,"bio" to 500)) {
                    val value = r.opt(key)
                    valid(value is String && value.length <= max && '\u0000' !in value &&
                        value.toByteArray().toString(Charsets.UTF_8) == value)
                }
            }
            else -> valid(keys == setOf("ok"))
        }
        return r
    }
    private fun credentials(login: String, password: String) =
        JSONObject().put("login",login).put("password",password)

    suspend fun register(login: String, password: String) {
        call("register",credentials(login,password))
    }
    suspend fun login(login: String, password: String): Session {
        val epoch = synchronized(lock) { published = null; ++generation }
        val token = call("login",credentials(login,password)).getString("token")
        return synchronized(lock) {
            if (generation != epoch) throw ProfileFailure("stale")
            Session(epoch,token)
        }
    }
    class Snapshot internal constructor(val revision: Long,val displayName: String,val bio: String)
    class Consent internal constructor(internal val base: Snapshot,internal val name: String,internal val bio: String)

    inner class Session internal constructor(private val epoch: Long,private val token: String) {
        private var latest = 0L
        private var permission: Consent? = null
        private fun active() {
            if (epoch != generation) throw ProfileFailure("stale")
        }
        fun confirm(base: Snapshot,guest: CommunityProfile,confirmed: Boolean) = synchronized(lock) {
            active()
            permission = null
            require(confirmed && base === published && guest.id == CommunityProfile.LOCAL_PROFILE_ID)
            Consent(base,guest.visibleName,guest.bio).also { permission = it }
        }
        fun cancel() = synchronized(lock) { permission = null }
        private suspend fun request(grant: Consent?): Snapshot {
            val serial = synchronized(lock) {
                active()
                if (grant != null) require(permission === grant && grant.base === published)
                permission = null
                ++latest
            }
            val reply = runCatching {
                if (grant == null) call("read",JSONObject(),token)
                else call("save",JSONObject().put("rev",grant.base.revision)
                    .put("displayName",grant.name).put("bio",grant.bio),token)
            }
            reply.exceptionOrNull()?.let { if (it is java.util.concurrent.CancellationException) throw it }
            return synchronized(lock) {
                active()
                if (serial != latest) throw ProfileFailure("stale")
                val r = reply.getOrThrow()
                val rev = number(r,"rev")
                valid(rev >= (published?.revision ?: 0L))
                if (grant != null) valid(rev == grant.base.revision+1 &&
                    grant.name == r.getString("displayName") && grant.bio == r.getString("bio"))
                Snapshot(rev,r.getString("displayName"),r.getString("bio")).also {
                    permission = null
                    published = it
                }
            }
        }
        suspend fun read() = request(null)
        suspend fun upload(grant: Consent) = request(grant)
        suspend fun logout() {
            synchronized(lock) {
                active()
                permission = null
                generation++
                published = null
            }
            call("logout",JSONObject(),token)
        }
    }
}
