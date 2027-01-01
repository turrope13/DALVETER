package ru.dikora.app.data.news

import android.content.Context
import android.content.SharedPreferences
import android.util.AtomicFile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

internal data class MchsNewsSnapshot(
    val candidates: List<MchsNewsCandidate>,
    val checkedAtMs: Long,
    val withheld: Int,
)

internal enum class MchsNewsStatus { NOT_CHECKED, CACHED, UPDATED, WAIT, UNAVAILABLE, REJECTED }

internal data class MchsNewsState(
    val snapshot: MchsNewsSnapshot? = null,
    val status: MchsNewsStatus = MchsNewsStatus.NOT_CHECKED,
    val nextAllowedAtMs: Long? = null,
)

internal interface MchsNewsAccess {
    suspend fun readCached(): MchsNewsState
    suspend fun refreshExplicit(isStillAllowed: () -> Boolean): MchsNewsState
}

internal const val MCHS_NEWS_INTERVAL_MS = 43_200_000L

internal sealed interface MchsNewsAdmission {
    data class Allowed(val nextAllowedAtMs: Long) : MchsNewsAdmission
    data class Wait(val nextAllowedAtMs: Long) : MchsNewsAdmission
    data object Unavailable : MchsNewsAdmission
}

/** Process-wide serialization and fail-closed persistence. Reserve before every attempted HTTP request. */
internal class MchsNewsGate(
    private val preferences: SharedPreferences,
    private val namespace: String = PREFERENCES_NAME,
) {
    constructor(context: Context, source: MchsNewsSource = MchsNewsSource.FEDERAL) : this(
        context.applicationContext.getSharedPreferences(source.gateName, Context.MODE_PRIVATE), source.gateName)

    companion object {
        const val PREFERENCES_NAME = "dalveter_mchs_news_gate_v1"
        private const val KEY = "nextAllowedAtMs"
        private val LOCK = Any()
        // A failed commit may already have modified process memory; deny further dispatch in this process.
        private val uncertain = mutableSetOf<String>()
    }

    private fun read(): Long? = runCatching { preferences.getLong(KEY,0L) }.getOrNull()?.takeIf { it >= 0L }

    private fun commit(deadline: Long): Boolean {
        val ok = runCatching {
            preferences.edit().putLong(KEY,deadline).commit() && preferences.getLong(KEY,-1L)==deadline
        }.getOrDefault(false)
        if (!ok) uncertain += namespace
        return ok
    }

    fun deadline(): Long? = synchronized(LOCK) {
        if (namespace in uncertain) null else read()?.takeIf { it > 0L }
    }

    fun reserve(now: Long, check: () -> Unit): MchsNewsAdmission {
        check()
        if (now !in 1..Long.MAX_VALUE-MCHS_NEWS_INTERVAL_MS) return MchsNewsAdmission.Unavailable
        return synchronized(LOCK) {
            if (namespace in uncertain) return@synchronized MchsNewsAdmission.Unavailable
            val previous = read() ?: return@synchronized MchsNewsAdmission.Unavailable
            if (previous > now) return@synchronized MchsNewsAdmission.Wait(previous)
            check()
            val until = now + MCHS_NEWS_INTERVAL_MS
            if (commit(until)) MchsNewsAdmission.Allowed(until) else MchsNewsAdmission.Unavailable
        }
    }

    /** Respect a valid server backoff even if the request was unsuccessful; never shorten local deadline. */
    fun defer(now: Long, raw: String?): Long? = synchronized(LOCK) {
        if (namespace in uncertain || now !in 1..Long.MAX_VALUE-MCHS_NEWS_INTERVAL_MS) return@synchronized null
        val previous = read() ?: return@synchronized null
        val value = raw?.trim()?.takeIf { it.length in 1..80 && it.all { c -> c in ' '..'~' } }
        val server = if (value != null && value.all { it in '0'..'9' }) {
            value.toLongOrNull()?.let { seconds ->
                runCatching { Math.addExact(now,Math.multiplyExact(seconds,1_000L)) }.getOrDefault(Long.MAX_VALUE)
            } ?: Long.MAX_VALUE
        } else value?.let {
            runCatching { ZonedDateTime.parse(it,DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli() }.getOrNull()
        } ?: 0L
        val until = maxOf(previous, now+MCHS_NEWS_INTERVAL_MS, server)
        if (commit(until)) until else null
    }
}

/** Private bounded RSS envelope. On every read, revalidate with the same parser and recorded check time. */
internal class MchsNewsCache(private val file: File, private val source: MchsNewsSource = MchsNewsSource.FEDERAL) {
    constructor(context: Context, source: MchsNewsSource = MchsNewsSource.FEDERAL) : this(
        File(context.applicationContext.filesDir, source.cacheFileName), source)
    companion object {
        const val FILE_NAME = "mchs_news_v1.bin"
        private const val MAGIC = 0x4D434853
        private val LOCK = Any()
    }

    private data class Stored(val bytes: ByteArray, val snapshot: MchsNewsSnapshot)

    private fun parse(bytes: ByteArray, checked: Long): MchsNewsSnapshot {
        if (checked !in 1..Long.MAX_VALUE-600_000L || bytes.size !in 1..MCHS_NEWS_MAX_BYTES)
            throw IOException("Недопустимый снимок ленты.")
        val result = MchsRssParser.parse(bytes,checked,source) as? MchsRssParse.Accepted
            ?: throw IOException("Лента не прошла проверку.")
        if (result.candidates.isEmpty()) throw IOException("Лента пуста.")
        return MchsNewsSnapshot(result.candidates,checked,result.withheld)
    }

    private fun readStored(atomic: AtomicFile): Stored {
        DataInputStream(atomic.openRead()).use { input ->
            if (input.readInt()!=MAGIC) throw IOException("Неизвестный формат кэша.")
            val checked = input.readLong()
            val size = input.readInt()
            if (size !in 1..MCHS_NEWS_MAX_BYTES) throw IOException("Недопустимый размер кэша.")
            val bytes = ByteArray(size)
            input.readFully(bytes)
            if (input.read()!=-1) throw IOException("Избыточные данные кэша.")
            return Stored(bytes,parse(bytes,checked))
        }
    }

    fun read(): MchsNewsSnapshot? = synchronized(LOCK) {
        try { readStored(AtomicFile(file)).snapshot } catch (_: Exception) { null }
    }

    fun write(bytes: ByteArray, checked: Long, check: () -> Unit): MchsNewsSnapshot = synchronized(LOCK) {
        val snapshot = parse(bytes,checked)
        check()
        val atomic = AtomicFile(file)
        val output = atomic.startWrite()
        var finished = false
        try {
            val stream = DataOutputStream(output)
            stream.writeInt(MAGIC)
            stream.writeLong(checked)
            stream.writeInt(bytes.size)
            stream.write(bytes)
            stream.flush()
            check()
            atomic.finishWrite(output)
            finished = true
            val observed = readStored(atomic)
            if (observed.snapshot != snapshot || !observed.bytes.contentEquals(bytes))
                throw IOException("Контрольное чтение ленты не подтверждено.")
            snapshot
        } finally {
            if (!finished) atomic.failWrite(output)
        }
    }
}

/** Only explicit user refresh can call this public publisher; cached reads require no network. */
internal class MchsNewsRepository(
    context: Context,
    fetch: ((() -> Unit) -> MchsNewsHttpResult)? = null,
    private val now: () -> Long = System::currentTimeMillis,
    gate: MchsNewsGate? = null,
    cache: MchsNewsCache? = null,
    private val source: MchsNewsSource = MchsNewsSource.FEDERAL,
) : MchsNewsAccess {
    private val fetch = fetch ?: MchsNewsTransport(source=source)::get
    private val gate = gate ?: MchsNewsGate(context,source)
    private val cache = cache ?: MchsNewsCache(context,source)

    override suspend fun readCached(): MchsNewsState = withContext(Dispatchers.IO) {
        val prior = cache.read()
        MchsNewsState(prior, if (prior==null) MchsNewsStatus.NOT_CHECKED else MchsNewsStatus.CACHED, gate.deadline())
    }

    override suspend fun refreshExplicit(isStillAllowed: () -> Boolean): MchsNewsState = withContext(Dispatchers.IO) {
        val job = currentCoroutineContext()[Job]
        val check: () -> Unit = {
            job?.ensureActive()
            if (!isStillAllowed()) throw CancellationException("Получение ленты отменено.")
        }
        check()
        val prior = cache.read()
        fun result(status: MchsNewsStatus, deadline: Long? = gate.deadline()) = MchsNewsState(prior,status,deadline)
        when (val admission = gate.reserve(now(),check)) {
            MchsNewsAdmission.Unavailable -> return@withContext result(MchsNewsStatus.UNAVAILABLE)
            is MchsNewsAdmission.Wait -> return@withContext result(MchsNewsStatus.WAIT,admission.nextAllowedAtMs)
            is MchsNewsAdmission.Allowed -> Unit
        }
        try {
            check()
            val response = fetch(check)
            // Backoff is persisted even if the UI has just closed; it is only a provider deadline, not user data.
            if (response is MchsNewsHttpResult.RateLimited) {
                val deadline = gate.defer(now(),response.retryAfter)
                check()
                return@withContext result(if (deadline==null) MchsNewsStatus.UNAVAILABLE else MchsNewsStatus.WAIT,deadline)
            }
            check()
            if (response !is MchsNewsHttpResult.Ok) return@withContext result(MchsNewsStatus.UNAVAILABLE)
            val checked = now()
            if (checked !in 1..Long.MAX_VALUE-600_000L) return@withContext result(MchsNewsStatus.REJECTED)
            val parsed = MchsRssParser.parse(response.body,checked,source)
            if (parsed !is MchsRssParse.Accepted || parsed.candidates.isEmpty())
                return@withContext result(MchsNewsStatus.REJECTED)
            check()
            val saved = cache.write(response.body,checked,check)
            MchsNewsState(saved,MchsNewsStatus.UPDATED,gate.deadline())
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            result(MchsNewsStatus.UNAVAILABLE)
        }
    }
}

