package tachiyomi.decoder

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Rect
import java.io.InputStream

/**
 * Host implementation of the `tachiyomi.decoder.ImageDecoder` library used by some extensions
 * (e.g. long-strip splitters) to inspect and crop page images without loading everything at once.
 *
 * The real library also handles animated GIF/APNG/WebP. Extensions that split long strips only
 * need a region decode, so this falls back to a full bitmap for formats the platform region
 * decoder doesn't understand.
 */
class ImageDecoder private constructor(
    private val regionDecoder: BitmapRegionDecoder?,
    private val fullBitmap: Bitmap?,
    val width: Int,
    val height: Int,
) {

    private var recycled = false

    fun decode(region: Rect = Rect(0, 0, width, height), sampleSize: Int = 1): Bitmap? {
        if (recycled) return null
        val safeRegion = Rect(region).apply {
            if (right > width) right = width
            if (bottom > height) bottom = height
            if (left < 0) left = 0
            if (top < 0) top = 0
        }
        if (safeRegion.isEmpty) return null

        regionDecoder?.let { decoder ->
            return runCatching {
                val options = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize.coerceAtLeast(1)
                }
                decoder.decodeRegion(safeRegion, options)
            }.getOrNull()
        }

        val bitmap = fullBitmap ?: return null
        return runCatching {
            Bitmap.createBitmap(
                bitmap,
                safeRegion.left,
                safeRegion.top,
                safeRegion.width(),
                safeRegion.height(),
            )
        }.getOrNull()
    }

    fun recycle() {
        if (recycled) return
        recycled = true
        runCatching { regionDecoder?.recycle() }
        runCatching { fullBitmap?.recycle() }
    }

    companion object {
        fun newInstance(
            stream: InputStream,
            cropBorders: Boolean = false,
            displayProfile: ByteArray? = null,
        ): ImageDecoder? {
            val bytes = runCatching { stream.use { it.readBytes() } }.getOrNull() ?: return null
            if (bytes.isEmpty()) return null

            val region = runCatching {
                BitmapRegionDecoder.newInstance(bytes, 0, bytes.size, false)
            }.getOrNull()
            if (region != null) {
                return ImageDecoder(region, null, region.width, region.height)
            }

            val bitmap = runCatching {
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }.getOrNull() ?: return null
            return ImageDecoder(null, bitmap, bitmap.width, bitmap.height)
        }
    }
}
