package com.kurizu.kizuna.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.security.SecureRandom
import java.util.concurrent.TimeUnit

data class TrackerSearchResult(
    val service: String, // "anilist" | "mal"
    val remoteId: Int,
    val title: String,
    val subtitle: String = "",
    val coverUrl: String = "",
    val totalChapters: Int = 0,
    val mediaFormat: String = ""
)

/**
 * Real AniList (GraphQL) & MyAnimeList (v2 REST) tracker integration:
 * - OAuth2 + direct access token verification
 * - Live manga & light novel search for binding shelf titles
 * - Automatic chapter progress & status sync
 */
object TrackerManager {

    const val SERVICE_ANILIST = "anilist"
    const val SERVICE_MAL = "mal"
    const val REDIRECT_URI_ANILIST = "kizuna://auth/anilist"
    const val REDIRECT_URI_MAL = "kizuna://auth/mal"

    private const val ANILIST_ENDPOINT = "https://graphql.anilist.co"
    private const val MAL_API_BASE = "https://api.myanimelist.net/v2"
    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    @Volatile
    var pendingMalCodeVerifier: String? = null

    fun generatePkceVerifier(): String {
        val chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~"
        val rng = SecureRandom()
        return buildString(64) {
            repeat(64) { append(chars[rng.nextInt(chars.length)]) }
        }.also { pendingMalCodeVerifier = it }
    }

    fun aniListAuthUrl(clientId: String): String {
        val cleanId = URLEncoder.encode(clientId.trim(), "UTF-8")
        return "https://anilist.co/api/v2/oauth/authorize?client_id=$cleanId&response_type=token"
    }

    fun malAuthUrl(clientId: String, codeVerifier: String): String {
        val cleanId = URLEncoder.encode(clientId.trim(), "UTF-8")
        val redir = URLEncoder.encode(REDIRECT_URI_MAL, "UTF-8")
        val chal = URLEncoder.encode(codeVerifier, "UTF-8")
        return "https://myanimelist.net/v1/oauth2/authorize?response_type=code&client_id=$cleanId&code_challenge=$chal&code_challenge_method=plain&redirect_uri=$redir"
    }

