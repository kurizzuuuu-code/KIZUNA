package com.kurizu.kizuna.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.time.Instant
import java.util.concurrent.TimeUnit

data class RemoteManga(
    val id: String,
    val title: String,
    val author: String,
    val description: String,
    val coverUrl: String,
    val tags: List<String>,
    val publicationStatus: String,
    val year: String
)

data class RemoteChapter(
    val id: String,
    val title: String,
    val number: String,
    val pages: Int,
    val publishedAt: String
)

class MangaDexApi {

    private val client = OkHttpClient.Builder()
        .dispatcher(Dispatcher().apply {
            maxRequests = 64
            maxRequestsPerHost = 12
        })
        .connectionPool(ConnectionPool(16, 5, TimeUnit.MINUTES))
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .callTimeout(45, TimeUnit.SECONDS)
        .build()

    private val base = "https://api.mangadex.org".toHttpUrl()
    private val tagIds = java.util.concurrent.ConcurrentHashMap<String, String>()

    private fun resolveTagId(tagName: String): String? {
        val key = tagName.trim().lowercase()
        if (key.isBlank()) return null
        tagIds[key]?.let { return it }
        runCatching {
            val json = requestJson("https://api.mangadex.org/manga/tag")
            val data = json.optJSONArray("data") ?: return@runCatching
            for (i in 0 until data.length()) {
                val item = data.optJSONObject(i) ?: continue
                val id = item.optString("id")
                val name = item.optJSONObject("attributes")?.optJSONObject("name")?.optString("en").orEmpty()
                if (id.isNotBlank() && name.isNotBlank()) {
                    tagIds[name.trim().lowercase()] = id
                }
            }
        }
        return tagIds[key]
    }

    suspend fun popular(offset: Int = 0, includeNsfw: Boolean = false): List<RemoteManga> =
        browse(sort = "popular", query = "", tag = null, offset = offset, includeNsfw = includeNsfw)

    suspend fun search(query: String, offset: Int = 0, includeNsfw: Boolean = false): List<RemoteManga> =
        browse(sort = "popular", query = query, tag = null, offset = offset, includeNsfw = includeNsfw)

    suspend fun browse(
        sort: String = "popular",
        query: String = "",
        tag: String? = null,
        offset: Int = 0,
        includeNsfw: Boolean = false
    ): List<RemoteManga> = withContext(Dispatchers.IO) {
        val tagUuid = tag?.takeIf { it.isNotBlank() }?.let { resolveTagId(it) }
        val effectiveQuery = if (query.isBlank() && tag != null && tagUuid == null) tag else query
        val url = base.newBuilder()
            .addPathSegments("manga")
            .addQueryParameter("limit", "24")
            .addQueryParameter("offset", offset.toString())
            .apply {
                if (effectiveQuery.isNotBlank()) addQueryParameter("title", effectiveQuery.trim())
                if (tagUuid != null) addQueryParameter("includedTags[]", tagUuid)
            }
            .addQueryParameter("includes[]", "cover_art")
            .addQueryParameter("includes[]", "author")
            .addQueryParameter("contentRating[]", "safe")
            .addQueryParameter("contentRating[]", "suggestive")
            .apply {
                if (includeNsfw) {
                    addQueryParameter("contentRating[]", "erotica")
                    addQueryParameter("contentRating[]", "pornographic")
                }
            }
            .addQueryParameter("availableTranslatedLanguage[]", "en")
            .addQueryParameter("hasAvailableChapters", "true")
            .apply {
                when (sort) {
                    "newest" -> addQueryParameter("order[latestUploadedChapter]", "desc")
                    "oldest" -> addQueryParameter("order[createdAt]", "asc")
                    else -> {
                        if (effectiveQuery.isNotBlank()) addQueryParameter("order[relevance]", "desc")
                        else addQueryParameter("order[followedCount]", "desc")
                    }
                }
            }
            .build()
        parseMangaList(requestJson(url.toString()))
    }

