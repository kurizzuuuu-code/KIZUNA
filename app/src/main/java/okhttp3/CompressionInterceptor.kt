package okhttp3

import okhttp3.Interceptor
import okhttp3.Response

class CompressionInterceptor(
    private val algorithms: Array<DecompressionAlgorithm> = emptyArray(),
) : Interceptor {
    interface DecompressionAlgorithm

    override fun intercept(chain: Interceptor.Chain): Response = chain.proceed(chain.request())
}