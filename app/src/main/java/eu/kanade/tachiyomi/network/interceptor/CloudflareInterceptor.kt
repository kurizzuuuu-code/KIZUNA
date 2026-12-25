package eu.kanade.tachiyomi.network.interceptor

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import okhttp3.CookieJar
import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException

/**
 * Thrown when a site responds with a Cloudflare / anti-bot challenge so the UI can direct
 * the user to verify in the visible in-app WebView using the extension's matching User-Agent.
 */
class CloudflareBlockedException(val url: String, val code: Int) :
    IOException("Cloudflare check required (HTTP $code). Open WebView to verify, then retry.")

class CloudflareInterceptor(
    private val context: Context,
    private val cookieJar: CookieJar,
    private val scope: CoroutineScope,
    private val userAgentProvider: () -> String,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val response = chain.proceed(request)
        if (isCloudflareChallenge(response)) {
            val code = response.code
            response.close()
            throw CloudflareBlockedException(request.url.toString(), code)
        }
        return response
    }

    private fun isCloudflareChallenge(response: Response): Boolean {
        if (response.code !in CLOUDFLARE_CODES) return false
        val server = response.header("Server").orEmpty().lowercase()
        val cfMitigated = response.header("cf-mitigated").orEmpty().lowercase()
        if (cfMitigated == "challenge") return true
        if (server in SERVER_CHECK) {
            val peek = runCatching { response.peekBody(16_384).string() }.getOrDefault("")
            if (
                peek.contains("cf-browser-verification", ignoreCase = true) ||
                peek.contains("challenge-platform", ignoreCase = true) ||
                peek.contains("Just a moment", ignoreCase = true) ||
                peek.contains("Attention Required", ignoreCase = true) ||
                peek.contains("_cf_chl_opt", ignoreCase = true) ||
                peek.contains("turnstile", ignoreCase = true)
            ) {
                return true
            }
        }
        return false
    }

    companion object {
        private val CLOUDFLARE_CODES = setOf(403, 503)
        private val SERVER_CHECK = setOf("cloudflare-nginx", "cloudflare")
    }
}
