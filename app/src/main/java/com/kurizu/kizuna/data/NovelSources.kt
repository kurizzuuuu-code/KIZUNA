package com.kurizu.kizuna.data

import eu.kanade.tachiyomi.ExtensionHost
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.io.IOException
import java.net.URLEncoder

data class NovelDetail(
    val title: String,
    val author: String,
    val description: String,
    val coverUrl: String,
    val status: String,
    val tags: List<String>,
    val chapters: List<NovelChapterInfo>
)

data class NovelChapterInfo(
    val url: String,
    val title: String,
    val number: String
)

interface NovelSource {
    val id: String       // e.g. "novel:novelbin"
    val name: String     // e.g. "NovelBin"
    val baseUrl: String
    val subtitle: String

    fun browse(sort: String, query: String, tag: String?, page: Int): Pair<List<RemoteManga>, Boolean>
    fun fetchDetail(novelUrl: String, fallback: RemoteManga? = null): NovelDetail
    fun fetchChapterText(chapterUrl: String): List<String>
}

object NovelSourceRegistry {
    val all: List<NovelSource> = listOf(
        NovelBinSource(),
        ReadNovelFullSource(),
        FreeWebNovelSource(),
        LibReadSource(),
        NovelFullSource("novel:novelfull", "NovelFull", "https://novelfull.net", "Built-in Light Novel source · classic catalogue"),
        NovelFullSource("novel:novelfullcom", "NovelFull Classic", "https://novelfull.com", "Built-in Light Novel source · full archive mirror"),
        NovGoSource(),
        NovelHallSource(),
        WuxiaBoxSource("novel:wuxiabox", "WuxiaBox", "https://www.wuxiabox.com", "Built-in Light Novel source · JP/KR/CN webnovels"),
        WuxiaBoxSource("novel:fanmtl", "FanMTL", "https://www.fanmtl.com", "Built-in Light Novel source · webnovels & fanfics"),
        WuxiaBoxSource("novel:wuxiaspot", "WuxiaSpot", "https://www.wuxiaspot.com", "Built-in Light Novel source · huge translated archive")
    )

    private val romajiAliases = mapOf(
        "apothecary diaries" to "Kusuriya no Hitorigoto",
        "classroom of the elite" to "Youkoso Jitsuryoku",
        "eminence in shadow" to "Kage no Jitsuryokusha",
        "that time i got reincarnated as a slime" to "Tensei Shitara Slime",
        "tensura" to "Tensei Shitara Slime",
        "jobless reincarnation" to "Mushoku Tensei",
        "ascendance of a bookworm" to "Honzuki no Gekokujou",
        "rising of the shield hero" to "Tate no Yuusha",
        "so i'm a spider" to "Kumo Desu ga",
        "re:zero" to "Re:Zero kara Hajimeru",
        "konosuba" to "Kono Subarashii Sekai",
        "danmachi" to "Dungeon ni Deai",
        "oregairu" to "Yahari Ore no Seishun",
        "roshidere" to "Tokidoki Bosotto"
    )

    fun romajiFallback(query: String): String? {
        val low = query.trim().lowercase()
        return romajiAliases.entries.firstOrNull { (en, _) -> en in low }?.value
    }

    fun byId(id: String): NovelSource? = all.firstOrNull { it.id == id }
    fun isNovelSource(sourceId: String): Boolean = sourceId.startsWith("novel:")
}

private abstract class BaseNovelSource : NovelSource {
    protected val client: OkHttpClient
        get() = ExtensionHost.network.client

