package ru.dikora.app.data.news

import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.net.URI
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

internal const val MCHS_PUBLIC_NEWS_FEED = "https://mchs.gov.ru/deyatelnost/press-centr/vse-novosti/rss"
internal const val MCHS_PUBLIC_NEWS_LICENSE = "https://mchs.gov.ru/chek-listy/informaciya-o-sayte/ob-ispolzovanii-informacii-sayta-i-obrabotke-personalnyh-dannyh"

/** Publisher metadata, not a regional/legal classification and not an active safety warning. */
internal data class MchsNewsCandidate(val title: String, val url: String, val publishedAtMs: Long)

internal sealed interface MchsRssParse {
    data class Accepted(val candidates: List<MchsNewsCandidate>, val withheld: Int) : MchsRssParse
    data class Rejected(val reason: String) : MchsRssParse
}

/** Untrusted RSS input only. Never fetch linked content/media or infer a jurisdiction from the publisher. */
internal object MchsRssParser {
    private const val MAX_BYTES = 1_048_576
    private const val MAX_ITEMS = 300
    private const val MAX_NODES = 30_000
    private const val MAX_DEPTH = 32
    private val unsafeDeclaration = Regex("<!\\s*(DOCTYPE|ENTITY)", RegexOption.IGNORE_CASE)
    private val space = Regex("\\s+")

    fun parse(bytes: ByteArray, nowMs: Long, source: MchsNewsSource = MchsNewsSource.FEDERAL): MchsRssParse = try {
        require(bytes.isNotEmpty() && bytes.size <= MAX_BYTES && nowMs > 0) { "Не подтверждён размер или время получения." }
        val html = Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes)).toString()
        require(!unsafeDeclaration.containsMatchIn(html)) { "Небезопасное объявление XML." }
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false)
        parser.setInput(StringReader(html))
        var roots=0; var channels=0; var itemCount=0; var nodes=0; var inChannel=false
        var itemDepth=0; var withheld=0
        var title: String?=null; var link: String?=null; var pubDate: String?=null
        val out=linkedMapOf<String,MchsNewsCandidate>()
        while (parser.eventType != XmlPullParser.END_DOCUMENT) {
            require(++nodes<=MAX_NODES && parser.depth<=MAX_DEPTH) { "Переполненная лента." }
            when (parser.eventType) {
                XmlPullParser.START_TAG -> when {
                    parser.depth==1 -> { require(parser.name=="rss"); roots++ }
                    parser.depth==2 && parser.name=="channel" -> { channels++; inChannel=true }
                    inChannel && parser.depth==3 && parser.name=="item" -> {
                        require(++itemCount<=MAX_ITEMS)
                        itemDepth=parser.depth;title=null;link=null;pubDate=null
                    }
                    itemDepth>0 && parser.depth==itemDepth+1 -> when(parser.name) {
                        "title" -> { require(title==null);title=parser.nextText() }
                        "link" -> { require(link==null);link=parser.nextText() }
                        "pubDate" -> { require(pubDate==null);pubDate=parser.nextText() }
                    }
                }
                XmlPullParser.END_TAG -> if (parser.depth==2 && parser.name=="channel") inChannel=false else if (itemDepth>0 && parser.depth==itemDepth && parser.name=="item") {
                    val candidate=admit(title,link,pubDate,nowMs,source)
                    if(candidate==null) withheld++ else {
                        val old=out[candidate.url]
                        require(old==null || old==candidate) { "Противоречивый дубль." }
                        if(old==null)out[candidate.url]=candidate else withheld++
                    }
                    itemDepth=0
                }
            }
            parser.next()
        }
        require(roots==1 && channels==1 && itemDepth==0 && !inChannel) { "Неизвестный формат ленты." }
        require(itemCount==0 || out.isNotEmpty()) { "Нет допустимых записей." }
        MchsRssParse.Accepted(out.values.sortedWith(compareByDescending<MchsNewsCandidate>{it.publishedAtMs}.thenBy{it.url}),withheld)
    } catch (e: Exception) {
        MchsRssParse.Rejected("Лента не прошла проверку формата и источника.")
    }

    private fun admit(title: String?, url: String?, pubDate: String?, nowMs: Long, source: MchsNewsSource): MchsNewsCandidate? = runCatching {
        require(title!=null && url!=null && pubDate!=null)
        val label=title.trim().replace(space," ")
        require(label.length in 1..400 && label.none { it.isISOControl() || Character.getType(it)==Character.FORMAT.toInt() })
        val canonical=url.trim()
        require(isMchsNewsArticleUrl(canonical,source))
        val time=ZonedDateTime.parse(pubDate.trim(),DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli()
        require(time>0 && time<=nowMs+600_000L)
        MchsNewsCandidate(label,canonical,time)
    }.getOrNull()
}

/** Explicit link-opening guard, same strict allowlist as the parser. */
internal fun isMchsNewsArticleUrl(url: String, source: MchsNewsSource = MchsNewsSource.FEDERAL): Boolean = runCatching {
    val p = URI(url)
    p.scheme == "https" && p.host == source.host && p.rawAuthority == source.host &&
        p.port == -1 && p.rawUserInfo == null && p.rawQuery == null && p.rawFragment == null &&
        p.rawPath == p.path && source.acceptsArticlePath(p.path)
}.getOrDefault(false)

