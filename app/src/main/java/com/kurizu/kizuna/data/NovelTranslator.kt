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
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * 100% offline on-device Light Novel text translator powered by Google ML Kit Translate.
 * Supports Korean (ko -> en) and Chinese (zh -> en), auto-detects Hangul vs Hanzi per chapter,
 * preserves inline `[[IMG:...]]` tags, and caches translated chapters on disk for instant reopening.
 */
object NovelTranslator {

    const val LANG_AUTO = "auto"
    const val LANG_KOREAN = "ko"
    const val LANG_CHINESE = "zh"

    private const val BLOCK_SEPARATOR = "\n<<<KIZUNA_TR_SEP>>>\n"

    private val translators = ConcurrentHashMap<String, Translator>()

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

    private fun cacheFile(context: Context, mangaId: String, chapterId: String, langCode: String): File =
        File(context.cacheDir, "kizuna-novel-tr/$mangaId/${chapterId}_$langCode.txt")

    fun clearCacheForManga(context: Context, mangaId: String) {
        File(context.cacheDir, "kizuna-novel-tr/$mangaId").deleteRecursively()
    }

    /**
     * Translates a novel chapter's text blocks offline into English.
     * - Automatically downloads the required ML Kit model (~30 MB) on first use if not yet present.
     * - Leaves `[[IMG:...]]` blocks and pure English paragraphs untouched.
     * - Caches results on disk so reopening the chapter is instant.
     */
    suspend fun translateChapter(
        context: Context,
        mangaId: String,
        chapterId: String,
        blocks: List<String>,
        requestedLang: String,
        onProgress: (done: Int, total: Int, status: String) -> Unit = { _, _, _ -> }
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

        // Fast path: disk cache hit
        val cachedFile = cacheFile(context, mangaId, chapterId, resolvedLang)
        if (cachedFile.isFile) {
            val cached = runCatching { cachedFile.readText(Charsets.UTF_8).split(BLOCK_SEPARATOR) }.getOrNull()
            if (cached != null && cached.size == blocks.size) {
                return@withContext (resolvedLang to cached)
            }
        }

        // Ensure offline model pack is downloaded
        if (!isModelDownloaded(resolvedLang)) {
            onProgress(0, blocks.size, "downloading ${displayName(resolvedLang)} offline pack (~30 MB)...")
            downloadModel(resolvedLang)
        }

        val translator = translatorFor(resolvedLang)
        // Also ensure translator is ready (no-op once model is on disk)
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
                runCatching { translator.translate(trimmed).awaitResult() }
                    .getOrElse { err ->
                        throw IOException("Offline $langLabel translation failed: ${err.message}", err)
                    }
            }
            result += translated
            if (i % 3 == 0 || i == total - 1) {
                onProgress(i + 1, total, "translating $langLabel ${i + 1}/$total...")
            }
        }

        runCatching {
            cachedFile.parentFile?.mkdirs()
            cachedFile.writeText(result.joinToString(BLOCK_SEPARATOR), Charsets.UTF_8)
        }
        resolvedLang to result
    }
}
