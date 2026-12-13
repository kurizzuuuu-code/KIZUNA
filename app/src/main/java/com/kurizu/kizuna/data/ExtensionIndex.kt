package com.kurizu.kizuna.data

import com.kurizu.kizuna.data.ExtensionManager.AvailableExtension
import com.kurizu.kizuna.data.ExtensionManager.AvailableSource
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * Reads Tachiyomi/Mihon extension repository indexes.
 *
 * Two shapes exist in the wild:
 *  - Keiyoushi / Mihon: `{ "extensionList": { "extensions": [ ... ] } }` where the APK link lives
 *    under `resources.apkUrl` and the warning is a `CONTENT_WARNING_*` label.
 *  - Legacy minimal indexes: a top-level array of flat extension objects.
 */
internal object ExtensionIndex {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parse(repoUrl: String, text: String): List<AvailableExtension> {
        val element = runCatching { json.parseToJsonElement(text) }.getOrNull() ?: return emptyList()
        return when (element) {
            is JsonArray -> parseMinIndex(repoUrl, element)
            is JsonObject -> {
                val extList = element["extensionList"].asObjectOrNull()?.get("extensions").asArrayOrNull()
                    ?: element["extensions"].asArrayOrNull()
                    ?: return emptyList()
                parseFullIndex(repoUrl, extList)
            }
            else -> emptyList()
        }
    }

    private fun parseFullIndex(repoUrl: String, arr: JsonArray): List<AvailableExtension> {
        val base = repoBaseUrl(repoUrl)
        return arr.mapNotNull { el ->
            val o = el.asObjectOrNull() ?: return@mapNotNull null
            val name = o["name"].asStringOrNull() ?: return@mapNotNull null
            val pkg = o["packageName"].asStringOrNull()
                ?: o["pkg"].asStringOrNull()
                ?: return@mapNotNull null
            val resources = o["resources"].asObjectOrNull()
            val rawApk = o["apkUrl"].asStringOrNull()
                ?: resources?.get("apkUrl").asStringOrNull()
                ?: o["apk"].asStringOrNull()
                ?: return@mapNotNull null
            val apkUrl = resolveRelativeUrl(base, rawApk)
            val versionName = o["versionName"].asStringOrNull()
                ?: o["version"].asStringOrNull()
                ?: ""
            val versionCode = o["versionCode"].asLongOrNull()
                ?: o["code"].asLongOrNull()
                ?: 0L
            val iconUrl = (o["iconUrl"].asStringOrNull()
                ?: resources?.get("iconUrl").asStringOrNull()
                ?: "icon/$pkg.png")
                .let { resolveRelativeUrl(base, it) }
            val contentWarning = parseContentWarning(o["contentWarning"] ?: o["nsfw"])
            val sources = o["sources"].asArrayOrNull()?.mapNotNull { s ->
                val so = s.asObjectOrNull() ?: return@mapNotNull null
                AvailableSource(
                    id = so["id"].asStringOrNull() ?: "",
                    name = so["name"].asStringOrNull() ?: name,
                    lang = so["language"].asStringOrNull()
                        ?: so["lang"].asStringOrNull()
                        ?: "all",
                    baseUrl = so["homeUrl"].asStringOrNull()
                        ?: so["baseUrl"].asStringOrNull()
                        ?: ""
                )
            } ?: emptyList()
            AvailableExtension(name, pkg, versionName, versionCode, apkUrl, iconUrl, contentWarning, sources, repoUrl)
        }
    }

    /**
     * Extension indexes use either the older integer flag (0 = safe, 2 = NSFW) or the newer
     * `CONTENT_WARNING_*` labels. Normalise both so the NSFW filter behaves.
     */
    private fun parseContentWarning(element: JsonElement?): Int {
        val value = element.asStringOrNull() ?: return 0
        return when {
            value.equals("CONTENT_WARNING_NSFW", ignoreCase = true) -> 2
            value.equals("CONTENT_WARNING_MIXED", ignoreCase = true) -> 1
            value.equals("CONTENT_WARNING_SAFE", ignoreCase = true) -> 0
            else -> value.toIntOrNull() ?: if (value.equals("true", ignoreCase = true)) 2 else 0
        }
    }

    private fun parseMinIndex(repoUrl: String, arr: JsonArray): List<AvailableExtension> {
        val base = repoBaseUrl(repoUrl)
        return arr.mapNotNull { el ->
            val o = el.asObjectOrNull() ?: return@mapNotNull null
            val name = o["name"].asStringOrNull() ?: return@mapNotNull null
            val pkg = o["pkg"].asStringOrNull()
                ?: o["packageName"].asStringOrNull()
                ?: return@mapNotNull null
            val apk = o["apk"].asStringOrNull()
                ?: o["apkUrl"].asStringOrNull()
                ?: return@mapNotNull null
            val apkUrl = resolveRelativeUrl(base, apk)
            val versionName = o["version"].asStringOrNull()
                ?: o["versionName"].asStringOrNull()
                ?: ""
            val versionCode = o["code"].asLongOrNull()
                ?: o["versionCode"].asLongOrNull()
                ?: 0L
            val contentWarning = o["nsfw"].asIntOrNull()
                ?: parseContentWarning(o["contentWarning"] ?: o["nsfw"])
            val sources = o["sources"].asArrayOrNull()?.mapNotNull { s ->
                val so = s.asObjectOrNull() ?: return@mapNotNull null
                AvailableSource(
                    id = so["id"].asStringOrNull() ?: "",
                    name = so["name"].asStringOrNull() ?: name,
                    lang = so["lang"].asStringOrNull()
                        ?: so["language"].asStringOrNull()
                        ?: "all",
                    baseUrl = so["baseUrl"].asStringOrNull()
                        ?: so["homeUrl"].asStringOrNull()
                        ?: ""
                )
            } ?: emptyList()
            val iconUrl = (o["iconUrl"].asStringOrNull() ?: "icon/$pkg.png")
                .let { resolveRelativeUrl(base, it) }
            AvailableExtension(name, pkg, versionName, versionCode, apkUrl, iconUrl, contentWarning, sources, repoUrl)
        }
    }

    /** Strip any trailing `index*.json` file name so relative APK paths resolve against the repo root. */
    private fun repoBaseUrl(repoUrl: String): String {
        val clean = repoUrl.trim().substringBefore('#').substringBefore('?')
        val lastSegment = clean.substringAfterLast('/')
        return if (lastSegment.endsWith(".json", ignoreCase = true) && clean.contains('/')) {
            clean.substringBeforeLast('/').trimEnd('/')
        } else {
            clean.trimEnd('/')
        }
    }

    private fun resolveRelativeUrl(base: String, value: String): String {
        val trimmed = value.trim()
        return when {
            trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            base.isBlank() -> trimmed
            else -> "$base/${trimmed.trimStart('/')}"
        }
    }

    private fun JsonElement?.asObjectOrNull(): JsonObject? = this as? JsonObject
    private fun JsonElement?.asArrayOrNull(): JsonArray? = this as? JsonArray
    private fun JsonElement?.asStringOrNull(): String? = (this as? JsonPrimitive)?.contentOrNull
    private fun JsonElement?.asLongOrNull(): Long? = asStringOrNull()?.toLongOrNull()
    private fun JsonElement?.asIntOrNull(): Int? = asStringOrNull()?.toIntOrNull()
}
