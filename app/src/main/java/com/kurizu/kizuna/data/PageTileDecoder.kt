package com.kurizu.kizuna.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Rect
import android.graphics.drawable.BitmapDrawable
import coil.ImageLoader
import coil.annotation.ExperimentalCoilApi
import coil.decode.DataSource
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.key.Keyer
import coil.request.Options
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * Pure geometry & tiling planner for tall webtoon / manhwa strips.
 *
 * Android GPUs enforce `GL_MAX_TEXTURE_SIZE` (4096px on older/midrange GPUs).
 * Decoding an 800x16000 strip into a single 4096-capped bitmap shrinks its width to ~200px,
 * causing severe blurriness when stretched to screen width. Slicing tall strips into
 * vertical tiles of <= 2048px keeps every tile at full native horizontal resolution
 * while staying safely under GPU texture limits.
 */
object TallImageTiling {
    const val TALL_HEIGHT_THRESHOLD = 3584
    const val ASPECT_TALL_MIN_HEIGHT = 2048
    const val ASPECT_TALL_RATIO = 2.2f
    const val MAX_TILE_HEIGHT = 2048
    const val MAX_TILE_WIDTH = 2560

    data class ImageBounds(
        val width: Int,
        val height: Int,
        val mimeType: String
    )

    data class TileSlice(
        val index: Int,
        val top: Int,
        val bottom: Int,
        val width: Int,
        val sampleSize: Int
    ) {
        val height: Int get() = (bottom - top).coerceAtLeast(1)
        val aspectRatio: Float get() = width.toFloat() / height.toFloat()
    }

    data class TilePlan(
        val source: String,
        val isDiskCacheKey: Boolean,
        val fullWidth: Int,
        val fullHeight: Int,
        val slices: List<TileSlice>
    )

    fun shouldTile(width: Int, height: Int, mimeType: String?): Boolean {
        if (width <= 0 || height <= 0) return false
        if (mimeType.equals("image/gif", ignoreCase = true)) return false
        if (height > TALL_HEIGHT_THRESHOLD) return true
        return height > ASPECT_TALL_MIN_HEIGHT &&
            (height.toFloat() / width.toFloat()) >= ASPECT_TALL_RATIO
    }

    fun computeSampleSizeForWidth(width: Int, maxWidth: Int = MAX_TILE_WIDTH): Int {
        if (width <= maxWidth || maxWidth <= 0) return 1
        var sample = 1
        while (width / (sample * 2) >= maxWidth / 2 && width / sample > maxWidth) {
            sample *= 2
        }
        return sample.coerceAtLeast(1)
    }

    fun computeSlices(
        width: Int,
        height: Int,
        maxTileHeight: Int = MAX_TILE_HEIGHT,
        maxTileWidth: Int = MAX_TILE_WIDTH
    ): List<TileSlice> {
        if (width <= 0 || height <= 0) return emptyList()
        val sampleSize = computeSampleSizeForWidth(width, maxTileWidth)
        val step = (maxTileHeight * sampleSize).coerceAtLeast(512)
        val slices = ArrayList<TileSlice>((height / step) + 1)
        var top = 0
        var index = 0
        while (top < height) {
            val bottom = (top + step).coerceAtMost(height)
            slices += TileSlice(
                index = index++,
                top = top,
                bottom = bottom,
                width = width,
                sampleSize = sampleSize
            )
            top = bottom
        }
        return slices
    }

    fun inspectFileBounds(file: File): ImageBounds? {
        if (!file.isFile || file.length() < 12L) return null
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching { BitmapFactory.decodeFile(file.absolutePath, opts) }
        if (opts.outWidth <= 0 || opts.outHeight <= 0) return null
        return ImageBounds(
            width = opts.outWidth,
            height = opts.outHeight,
            mimeType = opts.outMimeType.orEmpty()
        )
    }

    suspend fun planForLocalFile(path: String): TilePlan? = withContext(Dispatchers.IO) {
        if (path.isBlank() || path.startsWith("http") || path.startsWith("asset:")) return@withContext null
        val file = File(path)
        val bounds = inspectFileBounds(file) ?: return@withContext null
        if (!shouldTile(bounds.width, bounds.height, bounds.mimeType)) return@withContext null
        val slices = computeSlices(bounds.width, bounds.height)
        if (slices.size <= 1) return@withContext null
        TilePlan(
            source = path,
            isDiskCacheKey = false,
            fullWidth = bounds.width,
            fullHeight = bounds.height,
            slices = slices
        )
    }

