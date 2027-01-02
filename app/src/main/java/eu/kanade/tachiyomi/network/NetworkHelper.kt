package eu.kanade.tachiyomi.network

import android.content.Context
import android.os.Build
import android.webkit.WebSettings
import com.kurizu.kizuna.BuildConfig
import eu.kanade.tachiyomi.network.interceptor.CloudflareInterceptor
import eu.kanade.tachiyomi.network.interceptor.UncaughtExceptionInterceptor
import eu.kanade.tachiyomi.network.interceptor.UserAgentInterceptor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import okhttp3.ConnectionPool
import okhttp3.CookieJar
import okhttp3.Dispatcher
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.ResponseBody.Companion.asResponseBody
import okio.GzipSource
import okio.buffer
import java.util.concurrent.TimeUnit

class NetworkHelper(val context: Context) {
    val cookieJar: CookieJar = MemoryCookieJar()

    /**
     * Some extensions manually add `Accept-Encoding: gzip, deflate, br` to requests.
     * When `Accept-Encoding` is set manually, OkHttp's BridgeInterceptor skips automatic
     * decompression and returns raw compressed bytes (breaking HTML/JSON parsers with empty results).
     * Removing manual `Accept-Encoding` lets OkHttp negotiate gzip and transparently decompress,
     * and we also transparently gunzip if a server still replies with `Content-Encoding: gzip`.
     */
    private val compressionSanitizer = Interceptor { chain ->
        val orig = chain.request()
        val cleaned = if (orig.header("Accept-Encoding") != null) {
            orig.newBuilder().removeHeader("Accept-Encoding").build()
        } else {
            orig
        }
        val response = chain.proceed(cleaned)
        val encoding = response.header("Content-Encoding")?.trim()?.lowercase()
        val body = response.body
        if (encoding == "gzip" && body != null) {
            val unzipped = GzipSource(body.source()).buffer()
            val strippedHeaders = response.headers.newBuilder()
                .removeAll("Content-Encoding")
                .removeAll("Content-Length")
                .build()
            response.newBuilder()
                .headers(strippedHeaders)
                .body(unzipped.asResponseBody(body.contentType(), -1L))
                .build()
        } else {
            response
        }
    }

    val client: OkHttpClient by lazy {
        val dispatcher = Dispatcher().apply {
            maxRequests = 64
            maxRequestsPerHost = 12
        }
        OkHttpClient.Builder()
            .dispatcher(dispatcher)
            .connectionPool(ConnectionPool(16, 5, TimeUnit.MINUTES))
            .cookieJar(cookieJar)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .callTimeout(90, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .addInterceptor(UserAgentInterceptor(::defaultUserAgentProvider))
            .addInterceptor(compressionSanitizer)
            .addInterceptor(CloudflareInterceptor(context, cookieJar, CoroutineScope(Dispatchers.Default), ::defaultUserAgentProvider))
            .addInterceptor(UncaughtExceptionInterceptor())
            // Do not overwrite a User-Agent an extension set on its request: several sources
            // reject or serve different images when their own UA is replaced.
            .build()
    }

    @Deprecated("The regular client handles Cloudflare", ReplaceWith("client"))
    val cloudflareClient: OkHttpClient
        get() = client

    private val fallbackUserAgent: String by lazy {
        "Mozilla/5.0 (Linux; Android ${Build.VERSION.RELEASE ?: "13"}; ${Build.MODEL ?: "Mobile"}) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
    }

    @Volatile
    private var resolvedUserAgent: String? = null

    fun defaultUserAgentProvider(): String {
        resolvedUserAgent?.let { return it }
        // Never invoke WebSettings.getDefaultUserAgent() on the Main Thread: on cold starts
        // and right after app updates it initializes Chromium WebView synchronously (2-6s ANR!).
        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
            return fallbackUserAgent
        }
        val raw = runCatching { WebSettings.getDefaultUserAgent(context) }.getOrNull().orEmpty()
        // Strip Android WebView tokens (`; wv` and `Version/4.0`) that Madara / Cloudflare WAFs
        // immediately reject — matching Mihon's clean browser User-Agent behavior.
        val cleaned = raw
            .replace(Regex(";\\s*wv(?=\\))", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\bVersion/\\d+(?:\\.\\d+)*\\s*", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s{2,}"), " ")
            .trim()
        val chosen = cleaned.takeIf { it.isNotBlank() && it.contains("Mozilla/", ignoreCase = true) }
            ?: fallbackUserAgent
        resolvedUserAgent = chosen
        return chosen
    }
}