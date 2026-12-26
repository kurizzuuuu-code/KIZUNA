package eu.kanade.tachiyomi.network.interceptor

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import java.util.concurrent.TimeUnit
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

class RateLimitInterceptor(
    private val host: String?,
    private val permits: Int,
    period: Long = 1,
    unit: TimeUnit = TimeUnit.SECONDS,
) : Interceptor {

    constructor(
        permits: Int,
        period: Long = 1,
        unit: TimeUnit = TimeUnit.SECONDS,
    ) : this(null, permits, period, unit)

    private val periodMs = unit.toMillis(period).coerceAtLeast(1L)
    private val timestamps = ArrayDeque<Long>()

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (permits > 0 && (host == null || request.url.host.equals(host, ignoreCase = true))) {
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
        return chain.proceed(request)
    }
}

@JvmOverloads
fun OkHttpClient.Builder.rateLimit(
    permits: Int,
    period: Long = 1,
    unit: TimeUnit = TimeUnit.SECONDS,
): OkHttpClient.Builder = addInterceptor(RateLimitInterceptor(null, permits, period, unit))

fun OkHttpClient.Builder.rateLimit(
    permits: Int,
    period: Duration = 1.seconds,
): OkHttpClient.Builder = addInterceptor(
    RateLimitInterceptor(null, permits, period.inWholeMilliseconds.coerceAtLeast(1L), TimeUnit.MILLISECONDS)
)

@JvmOverloads
fun OkHttpClient.Builder.rateLimitHost(
    url: HttpUrl,
    permits: Int,
    period: Long = 1,
    unit: TimeUnit = TimeUnit.SECONDS,
): OkHttpClient.Builder = addInterceptor(RateLimitInterceptor(url.host, permits, period, unit))

fun OkHttpClient.Builder.rateLimitHost(
    url: HttpUrl,
    permits: Int,
    period: Duration = 1.seconds,
): OkHttpClient.Builder = addInterceptor(
    RateLimitInterceptor(url.host, permits, period.inWholeMilliseconds.coerceAtLeast(1L), TimeUnit.MILLISECONDS)
)

@JvmOverloads
fun OkHttpClient.Builder.rateLimitHost(
    url: String,
    permits: Int,
    period: Long = 1,
    unit: TimeUnit = TimeUnit.SECONDS,
): OkHttpClient.Builder = addInterceptor(
    RateLimitInterceptor(url.toHttpUrlOrNull()?.host ?: url, permits, period, unit)
)

fun OkHttpClient.Builder.rateLimitHost(
    url: String,
    permits: Int,
    period: Duration = 1.seconds,
): OkHttpClient.Builder = addInterceptor(
    RateLimitInterceptor(
        url.toHttpUrlOrNull()?.host ?: url,
        permits,
        period.inWholeMilliseconds.coerceAtLeast(1L),
        TimeUnit.MILLISECONDS
    )
)