    protected fun fetchDoc(url: String): Document {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", ExtensionHost.network.defaultUserAgentProvider())
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .header("Referer", "$baseUrl/")
            .build()
        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) throw IOException("$name returned HTTP ${res.code}.")
            val html = res.body?.string().orEmpty()
            return Jsoup.parse(html, url)
        }
    }

    protected fun postDoc(url: String, form: Map<String, String>): Document {
        val body = FormBody.Builder().apply {
            form.forEach { (k, v) -> add(k, v) }
        }.build()
        val req = Request.Builder()
            .url(url)
            .post(body)
            .header("User-Agent", ExtensionHost.network.defaultUserAgentProvider())
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .header("Referer", "$baseUrl/")
            .build()
        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) throw IOException("$name returned HTTP ${res.code}.")
            val html = res.body?.string().orEmpty()
            return Jsoup.parse(html, url)
        }
    }

    protected fun abs(raw: String): String {
        val t = raw.trim()
        return when {
            t.isBlank() -> ""
            t.startsWith("http://", true) || t.startsWith("https://", true) -> t
            t.startsWith("//") -> "https:$t"
            t.startsWith("/") -> baseUrl.trimEnd('/') + t
            else -> baseUrl.trimEnd('/') + "/" + t
        }
    }

    protected fun imgSrc(el: Element?): String {
        if (el == null) return ""
        val candidates = listOf(
            el.attr("data-src"),
            el.attr("data-lazy-src"),
            el.attr("data-original"),
            el.attr("data-cfsrc"),
            el.attr("src")
        ).map { it.trim() }.filter { it.isNotBlank() && !it.startsWith("data:") }
        val chosen = candidates.firstOrNull { c ->
            val low = c.lowercase()
            !low.contains("placeholder") && !low.contains("loading.") && !low.contains("blank.")
        } ?: candidates.firstOrNull().orEmpty()
        val resolved = abs(chosen)
        if (resolved.startsWith("http")) {
            ImageHeaders.register(
                resolved,
                okhttp3.Headers.headersOf(
                    "Referer", "$baseUrl/",
                    "User-Agent", ExtensionHost.network.defaultUserAgentProvider()
                )
            )
        }
        return resolved
    }

    protected fun encode(s: String): String = URLEncoder.encode(s.trim(), "UTF-8")

    protected fun extractParagraphs(container: Element?): List<String> {
        if (container == null) return emptyList()
        val clone = container.clone()
        clone.select("script, style, ins, iframe, .ads, .adsbygoogle, .unlock-buttons, .chapter-nav").remove()
        val out = mutableListOf<String>()
        fun addClean(raw: String) {
            val cleaned = raw
                .replace('\u00A0', ' ')
                .replace(Regex("[ \\t\\r]+"), " ")
                .trim()
            if (cleaned.isNotBlank() &&
                !cleaned.contains("novelbin", ignoreCase = true) &&
                !cleaned.contains("freewebnovel", ignoreCase = true) &&
                !cleaned.contains("novelfull", ignoreCase = true)
            ) {
                out += cleaned
            }
        }
        val emittedImgs = HashSet<String>()
        fun addImg(el: Element) {
            val url = imgSrc(el)
            if (url.startsWith("http") &&
                !url.contains("avatar", true) &&
                !url.contains("logo", true) &&
                !url.contains("emoji", true) &&
                !url.contains("icon", true) &&
                emittedImgs.add(url)
            ) {
                out += "[[IMG:$url]]"
            }
        }
        val ps = clone.select("p, h1, h2, h3, blockquote, img")
        if (ps.isNotEmpty()) {
            ps.forEach { p ->
                if (p.tagName().equals("img", ignoreCase = true)) {
                    addImg(p)
                } else {
                    p.select("img").forEach { addImg(it) }
                    val c = p.clone()
                    c.select("br").after("\\n")
                    c.text().replace("\\n", "\n").split('\n').forEach { addClean(it) }
                }
            }
        }
        if (out.isEmpty()) {
            clone.select("br").after("\\n")
            clone.text().replace("\\n", "\n").split('\n').forEach { addClean(it) }
        }
        return out
    }
}

private class NovelBinSource : BaseNovelSource() {
    override val id = "novel:novelbin"
    override val name = "NovelBin"
    override val baseUrl = "https://novelbin.com"
    override val subtitle = "Built-in Light Novel source · fast full archive"

    override fun browse(sort: String, query: String, tag: String?, page: Int): Pair<List<RemoteManga>, Boolean> {
        val url = when {
            query.isNotBlank() -> "$baseUrl/search?keyword=${encode(query)}&page=$page"
            !tag.isNullOrBlank() -> "$baseUrl/genre/${tag.trim().lowercase().replace(' ', '-')}?page=$page"
            sort == "newest" -> "$baseUrl/sort/latest?page=$page"
            sort == "oldest" -> "$baseUrl/sort/completed?page=$page"
            else -> "$baseUrl/sort/top-view-novel?page=$page"
        }
        val doc = fetchDoc(url)
        val rows = doc.select("div.list-novel div.row, div.col-novel-main div.row")
        val items = rows.mapNotNull { row ->
            val link = row.selectFirst("h3.novel-title a, .novel-title a") ?: return@mapNotNull null
            val href = abs(link.attr("href"))
            val title = link.text().trim()
            if (href.isBlank() || title.isBlank()) return@mapNotNull null
            val cover = imgSrc(row.selectFirst("img.cover, img"))
            val author = row.selectFirst("span.author")?.text()?.trim().orEmpty()
            RemoteManga(
                id = href,
                title = title,
                author = author,
                description = "",
                coverUrl = cover,
                tags = listOf("Light Novel"),
                publicationStatus = "",
                year = ""
            )
        }.distinctBy { it.id }
        val hasNext = doc.selectFirst("ul.pagination li.next:not(.disabled) a, a[rel=next]") != null
        if (items.isEmpty() && query.isNotBlank() && page == 1) {
            val alt = NovelSourceRegistry.romajiFallback(query)
            if (alt != null && !alt.equals(query, ignoreCase = true)) {
                return browse(sort, alt, tag, page)
            }
        }
        return items to (hasNext && items.isNotEmpty())
    }

    override fun fetchDetail(novelUrl: String, fallback: RemoteManga?): NovelDetail {
        val doc = fetchDoc(abs(novelUrl))
        val title = doc.selectFirst("h3.title, .desc h3")?.text()?.trim()?.ifBlank { null }
            ?: fallback?.title ?: "Untitled Novel"
        val cover = imgSrc(doc.selectFirst(".book img, .books img")).ifBlank { fallback?.coverUrl.orEmpty() }
        val desc = doc.selectFirst(".desc-text")?.text()?.trim().orEmpty()
        var author = fallback?.author.orEmpty()
        var status = "ongoing"
        val tags = mutableListOf("Light Novel")
        doc.select("ul.info-meta li, .info li").forEach { li ->
            val label = li.selectFirst("h3")?.text()?.lowercase().orEmpty()
            when {
                "author" in label -> author = li.select("a").joinToString(", ") { it.text().trim() }.ifBlank { li.ownText().trim() }
                "genre" in label -> li.select("a").forEach { a -> a.text().trim().takeIf { it.isNotBlank() }?.let { tags += it } }
                "status" in label -> status = li.selectFirst("a")?.text()?.trim()?.lowercase() ?: status
            }
        }
        val novelId = doc.selectFirst("#rating[data-novel-id]")?.attr("data-novel-id")
            ?: abs(novelUrl).substringAfter("/b/").substringBefore('/').substringBefore('?')
        val chDoc = runCatching { fetchDoc("$baseUrl/ajax/chapter-archive?novelId=$novelId") }.getOrNull()
        val chLinks = chDoc?.select("ul.list-chapter li a, a[href*=/b/]")
            ?.takeIf { it.isNotEmpty() }
            ?: doc.select("ul.list-chapter li a")
        val chapters = chLinks.mapIndexedNotNull { idx, a ->
            val href = abs(a.attr("href"))
            val chTitle = a.attr("title").ifBlank { a.text() }.trim()
            if (href.isBlank() || chTitle.isBlank()) return@mapIndexedNotNull null
            NovelChapterInfo(
                url = href,
                title = chTitle,
                number = extractChapterNumber(chTitle) ?: (idx + 1).toString()
            )
        }.distinctBy { it.url }
        return NovelDetail(title, author, desc, cover, status, tags.distinct().take(10), chapters)
    }

