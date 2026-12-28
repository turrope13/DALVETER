package ru.dikora.app.data.ai

import java.net.URI

/** Supplied only by a future independently approved application build pin, never a response or preference. */
internal class PcReleaseTrust(val revision: Long, val ownerPublicKey: String) {
    override fun toString() = "PcReleaseTrust(redacted)"
}
internal class PcReleaseEnvelope(val revision: Long, val notBefore: Long, val expires: Long,
    val directory: String, val authority: String, val suffix: String,
    val serverPublicKey: String, val proof: String) {
    override fun toString() = "PcReleaseEnvelope(redacted)"
}

private const val RELEASE_PACKAGE = "ru.dikora.app"
private const val RELEASE_MAX_TTL_SECONDS = 7_776_000L // 90 days
private val releaseDns = Regex("(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?")

/** Pure verification; no storage/identity/network. Call for each future admission, not a forever grant. */
internal fun approvedPcServerReleaseConfig(applicationId: String, debug: Boolean, trust: PcReleaseTrust?,
    envelope: PcReleaseEnvelope?, now: Long): PcHttpsRouteConfig? {
    if (debug || applicationId != RELEASE_PACKAGE || trust == null || envelope == null) return null
    if (trust.revision <= 0L || envelope.revision != trust.revision ||
        envelope.notBefore < 0L || now < envelope.notBefore || now >= envelope.expires ||
        envelope.expires <= envelope.notBefore ||
        envelope.expires - envelope.notBefore > RELEASE_MAX_TTL_SECONDS) return null

    // The pinned owner must be independent of the server signing identity.
    val ownerKey = PcV2Codec.publicKey(trust.ownerPublicKey) ?: return null
    val serverKey = PcV2Codec.publicKey(envelope.serverPublicKey) ?: return null
    if (ownerKey.w == serverKey.w) return null

    // HTTPS directory only; the resolver independently verifies its signed tunnel origin.
    val uri = try {
        if (envelope.directory.length > 2048) return null
        URI(envelope.directory)
    } catch (_: Exception) { return null }
    if (uri.scheme != "https" || uri.host != envelope.authority ||
        uri.rawAuthority != envelope.authority || uri.rawUserInfo != null || uri.port != -1 ||
        uri.rawQuery != null || uri.rawFragment != null ||
        !validReleaseDns(envelope.authority) || !validReleaseDns(envelope.suffix)) return null
    val path = uri.rawPath ?: return null
    if (path.length <= 1 || !releasePath.matches(path) ||
        path.split('/').any { it == "." || it == ".." }) return null

    val canonical = "DALVETER-PC-RELEASE/v1|$RELEASE_PACKAGE|${envelope.revision}|" +
        "${envelope.notBefore}|${envelope.expires}|${envelope.directory}|" +
        "${envelope.authority}|${envelope.suffix}|${envelope.serverPublicKey}"
    if (!PcV2Codec.verify(ownerKey, canonical.toByteArray(Charsets.UTF_8), envelope.proof)) return null
    return PcHttpsRouteConfig(envelope.directory, envelope.authority, envelope.suffix, envelope.serverPublicKey)
}

private val releasePath = Regex("/[a-zA-Z0-9._~/-]+")

private fun validReleaseDns(value: String): Boolean =
    value.length <= 253 && releaseDns.matches(value) && value.substringAfterLast('.').any { it in 'a'..'z' }

