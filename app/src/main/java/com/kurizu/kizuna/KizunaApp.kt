package com.kurizu.kizuna

import android.app.Application
import android.os.Build
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.kurizu.kizuna.data.ImageHeaders
import com.kurizu.kizuna.data.PageTileFetcher
import com.kurizu.kizuna.data.PageTileKeyer
import eu.kanade.tachiyomi.ExtensionHost
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class KizunaApp : Application(), ImageLoaderFactory {
    override fun onCreate() {
        super.onCreate()
        ImageHeaders.init(this)
        ExtensionHost.init(this)
    }

    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .components {
            add(PageTileKeyer())
            add(PageTileFetcher.Factory(this@KizunaApp))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                add(ImageDecoderDecoder.Factory())
            } else {
                add(GifDecoder.Factory())
            }
        }
        .okHttpClient {
            val defaultAccept = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                "image/avif,image/webp,image/apng,image/*,*/*;q=0.8"
            } else {
                // Android < 12 lacks native AVIF decoding; advertising image/avif makes CDNs
                // (Cloudflare Polish, Imgix, BunnyCDN) serve undecodable AVIF responses.
                "image/webp,image/apng,image/*,*/*;q=0.8"
            }
            OkHttpClient.Builder()
                .cookieJar(ExtensionHost.network.cookieJar)
                .addInterceptor { chain ->
                    val request = chain.request()
                    val extra = ImageHeaders.headersFor(request.url.toString())
                    val builder = request.newBuilder()
                    extra.forEach { (name, value) ->
                        builder.header(name, value)
                    }
                    if (request.header("User-Agent") == null && !extra.containsKey("user-agent")) {
                        builder.header("User-Agent", ExtensionHost.network.defaultUserAgentProvider())
                    }
                    if (request.header("Accept") == null && !extra.containsKey("accept")) {
                        builder.header("Accept", defaultAccept)
                    }
                    chain.proceed(builder.build())
                }
                .connectionPool(okhttp3.ConnectionPool(10, 5, TimeUnit.MINUTES))
                .retryOnConnectionFailure(true)
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .build()
        }
        .allowHardware(true)
        .crossfade(180)
        .memoryCache {
            MemoryCache.Builder(this)
                .maxSizePercent(0.22)
                .build()
        }
        .diskCache {
            DiskCache.Builder()
                .directory(cacheDir.resolve("image_cache"))
                .maxSizeBytes(160L * 1024 * 1024)
                .build()
        }
        .build()

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_RUNNING_LOW) {
            runCatching { coil.Coil.imageLoader(this).memoryCache?.clear() }
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        runCatching { coil.Coil.imageLoader(this).memoryCache?.clear() }
    }
}