    override fun fetchChapterText(chapterUrl: String): List<String> {
        val doc = fetchDoc(abs(chapterUrl))
        return extractParagraphs(doc.selectFirst("#chr-content, .chr-c"))
    }
}

private class FreeWebNovelSource : BaseNovelSource() {
    override val id = "novel:freewebnovel"
    override val name = "FreeWebNovel"
    override val baseUrl = "https://freewebnovel.com"
    override val subtitle = "Built-in Light Novel source · popular webnovels"

    override fun browse(sort: String, query: String, tag: String?, page: Int): Pair<List<RemoteManga>, Boolean> {
        val doc = when {
            query.isNotBlank() -> postDoc("$baseUrl/search", mapOf("searchkey" to query.trim()))
            !tag.isNullOrBlank() -> fetchDoc(
                if (page <= 1) "$baseUrl/genre/${tag.trim().lowercase().replace(' ', '-')}"
                else "$baseUrl/genre/${tag.trim().lowercase().replace(' ', '-')}/$page"
            )
            sort == "newest" -> fetchDoc(
                if (page <= 1) "$baseUrl/sort/latest-release" else "$baseUrl/sort/latest-release/$page"
            )
            sort == "oldest" -> fetchDoc(
                if (page <= 1) "$baseUrl/sort/completed-novels" else "$baseUrl/sort/completed-novels/$page"
            )
            else -> fetchDoc(
                if (page <= 1) "$baseUrl/sort/most-popular" else "$baseUrl/sort/most-popular/$page"
            )
        }
        val items = doc.select("div.li-row").mapNotNull { row ->
            val link = row.selectFirst("h3.tit a, .pic a") ?: return@mapNotNull null
            val href = abs(link.attr("href"))
            val title = row.selectFirst("h3.tit a")?.text()?.trim() ?: link.attr("title").trim()
            if (href.isBlank() || title.isBlank()) return@mapNotNull null
            val cover = imgSrc(row.selectFirst(".pic img, img"))
            RemoteManga(
                id = href,
                title = title,
                author = "",
                description = "",
                coverUrl = cover,
                tags = listOf("Light Novel"),
                publicationStatus = "",
                year = ""
            )
        }.distinctBy { it.id }
        val hasNext = query.isBlank() && items.size >= 10
        return items to hasNext
    }

    override fun fetchDetail(novelUrl: String, fallback: RemoteManga?): NovelDetail {
        val doc = fetchDoc(abs(novelUrl))
        val title = doc.selectFirst("h1.tit")?.text()?.trim()?.ifBlank { null }
            ?: fallback?.title ?: "Untitled Novel"
        val cover = imgSrc(doc.selectFirst(".m-imgtxt .pic img, .pic img")).ifBlank { fallback?.coverUrl.orEmpty() }
        val desc = doc.selectFirst(".m-desc .txt .inner, .m-desc .txt")?.text()?.trim().orEmpty()
        var author = fallback?.author.orEmpty()
        var status = "ongoing"
        val tags = mutableListOf("Light Novel")
        doc.select(".m-imgtxt .item").forEach { item ->
            val txt = item.text().lowercase()
            when {
                "author" in txt -> author = item.select("a").joinToString(", ") { it.text().trim() }
                    .ifBlank { item.text().replace(Regex("(?i)author\\s*:?\\s*"), "").trim() }
                "genre" in txt -> item.select("a").forEach { a -> a.text().trim().takeIf { it.isNotBlank() }?.let { tags += it } }
                "status" in txt -> status = item.selectFirst(".s1, a")?.text()?.trim()?.lowercase() ?: status
            }
        }
        val chapters = doc.select("#idData li a, ul.ul-list5 li a").mapIndexedNotNull { idx, a ->
            val href = abs(a.attr("href"))
            val chTitle = a.attr("title").ifBlank { a.text() }.trim()
            if (href.isBlank() || chTitle.isBlank()) return@mapIndexedNotNull null
            NovelChapterInfo(
                url = href,
                title = chTitle,
                number = extractChapterNumber(chTitle) ?: (idx + 1).toString()
            )
        }.distinctBy { it.url }
        return NovelDetail(title, author, desc, cover, status, tags.distinct().take(10), chapters)
    }

