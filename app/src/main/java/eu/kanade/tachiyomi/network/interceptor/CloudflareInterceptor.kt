package eu.kanade.tachiyomi.network.interceptor

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import okhttp3.CookieJar
import okhttp3.Interceptor
import okhttp3.Response

class CloudflareInterceptor(
    context: Context,
    cookieJar: CookieJar,
    scope: CoroutineScope,
    userAgentProvider: () -> String,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response = chain.proceed(chain.request())
}