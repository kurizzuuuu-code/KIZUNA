package eu.kanade.tachiyomi.network

import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import java.util.concurrent.ConcurrentHashMap

/**
 * Small in-memory cookie jar shared by extension requests and Coil.
 *
 * Extensions frequently receive a session/clearance cookie from the site and need it on the
 * image CDN. Without a jar the cookie is dropped between requests and images fail with 403.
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
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        synchronized(store) {
            purgeExpired()
            return store.values.flatten().filter { it.matches(url) }
        }
    }

    fun clear() {
        synchronized(store) { store.clear() }
    }

    private fun purgeExpired() {
        val now = System.currentTimeMillis()
        store.values.forEach { bucket -> bucket.removeAll { it.expiresAt < now } }
    }
}
