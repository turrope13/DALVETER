package ru.dikora.app.data.knowledge

import org.json.JSONObject
import java.net.URI
import java.util.Locale

internal data class KnowledgePhoto(
    val path: String, val author: String, val license: String,
    val source: String, val licenseUrl: String, val description: String,
    val transformations: String
)

internal data class KnowledgePhotoGallery(val photos: List<KnowledgePhoto>, val omittedCount: Int = 0)

/** Bundled credits are immutable for the running app version. Parse once, off the UI thread.
 * Access to the private JSONObject is serialized; callers receive only immutable photo records.
 */
internal object BundledKnowledgePhotoCredits {
    private val gate = Any()
    private var cached: JSONObject? = null
    private val verifiedAssets = java.util.concurrent.ConcurrentHashMap<String, Boolean>()

    fun gallery(context: android.content.Context, articleId: String, primary: String): KnowledgePhotoGallery {
        val root = credits(context)
        return readKnowledgePhotoGallery(root, articleId, primary) { photo -> assetBytesMatch(context, photo) }
    }

    private fun credits(context: android.content.Context): JSONObject = synchronized(gate) {
        cached ?: context.applicationContext.assets.open("knowledge/photo-credits.json")
            .bufferedReader(Charsets.UTF_8).use { JSONObject(it.readText()) }.also { cached = it }
    }

    /** Hash outside the catalog lock so a scrolling list can check several files at once. */
    private fun assetBytesMatch(context: android.content.Context, photo: KnowledgePhoto): Boolean {
        verifiedAssets[photo.path]?.let { return it }
        val matches = try {
            context.applicationContext.assets.open(photo.path).use { stream ->
                matchesKnowledgePhoto(stream, photo.path.substringAfterLast('/').removeSuffix(".webp"))
            }
        } catch (_: java.io.IOException) { false }
        return verifiedAssets.putIfAbsent(photo.path, matches) ?: matches
    }
}

/** Resolve only reviewed, attributed images belonging to the requested article and cover. */
internal fun readKnowledgePhotoGallery(root: JSONObject, articleId: String, primary: String,
    assetVerified: (KnowledgePhoto) -> Boolean = { true }): KnowledgePhotoGallery {
    val row = root.optJSONObject(articleId) ?: return KnowledgePhotoGallery(emptyList())
    val cover = parseKnowledgePhoto(row)?.takeIf { it.path == primary && assetVerified(it) } ?: return KnowledgePhotoGallery(emptyList())
    val photos = mutableListOf(cover)
    val seen = mutableSetOf(cover.path)
    val additional = row.optJSONArray("gallery")
    var omitted = 0
    for (index in 0 until (additional?.length() ?: 0)) {
        // Once the display cap is reached, count the remaining rows without parsing metadata.
        if (photos.size >= 32) {
            omitted += requireNotNull(additional).length() - index
            break
        }
        val photo = additional?.optJSONObject(index)?.let(::parseKnowledgePhoto)
        if (photo == null || !seen.add(photo.path) || !assetVerified(photo)) omitted++
        else photos.add(photo)
    }
    return KnowledgePhotoGallery(photos.toList(), omitted)
}

private fun parseKnowledgePhoto(row: JSONObject): KnowledgePhoto? {
    fun required(key: String) = (row.opt(key) as? String)?.takeIf { it.isNotBlank() }
    val path = required("assetPath") ?: return null
    val digest = required("sha256") ?: return null
    if (!digest.matches(Regex("[a-f0-9]{64}")) || path != "knowledge/photos/$digest.webp" ||
        row.opt("identityReviewed") != true) return null
    val author = required("author") ?: return null
    val license = required("license") ?: return null
    val source = required("sourceUrl") ?: return null
    val licenseUrl = required("licenseUrl") ?: return null
    val description = required("description") ?: return null
    val transformations = required("transformations") ?: return null
    if (safePhotoUri(source) == null || safePhotoUri(required("originalUrl") ?: return null) == null) return null
    val uri = safePhotoUri(licenseUrl) ?: return null
    if (!knowledgeLicenseMatches(license, uri) || uri.query != null || uri.fragment != null) return null
    return KnowledgePhoto(path, author, license, source, licenseUrl, description, transformations)
}

/** Accept normalized Wikimedia labels only when the exact supported deed version matches. */
private fun knowledgeLicenseMatches(license: String, uri: URI): Boolean {
    if (uri.rawAuthority !in setOf("creativecommons.org", "creativecommons.org:443")) return false
    val key = license.trim().uppercase(Locale.ROOT).replace(' ', '-')
    val path = when (key) {
        "CC-BY-SA-2.0-DE" -> "/licenses/by-sa/2.0/de"
        "CC-BY-SA-3.0-DE" -> "/licenses/by-sa/3.0/de"
        "CC-BY-SA-3.0-NL" -> "/licenses/by-sa/3.0/nl"
        "CC0", "CC0-1.0" -> "/publicdomain/zero/1.0"
        "PUBLIC-DOMAIN" -> "/publicdomain/mark/1.0"
        "CC-BY-2.0", "CC-BY-2.5", "CC-BY-3.0", "CC-BY-4.0" -> "/licenses/by/${key.substringAfterLast('-')}"
        "CC-BY-SA-2.0", "CC-BY-SA-2.5", "CC-BY-SA-3.0", "CC-BY-SA-4.0" -> "/licenses/by-sa/${key.substringAfterLast('-')}"
        else -> return false
    }
    return uri.rawPath.matches(Regex(Regex.escape(path) + "(?:/deed\\.[a-zA-Z-]+)?/?"))
}

private fun safePhotoUri(value: String): URI? = if (isSafeKnowledgeSource(value)) URI(value) else null
