package com.kurizu.kizuna.data

import android.content.Context
import android.content.SharedPreferences
import okhttp3.Headers
import okhttp3.Request
import org.json.JSONObject

/**
 * Extension sources often need a Referer or custom User-Agent to serve page images.
 * When pages are resolved we remember the headers the source used for that exact image URL
 * (with a host fallback) so Coil's shared OkHttp client can replay them.
 *
 * Host-level headers are also persisted to SharedPreferences so covers load immediately
 * after an app restart without waiting for the user to browse the extension first.
 */
object ImageHeaders {

    private val byUrl = java.util.concurrent.ConcurrentHashMap<String, Map<String, String>>()
    private val byHost = java.util.concurrent.ConcurrentHashMap<String, Map<String, String>>()
    private val ioExecutor = java.util.concurrent.Executors.newSingleThreadExecutor { r ->
        Thread(r, "kizuna-img-headers").apply { isDaemon = true }
    }
    private val persistScheduled = java.util.concurrent.atomic.AtomicBoolean(false)
    @Volatile
    private var prefs: SharedPreferences? = null

    private val allowed = setOf(
        "user-agent",
        "referer",
        "referrer",
        "origin",
        "accept",
        "accept-language",
        "cookie",
        "authorization",
        "x-requested-with",
        "x-csrf-token",
    )

    fun init(context: Context) {
        val appCtx = context.applicationContext
        ioExecutor.execute {
            val sp = appCtx.getSharedPreferences("kizuna_image_headers", Context.MODE_PRIVATE)
            prefs = sp
            val raw = sp.getString("by_host", null) ?: return@execute
            runCatching {
                val root = JSONObject(raw)
                val hosts = root.keys()
                while (hosts.hasNext()) {
                    val host = hosts.next()
                    val obj = root.optJSONObject(host) ?: continue
                    val map = mutableMapOf<String, String>()
                    val keys = obj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val v = obj.optString(k)
                        if (k in allowed && v.isNotBlank()) map[k] = v
                    }
                    if (map.isNotEmpty()) byHost.putIfAbsent(host, map)
                }
            }
        }
    }

    fun register(url: String, headers: Headers) {
        val map = filter(headers)
        if (map.isNotEmpty()) {
            val host = hostOf(url)
            var persistNeeded = false
            if (host != null && byHost[host] != map) {
                byHost[host] = map
                persistNeeded = true
            }
            byUrl[normalize(url)] = map
            if (persistNeeded) schedulePersistHosts()
        }
    }

    fun register(url: String, request: Request) = register(url, request.headers)

    fun headersFor(url: String): Map<String, String> {
        byUrl[normalize(url)]?.let { return it }
        return hostOf(url)?.let { byHost[it] } ?: emptyMap()
    }

    fun clear() {
        byUrl.clear()
        byHost.clear()
        ioExecutor.execute {
            prefs?.edit()?.remove("by_host")?.apply()
        }
    }

    private fun schedulePersistHosts() {
        if (!persistScheduled.compareAndSet(false, true)) return
        ioExecutor.execute {
            runCatching { Thread.sleep(250L) }
            persistScheduled.set(false)
            val sp = prefs ?: return@execute
            runCatching {
                val root = JSONObject()
                byHost.entries.take(150).forEach { (host, map) ->
                    val obj = JSONObject()
                    map.forEach { (k, v) -> obj.put(k, v) }
                    root.put(host, obj)
                }
                sp.edit().putString("by_host", root.toString()).apply()
            }
        }
    }

    private fun filter(headers: Headers): Map<String, String> = headers.toMultimap()
        .mapNotNull { (name, values) ->
            val key = name.lowercase()
            if (key !in allowed) return@mapNotNull null
            values.firstOrNull()?.takeIf { it.isNotBlank() }?.let { key to it }
        }
        .toMap()

    /** URL keys ignore fragments so retries with a cache-busting fragment still match. */
    private fun normalize(url: String): String = url.substringBefore('#')

    private fun hostOf(url: String): String? = runCatching {
        java.net.URI(url).host?.lowercase()
    }.getOrNull()
}