    override fun fetchChapterText(chapterUrl: String): List<String> {
        val doc = fetchDoc(abs(chapterUrl))
        return extractParagraphs(doc.selectFirst("#article, .m-read .txt"))
    }
}

private class NovelFullSource(
    override val id: String = "novel:novelfull",
    override val name: String = "NovelFull",
    override val baseUrl: String = "https://novelfull.net",
    override val subtitle: String = "Built-in Light Novel source · classic catalogue"
) : BaseNovelSource() {

    override fun browse(sort: String, query: String, tag: String?, page: Int): Pair<List<RemoteManga>, Boolean> {
        val url = when {
            query.isNotBlank() -> "$baseUrl/search?keyword=${encode(query)}&page=$page"
            !tag.isNullOrBlank() -> "$baseUrl/genre/${encode(tag.trim())}?page=$page"
            sort == "newest" -> "$baseUrl/latest-release-novel?page=$page"
            sort == "oldest" -> "$baseUrl/completed-novel?page=$page"
            else -> "$baseUrl/most-popular?page=$page"
        }
        val doc = fetchDoc(url)
        val items = doc.select("div.list-truyen div.row, div.col-truyen-main div.row").mapNotNull { row ->
            val link = row.selectFirst("h3.truyen-title a, .truyen-title a") ?: return@mapNotNull null
            val href = abs(link.attr("href"))
            val title = link.text().trim()
            if (href.isBlank() || title.isBlank()) return@mapNotNull null
            val cover = imgSrc(row.selectFirst("img.cover, img"))
            val author = row.selectFirst("span.author")?.text()?.trim().orEmpty()
            RemoteManga(
                id = href,
                title = title,
                author = author,
                description = "",
                coverUrl = cover,
                tags = listOf("Light Novel"),
                publicationStatus = "",
                year = ""
            )
        }.distinctBy { it.id }
        val hasNext = doc.selectFirst("ul.pagination li.next:not(.disabled) a") != null
        return items to (hasNext && items.isNotEmpty())
    }

    override fun fetchDetail(novelUrl: String, fallback: RemoteManga?): NovelDetail {
        val doc = fetchDoc(abs(novelUrl))
        val title = doc.selectFirst("h3.title")?.text()?.trim()?.ifBlank { null }
            ?: fallback?.title ?: "Untitled Novel"
        val cover = imgSrc(doc.selectFirst(".book img, .books img")).ifBlank { fallback?.coverUrl.orEmpty() }
        val desc = doc.selectFirst(".desc-text")?.text()?.trim().orEmpty()
        var author = fallback?.author.orEmpty()
        var status = "ongoing"
        val tags = mutableListOf("Light Novel")
        doc.select(".info div").forEach { div ->
            val label = div.selectFirst("h3")?.text()?.lowercase().orEmpty()
            when {
                "author" in label -> author = div.select("a").joinToString(", ") { it.text().trim() }
                "genre" in label -> div.select("a").forEach { a -> a.text().trim().takeIf { it.isNotBlank() }?.let { tags += it } }
                "status" in label -> status = div.selectFirst("a")?.text()?.trim()?.lowercase() ?: status
            }
        }
        val novelId = doc.selectFirst("#rating[data-novel-id]")?.attr("data-novel-id").orEmpty()
        val ajaxChapters = if (novelId.isNotBlank()) {
            val optDoc = runCatching { fetchDoc("$baseUrl/ajax-chapter-option?novelId=$novelId") }.getOrNull()
            optDoc?.select("option[value]")?.mapIndexedNotNull { idx, opt ->
                val href = abs(opt.attr("value"))
                val chTitle = opt.text().trim()
                if (href.isBlank() || chTitle.isBlank()) return@mapIndexedNotNull null
                NovelChapterInfo(
                    url = href,
                    title = chTitle,
                    number = extractChapterNumber(chTitle) ?: (idx + 1).toString()
                )
            }?.distinctBy { it.url }.orEmpty()
        } else emptyList()
        val chapters = ajaxChapters.ifEmpty {
            doc.select("ul.list-chapter li a").mapIndexedNotNull { idx, a ->
                val href = abs(a.attr("href"))
                val chTitle = a.text().trim()
                if (href.isBlank() || chTitle.isBlank()) return@mapIndexedNotNull null
                NovelChapterInfo(
                    url = href,
                    title = chTitle,
                    number = extractChapterNumber(chTitle) ?: (idx + 1).toString()
                )
            }.distinctBy { it.url }
        }
        return NovelDetail(title, author, desc, cover, status, tags.distinct().take(10), chapters)
    }

    override fun fetchChapterText(chapterUrl: String): List<String> {
        val doc = fetchDoc(abs(chapterUrl))
        return extractParagraphs(doc.selectFirst("#chapter-content"))
    }
}

private class ReadNovelFullSource : BaseNovelSource() {
    override val id = "novel:readnovelfull"
    override val name = "ReadNovelFull"
    override val baseUrl = "https://readnovelfull.com"
    override val subtitle = "Built-in Light Novel source · huge LN/WN archive"