    @OptIn(ExperimentalCoilApi::class)
    suspend fun planForDiskCacheKey(imageLoader: ImageLoader, diskCacheKey: String): TilePlan? =
        withContext(Dispatchers.IO) {
            if (diskCacheKey.isBlank()) return@withContext null
            val cache = imageLoader.diskCache ?: return@withContext null
            val bounds = runCatching {
                cache.openSnapshot(diskCacheKey)?.use { snapshot ->
                    inspectFileBounds(snapshot.data.toFile())
                }
            }.getOrNull() ?: return@withContext null
            if (!shouldTile(bounds.width, bounds.height, bounds.mimeType)) return@withContext null
            val slices = computeSlices(bounds.width, bounds.height)
            if (slices.size <= 1) return@withContext null
            TilePlan(
                source = diskCacheKey,
                isDiskCacheKey = true,
                fullWidth = bounds.width,
                fullHeight = bounds.height,
                slices = slices
            )
        }
}

/**
 * Coil model representing one vertical region slice of a tall webtoon/manhwa image.
 */
data class PageTileRequest(
    val source: String,
    val isDiskCacheKey: Boolean,
    val top: Int,
    val bottom: Int,
    val width: Int,
    val sampleSize: Int
)

class PageTileKeyer : Keyer<PageTileRequest> {
    override fun key(data: PageTileRequest, options: Options): String =
        "kizuna_tile:${data.source}:${data.top}:${data.bottom}:${data.sampleSize}"
}

class PageTileFetcher(
    private val context: Context,
    private val imageLoader: ImageLoader,
    private val data: PageTileRequest
) : Fetcher {

    @OptIn(ExperimentalCoilApi::class)
    override suspend fun fetch(): FetchResult {
        val bitmap = if (data.isDiskCacheKey) {
            val cache = imageLoader.diskCache
                ?: throw IOException("Image disk cache unavailable for tile.")
            cache.openSnapshot(data.source)?.use { snapshot ->
                decodeTileFromFile(snapshot.data.toFile())
            } ?: throw IOException("Cached image snapshot evicted for ${data.source}")
        } else {
            decodeTileFromFile(File(data.source))
        } ?: throw IOException("Could not decode tile [${data.top}..${data.bottom}] for ${data.source}")

        return DrawableResult(
            drawable = BitmapDrawable(context.resources, bitmap),
            isSampled = data.sampleSize > 1,
            dataSource = DataSource.DISK
        )
    }

    private fun decodeTileFromFile(file: File): Bitmap? {
        if (!file.isFile || file.length() < 12L) return null
        val rect = Rect(0, data.top, data.width, data.bottom)
        val regionBitmap = runCatching {
            @Suppress("DEPRECATION")
            val decoder = BitmapRegionDecoder.newInstance(file.absolutePath, false)
                ?: return@runCatching null
            try {
                val safeRect = Rect(
                    0,
                    data.top.coerceIn(0, decoder.height),
                    decoder.width,
                    data.bottom.coerceIn(0, decoder.height)
                )
                if (safeRect.isEmpty) return@runCatching null
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = data.sampleSize.coerceAtLeast(1)
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                decoder.decodeRegion(safeRect, opts)
            } finally {
                runCatching { decoder.recycle() }
            }
        }.getOrNull()
        if (regionBitmap != null) return regionBitmap

        // Fallback for formats BitmapRegionDecoder doesn't support (e.g., non-standard WebP/BMP)
        return runCatching {
            val opts = BitmapFactory.Options().apply {
                inSampleSize = data.sampleSize.coerceAtLeast(1)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val full = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return@runCatching null
            try {
                val s = opts.inSampleSize.coerceAtLeast(1)
                val scaledTop = (rect.top / s).coerceIn(0, full.height - 1)
                val scaledBottom = (rect.bottom / s).coerceIn(scaledTop + 1, full.height)
                Bitmap.createBitmap(full, 0, scaledTop, full.width, scaledBottom - scaledTop)
            } finally {
                full.recycle()
            }
        }.getOrNull()
    }

    class Factory(private val context: Context) : Fetcher.Factory<PageTileRequest> {
        override fun create(
            data: PageTileRequest,
            options: Options,
            imageLoader: ImageLoader
        ): Fetcher = PageTileFetcher(context.applicationContext, imageLoader, data)
    }
}
