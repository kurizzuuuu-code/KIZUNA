package eu.kanade.tachiyomi.network.interceptor

import okhttp3.Interceptor
import okhttp3.Response

class UserAgentInterceptor(private val userAgentProvider: () -> String) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val newRequest = if (request.header("User-Agent") == null) {
            request.newBuilder().header("User-Agent", userAgentProvider()).build()
        } else {
            request
        }
        return chain.proceed(newRequest)
    }
}