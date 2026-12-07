package okhttp3.brotli

import okhttp3.Interceptor
import okhttp3.Response

/**
 * Host-side stand-in for okhttp-brotli's interceptor.
 *
 * Keiyoushi extensions run `interceptor is BrotliInterceptor` checks against the default client,
 * so the class must be resolvable or ART throws NoClassDefFoundError while the source is created.
 * Kizuna never adds it to a client; responses are decoded by OkHttp's built-in gzip support.
 */
object BrotliInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response = chain.proceed(chain.request())
}