    override fun browse(sort: String, query: String, tag: String?, page: Int): Pair<List<RemoteManga>, Boolean> {
        val url = when {
            query.isNotBlank() -> "$baseUrl/novel-list/search?keyword=${encode(query)}&page=$page"
            !tag.isNullOrBlank() -> "$baseUrl/genres/${tag.trim().lowercase().replace(' ', '-')}?page=$page"
            sort == "newest" -> "$baseUrl/novel-list/latest-release-novel?page=$page"
            sort == "oldest" -> "$baseUrl/novel-list/completed-novel?page=$page"
            else -> "$baseUrl/novel-list/most-popular-novel?page=$page"
        }
        val doc = fetchDoc(url)
        val rows = doc.select("div.list-novel div.row, div.col-novel-main div.row")
        val items = rows.mapNotNull { row ->
            val link = row.selectFirst("h3.novel-title a, .novel-title a") ?: return@mapNotNull null
            val href = abs(link.attr("href"))
            val title = link.text().trim()
            if (href.isBlank() || title.isBlank()) return@mapNotNull null
            val cover = imgSrc(row.selectFirst("img.cover, img"))
            val author = row.selectFirst("span.author")?.text()?.trim().orEmpty()
            RemoteManga(
                id = href,
                title = title,
                author = author,
                description = "",
                coverUrl = cover,
                tags = listOf("Light Novel"),
                publicationStatus = "",
                year = ""
            )
        }.distinctBy { it.id }
        val hasNext = doc.selectFirst("ul.pagination li.next:not(.disabled) a, a[rel=next]") != null
        if (items.isEmpty() && query.isNotBlank() && page == 1) {
            val alt = NovelSourceRegistry.romajiFallback(query)
            if (alt != null && !alt.equals(query, ignoreCase = true)) {
                return browse(sort, alt, tag, page)
            }
        }
        return items to (hasNext && items.isNotEmpty())
    }

    override fun fetchDetail(novelUrl: String, fallback: RemoteManga?): NovelDetail {
        val doc = fetchDoc(abs(novelUrl))
        val title = doc.selectFirst("h3.title, .desc h3")?.text()?.trim()?.ifBlank { null }
            ?: fallback?.title ?: "Untitled Novel"
        val cover = imgSrc(doc.selectFirst(".book img, .books img")).ifBlank { fallback?.coverUrl.orEmpty() }
        val desc = doc.selectFirst(".desc-text")?.text()?.trim().orEmpty()
        var author = fallback?.author.orEmpty()
        var status = "ongoing"
        val tags = mutableListOf("Light Novel")
        doc.select("ul.info-meta li, .info li").forEach { li ->
            val label = li.selectFirst("h3")?.text()?.lowercase().orEmpty()
            when {
                "author" in label -> author = li.select("a").joinToString(", ") { it.text().trim() }.ifBlank { li.ownText().trim() }
                "genre" in label -> li.select("a").forEach { a -> a.text().trim().takeIf { it.isNotBlank() }?.let { tags += it } }
                "status" in label -> status = li.selectFirst("a")?.text()?.trim()?.lowercase() ?: status
            }
        }
        val novelId = doc.selectFirst("#rating[data-novel-id]")?.attr("data-novel-id").orEmpty()
        val chDoc = if (novelId.isNotBlank()) {
            runCatching { fetchDoc("$baseUrl/ajax/chapter-archive?novelId=$novelId") }.getOrNull()
        } else null
        val chLinks = chDoc?.select("ul.list-chapter li a, .panel-body a")
            ?.takeIf { it.isNotEmpty() }
            ?: doc.select("ul.list-chapter li a")
        val chapters = chLinks.mapIndexedNotNull { idx, a ->
            val href = abs(a.attr("href"))
            val chTitle = a.attr("title").ifBlank { a.text() }.trim()
            if (href.isBlank() || chTitle.isBlank()) return@mapIndexedNotNull null
            NovelChapterInfo(
                url = href,
                title = chTitle,
                number = extractChapterNumber(chTitle) ?: (idx + 1).toString()
            )
        }.distinctBy { it.url }
        return NovelDetail(title, author, desc, cover, status, tags.distinct().take(10), chapters)
    }

    override fun fetchChapterText(chapterUrl: String): List<String> {
        val doc = fetchDoc(abs(chapterUrl))
        return extractParagraphs(doc.selectFirst("#chr-content, .chr-c"))
    }
}

private class LibReadSource : BaseNovelSource() {
    override val id = "novel:libread"
    override val name = "LibRead"
    override val baseUrl = "https://libread.com"
    override val subtitle = "Built-in Light Novel source · fast webnovel library"

    override fun browse(sort: String, query: String, tag: String?, page: Int): Pair<List<RemoteManga>, Boolean> {
        val doc = when {
            query.isNotBlank() -> postDoc("$baseUrl/search", mapOf("searchkey" to query.trim()))
            !tag.isNullOrBlank() -> fetchDoc(
                if (page <= 1) "$baseUrl/genre/${tag.trim().lowercase().replace(' ', '-')}"
                else "$baseUrl/genre/${tag.trim().lowercase().replace(' ', '-')}/$page"
            )
            sort == "newest" -> fetchDoc(
                if (page <= 1) "$baseUrl/sort/latest-release" else "$baseUrl/sort/latest-release/$page"
            )
            sort == "oldest" -> fetchDoc(
                if (page <= 1) "$baseUrl/sort/completed-novels" else "$baseUrl/sort/completed-novels/$page"
            )
            else -> fetchDoc(
                if (page <= 1) "$baseUrl/sort/most-popular" else "$baseUrl/sort/most-popular/$page"
            )
        }
        val items = doc.select("div.li-row").mapNotNull { row ->
            val link = row.selectFirst("h3.tit a, .pic a") ?: return@mapNotNull null
            val href = abs(link.attr("href"))
            val title = row.selectFirst("h3.tit a")?.text()?.trim() ?: link.attr("title").trim()
            if (href.isBlank() || title.isBlank()) return@mapNotNull null
            val cover = imgSrc(row.selectFirst(".pic img, img"))
            RemoteManga(
                id = href,
                title = title,
                author = "",
                description = "",
                coverUrl = cover,
                tags = listOf("Light Novel"),
                publicationStatus = "",
                year = ""
            )
        }.distinctBy { it.id }
        val hasNext = query.isBlank() && items.size >= 10
        return items to hasNext
    }

