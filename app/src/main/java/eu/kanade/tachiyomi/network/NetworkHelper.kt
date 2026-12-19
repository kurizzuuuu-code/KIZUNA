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
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class NetworkHelper(val context: Context) {
    val cookieJar: CookieJar = MemoryCookieJar()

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
            .addInterceptor(CloudflareInterceptor(context, cookieJar, CoroutineScope(Dispatchers.Default), ::defaultUserAgentProvider))
            .addInterceptor(UserAgentInterceptor(::defaultUserAgentProvider))
            .addInterceptor(UncaughtExceptionInterceptor())
            // Do not overwrite a User-Agent an extension set on its request: several sources
            // reject or serve different images when their own UA is replaced.
            .build()
    }

    @Deprecated("The regular client handles Cloudflare", ReplaceWith("client"))
    val cloudflareClient: OkHttpClient
        get() = client

    private val cachedUserAgent: String by lazy {
        runCatching { WebSettings.getDefaultUserAgent(context) }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: "Mozilla/5.0 (Linux; Android ${Build.VERSION.RELEASE ?: "13"}; ${Build.MODEL ?: "Mobile"}) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
    }

    fun defaultUserAgentProvider(): String = cachedUserAgent
}