    /**
     * Fetches popular manga matching multiple genre tag names:
     * tries 3-tag AND first, then 2-tag AND, then multi-tag OR so candidates match the
     * target's full multi-genre combination before local re-ranking.
     */
    suspend fun browseByTags(
        tags: List<String>,
        includeNsfw: Boolean = false,
        limit: Int = 28
    ): List<RemoteManga> = withContext(Dispatchers.IO) {
        val uuids = tags.mapNotNull { resolveTagId(it) }.distinct().take(4)
        if (uuids.isEmpty()) return@withContext emptyList()

        fun query(tagList: List<String>, mode: String, count: Int = limit): List<RemoteManga> {
            val url = base.newBuilder()
                .addPathSegments("manga")
                .addQueryParameter("limit", count.toString())
                .apply {
                    tagList.forEach { addQueryParameter("includedTags[]", it) }
                    addQueryParameter("includedTagsMode", mode)
                }
                .addQueryParameter("includes[]", "cover_art")
                .addQueryParameter("includes[]", "author")
                .addQueryParameter("contentRating[]", "safe")
                .addQueryParameter("contentRating[]", "suggestive")
                .apply {
                    if (includeNsfw) {
                        addQueryParameter("contentRating[]", "erotica")
                        addQueryParameter("contentRating[]", "pornographic")
                    }
                }
                .addQueryParameter("availableTranslatedLanguage[]", "en")
                .addQueryParameter("hasAvailableChapters", "true")
                .addQueryParameter("order[followedCount]", "desc")
                .build()
            return parseMangaList(requestJson(url.toString()))
        }

        val combined = LinkedHashMap<String, RemoteManga>()
        fun addAll(list: List<RemoteManga>) {
            list.forEach { combined.putIfAbsent(it.id, it) }
        }

        if (uuids.size >= 3) {
            addAll(runCatching { query(uuids.take(3), "AND", limit) }.getOrDefault(emptyList()))
        }
        if (combined.size < 14 && uuids.size >= 2) {
            addAll(runCatching { query(uuids.take(2), "AND", limit) }.getOrDefault(emptyList()))
        }
        if (combined.size < 14 && uuids.size >= 3) {
            addAll(runCatching { query(listOf(uuids[0], uuids[2]), "AND", limit) }.getOrDefault(emptyList()))
        }
        if (combined.size < 12) {
            addAll(runCatching { query(uuids, "OR", limit) }.getOrDefault(emptyList()))
        }
        combined.values.take(limit)
    }

    /**
     * Mihon shows every chapter the source can serve. MangaDex frequently has
     * titles with no English scanlation but plenty of readable chapters in other
     * languages, so fall back to an unfiltered feed instead of reporting the
     * title as unreadable.
     */
    suspend fun chapters(mangaId: String): List<RemoteChapter> = withContext(Dispatchers.IO) {
        val english = requestChapters(mangaId, "en")
        if (english.isNotEmpty()) english else requestChapters(mangaId, null)
    }

    private fun requestChapters(mangaId: String, language: String?): List<RemoteChapter> {
        val url = base.newBuilder()
            .addPathSegments("manga/$mangaId/feed")
            .addQueryParameter("limit", "500")
            .apply { if (language != null) addQueryParameter("translatedLanguage[]", language) }
            .addQueryParameter("order[chapter]", "desc")
            .addQueryParameter("includeExternalUrl", "0")
            .addQueryParameter("includeFutureUpdates", "0")
            .addQueryParameter("contentRating[]", "safe")
            .addQueryParameter("contentRating[]", "suggestive")
            .addQueryParameter("contentRating[]", "erotica")
            .addQueryParameter("contentRating[]", "pornographic")
            .build()
        val json = requestJson(url.toString())
        val data = json.optJSONArray("data") ?: return emptyList()
        val chapters = mutableListOf<RemoteChapter>()
        val seenNumbers = mutableSetOf<String>()
        for (i in 0 until data.length()) {
            val item = data.optJSONObject(i) ?: continue
            val attrs = item.optJSONObject("attributes") ?: continue
            val external = attrs.optString("externalUrl")
            if (external.isNotBlank()) continue
            val pages = attrs.optInt("pages", 0)
            if (pages <= 0) continue
            val number = attrs.optString("chapter")
            val lang = attrs.optString("translatedLanguage")
            val dedupeKey = "$number|$lang"
            if (number.isNotBlank() && !seenNumbers.add(dedupeKey)) continue
            val title = attrs.optString("title")
            chapters += RemoteChapter(
                id = item.optString("id"),
                title = title,
                number = number,
                pages = pages,
                publishedAt = attrs.optString("publishAt")
            )
            if (chapters.size >= 500) break
        }
        return chapters
    }

    suspend fun pages(chapterId: String): List<String> = withContext(Dispatchers.IO) {
        val url = base.newBuilder()
            .addPathSegments("at-home/server/$chapterId")
            .build()
        val json = requestJson(url.toString())
        val baseUrl = json.optString("baseUrl")
        val chapter = json.optJSONObject("chapter") ?: return@withContext emptyList()
        val hash = chapter.optString("hash")
        val data = chapter.optJSONArray("data") ?: return@withContext emptyList()
        if (baseUrl.isBlank() || hash.isBlank()) return@withContext emptyList()
        (0 until data.length()).mapNotNull { index ->
            data.optString(index).takeIf { it.isNotBlank() }?.let { file ->
                "$baseUrl/data/$hash/$file"
            }
        }
    }