    override fun fetchDetail(novelUrl: String, fallback: RemoteManga?): NovelDetail {
        val doc = fetchDoc(abs(novelUrl))
        val title = doc.selectFirst("h1.tit")?.text()?.trim()?.ifBlank { null }
            ?: fallback?.title ?: "Untitled Novel"
        val cover = imgSrc(doc.selectFirst(".m-imgtxt .pic img, .pic img")).ifBlank { fallback?.coverUrl.orEmpty() }
        val desc = doc.selectFirst(".m-desc .txt .inner, .m-desc .txt")?.text()?.trim().orEmpty()
        var author = fallback?.author.orEmpty()
        var status = "ongoing"
        val tags = mutableListOf("Light Novel")
        doc.select(".m-imgtxt .item").forEach { item ->
            val txt = item.text().lowercase()
            when {
                "author" in txt -> author = item.select("a").joinToString(", ") { it.text().trim() }
                    .ifBlank { item.text().replace(Regex("(?i)author\\s*:?\\s*"), "").trim() }
                "genre" in txt -> item.select("a").forEach { a -> a.text().trim().takeIf { it.isNotBlank() }?.let { tags += it } }
                "status" in txt -> status = item.selectFirst(".s1, a")?.text()?.trim()?.lowercase() ?: status
            }
        }
        val chapters = doc.select("#idData li a, ul.ul-list5 li a").mapIndexedNotNull { idx, a ->
            val href = abs(a.attr("href"))
            val chTitle = a.attr("title").ifBlank { a.text() }.trim()
            if (href.isBlank() || chTitle.isBlank()) return@mapIndexedNotNull null
            NovelChapterInfo(
                url = href,
                title = chTitle,
                number = extractChapterNumber(chTitle) ?: (idx + 1).toString()
            )
        }.distinctBy { it.url }
        return NovelDetail(title, author, desc, cover, status, tags.distinct().take(10), chapters)
    }

    override fun fetchChapterText(chapterUrl: String): List<String> {
        val doc = fetchDoc(abs(chapterUrl))
        return extractParagraphs(doc.selectFirst("#article, .m-read .txt"))
    }
}

private class NovGoSource : BaseNovelSource() {
    override val id = "novel:novgo"
    override val name = "NovGo"
    override val baseUrl = "https://novgo.net"
    override val subtitle = "Built-in Light Novel source · AllNovelFull mirror"

    override fun browse(sort: String, query: String, tag: String?, page: Int): Pair<List<RemoteManga>, Boolean> {
        val url = when {
            query.isNotBlank() -> "$baseUrl/search?keyword=${encode(query)}&page=$page"
            !tag.isNullOrBlank() -> "$baseUrl/genre/${encode(tag.trim())}?page=$page"
            sort == "newest" -> "$baseUrl/latest-release-novel?page=$page"
            sort == "oldest" -> "$baseUrl/completed-novel?page=$page"
            else -> "$baseUrl/most-popular?page=$page"
        }
        val doc = fetchDoc(url)
        val items = doc.select("div.li-row").mapNotNull { row ->
            val link = row.selectFirst("h3.tit a, .pic a") ?: return@mapNotNull null
            val href = abs(link.attr("href"))
            val title = row.selectFirst("h3.tit a")?.text()?.trim() ?: link.attr("title").trim()
            if (href.isBlank() || title.isBlank()) return@mapNotNull null
            val cover = imgSrc(row.selectFirst(".pic img, img"))
            RemoteManga(
                id = href,
                title = title,
                author = "",
                description = "",
                coverUrl = cover,
                tags = listOf("Light Novel"),
                publicationStatus = "",
                year = ""
            )
        }.distinctBy { it.id }
        val hasNext = doc.selectFirst("ul.pagination li.next:not(.disabled) a, a[rel=next]") != null
        if (items.isEmpty() && query.isNotBlank() && page == 1) {
            val alt = NovelSourceRegistry.romajiFallback(query)
            if (alt != null && !alt.equals(query, ignoreCase = true)) {
                return browse(sort, alt, tag, page)
            }
        }
        return items to (hasNext && items.isNotEmpty())
    }