    suspend fun exchangeMalCode(
        clientId: String,
        code: String,
        codeVerifier: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val form = FormBody.Builder()
                .add("client_id", clientId.trim())
                .add("grant_type", "authorization_code")
                .add("code", code.trim())
                .add("code_verifier", codeVerifier)
                .add("redirect_uri", REDIRECT_URI_MAL)
                .build()
            val req = Request.Builder()
                .url("https://myanimelist.net/v1/oauth2/token")
                .post(form)
                .build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) throw IOException("MAL token exchange failed (HTTP ${res.code}).")
                val token = JSONObject(raw).optString("access_token").trim()
                if (token.isBlank()) throw IOException("MAL did not return an access token.")
                token
            }
        }
    }

    // --------------------------------------------------------------- AniList

    suspend fun verifyAniListToken(token: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = token.trim().removePrefix("Bearer ").trim()
            if (clean.isBlank()) throw IOException("Paste your AniList access token first.")
            val payload = JSONObject().apply {
                put("query", "query { Viewer { id name } }")
            }
            val req = Request.Builder()
                .url(ANILIST_ENDPOINT)
                .header("Authorization", "Bearer $clean")
                .header("Accept", "application/json")
                .post(payload.toString().toRequestBody(JSON_MEDIA))
                .build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) throw IOException("AniList rejected that token (HTTP ${res.code}).")
                val viewer = JSONObject(raw).optJSONObject("data")?.optJSONObject("Viewer")
                    ?: throw IOException("AniList token invalid or expired.")
                val name = viewer.optString("name").trim()
                if (name.isBlank()) throw IOException("Could not read AniList username.")
                name
            }
        }
    }

    suspend fun searchAniList(
        query: String,
        isNovel: Boolean,
        token: String = ""
    ): Result<List<TrackerSearchResult>> = withContext(Dispatchers.IO) {
        runCatching {
            val q = query.trim()
            if (q.isBlank()) return@runCatching emptyList()
            val gql = """
                query (${'$'}search: String, ${'$'}format: MediaFormat) {
                  Page(page: 1, perPage: 12) {
                    media(search: ${'$'}search, type: MANGA, format: ${'$'}format, sort: SEARCH_MATCH) {
                      id
                      chapters
                      volumes
                      format
                      status
                      title { english romaji native }
                      coverImage { medium }
                    }
                  }
                }
            """.trimIndent()
            val vars = JSONObject().apply {
                put("search", q)
                if (isNovel) put("format", "NOVEL")
            }
            val payload = JSONObject().apply {
                put("query", gql)
                put("variables", vars)
            }
            val reqBuilder = Request.Builder()
                .url(ANILIST_ENDPOINT)
                .header("Accept", "application/json")
                .post(payload.toString().toRequestBody(JSON_MEDIA))
            val cleanTok = token.trim().removePrefix("Bearer ").trim()
            if (cleanTok.isNotBlank()) reqBuilder.header("Authorization", "Bearer $cleanTok")

            client.newCall(reqBuilder.build()).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) throw IOException("AniList search returned HTTP ${res.code}.")
                val arr = JSONObject(raw)
                    .optJSONObject("data")
                    ?.optJSONObject("Page")
                    ?.optJSONArray("media") ?: return@runCatching emptyList()
                buildList {
                    for (i in 0 until arr.length()) {
                        val m = arr.optJSONObject(i) ?: continue
                        val id = m.optInt("id", 0)
                        if (id <= 0) continue
                        val tObj = m.optJSONObject("title")
                        val eng = tObj?.optString("english").orEmpty().takeUnless { it == "null" }.orEmpty()
                        val rom = tObj?.optString("romaji").orEmpty().takeUnless { it == "null" }.orEmpty()
                        val nat = tObj?.optString("native").orEmpty().takeUnless { it == "null" }.orEmpty()
                        val title = eng.ifBlank { rom.ifBlank { nat.ifBlank { "Untitled" } } }
                        val chs = m.optInt("chapters", 0)
                        val fmt = m.optString("format", "").replace('_', ' ')
                        val status = m.optString("status", "").lowercase()
                        val sub = listOfNotNull(
                            fmt.takeIf { it.isNotBlank() },
                            if (chs > 0) "$chs ch" else null,
                            status.takeIf { it.isNotBlank() }
                        ).joinToString(" · ")
                        add(
                            TrackerSearchResult(
                                service = SERVICE_ANILIST,
                                remoteId = id,
                                title = title,
                                subtitle = sub,
                                coverUrl = m.optJSONObject("coverImage")?.optString("medium").orEmpty(),
                                totalChapters = chs,
                                mediaFormat = fmt
                            )
                        )
                    }
                }
            }
        }
    }

    suspend fun syncAniListProgress(
        token: String,
        mediaId: Int,
        chapterNum: Int,
        kizunaStatus: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = token.trim().removePrefix("Bearer ").trim()
            if (clean.isBlank() || mediaId <= 0) throw IOException("AniList not linked.")
            val aniStatus = mapStatusToAniList(kizunaStatus)
            val gql = """
                mutation (${'$'}mediaId: Int, ${'$'}progress: Int, ${'$'}status: MediaListStatus) {
                  SaveMediaListEntry(mediaId: ${'$'}mediaId, progress: ${'$'}progress, status: ${'$'}status) {
                    id
                    progress
                    status
                  }
                }
            """.trimIndent()
            val vars = JSONObject().apply {
                put("mediaId", mediaId)
                put("progress", chapterNum.coerceAtLeast(0))
                put("status", aniStatus)
            }
            val payload = JSONObject().apply {
                put("query", gql)
                put("variables", vars)
            }
            val req = Request.Builder()
                .url(ANILIST_ENDPOINT)
                .header("Authorization", "Bearer $clean")
                .header("Accept", "application/json")
                .post(payload.toString().toRequestBody(JSON_MEDIA))
                .build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) throw IOException("AniList sync failed (HTTP ${res.code}).")
            }
        }
    }

    // --------------------------------------------------------- MyAnimeList

    suspend fun verifyMalToken(token: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = token.trim().removePrefix("Bearer ").trim()
            if (clean.isBlank()) throw IOException("Paste your MyAnimeList access token first.")
            val req = Request.Builder()
                .url("$MAL_API_BASE/users/@me")
                .header("Authorization", "Bearer $clean")
                .build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) throw IOException("MAL rejected that token (HTTP ${res.code}).")
                val name = JSONObject(raw).optString("name").trim()
                if (name.isBlank()) throw IOException("Could not read MAL username.")
                name
            }
        }
    }

    suspend fun searchMal(
        query: String,
        token: String,
        clientId: String = ""
    ): Result<List<TrackerSearchResult>> = withContext(Dispatchers.IO) {
        runCatching {
            val q = query.trim()
            if (q.isBlank()) return@runCatching emptyList()
            val cleanTok = token.trim().removePrefix("Bearer ").trim()
            val cleanCid = clientId.trim()
            if (cleanTok.isBlank() && cleanCid.isBlank()) {
                throw IOException("Connect MyAnimeList in Settings -> Tracking first.")
            }
            val encoded = URLEncoder.encode(q.take(64), "UTF-8")
            val reqBuilder = Request.Builder()
                .url("$MAL_API_BASE/manga?q=$encoded&limit=12&fields=num_chapters,media_type,status,main_picture")
            if (cleanTok.isNotBlank()) reqBuilder.header("Authorization", "Bearer $cleanTok")
            if (cleanCid.isNotBlank()) reqBuilder.header("X-MAL-CLIENT-ID", cleanCid)

            client.newCall(reqBuilder.build()).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) throw IOException("MAL search failed (HTTP ${res.code}).")
                val arr = JSONObject(raw).optJSONArray("data") ?: return@runCatching emptyList()
                buildList {
                    for (i in 0 until arr.length()) {
                        val node = arr.optJSONObject(i)?.optJSONObject("node") ?: continue
                        val id = node.optInt("id", 0)
                        if (id <= 0) continue
                        val title = node.optString("title").ifBlank { "Untitled" }
                        val chs = node.optInt("num_chapters", 0)
                        val type = node.optString("media_type", "").replace('_', ' ')
                        val status = node.optString("status", "").replace('_', ' ')
                        val sub = listOfNotNull(
                            type.takeIf { it.isNotBlank() },
                            if (chs > 0) "$chs ch" else null,
                            status.takeIf { it.isNotBlank() }
                        ).joinToString(" · ")
                        val cover = node.optJSONObject("main_picture")?.optString("medium").orEmpty()
                        add(
                            TrackerSearchResult(
                                service = SERVICE_MAL,
                                remoteId = id,
                                title = title,
                                subtitle = sub,
                                coverUrl = cover,
                                totalChapters = chs,
                                mediaFormat = type
                            )
                        )
                    }
                }
            }
        }
    }

    suspend fun syncMalProgress(
        token: String,
        mangaId: Int,
        chapterNum: Int,
        kizunaStatus: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = token.trim().removePrefix("Bearer ").trim()
            if (clean.isBlank() || mangaId <= 0) throw IOException("MyAnimeList not linked.")
            val malStatus = mapStatusToMal(kizunaStatus)
            val form = FormBody.Builder()
                .add("status", malStatus)
                .add("num_chapters_read", chapterNum.coerceAtLeast(0).toString())
                .build()
            val req = Request.Builder()
                .url("$MAL_API_BASE/manga/$mangaId/my_list_status")
                .header("Authorization", "Bearer $clean")
                .patch(form)
                .build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) throw IOException("MAL sync failed (HTTP ${res.code}).")
            }
        }
    }

    fun mapStatusToAniList(kizunaStatus: String): String = when (kizunaStatus.lowercase()) {
        "completed" -> "COMPLETED"
        "plan" -> "PLANNING"
        "hold" -> "PAUSED"
        "dropped" -> "DROPPED"
        else -> "CURRENT"
    }

    fun mapStatusToMal(kizunaStatus: String): String = when (kizunaStatus.lowercase()) {
        "completed" -> "completed"
        "plan" -> "plan_to_read"
        "hold" -> "on_hold"
        "dropped" -> "dropped"
        else -> "reading"
    }
}
