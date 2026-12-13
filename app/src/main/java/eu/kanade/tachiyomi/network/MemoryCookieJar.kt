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
        runCatching {
            val raw = CookieManager.getInstance().getCookie(url.toString())
            if (!raw.isNullOrBlank()) {
                raw.split(';').forEach { pair ->
                    val parsed = Cookie.parse(url, pair.trim())
                    if (parsed != null) merged[parsed.name] = parsed
                }
            }
        }
        synchronized(store) {
            purgeExpired()
            store.values.flatten().filter { it.matches(url) }.forEach { cookie ->
                merged.putIfAbsent(cookie.name, cookie)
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
            val parsed = raw.split(';').mapNotNull { Cookie.parse(httpUrl, it.trim()) }
            if (parsed.isNotEmpty()) {
                synchronized(store) {
                    val bucket = store.getOrPut(httpUrl.host) { mutableListOf() }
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
