package eu.kanade.tachiyomi.network

import android.webkit.CookieManager
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.util.concurrent.ConcurrentHashMap

/**
 * Cookie jar shared by extension requests, Coil, and Android's WebView CookieManager.
 *
 * When a user solves a Cloudflare check in Kizuna's in-app WebView, those clearance cookies
 * are immediately visible to OkHttp and Coil.
 */
class MemoryCookieJar : CookieJar {

    private val store = ConcurrentHashMap<String, MutableList<Cookie>>()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (cookies.isEmpty()) return
        synchronized(store) {
            val bucket = store.getOrPut(url.host) { mutableListOf() }
            cookies.forEach { cookie ->
                bucket.removeAll { it.name == cookie.name && it.path == cookie.path }
                bucket += cookie
            }
            purgeExpired()
        }
        runCatching {
            val cm = CookieManager.getInstance()
            val urlStr = url.toString()
            cookies.forEach { cm.setCookie(urlStr, it.toString()) }
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val merged = LinkedHashMap<String, Cookie>()
        synchronized(store) {
            purgeExpired()
            store.values.flatten().filter { it.matches(url) }.forEach { cookie ->
                merged[cookie.name] = cookie
            }
        }
        // WebView CookieManager always wins for matching names (e.g. fresh cf_clearance after user check)
        runCatching {
            val raw = CookieManager.getInstance().getCookie(url.toString())
            if (!raw.isNullOrBlank()) {
                raw.split(';').forEach { pair ->
                    val parsed = Cookie.parse(url, pair.trim())
                    if (parsed != null) merged[parsed.name] = parsed
                }
            }
        }
        return merged.values.toList()
    }

    fun syncFromWebView(rawUrl: String) {
        val httpUrl = rawUrl.toHttpUrlOrNull() ?: return
        runCatching {
            val cm = CookieManager.getInstance()
            cm.flush()
            val raw = cm.getCookie(rawUrl) ?: return@runCatching
            val hostParts = httpUrl.host.split('.')
            val apexDomain = if (hostParts.size >= 2) {
                hostParts.takeLast(2).joinToString(".")
            } else {
                httpUrl.host
            }
            val parsed = raw.split(';').mapNotNull { part ->
                val trimmed = part.trim()
                if (trimmed.isBlank()) return@mapNotNull null
                // Store with apex domain so subdomains (e.g. api.site.com / www.site.com) also receive clearance cookies
                Cookie.parse(httpUrl, "$trimmed; Domain=$apexDomain; Path=/")
                    ?: Cookie.parse(httpUrl, trimmed)
            }
            if (parsed.isNotEmpty()) {
                synchronized(store) {
                    val bucket = store.getOrPut(apexDomain) { mutableListOf() }
                    parsed.forEach { cookie ->
                        bucket.removeAll { it.name == cookie.name && it.path == cookie.path }
                        bucket += cookie
                    }
                }
            }
        }
    }

    fun clear() {
        synchronized(store) { store.clear() }
        runCatching { CookieManager.getInstance().removeAllCookies(null) }
    }

    private fun purgeExpired() {
        val now = System.currentTimeMillis()
        store.values.forEach { bucket -> bucket.removeAll { it.expiresAt < now } }
    }
}
