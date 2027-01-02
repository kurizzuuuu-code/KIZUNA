package com.kurizu.kizuna.data

import okhttp3.ConnectionPool
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

enum class CoWriterAction(
    val id: String,
    val label: String,
    val subtitle: String
) {
    CONTINUE("continue", "Continue", "Write the next 2–3 paragraphs seamlessly"),
    POLISH("polish", "Polish", "Improve flow, grammar & imagery"),
    EXPAND("expand", "Expand", "Turn rough notes or short text into full prose"),
    DIALOGUE("dialogue", "Dialogue", "Sharpen banter, emotion & character voices"),
    BRAINSTORM("brainstorm", "Brainstorm", "Plot twists, next beats & lore ideas"),
    CUSTOM("custom", "Custom", "Ask Gemini anything about your story")
}

object GeminiCoWriter {
    const val AI_STUDIO_KEY_URL = "https://aistudio.google.com/apikey"

    val defaultModels = listOf(
        "gemini-2.5-flash" to "2.5 Flash",
        "gemini-2.5-flash-lite" to "2.5 Flash-Lite",
        "gemini-2.0-flash" to "2.0 Flash",
        "gemini-1.5-flash" to "1.5 Flash"
    )

    val availableModels = defaultModels

    val stylePresets = listOf(
        "match" to "Match My Style",
        "light_novel" to "Light Novel",
        "fantasy" to "Dark Fantasy",
        "romance" to "Romance",
        "action" to "Action",
        "slice_of_life" to "Slice of Life"
    )

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val inlineImgRegex = Regex("""\[\[IMG:[^\]]+]]""")

    private val client by lazy {
        OkHttpClient.Builder()
            .connectionPool(ConnectionPool(6, 5, TimeUnit.MINUTES))
            .retryOnConnectionFailure(true)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    private val cachedModelsByKey = ConcurrentHashMap<String, List<Pair<String, String>>>()

    /**
     * Queries Google AI Studio's `/v1beta/models` endpoint for this key and returns
     * `(modelId, displayLabel)` pairs that support `generateContent` for text writing.
     */
    fun fetchAvailableModels(apiKey: String): List<Pair<String, String>> {
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) throw IOException("Please paste your Gemini API key first.")

        val req = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models?pageSize=100")
            .header("x-goog-api-key", cleanKey)
            .get()
            .build()

        client.newCall(req).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                val apiMsg = runCatching {
                    JSONObject(raw).optJSONObject("error")?.optString("message").orEmpty()
                }.getOrDefault("")
                val friendly = when (res.code) {
                    400, 401, 403 -> "Invalid Gemini API key. Check your key from Google AI Studio."
                    429 -> "Free-tier rate limit reached. Wait a moment and try again."
                    else -> apiMsg.ifBlank { "Google AI Studio returned HTTP ${res.code}." }
                }
                throw IOException(friendly)
            }

            val root = JSONObject(raw)
            val arr = root.optJSONArray("models") ?: return emptyList()
            val blocked = listOf(
                "embedding", "imagen", "veo", "tts", "audio", "live",
                "vision", "robotics", "computer-use", "aqa", "bison", "gecko"
            )
            val found = mutableListOf<Pair<String, String>>()
            for (i in 0 until arr.length()) {
                val m = arr.optJSONObject(i) ?: continue
                val fullName = m.optString("name").removePrefix("models/").trim()
                if (!fullName.startsWith("gemini-") && !fullName.startsWith("gemma-")) continue
                val lower = fullName.lowercase()
                if (blocked.any { lower.contains(it) }) continue

                val methods = m.optJSONArray("supportedGenerationMethods") ?: continue
                var supportsGenerate = false
                for (j in 0 until methods.length()) {
                    if (methods.optString(j) == "generateContent") {
                        supportsGenerate = true
                        break
                    }
                }
                if (!supportsGenerate) continue

                val label = m.optString("displayName")
                    .removePrefix("Gemini ")
                    .trim()
                    .ifBlank { fullName.removePrefix("gemini-") }
                found.add(fullName to label)
            }