    override fun fetchDetail(novelUrl: String, fallback: RemoteManga?): NovelDetail {
        val doc = fetchDoc(abs(novelUrl))
        val title = doc.selectFirst("h1.tit, h3.title")?.text()?.trim()?.ifBlank { null }
            ?: fallback?.title ?: "Untitled Novel"
        val cover = imgSrc(doc.selectFirst(".m-imgtxt .pic img, .book img, .pic img")).ifBlank { fallback?.coverUrl.orEmpty() }
        val desc = doc.selectFirst(".m-desc .txt .inner, .m-desc .txt, .desc-text")?.text()?.trim().orEmpty()
        var author = fallback?.author.orEmpty()
        var status = "ongoing"
        val tags = mutableListOf("Light Novel")
        doc.select(".m-imgtxt .item, .info div").forEach { item ->
            val txt = item.text().lowercase()
            when {
                "author" in txt -> author = item.select("a").joinToString(", ") { it.text().trim() }
                    .ifBlank { item.text().replace(Regex("(?i)author\\s*:?\\s*"), "").trim() }
                "genre" in txt -> item.select("a").forEach { a -> a.text().trim().takeIf { it.isNotBlank() }?.let { tags += it } }
                "status" in txt -> status = item.selectFirst(".s1, a")?.text()?.trim()?.lowercase() ?: status
            }
        }
        val chapters = doc.select("#idData li a, ul.list-chapter li a").mapIndexedNotNull { idx, a ->
            val href = abs(a.attr("href"))
            val chTitle = a.attr("title").ifBlank { a.text() }.trim()
            if (href.isBlank() || chTitle.isBlank()) return@mapIndexedNotNull null
            NovelChapterInfo(
                url = href,
                title = chTitle,
                number = extractChapterNumber(chTitle) ?: (idx + 1).toString()
            )
        }.distinctBy { it.url }
        return NovelDetail(title, author, desc, cover, status, tags.distinct().take(10), chapters)
    }

    override fun fetchChapterText(chapterUrl: String): List<String> {
        val doc = fetchDoc(abs(chapterUrl))
        return extractParagraphs(doc.selectFirst("#chapter-content, #article, .m-read .txt"))
    }
}

private class WuxiaBoxSource(
    override val id: String,
    override val name: String,
    override val baseUrl: String,
    override val subtitle: String
) : BaseNovelSource() {

    override fun browse(sort: String, query: String, tag: String?, page: Int): Pair<List<RemoteManga>, Boolean> {
        val zeroPage = (page - 1).coerceAtLeast(0)
        val doc = when {
            query.isNotBlank() -> postDoc(
                "$baseUrl/e/search/index.php",
                mapOf(
                    "show" to "title",
                    "tempid" to "1",
                    "tbname" to "news",
                    "keyboard" to query.trim()
                )
            )
            !tag.isNullOrBlank() -> fetchDoc("$baseUrl/list/${tag.trim().lowercase().replace(' ', '-')}/all-onclick-$zeroPage.html")
            sort == "newest" -> fetchDoc("$baseUrl/list/all/all-newstime-$zeroPage.html")
            sort == "oldest" -> fetchDoc("$baseUrl/list/all/Completed-onclick-$zeroPage.html")
            else -> fetchDoc("$baseUrl/list/all/all-onclick-$zeroPage.html")
        }
        val items = doc.select("li.novel-item").mapNotNull { row ->
            val link = row.selectFirst("a[href]") ?: return@mapNotNull null
            val href = abs(link.attr("href"))
            val title = row.selectFirst("h4.novel-title, .novel-title")?.text()?.trim()
                ?: link.attr("title").trim()
            if (href.isBlank() || title.isBlank()) return@mapNotNull null
            val cover = imgSrc(row.selectFirst("img"))
            RemoteManga(
                id = href,
                title = title,
                author = "",
                description = "",
                coverUrl = cover,
                tags = listOf("Light Novel"),
                publicationStatus = "",
                year = ""
            )
        }.distinctBy { it.id }
        val hasNext = query.isBlank() && items.size >= 15
        return items to hasNext
    }

    override fun fetchDetail(novelUrl: String, fallback: RemoteManga?): NovelDetail {
        val fullUrl = abs(novelUrl)
        val doc = fetchDoc(fullUrl)
        val title = doc.selectFirst("h1.novel-title, .novel-title")?.text()?.trim()?.ifBlank { null }
            ?: fallback?.title ?: "Untitled Novel"
        val cover = imgSrc(doc.selectFirst(".fixed-img img, .cover img")).ifBlank { fallback?.coverUrl.orEmpty() }
        val desc = doc.selectFirst(".summary .content, .description")?.text()?.trim().orEmpty()
        val author = doc.selectFirst(".author span[itemprop=author], .author a")?.text()?.trim()
            ?.ifBlank { fallback?.author.orEmpty() } ?: fallback?.author.orEmpty()
        val status = doc.selectFirst(".header-stats .ongoing, .header-stats .completed")?.text()?.trim()?.lowercase()
            ?: "ongoing"
        val tags = (listOf("Light Novel") + doc.select(".categories ul li a, .tags a").map { it.text().trim() })
            .filter { it.isNotBlank() }
            .distinct()
            .take(10)

        val slug = fullUrl.substringAfterLast('/').substringBefore(".html")
        val collected = mutableListOf<NovelChapterInfo>()
        // Fetch up to 3 pages (300 chapters) from fy.php, or fall back to links on detail page
        for (p in 0..2) {
            val fyDoc = runCatching { fetchDoc("$baseUrl/e/extend/fy.php?page=$p&wjm=$slug") }.getOrNull() ?: break
            val links = fyDoc.select("ul.chapter-list li a, a[href*=_]")
            if (links.isEmpty()) break
            var addedThisPage = 0
            links.forEach { a ->
                val href = abs(a.attr("href"))
                if (!href.contains("_") || !href.endsWith(".html")) return@forEach
                val chTitle = a.selectFirst(".chapter-title")?.text()?.trim()
                    ?: a.attr("title").ifBlank { a.text() }.trim()
                if (chTitle.isBlank()) return@forEach
                val num = href.substringAfterLast('_').substringBefore(".html")
                if (collected.none { it.url == href }) {
                    collected += NovelChapterInfo(url = href, title = chTitle, number = num)
                    addedThisPage++
                }
            }
            if (addedThisPage < 50) break
        }
        val chapters = if (collected.isNotEmpty()) {
            collected.sortedBy { it.number.toIntOrNull() ?: Int.MAX_VALUE }
        } else {
            doc.select("ul.chapter-list li a, a[href*=_]").mapNotNull { a ->
                val href = abs(a.attr("href"))
                if (!href.contains("_") || !href.endsWith(".html")) return@mapNotNull null
                val chTitle = a.attr("title").ifBlank { a.text() }.trim().ifBlank { "Chapter" }
                val num = href.substringAfterLast('_').substringBefore(".html")
                NovelChapterInfo(url = href, title = chTitle, number = num)
            }.distinctBy { it.url }.sortedBy { it.number.toIntOrNull() ?: Int.MAX_VALUE }
        }
        return NovelDetail(title, author, desc, cover, status, tags, chapters)
    }

    override fun fetchChapterText(chapterUrl: String): List<String> {
        val doc = fetchDoc(abs(chapterUrl))
        return extractParagraphs(doc.selectFirst(".chapter-content, #chapter-content"))
    }
}