    fun downloadPage(
        url: String,
        dest: File,
        onCallCreated: (okhttp3.Call) -> Unit = {},
        onCallFinished: (okhttp3.Call) -> Unit = {}
    ): Boolean = runCatching {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .build()
        val call = client.newCall(request)
        onCallCreated(call)
        val temp = File(dest.parentFile, dest.name + ".part")
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) return@runCatching false
                val body = response.body ?: return@runCatching false
                dest.parentFile?.mkdirs()
                body.byteStream().use { input ->
                    temp.outputStream().use { out -> input.copyTo(out, bufferSize = 65_536) }
                }
                if (!isValidImageFile(temp)) {
                    temp.delete()
                    return@runCatching false
                }
                if (dest.exists()) dest.delete()
                if (!temp.renameTo(dest)) {
                    temp.copyTo(dest, overwrite = true)
                    temp.delete()
                }
                dest.exists() && dest.length() >= 12L
            }
        } finally {
            onCallFinished(call)
            if (temp.exists()) runCatching { temp.delete() }
        }
    }.getOrDefault(false)

    private fun isValidImageFile(file: File): Boolean {
        if (!file.isFile || file.length() < 12L) return false
        val head = ByteArray(12)
        val read = runCatching { file.inputStream().use { it.read(head) } }.getOrDefault(0)
        if (read < 4) return false
        fun at(index: Int, vararg bytes: Int): Boolean =
            read > index + bytes.lastIndex &&
                bytes.indices.all { (head[index + it].toInt() and 0xFF) == bytes[it] }
        return when {
            at(0, 0xFF, 0xD8, 0xFF) -> true
            at(0, 0x89, 0x50, 0x4E, 0x47) -> true
            at(0, 0x47, 0x49, 0x46, 0x38) -> true
            at(0, 0x42, 0x4D) -> true
            at(0, 0x52, 0x49, 0x46, 0x46) && at(8, 0x57, 0x45, 0x42, 0x50) -> true
            at(4, 0x66, 0x74, 0x79, 0x70) -> true
            else -> false
        }
    }

    private fun parseMangaList(json: JSONObject): List<RemoteManga> {
        val data = json.optJSONArray("data") ?: return emptyList()
        val result = mutableListOf<RemoteManga>()
        for (i in 0 until data.length()) {
            val item = data.optJSONObject(i) ?: continue
            result += parseManga(item)
        }
        return result
    }

    private fun parseManga(item: JSONObject): RemoteManga {
        val attrs = item.optJSONObject("attributes") ?: JSONObject()
        val id = item.optString("id")
        var coverUrl = ""
        val authors = mutableListOf<String>()
        item.optJSONArray("relationships")?.let { relationships ->
            for (i in 0 until relationships.length()) {
                val rel = relationships.optJSONObject(i) ?: continue
                when (rel.optString("type")) {
                    "cover_art" -> {
                        val file = rel.optJSONObject("attributes")?.optString("fileName").orEmpty()
                        if (file.isNotBlank()) {
                            coverUrl = "https://uploads.mangadex.org/covers/$id/$file.512.jpg"
                        }
                    }
                    "author" -> {
                        val name = rel.optJSONObject("attributes")?.optString("name").orEmpty()
                        if (name.isNotBlank()) authors += name
                    }
                }
            }
        }
        val tags = mutableListOf<String>()
        attrs.optJSONArray("tags")?.let { array ->
            for (i in 0 until array.length()) {
                val tag = array.optJSONObject(i)?.optJSONObject("attributes")?.optJSONObject("name")
                val name = localized(tag)
                if (name.isNotBlank()) tags += name
            }
        }
        return RemoteManga(
            id = id,
            title = localized(attrs.optJSONObject("title")).ifBlank { "Untitled" },
            author = authors.distinct().joinToString(", "),
            description = localized(attrs.optJSONObject("description")),
            coverUrl = coverUrl,
            tags = tags.distinct().take(10),
            publicationStatus = attrs.optString("status"),
            year = attrs.optString("year")
        )
    }

    private fun localized(obj: JSONObject?): String {
        if (obj == null) return ""
        val en = obj.optString("en")
        if (en.isNotBlank()) return en
        val keys = obj.keys()
        while (keys.hasNext()) {
            val value = obj.optString(keys.next())
            if (value.isNotBlank()) return value
        }
        return ""
    }

    private fun requestJson(url: String): JSONObject {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException(
                    if (body.contains("challenge", ignoreCase = true)) {
                        "MangaDex is showing a browser check on this network. Try again in a bit."
                    } else {
                        "MangaDex returned ${response.code}. Try again in a bit."
                    }
                )
            }
            if (body.trimStart().startsWith("<")) {
                throw IOException("MangaDex blocked this network with a browser check. Try again in a bit.")
            }
            return JSONObject(body)
        }
    }

    companion object {
        const val USER_AGENT = "Kizuna/1.0 (Android; +https://github.com/kurizzuuuu-code)"
    }
}

fun RemoteManga.toManga(chapters: List<RemoteChapter>): Manga {
    val now = System.currentTimeMillis()
    return Manga(
        id = "mdx-$id",
        title = title,
        author = author,
        description = description,
        cover = coverUrl,
        source = "mangadex",
        remoteId = id,
        status = "plan",
        publicationStatus = publicationStatus,
        tags = tags,
        chapters = chapters.map { chapter ->
            Chapter(
                id = "mdx-${chapter.id}",
                title = chapter.title.ifBlank { "Chapter ${chapter.number}" },
                number = chapter.number,
                pageCountHint = chapter.pages,
                remoteId = chapter.id,
                addedAt = parseDate(chapter.publishedAt)
            )
        },
        addedAt = now,
        latestAt = chapters.maxOfOrNull { parseDate(it.publishedAt) } ?: now
    )
}

fun parseDate(raw: String): Long = runCatching {
    Instant.parse(raw).toEpochMilli()
}.getOrDefault(System.currentTimeMillis())
