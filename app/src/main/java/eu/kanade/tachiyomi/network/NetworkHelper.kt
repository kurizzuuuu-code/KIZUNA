package eu.kanade.tachiyomi.network

import android.content.Context
import android.os.Build
import com.kurizu.kizuna.BuildConfig
import eu.kanade.tachiyomi.network.interceptor.CloudflareInterceptor
import eu.kanade.tachiyomi.network.interceptor.UncaughtExceptionInterceptor
import eu.kanade.tachiyomi.network.interceptor.UserAgentInterceptor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import okhttp3.CookieJar
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class NetworkHelper(val context: Context) {
    val cookieJar: CookieJar = MemoryCookieJar()

    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .cookieJar(cookieJar)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .callTimeout(2, TimeUnit.MINUTES)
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

    fun defaultUserAgentProvider(): String =
        "Kizuna/${BuildConfig.VERSION_NAME} (Android ${Build.VERSION.RELEASE}; ${Build.MODEL})"
}