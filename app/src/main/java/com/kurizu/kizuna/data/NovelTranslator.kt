package com.kurizu.kizuna.data

import android.content.Context
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Light Novel text translator (Korean & Chinese -> English) supporting three modes:
 * - **Online (Clean & Free)**: Google's full modern cloud NMT with paragraph-context batching,
 *   no API key required, cached locally on disk for offline re-reading, with automatic ML Kit fallback.
 * - **AI Literary (Gemini)**: context-aware batch translation for fluent, natural novel prose.
 * - **Offline (ML Kit + Grammar Polish)**: 100% on-device offline fallback with webnovel
 *   pre-processing (idioms, terms, quotes) and English grammar/punctuation post-processing.
 *
 * Preserves inline `[[IMG:...]]` tags and caches translated chapters on disk for instant reopening.
 */
object NovelTranslator {

    const val LANG_AUTO = "auto"
    const val LANG_KOREAN = "ko"
    const val LANG_CHINESE = "zh"

    const val MODE_ONLINE = "online"
    const val MODE_OFFLINE = "offline"
    const val MODE_AI = "ai"

    private const val CACHE_VERSION = "v3"
    private const val BLOCK_SEPARATOR = "\n<<<KIZUNA_TR_SEP>>>\n"
    private const val ONLINE_SEP_MARKER = "|||KIZ_99|||"

    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectionPool(ConnectionPool(6, 5, TimeUnit.MINUTES))
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    private val translators = ConcurrentHashMap<String, Translator>()
    private val chapterLocks = ConcurrentHashMap<String, Mutex>()

