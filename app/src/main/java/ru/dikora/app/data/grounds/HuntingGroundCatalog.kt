package ru.dikora.app.data.grounds

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.time.LocalDate
import java.util.Locale

internal data class HuntingGroundCoordinates(
    val latitude: Double,
    val longitude: Double,
    val sourceUrl: String,
    val checkedAt: String,
    val kind: String,
)

internal data class HuntingGroundContact(val kind: String, val value: String, val sourceUrl: String)

internal data class HuntingGroundPrice(
    val label: String,
    val amountRub: Int,
    val unit: String,
    val qualifier: String,
    val sourceUrl: String,
    val checkedAt: String,
    val period: String,
)

internal data class HuntingGround(
    val id: String,
    val name: String,
    val region: String,
    val locality: String,
    val operator: String,
    val website: String,
    val contacts: List<HuntingGroundContact>,
    val prices: List<HuntingGroundPrice>,
    val sourceUrls: List<String>,
    val checkedAt: String,
    val registryStatus: String,
    val locationStatus: String,
    val coordinates: HuntingGroundCoordinates?,
)

internal data class HuntingGroundCatalog(val entries: List<HuntingGround>) {
    fun search(query: String): List<HuntingGround> {
        val words = query.trim().lowercase(Locale.ROOT).replace('ё', 'е').split(Regex("\\s+")).filter { it.isNotBlank() }
        return entries.filter { ground ->
            val index = listOf(ground.name, ground.region, ground.locality, ground.operator)
                .joinToString(" ").lowercase(Locale.ROOT).replace('ё', 'е')
            words.all { index.contains(it) }
        }
    }

    companion object {
        private const val ASSET = "release_v1/hunting_grounds.json"
        private const val MAX_BYTES = 1_000_000

        fun load(context: Context): HuntingGroundCatalog {
            val bytes = context.assets.open(ASSET).use { input ->
                val data = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(4096)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    if (read == 0) continue
                    require(data.size() + read <= MAX_BYTES) { "Catalog exceeds size limit" }
                    data.write(buffer, 0, read)
                }
                data.toByteArray()
            }
            return parse(bytes.toString(Charsets.UTF_8)).getOrThrow()
        }

        /** A partial operator directory, not proof of boundaries, permission or availability. */
        fun parse(source: String): Result<HuntingGroundCatalog> = runCatching {
            require(source.length <= MAX_BYTES)
            val root = JSONObject(source)
            require(root.getInt("schemaVersion") == 1 && root.getString("coverageStatus") == "PARTIAL")
            val entries = root.getJSONArray("entries").objects(2_000).map { e ->
                val id = e.string("id").also { require(it.matches(Regex("[a-z0-9-]+"))) }
                val urls = e.getJSONArray("sourceUrls").let { arr ->
                    require(arr.length() in 1..30)
                    List(arr.length()) { url(arr.getString(it)) }.also { require(it.distinct() == it) }
                }
                fun sourceUrl(o: JSONObject) = url(o.string("sourceUrl")).also { require(it in urls) }
                val contacts = e.getJSONArray("contacts").objects(20).map { c ->
                    HuntingGroundContact(c.string("kind").also { require(it in setOf("phone", "email")) },
                        c.string("value"), sourceUrl(c))
                }
                require(contacts.isNotEmpty())
                val prices = e.getJSONArray("prices").objects(100).map { p ->
                    val amount = p.get("amountRub")
                    require(amount is Int && amount > 0)
                    HuntingGroundPrice(p.string("label"), amount, p.string("unit"),
                        p.string("qualifier").also { require(it in setOf("PUBLISHED", "FROM", "HISTORICAL")) },
                        sourceUrl(p), date(p.string("checkedAt")), p.string("period"))
                }
                val coordinates = if (e.isNull("coordinates")) null else e.getJSONObject("coordinates").let { c ->
                    val lat = c.getDouble("latitude")
                    val lon = c.getDouble("longitude")
                    require(lat.isFinite() && lon.isFinite() && lat in -90.0..90.0 && lon in -180.0..180.0)
                    HuntingGroundCoordinates(lat, lon, sourceUrl(c), date(c.string("checkedAt")),
                        c.string("kind").also { require(it == "office") })
                }
                val registry = e.string("registryStatus").also { require(it == "UNCONFIRMED") }
                val location = e.string("locationStatus").also {
                    require(it == (if (coordinates == null) "TEXT_ONLY" else "OFFICE_POINT"))
                }
                require(e.isNull("boundarySourceUrl")) // Schema v1 contains no verified boundary geometry.
                HuntingGround(id, e.string("name"), e.string("region"), e.string("locality"),
                    e.string("operator"), url(e.string("website")).also { require(it in urls) },
                    contacts, prices, urls, date(e.string("checkedAt")), registry, location, coordinates)
            }
            require(entries.map { it.id }.distinct().size == entries.size)
            HuntingGroundCatalog(entries)
        }

        private fun JSONObject.string(key: String) = (get(key) as? String ?: error("Expected string")).also {
            require(it.isNotBlank() && it.length <= 1_024 && it.none { ch -> ch.isISOControl() })
        }
        private fun JSONArray.objects(maxCount: Int): List<JSONObject> {
            require(length() in 0..maxCount)
            return List(length()) { getJSONObject(it) }
        }
        private fun date(value: String): String = LocalDate.parse(value).toString().also { require(it == value) }
        private fun url(value: String): String = value.also {
            val uri = URI(it)
            require(uri.scheme == "https" && !uri.host.isNullOrBlank() && uri.userInfo == null)
        }
    }
}
