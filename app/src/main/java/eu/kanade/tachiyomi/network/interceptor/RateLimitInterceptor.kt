package eu.kanade.tachiyomi.network.interceptor

import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import java.util.concurrent.TimeUnit

class RateLimitInterceptor(
    private val permits: Int,
    period: Long = 1,
    unit: TimeUnit = TimeUnit.SECONDS,
) : Interceptor {

    private val periodMs = unit.toMillis(period).coerceAtLeast(1L)
    private val timestamps = ArrayDeque<Long>()

    override fun intercept(chain: Interceptor.Chain): Response {
        if (permits > 0) {
            while (true) {
                val waitMs: Long
                synchronized(timestamps) {
                    val now = System.currentTimeMillis()
                    while (timestamps.isNotEmpty() && now - timestamps.first() >= periodMs) {
                        timestamps.removeFirst()
                    }
                    if (timestamps.size < permits) {
                        timestamps.addLast(now)
                        waitMs = 0L
                    } else {
                        waitMs = (periodMs - (now - timestamps.first())).coerceAtLeast(1L)
                    }
                }
                if (waitMs <= 0L) break
                Thread.sleep(waitMs)
            }
        }
        return chain.proceed(chain.request())
    }
}

@JvmOverloads
fun OkHttpClient.Builder.rateLimit(
    permits: Int,
    period: Long = 1,
    unit: TimeUnit = TimeUnit.SECONDS,
): OkHttpClient.Builder = addInterceptor(RateLimitInterceptor(permits, period, unit))