    private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result ->
            if (cont.isActive) cont.resume(result)
        }
        addOnFailureListener { err ->
            if (cont.isActive) cont.resumeWithException(err)
        }
        addOnCanceledListener {
            if (cont.isActive) cont.cancel()
        }
    }

    private fun mlKitLang(code: String): String = when (code.lowercase()) {
        LANG_KOREAN -> TranslateLanguage.KOREAN
        LANG_CHINESE -> TranslateLanguage.CHINESE
        else -> TranslateLanguage.KOREAN
    }

    fun displayName(code: String): String = when (code.lowercase()) {
        LANG_KOREAN -> "Korean"
        LANG_CHINESE -> "Chinese"
        else -> "Auto (KR / CN)"
    }

    /**
     * Detects whether a novel chapter is primarily Korean (Hangul) or Chinese (CJK Hanzi).
     * Returns `null` if the chapter has no meaningful Korean or Chinese text (e.g., already English).
     */
    fun detectLanguage(blocks: List<String>): String? {
        var hangul = 0
        var cjk = 0
        var scanned = 0
        for (block in blocks) {
            val trimmed = block.trim()
            if (trimmed.startsWith("[[IMG:") && trimmed.endsWith("]]")) continue
            for (ch in trimmed) {
                when (ch.code) {
                    in 0xAC00..0xD7A3, in 0x1100..0x11FF, in 0x3130..0x318F -> hangul++
                    in 0x4E00..0x9FFF, in 0x3400..0x4DBF -> cjk++
                }
                scanned++
                if (scanned >= 4000) break
            }
            if (scanned >= 4000) break
        }
        if (hangul < 6 && cjk < 6) return null
        return if (hangul >= cjk) LANG_KOREAN else LANG_CHINESE
    }

    private fun containsCjkOrHangul(text: String): Boolean {
        for (ch in text) {
            val c = ch.code
            if (
                c in 0xAC00..0xD7A3 ||
                c in 0x1100..0x11FF ||
                c in 0x3130..0x318F ||
                c in 0x4E00..0x9FFF ||
                c in 0x3400..0x4DBF
            ) return true
        }
        return false
    }

    suspend fun downloadedModels(): Set<String> = withContext(Dispatchers.IO) {
        val manager = RemoteModelManager.getInstance()
        val models = runCatching {
            manager.getDownloadedModels(TranslateRemoteModel::class.java).awaitResult()
        }.getOrDefault(emptySet())
        val out = HashSet<String>()
        models.forEach { m ->
            when (m.language) {
                TranslateLanguage.KOREAN -> out += LANG_KOREAN
                TranslateLanguage.CHINESE -> out += LANG_CHINESE
            }
        }
        out
    }

    suspend fun isModelDownloaded(langCode: String): Boolean {
        val normalized = langCode.lowercase()
        if (normalized != LANG_KOREAN && normalized != LANG_CHINESE) return false
        return normalized in downloadedModels()
    }

    suspend fun downloadModel(langCode: String) = withContext(Dispatchers.IO) {
        val src = mlKitLang(langCode)
        val manager = RemoteModelManager.getInstance()
        val conditions = DownloadConditions.Builder().build()
        val srcModel = TranslateRemoteModel.Builder(src).build()
        val enModel = TranslateRemoteModel.Builder(TranslateLanguage.ENGLISH).build()
        manager.download(srcModel, conditions).awaitResult()
        manager.download(enModel, conditions).awaitResult()
    }

    suspend fun deleteModel(langCode: String) = withContext(Dispatchers.IO) {
        val normalized = langCode.lowercase()
        translators.remove(normalized)?.let { runCatching { it.close() } }
        val model = TranslateRemoteModel.Builder(mlKitLang(normalized)).build()
        RemoteModelManager.getInstance().deleteDownloadedModel(model).awaitResult()
    }

    private fun translatorFor(langCode: String): Translator {
        val key = langCode.lowercase()
        return translators.getOrPut(key) {
            val opts = TranslatorOptions.Builder()
                .setSourceLanguage(mlKitLang(key))
                .setTargetLanguage(TranslateLanguage.ENGLISH)
                .build()
            Translation.getClient(opts)
        }
    }

    private fun cacheFile(
        context: Context,
        mangaId: String,
        chapterId: String,
        langCode: String,
        mode: String
    ): File = File(context.cacheDir, "kizuna-novel-tr/$mangaId/${chapterId}_${langCode}_${mode}_$CACHE_VERSION.txt")

    fun clearCacheForManga(context: Context, mangaId: String) {
        File(context.cacheDir, "kizuna-novel-tr/$mangaId").deleteRecursively()
    }

    fun effectiveMode(mode: String, hasGeminiKey: Boolean): String = when {
        mode == MODE_AI && hasGeminiKey -> MODE_AI
        mode == MODE_OFFLINE -> MODE_OFFLINE
        else -> MODE_ONLINE
    }

    /**
     * Fast disk check used by continuous lookahead pre-translation so already-cached
     * upcoming chapters don't need to re-fetch or re-hit translation APIs.
     */
    fun hasCachedTranslation(
        context: Context,
        mangaId: String,
        chapterId: String,
        requestedLang: String,
        mode: String,
        hasGeminiKey: Boolean
    ): Boolean {
        val eff = effectiveMode(mode, hasGeminiKey)
        val langs = when (requestedLang.lowercase()) {
            LANG_KOREAN -> listOf(LANG_KOREAN)
            LANG_CHINESE -> listOf(LANG_CHINESE)
            else -> listOf(LANG_KOREAN, LANG_CHINESE)
        }
        return langs.any { lang -> cacheFile(context, mangaId, chapterId, lang, eff).isFile }
    }

    /**
     * Cleans source punctuation, broken line wraps, and common KR/CN webnovel terms that
     * small on-device ML Kit models consistently mistranslate or mangle.
     */
    internal fun preProcessSource(raw: String, langCode: String): String {
        var s = raw
            .replace("\r\n", "\n")
            .replace('\n', ' ')
            .replace("「", "\"")
            .replace("」", "\"")
            .replace("『", "\"")
            .replace("』", "\"")
            .replace("《", "<")
            .replace("》", ">")
            .replace("……", "...")
            .replace("…", "...")
            .replace("。", ". ")
            .replace("，", ", ")
            .replace("！", "! ")
            .replace("？", "? ")
            .replace("：", ": ")
            .replace("；", "; ")
            .replace(Regex("\\s+"), " ")
            .trim()

        if (langCode == LANG_KOREAN) {
            s = s
                .replace("페로몬", "pheromone")
                .replace("히트사이클", "heat cycle")
                .replace("러트", "rut")
                .replace("오메가", "Omega")
                .replace("알파", "Alpha")
                .replace("베타", "Beta")
                .replace("물 한 모금도 마시지 않", "hasn't even drunk a drop of water")
                .replace("물 한 모금 안 마셨", "hasn't even had a drop of water")
        } else if (langCode == LANG_CHINESE) {
            s = s
                .replace("信息素", "pheromone")
                .replace("发情期", "heat cycle")
                .replace("易感期", "rut")
                .replace("滴水未进", "hasn't even had a drop of water")
                .replace("水米未进", "hasn't had a bite to eat or a drop of water")
                .replace("一点水也没喝", "hasn't drunk any water at all")
                .replace("一口水都没喝", "hasn't even taken a sip of water")
        }
        return s
    }

    /**
     * Polishes English grammar, webnovel terminology, and punctuation quirks produced by
     * on-device ML Kit translation so sentences read much more naturally.
     */
    internal fun postProcessEnglish(raw: String): String {
        var s = raw.trim()
        if (s.isEmpty()) return s

        // 1. Normalize spacing around punctuation, quotes, and angle brackets
        s = s
            .replace(Regex("\\s+([.,!?;:])"), "$1")
            .replace(Regex("<\\s+"), "<")
            .replace(Regex("\\s+>"), ">")
            .replace(Regex("\\(\\s+"), "(")
            .replace(Regex("\\s+\\)"), ")")
            .replace(Regex("\\[\\s+"), "[")
            .replace(Regex("\\s+\\]"), "]")
            .replace(Regex("“\\s+"), "“")
            .replace(Regex("\\s+”"), "”")
            .replace(Regex("^\"\\s+"), "\"")
            .replace(Regex("\\s+\"$"), "\"")
            .replace(Regex("\\.{4,}"), "...")
            .replace(Regex(" {2,}"), " ")

        // 2. Fix webnovel terms ML Kit often mangles
        val termFixes = listOf(
            Regex("\\b[Ff]elimon\\b") to "pheromone",
            Regex("\\b[Ff]eromon(e|es)?\\b") to "pheromone",
            Regex("\\b[Pp]herimon\\b") to "pheromone",
            Regex("\\b[Pp]eromon\\b") to "pheromone",
            Regex("\\balpha\\b") to "Alpha",
            Regex("\\bbeta\\b") to "Beta",
            Regex("\\bomega\\b") to "Omega",
            Regex("(?i)\\bfrom yesterday,?\\s+there is no water\\b") to "he hasn't even had a drop of water since yesterday",
            Regex("(?i)\\bsince yesterday,?\\s+there is no water\\b") to "he hasn't even had a drop of water since yesterday",
            Regex("(?i)\\bthere is no water since yesterday\\b") to "he hasn't even had a drop of water since yesterday"
        )
        for ((rx, rep) in termFixes) {
            s = rx.replace(s, rep)
        }

        // 3. Fix frequent ML Kit English subject-verb & auxiliary grammar mistakes
        val grammarFixes = listOf(
            Regex("\\b(Why|What|Where|Who|How|When) is you\\b") to "$1 are you",
            Regex("\\b(why|what|where|who|how|when) is you\\b") to "$1 are you",
            Regex("\\bYou is\\b") to "You are",
            Regex("\\byou is\\b") to "you are",
            Regex("\\bThey is\\b") to "They are",
            Regex("\\bthey is\\b") to "they are",
            Regex("\\bWe is\\b") to "We are",
            Regex("\\bwe is\\b") to "we are",
            Regex("\\bI is\\b") to "I am",
            Regex("\\bYou was\\b") to "You were",
            Regex("\\byou was\\b") to "you were",
            Regex("\\bThey was\\b") to "They were",
            Regex("\\bthey was\\b") to "they were",
            Regex("\\bWe was\\b") to "We were",
            Regex("\\bwe was\\b") to "we were",
            Regex("\\b(He|She|It) don't\\b") to "$1 doesn't",
            Regex("\\b(he|she|it) don't\\b") to "$1 doesn't",
            Regex("\\b(doesn't|didn't|don't|won't|can't) has\\b") to "$1 have",
            Regex("\\b(didn't|did not) went\\b") to "$1 go",
            Regex("\\b(didn't|did not) knew\\b") to "$1 know",
            Regex("\\b(didn't|did not) saw\\b") to "$1 see",
            Regex("\\b(didn't|did not) came\\b") to "$1 come",
            Regex("\\b(didn't|did not) said\\b") to "$1 say",
            Regex("\\b(didn't|did not) took\\b") to "$1 take",
            Regex("\\b(didn't|did not) had\\b") to "$1 have",
            Regex("\\b(didn't|did not) made\\b") to "$1 make",
            Regex("\\b(didn't|did not) felt\\b") to "$1 feel",
            Regex("\\b(didn't|did not) thought\\b") to "$1 think",
            Regex("\\b(doesn't|does not) knows\\b") to "$1 know",
            Regex("\\b(doesn't|does not) wants\\b") to "$1 want",
            Regex("\\b(doesn't|does not) likes\\b") to "$1 like",
            Regex("\\b(doesn't|does not) seems\\b") to "$1 seem",
            Regex("\\bmore better\\b") to "better",
            Regex("\\breturn back\\b") to "return",
            Regex("\\bcan't able to\\b") to "unable to",
            Regex("\\bcannot able to\\b") to "unable to",
            Regex("\\bnot willing to\\.$") to "unwilling."
        )
        for ((rx, rep) in grammarFixes) {
            s = rx.replace(s, rep)
        }

        // 4. Clean spacing after ellipsis inside dialogue: `"... But` -> `"...But` or `"... But` clean
        s = s.replace(Regex("([.!?])([A-Za-z])"), "$1 $2")
            .replace(Regex("\\.\\.\\.\\s+([a-z])")) { m -> "... ${m.groupValues[1]}" }

        // 5. Capitalize the first alphabetical character at the start of a sentence/quote
        s = capitalizeSentenceStarts(s)
        return s.trim()
    }

    private fun capitalizeSentenceStarts(text: String): String {
        val chars = text.toCharArray()
        var needCap = true
        for (i in chars.indices) {
            val c = chars[i]
            when {
                needCap && c.isLetter() -> {
                    chars[i] = c.uppercaseChar()
                    needCap = false
                }
                c == '.' || c == '!' || c == '?' -> {
                    // Don't force-cap mid-ellipsis unless followed by space
                    val next = chars.getOrNull(i + 1)
                    if (next == ' ' || next == '"' || next == '”') {
                        needCap = true
                    }
                }
                c == ' ' || c == '"' || c == '“' || c == '<' || c == '(' || c == '[' -> {
                    // keep current needCap state
                }
                else -> needCap = false
            }
        }
        return String(chars)
    }

    /**
     * Translates a novel chapter's text blocks into English.
     * - In `MODE_ONLINE`, uses Google's free cloud NMT (with automatic ML Kit fallback when offline).
     * - In `MODE_AI`, uses Gemini Literary batch translation (falling back to ML Kit if needed).
     * - In `MODE_OFFLINE`, runs 100% offline ML Kit + pre/post grammar polishing.
     * - Leaves `[[IMG:...]]` blocks and pure English paragraphs untouched.
     * - Caches results on disk so reopening the chapter is instant.
     */
    suspend fun translateChapter(
        context: Context,
        mangaId: String,
        chapterId: String,
        blocks: List<String>,
        requestedLang: String,
        mode: String = MODE_ONLINE,
        geminiApiKey: String = "",
        geminiModel: String = "gemini-2.5-flash-lite",
        onProgress: (done: Int, total: Int, status: String) -> Unit = { _, _, _ -> },
        onPartialResult: (Pair<String, List<String>>) -> Unit = {}
    ): Pair<String, List<String>> = withContext(Dispatchers.IO) {
        if (blocks.isEmpty()) return@withContext (requestedLang to blocks)

        val resolvedLang = if (requestedLang == LANG_AUTO) {
            detectLanguage(blocks) ?: return@withContext ("en" to blocks)
        } else {
            requestedLang.lowercase()
        }
        if (resolvedLang != LANG_KOREAN && resolvedLang != LANG_CHINESE) {
            return@withContext ("en" to blocks)
        }

        val effectiveMode = effectiveMode(mode, geminiApiKey.isNotBlank())
        val lockKey = "$mangaId:$chapterId:$resolvedLang:$effectiveMode"
        val mutex = chapterLocks.getOrPut(lockKey) { Mutex() }

        mutex.withLock {
            // Fast path: disk cache hit (including if a background pre-translator just finished it!)
            val cachedFile = cacheFile(context, mangaId, chapterId, resolvedLang, effectiveMode)
            if (cachedFile.isFile) {
                val cached = runCatching { cachedFile.readText(Charsets.UTF_8).split(BLOCK_SEPARATOR) }.getOrNull()
                if (cached != null && cached.size == blocks.size) {
                    return@withLock (resolvedLang to cached)
                }
            }

            var usedMode = effectiveMode
            val translatedBlocks = when (effectiveMode) {
                MODE_AI -> translateWithGemini(
                    blocks = blocks,
                    resolvedLang = resolvedLang,
                    apiKey = geminiApiKey,
                    model = geminiModel,
                    onProgress = onProgress,
                    onPartialBlocks = { partial -> onPartialResult(resolvedLang to partial) }
                )
                MODE_ONLINE -> runCatching {
                    translateOnlineGoogle(
                        blocks = blocks,
                        resolvedLang = resolvedLang,
                        onProgress = onProgress,
                        onPartialBlocks = { partial -> onPartialResult(resolvedLang to partial) }
                    )
                }.getOrElse { onlineErr ->
                    if (onlineErr is kotlinx.coroutines.CancellationException) throw onlineErr
                    // If device is offline and ML Kit pack is already downloaded, seamlessly fall back
                    if (isModelDownloaded(resolvedLang)) {
                        usedMode = MODE_OFFLINE
                        onProgress(0, blocks.size, "no internet · using offline pack...")
                        translateOfflineMlKit(blocks, resolvedLang, onProgress)
                    } else {
                        throw onlineErr
                    }
                }
                else -> translateOfflineMlKit(
                    blocks = blocks,
                    resolvedLang = resolvedLang,
                    onProgress = onProgress
                )
            }

            val outFile = cacheFile(context, mangaId, chapterId, resolvedLang, usedMode)
            runCatching {
                outFile.parentFile?.mkdirs()
                outFile.writeText(translatedBlocks.joinToString(BLOCK_SEPARATOR), Charsets.UTF_8)
            }
            resolvedLang to translatedBlocks
        }
    }

    /**
     * Translates using Google's full modern cloud NMT model (free, zero API key needed).
     * Runs up to 3 batches concurrently and streams partial results as each batch lands.
     */
    private suspend fun translateOnlineGoogle(
        blocks: List<String>,
        resolvedLang: String,
        onProgress: (done: Int, total: Int, status: String) -> Unit,
        onPartialBlocks: (List<String>) -> Unit = {}
    ): List<String> = coroutineScope {
        val result = blocks.toMutableList()
        val sl = if (resolvedLang == LANG_CHINESE) "zh-CN" else "ko"
        val langLabel = displayName(resolvedLang).lowercase()

        val targets = blocks.indices.filter { i ->
            val t = blocks[i].trim()
            t.isNotBlank() && !(t.startsWith("[[IMG:") && t.endsWith("]]")) && containsCjkOrHangul(t)
        }
        if (targets.isEmpty()) return@coroutineScope result

        // Larger batches (~22 paragraphs / ~3200 chars) + 3 concurrent calls for fast turnaround
        val batches = mutableListOf<List<Int>>()
        var current = mutableListOf<Int>()
        var chars = 0
        for (idx in targets) {
            val len = blocks[idx].trim().length
            if (current.isNotEmpty() && (current.size >= 22 || chars + len > 3200)) {
                batches += current
                current = mutableListOf()
                chars = 0
            }
            current += idx
            chars += len + 16
        }
        if (current.isNotEmpty()) batches += current

        onProgress(0, targets.size, "translating $langLabel (${batches.size} ${if (batches.size == 1) "part" else "parts"})...")
        val gate = Semaphore(3)
        val writeMutex = Mutex()
        val doneCount = AtomicInteger(0)
        val splitRegex = Regex("""\s*\|\|\|\s*KIZ_99\s*\|\|\|\s*""", RegexOption.IGNORE_CASE)

        val jobs = batches.map { batchIndices ->
            async(Dispatchers.IO) {
                gate.withPermit {
                    val joined = batchIndices.joinToString("\n$ONLINE_SEP_MARKER\n") { idx ->
                        blocks[idx].trim().replace("\r\n", "\n").replace('\n', ' ')
                    }
                    val translatedJoined = callGoogleTranslate(sl, joined)
                    val parts = translatedJoined.split(splitRegex).map { it.trim() }

                    val pairs: List<Pair<Int, String>> = if (parts.size == batchIndices.size) {
                        batchIndices.mapIndexed { pos, blockIdx -> blockIdx to postProcessEnglish(parts[pos]) }
                    } else {
                        batchIndices.map { blockIdx ->
                            val single = callGoogleTranslate(sl, blocks[blockIdx].trim().replace('\n', ' '))
                            blockIdx to postProcessEnglish(single)
                        }
                    }

                    val done = doneCount.addAndGet(batchIndices.size)
                    writeMutex.withLock {
                        pairs.forEach { (blockIdx, text) -> result[blockIdx] = text }
                        onPartialBlocks(result.toList())
                    }
                    onProgress(done, targets.size, "translating $langLabel $done/${targets.size}...")
                }
            }
        }
        jobs.awaitAll()
        result
    }

    private fun callGoogleTranslate(sourceLang: String, text: String): String {
        val body = FormBody.Builder()
            .add("q", text)
            .build()
        val req = Request.Builder()
            .url("https://translate.googleapis.com/translate_a/single?client=gtx&sl=$sourceLang&tl=en&dt=t")
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 Chrome/126.0.0.0 Mobile Safari/537.36")
            .post(body)
            .build()

        httpClient.newCall(req).execute().use { res ->
            if (!res.isSuccessful) {
                throw IOException("Online translate returned HTTP ${res.code}. Try again or switch to Offline / AI Literary.")
            }
            val raw = res.body?.string().orEmpty()
            val root = JSONArray(raw)
            val sentences = root.optJSONArray(0) ?: throw IOException("Empty translation response.")
            val out = StringBuilder()
            for (i in 0 until sentences.length()) {
                val seg = sentences.optJSONArray(i) ?: continue
                val piece = seg.optString(0, "")
                if (piece.isNotEmpty()) out.append(piece)
            }
            return out.toString()
        }
    }

    private suspend fun translateOfflineMlKit(
        blocks: List<String>,
        resolvedLang: String,
        onProgress: (done: Int, total: Int, status: String) -> Unit
    ): List<String> {
        if (!isModelDownloaded(resolvedLang)) {
            onProgress(0, blocks.size, "downloading ${displayName(resolvedLang)} offline pack (~30 MB)...")
            downloadModel(resolvedLang)
        }

        val translator = translatorFor(resolvedLang)
        translator.downloadModelIfNeeded(DownloadConditions.Builder().build()).awaitResult()

        val total = blocks.size
        val result = ArrayList<String>(total)
        val langLabel = displayName(resolvedLang).lowercase()

        for (i in blocks.indices) {
            val raw = blocks[i]
            val trimmed = raw.trim()
            val translated = if (
                trimmed.isBlank() ||
                (trimmed.startsWith("[[IMG:") && trimmed.endsWith("]]")) ||
                !containsCjkOrHangul(trimmed)
            ) {
                raw
            } else {
                val prepped = preProcessSource(trimmed, resolvedLang)
                val mlOut = runCatching { translator.translate(prepped).awaitResult() }
                    .getOrElse { err ->
                        throw IOException("Offline $langLabel translation failed: ${err.message}", err)
                    }
                postProcessEnglish(mlOut)
            }
            result += translated
            if (i % 3 == 0 || i == total - 1) {
                onProgress(i + 1, total, "translating $langLabel ${i + 1}/$total...")
            }
        }
        return result
    }

    private suspend fun translateWithGemini(
        blocks: List<String>,
        resolvedLang: String,
        apiKey: String,
        model: String,
        onProgress: (done: Int, total: Int, status: String) -> Unit,
        onPartialBlocks: (List<String>) -> Unit = {}
    ): List<String> = coroutineScope {
        val result = blocks.toMutableList()
        val langName = displayName(resolvedLang)
        val sl = if (resolvedLang == LANG_CHINESE) "zh-CN" else "ko"

        // Collect indices that actually need translation (skip images & pure English)
        val targets = blocks.indices.filter { i ->
            val t = blocks[i].trim()
            t.isNotBlank() && !(t.startsWith("[[IMG:") && t.endsWith("]]")) && containsCjkOrHangul(t)
        }
        if (targets.isEmpty()) return@coroutineScope result

        // Larger batches (~32 paragraphs / ~4800 chars) so most chapters finish in 1 fast call
        val batches = mutableListOf<List<Pair<Int, String>>>()
        var current = mutableListOf<Pair<Int, String>>()
        var currentChars = 0
        for (idx in targets) {
            val text = blocks[idx].trim()
            if (current.isNotEmpty() && (current.size >= 32 || currentChars + text.length > 4800)) {
                batches += current
                current = mutableListOf()
                currentChars = 0
            }
            current += idx to text
            currentChars += text.length
        }
        if (current.isNotEmpty()) batches += current

        onProgress(0, targets.size, "AI translating $langName (${batches.size} ${if (batches.size == 1) "part" else "parts"})...")
        // Run up to 2 Gemini batches concurrently on long chapters with source-text lead-in context
        val gate = Semaphore(2)
        val writeMutex = Mutex()
        val doneCount = AtomicInteger(0)

        val jobs = batches.mapIndexed { bIdx, batch ->
            val leadContext = if (bIdx > 0) {
                batches[bIdx - 1].takeLast(2).joinToString("\n") { it.second }
            } else ""
            async(Dispatchers.IO) {
                gate.withPermit {
                    val translatedMap = GeminiCoWriter.translateNovelBatch(
                        apiKey = apiKey,
                        model = model,
                        sourceLangName = langName,
                        numberedParagraphs = batch,
                        previousContext = leadContext
                    )
                    val resolvedPairs = batch.map { (idx, original) ->
                        val tr = translatedMap[idx]
                        val finalText = if (!tr.isNullOrBlank()) {
                            postProcessEnglish(tr)
                        } else {
                            // Fallback cleanly to cloud NMT or offline ML Kit if Gemini skipped one index
                            runCatching { postProcessEnglish(callGoogleTranslate(sl, original)) }
                                .getOrElse {
                                    runCatching {
                                        if (isModelDownloaded(resolvedLang)) {
                                            val ml = translatorFor(resolvedLang)
                                                .translate(preProcessSource(original, resolvedLang))
                                                .awaitResult()
                                            postProcessEnglish(ml)
                                        } else original
                                    }.getOrDefault(original)
                                }
                        }
                        idx to finalText
                    }
                    val done = doneCount.addAndGet(batch.size)
                    writeMutex.withLock {
                        resolvedPairs.forEach { (idx, text) -> result[idx] = text }
                        onPartialBlocks(result.toList())
                    }
                    onProgress(done, targets.size, "AI translating $langName $done/${targets.size}...")
                }
            }
        }
        jobs.awaitAll()
        result
    }
}