            // Rank fast free-tier Flash models first (newest stable first)
            fun rank(id: String): Int {
                val l = id.lowercase()
                return when {
                    l == "gemini-2.5-flash-lite" -> 0
                    l == "gemini-2.5-flash" -> 1
                    l == "gemini-flash-latest" -> 2
                    l == "gemini-flash-lite-latest" -> 3
                    l == "gemini-2.0-flash-lite" -> 4
                    l == "gemini-2.0-flash" -> 5
                    l == "gemini-1.5-flash" -> 6
                    l == "gemini-1.5-flash-8b" -> 7
                    l.contains("flash-lite") -> 10
                    l.contains("flash") && !l.contains("exp") && !l.contains("preview") && !l.contains("thinking") -> 12
                    l.contains("flash") -> 20
                    l.contains("gemma") -> 25
                    l.contains("pro") && !l.contains("exp") && !l.contains("preview") -> 30
                    else -> 40
                }
            }

            return found
                .distinctBy { it.first }
                .sortedWith(compareBy<Pair<String, String>> { rank(it.first) }.thenBy { it.first })
        }
    }

    /**
     * Validates the API key against Google AI Studio (`/v1beta/models`) and auto-selects
     * a working free-tier Gemini model. Returns `(workingModelId, availableModels, warningOrNull)`.
     */
    fun connectAndVerify(
        apiKey: String,
        preferredModel: String = "gemini-2.5-flash-lite"
    ): Triple<String, List<Pair<String, String>>, String?> {
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) throw IOException("Please paste your Gemini API key first.")

        // 1. Validate the key via /v1beta/models (does not consume generation quota!)
        val models = fetchAvailableModels(cleanKey)
        if (models.isEmpty()) {
            throw IOException("No Gemini text models were found for this API key.")
        }

        // 2. Probe up to 6 free-tier candidates to find one with active free quota
        val candidates = buildList {
            models.firstOrNull { it.first == preferredModel }?.let { add(it.first) }
            models.forEach { if (it.first !in this) add(it.first) }
        }.take(6)

        var lastQuotaWarning: String? = null
        for (candidate in candidates) {
            try {
                callGemini(
                    apiKey = cleanKey,
                    model = candidate,
                    systemPrompt = "Reply with OK.",
                    userPrompt = "Ping",
                    maxOutputTokens = 8,
                    temperature = 0.1
                )
                return Triple(candidate, models.take(10), null)
            } catch (t: Throwable) {
                val msg = t.message.orEmpty()
                if (msg.contains("Invalid Gemini API key", ignoreCase = true)) throw t
                lastQuotaWarning = msg
            }
        }
        // Key IS valid (/v1beta/models succeeded!), so save it & let user see the exact quota note + switch models
        return Triple(models.first().first, models.take(10), lastQuotaWarning)
    }

    fun testApiKey(apiKey: String, model: String = "gemini-2.5-flash-lite"): String {
        return connectAndVerify(apiKey, model).first
    }

    fun generate(
        apiKey: String,
        model: String,
        action: CoWriterAction,
        stylePreset: String,
        novelTitle: String,
        novelSynopsis: String,
        chapterTitle: String,
        chapterText: String,
        selectedText: String,
        storyNotes: List<StoryNote>,
        includeNotes: Boolean,
        customInstruction: String
    ): String {
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) {
            throw IOException("Connect your free Google Gemini API key first.")
        }
        val safeModel = model.ifBlank { "gemini-2.5-flash" }

        val cleanChapter = inlineImgRegex.replace(chapterText, "").trim()
        val cleanSelected = inlineImgRegex.replace(selectedText, "").trim()
        val recentExcerpt = if (cleanChapter.length > 4200) {
            "…" + cleanChapter.takeLast(4200)
        } else {
            cleanChapter
        }

        val styleGuidance = when (stylePreset) {
            "light_novel" -> "Write in crisp, expressive Japanese light novel prose with lively inner monologue and punchy dialogue."
            "fantasy" -> "Write in atmospheric dark fantasy prose with rich worldbuilding and emotional weight."
            "romance" -> "Write in warm, character-driven romance prose focusing on subtle expressions, tension, and emotional beats."
            "action" -> "Write in kinetic, fast-paced action prose with clear choreography and vivid impact."
            "slice_of_life" -> "Write in cozy, grounded slice-of-life prose with gentle humor and lived-in detail."
            else -> "Closely match the author's existing voice, POV, tense, and pacing."
        }

        val systemPrompt = buildString {
            appendLine("You are Kizuna AI Co-Writer, a skilled light novel & fiction writing partner.")
            appendLine(styleGuidance)
            appendLine("Rules:")
            appendLine("- Never add meta-commentary like 'Here is your continuation:' unless brainstorming.")
            appendLine("- Output clean paragraphs separated by blank lines so they drop straight into the novel editor.")
            appendLine("- Do not use markdown headings (no #) or asterisks around prose unless brainstorming bullet points.")
            appendLine("- Stay faithful to the author's characters, names, and lore.")
        }

        val userPrompt = buildString {
            appendLine("Novel Title: $novelTitle")
            if (novelSynopsis.isNotBlank()) {
                appendLine("Synopsis: ${novelSynopsis.take(800)}")
            }
            if (includeNotes && storyNotes.isNotEmpty()) {
                appendLine("\nStory Notes (Lore / Characters / Plot):")
                storyNotes.take(12).forEach { note ->
                    val bodySnippet = note.body.trim().take(420)
                    appendLine("- [${note.category}] ${note.title}: $bodySnippet")
                }
            }
            if (chapterTitle.isNotBlank()) {
                appendLine("\nCurrent Chapter: $chapterTitle")
            }
            if (recentExcerpt.isNotBlank()) {
                appendLine("\nCurrent Chapter Excerpt:")
                appendLine(recentExcerpt)
            }
            if (cleanSelected.isNotBlank()) {
                appendLine("\nHighlighted Passage:")
                appendLine(cleanSelected)
            }

            appendLine("\nTask:")
            when (action) {
                CoWriterAction.CONTINUE -> {
                    appendLine("Continue the story seamlessly from where the chapter excerpt ends. Write 2 to 4 engaging paragraphs without repeating the last sentence.")
                }
                CoWriterAction.POLISH -> {
                    if (cleanSelected.isNotBlank()) {
                        appendLine("Rewrite and polish the Highlighted Passage for smoother flow, sharper imagery, and natural rhythm while keeping every story beat intact.")
                    } else {
                        appendLine("Rewrite and polish the last 2 to 3 paragraphs of the Current Chapter Excerpt for smoother flow, sharper imagery, and natural rhythm while keeping every story beat intact.")
                    }
                }
                CoWriterAction.EXPAND -> {
                    if (cleanSelected.isNotBlank()) {
                        appendLine("Expand the Highlighted Passage into a fuller, vivid light-novel scene with sensory details, inner thoughts, and natural dialogue.")
                    } else {
                        appendLine("Expand the ending of the Current Chapter Excerpt into a fuller, vivid light-novel scene with sensory details, inner thoughts, and natural dialogue.")
                    }
                }
                CoWriterAction.DIALOGUE -> {
                    if (cleanSelected.isNotBlank()) {
                        appendLine("Enhance the dialogue and character interplay in the Highlighted Passage so each character sounds distinct, natural, and emotionally alive.")
                    } else {
                        appendLine("Continue or enrich the current scene with sharp, character-driven dialogue that moves the tension forward.")
                    }
                }
                CoWriterAction.BRAINSTORM -> {
                    appendLine("Give 4 concrete, creative ideas for what could happen next (mix of plot twists, character moments, and hooks) based on the chapter and story notes. Keep each idea concise and actionable.")
                }
                CoWriterAction.CUSTOM -> {
                    val prompt = customInstruction.trim()
                    if (prompt.isNotBlank()) {
                        appendLine(prompt)
                    } else {
                        appendLine("Suggest how to strengthen this chapter and offer a compelling next scene.")
                    }
                }
            }
            if (action != CoWriterAction.CUSTOM && customInstruction.isNotBlank()) {
                appendLine("Additional direction from author: ${customInstruction.trim()}")
            }
        }

        return try {
            callGemini(
                apiKey = cleanKey,
                model = safeModel,
                systemPrompt = systemPrompt,
                userPrompt = userPrompt,
                maxOutputTokens = 1400,
                temperature = if (action == CoWriterAction.BRAINSTORM) 0.95 else 0.8
            )
        } catch (t: IOException) {
            if (t.message.orEmpty().contains("isn't available", ignoreCase = true)) {
                val fallback = fetchAvailableModels(cleanKey)
                    .firstOrNull { it.first != safeModel }
                    ?.first
                    ?: throw t
                callGemini(
                    apiKey = cleanKey,
                    model = fallback,
                    systemPrompt = systemPrompt,
                    userPrompt = userPrompt,
                    maxOutputTokens = 1400,
                    temperature = if (action == CoWriterAction.BRAINSTORM) 0.95 else 0.8
                )
            } else {
                throw t
            }
        }
    }

    /**
     * Translates a numbered batch of Korean/Chinese light-novel paragraphs into natural,
     * idiomatic English prose while preserving exact paragraph alignment (`[0]`, `[1]`, ...).
     */
    fun translateNovelBatch(
        apiKey: String,
        model: String,
        sourceLangName: String,
        numberedParagraphs: List<Pair<Int, String>>,
        previousContext: String = "",
        glossary: Map<String, String> = emptyMap()
    ): Map<Int, String> {
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) throw IOException("Add your free Gemini API key in Novel Writer -> AI to use AI Literary translation.")
        if (numberedParagraphs.isEmpty()) return emptyMap()

        val glossaryPrompt = if (glossary.isNotEmpty()) {
            buildString {
                appendLine()
                appendLine("Mandatory Glossary (ALWAYS render these exact terms/names consistently):")
                glossary.entries.take(60).forEach { (src, dst) ->
                    append("- ").append(src).append(" -> ").appendLine(dst)
                }
            }
        } else ""

        val systemPrompt = """
            Translate $sourceLangName webnovel paragraphs into fluent, idiomatic English fiction.
            - Natural grammar, tense, dialogue flow, and consistent pronouns/names.
            - Keep standard webnovel terms (pheromone, Alpha/Beta/Omega, mana, cultivation, system).
            - Output ONLY `[N] translated text` for every input `[N]`. No merging, skipping, or notes.$glossaryPrompt
        """.trimIndent()

        val userPrompt = buildString {
            if (previousContext.isNotBlank()) {
                appendLine("Context only (do NOT translate):")
                appendLine(previousContext.takeLast(500))
                appendLine()
            }
            numberedParagraphs.forEach { (idx, text) ->
                append("[").append(idx).append("] ").appendLine(text.replace("\n", " "))
            }
        }

        val safeModel = model.ifBlank { "gemini-2.5-flash-lite" }
        val responseText = try {
            callGemini(
                apiKey = cleanKey,
                model = safeModel,
                systemPrompt = systemPrompt,
                userPrompt = userPrompt,
                maxOutputTokens = 8192,
                temperature = 0.3,
                disableThinking = true
            )
        } catch (t: IOException) {
            val msg = t.message.orEmpty()
            if (msg.contains("isn't available", ignoreCase = true) || msg.contains("limit", ignoreCase = true)) {
                val models = cachedModelsByKey[cleanKey] ?: runCatching { fetchAvailableModels(cleanKey) }
                    .getOrDefault(emptyList())
                    .also { if (it.isNotEmpty()) cachedModelsByKey[cleanKey] = it }
                val fallback = models.firstOrNull { it.first != safeModel }?.first ?: throw t
                callGemini(
                    apiKey = cleanKey,
                    model = fallback,
                    systemPrompt = systemPrompt,
                    userPrompt = userPrompt,
                    maxOutputTokens = 8192,
                    temperature = 0.3,
                    disableThinking = true
                )
            } else {
                throw t
            }
        }

        val parsed = LinkedHashMap<Int, String>()
        val lineRegex = Regex("""^\[(\d+)]\s*(.*)$""")
        var currentIdx: Int? = null
        val buffer = StringBuilder()

        fun flushCurrent() {
            val idx = currentIdx ?: return
            val value = buffer.toString().trim()
            if (value.isNotEmpty()) parsed[idx] = value
            buffer.clear()
        }

        responseText.lines().forEach { rawLine ->
            val trimmed = rawLine.trim()
            val m = lineRegex.matchEntire(trimmed)
            if (m != null) {
                flushCurrent()
                currentIdx = m.groupValues[1].toIntOrNull()
                buffer.append(m.groupValues[2].trim())
            } else if (currentIdx != null && trimmed.isNotEmpty()) {
                if (buffer.isNotEmpty()) buffer.append(' ')
                buffer.append(trimmed)
            }
        }
        flushCurrent()
        return parsed
    }

    private fun callGemini(
        apiKey: String,
        model: String,
        systemPrompt: String,
        userPrompt: String,
        maxOutputTokens: Int,
        temperature: Double,
        disableThinking: Boolean = false
    ): String {
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent"

        val supportsZeroThinking = disableThinking &&
            model.startsWith("gemini-2.5", ignoreCase = true) &&
            !model.contains("pro", ignoreCase = true)

        val genConfig = JSONObject()
            .put("temperature", temperature)
            .put("maxOutputTokens", maxOutputTokens)
        if (supportsZeroThinking) {
            genConfig.put("thinkingConfig", JSONObject().put("thinkingBudget", 0))
        }

        val payload = JSONObject().apply {
            put(
                "systemInstruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", systemPrompt))
                )
            )
            put(
                "contents",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put(
                            "parts",
                            JSONArray().put(JSONObject().put("text", userPrompt))
                        )
                )
            )
            put("generationConfig", genConfig)
        }

        val req = Request.Builder()
            .url(url)
            .header("x-goog-api-key", apiKey)
            .header("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        client.newCall(req).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                val apiMsg = runCatching {
                    JSONObject(raw).optJSONObject("error")?.optString("message").orEmpty()
                }.getOrDefault("")
                // If a model variant rejects thinkingConfig, retry once cleanly without it
                if (res.code == 400 && supportsZeroThinking && apiMsg.contains("thinking", ignoreCase = true)) {
                    return callGemini(
                        apiKey = apiKey,
                        model = model,
                        systemPrompt = systemPrompt,
                        userPrompt = userPrompt,
                        maxOutputTokens = maxOutputTokens,
                        temperature = temperature,
                        disableThinking = false
                    )
                }
                val friendly = when (res.code) {
                    400, 401, 403 -> "Invalid Gemini API key. Check your key from Google AI Studio."
                    404 -> "Model '$model' isn't available right now. Try switching models."
                    429 -> if (apiMsg.contains("limit: 0", ignoreCase = true)) {
                        "Google AI Studio reports 0 free quota for '$model' on this key/region. Try another model chip above, or create a key in a new AI Studio project."
                    } else if (apiMsg.isNotBlank()) {
                        "Quota / rate limit on '$model': ${apiMsg.take(180)}"
                    } else {
                        "Free-tier rate limit reached on '$model'. Wait a moment or try another model."
                    }
                    else -> apiMsg.ifBlank { "Gemini returned HTTP ${res.code}." }
                }
                throw IOException(friendly)
            }

            val root = JSONObject(raw)
            val candidates = root.optJSONArray("candidates")
            if (candidates == null || candidates.length() == 0) {
                val blockReason = root.optJSONObject("promptFeedback")?.optString("blockReason").orEmpty()
                if (blockReason.isNotBlank()) {
                    throw IOException("Gemini blocked this prompt ($blockReason). Try adjusting your wording.")
                }
                throw IOException("Gemini returned an empty response. Try again.")
            }

            val parts = candidates.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
            val text = buildString {
                if (parts != null) {
                    for (i in 0 until parts.length()) {
                        val partText = parts.optJSONObject(i)?.optString("text").orEmpty()
                        if (partText.isNotEmpty()) append(partText)
                    }
                }
            }.trim()

            if (text.isBlank()) {
                throw IOException("Gemini returned no text. Try again or adjust your prompt.")
            }
            return text
        }
    }
}