private class NovelHallSource : BaseNovelSource() {
    override val id = "novel:novelhall"
    override val name = "NovelHall"
    override val baseUrl = "https://www.novelhall.com"
    override val subtitle = "Built-in Light Novel source · fast clean reader"

    override fun browse(sort: String, query: String, tag: String?, page: Int): Pair<List<RemoteManga>, Boolean> {
        val url = when {
            query.isNotBlank() -> "$baseUrl/index.php?s=so&module=book&keyword=${encode(query)}"
            !tag.isNullOrBlank() -> "$baseUrl/genre/${tag.trim().lowercase().replace(' ', '_')}/"
            else -> "$baseUrl/"
        }
        val doc = fetchDoc(url)
        val items = if (query.isNotBlank()) {
            doc.select("table tr, .section3 ul li, .type-list li").mapNotNull { row ->
                val link = row.select("a[href]").firstOrNull { a ->
                    val h = a.attr("href")
                    h.matches(Regex("^/[a-zA-Z0-9_-]+-\\d+/$"))
                } ?: return@mapNotNull null
                val href = abs(link.attr("href"))
                val title = link.text().trim()
                if (href.isBlank() || title.isBlank()) return@mapNotNull null
                RemoteManga(
                    id = href,
                    title = title,
                    author = "",
                    description = "",
                    coverUrl = "",
                    tags = listOf("Light Novel"),
                    publicationStatus = "",
                    year = ""
                )
            }.distinctBy { it.id }
        } else {
            doc.select("li.btm, .section1 li, .section2 li, .section3 li, a[href]").mapNotNull { el ->
                val link = if (el.tagName() == "a") el else el.selectFirst("a[href]") ?: return@mapNotNull null
                val rawHref = link.attr("href")
                if (!rawHref.matches(Regex("^/[a-zA-Z0-9_-]+-\\d+/$"))) return@mapNotNull null
                val href = abs(rawHref)
                val title = link.text().trim()
                if (title.length < 2) return@mapNotNull null
                val cover = imgSrc(el.selectFirst("img"))
                RemoteManga(
                    id = href,
                    title = title,
                    author = "",
                    description = "",
                    coverUrl = cover,
                    tags = listOf("Light Novel"),
                    publicationStatus = "",
                    year = ""
                )
            }.distinctBy { it.id }.take(40)
        }
        return items to false
    }

    override fun fetchDetail(novelUrl: String, fallback: RemoteManga?): NovelDetail {
        val doc = fetchDoc(abs(novelUrl))
        val title = doc.selectFirst(".book-info h1, h1")?.text()?.trim()?.ifBlank { null }
            ?: fallback?.title ?: "Untitled Novel"
        val cover = imgSrc(doc.selectFirst(".book-img img, img.cover")).ifBlank { fallback?.coverUrl.orEmpty() }
        val desc = doc.selectFirst(".intro .js-close-wrap, .intro")?.text()?.trim().orEmpty()
        var author = fallback?.author.orEmpty()
        val tags = mutableListOf("Light Novel")
        doc.select(".total span, .book-info span").forEach { sp ->
            val t = sp.text().trim()
            if (t.startsWith("Author", ignoreCase = true)) {
                author = t.substringAfter(':').trim()
            }
        }
        doc.select(".total a.red, .book-info a[href*=/genre/]").forEach { a ->
            a.text().trim().takeIf { it.isNotBlank() }?.let { tags += it }
        }
        val chapters = doc.select("#morelist ul li a, .book-catalog ul li a").mapIndexedNotNull { idx, a ->
            val href = abs(a.attr("href"))
            val chTitle = a.text().trim()
            if (href.isBlank() || chTitle.isBlank()) return@mapIndexedNotNull null
            NovelChapterInfo(
                url = href,
                title = chTitle,
                number = extractChapterNumber(chTitle) ?: (idx + 1).toString()
            )
        }.distinctBy { it.url }
        return NovelDetail(title, author, desc, cover, "ongoing", tags.distinct().take(10), chapters)
    }

    override fun fetchChapterText(chapterUrl: String): List<String> {
        val doc = fetchDoc(abs(chapterUrl))
        return extractParagraphs(doc.selectFirst("#htmlContent, .entry-content"))
    }
}
