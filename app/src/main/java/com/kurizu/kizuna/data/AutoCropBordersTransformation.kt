package com.kurizu.kizuna.data

import android.graphics.Bitmap
import android.graphics.Color
import coil.size.Size
import coil.transform.Transformation

/**
 * Smart manga border auto-cropper for Coil.
 * Scans outer rows and columns for uniform white or black scan margins and trims
 * only empty border pixels (safely capped at 18% per side so artwork is never clipped).
 */
class AutoCropBordersTransformation : Transformation {
    override val cacheKey: String = "kizuna_auto_crop_borders_v1"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val w = input.width
        val h = input.height
        if (w < 64 || h < 64) return input

        // Hardware bitmaps cannot read pixels directly; copy to ARGB_8888 if needed
        val src = if (input.config == Bitmap.Config.HARDWARE) {
            input.copy(Bitmap.Config.ARGB_8888, false) ?: return input
        } else {
            input
        }

        val maxCropX = (w * 0.18f).toInt()
        val maxCropY = (h * 0.18f).toInt()
        val stepX = (w / 40).coerceAtLeast(1)
        val stepY = (h / 40).coerceAtLeast(1)

        fun isBorderPixel(px: Int): Boolean {
            val r = Color.red(px)
            val g = Color.green(px)
            val b = Color.blue(px)
            val isWhite = r >= 238 && g >= 238 && b >= 238
            val isBlack = r <= 18 && g <= 18 && b <= 18
            return isWhite || isBlack
        }

        fun isBorderRow(y: Int): Boolean {
            var nonBorder = 0
            var total = 0
            var x = 0
            while (x < w) {
                total++
                if (!isBorderPixel(src.getPixel(x, y))) {
                    nonBorder++
                    if (nonBorder * 20 > total.coerceAtLeast(20)) return false
                }
                x += stepX
            }
            return nonBorder <= (total / 25).coerceAtLeast(1)
        }

        fun isBorderCol(x: Int, top: Int, bottom: Int): Boolean {
            var nonBorder = 0
            var total = 0
            var y = top
            while (y < bottom) {
                total++
                if (!isBorderPixel(src.getPixel(x, y))) {
                    nonBorder++
                    if (nonBorder * 20 > total.coerceAtLeast(20)) return false
                }
                y += stepY
            }
            return nonBorder <= (total / 25).coerceAtLeast(1)
        }

        var top = 0
        while (top < maxCropY && isBorderRow(top)) top += 2

        var bottom = h - 1
        while (bottom > h - 1 - maxCropY && bottom > top + 32 && isBorderRow(bottom)) bottom -= 2

        var left = 0
        while (left < maxCropX && isBorderCol(left, top, bottom)) left += 2

        var right = w - 1
        while (right > w - 1 - maxCropX && right > left + 32 && isBorderCol(right, top, bottom)) right -= 2

        val cropW = (right - left + 1).coerceAtLeast(1)
        val cropH = (bottom - top + 1).coerceAtLeast(1)

        // Only allocate cropped bitmap if we actually trimmed meaningful borders (>= 6px)
        val trimmedEnough = left >= 6 || (w - 1 - right) >= 6 || top >= 6 || (h - 1 - bottom) >= 6
        if (!trimmedEnough || cropW >= w && cropH >= h) {
            if (src !== input) src.recycle()
            return input
        }

        val cropped = runCatching { Bitmap.createBitmap(src, left, top, cropW, cropH) }.getOrNull()
        if (src !== input) src.recycle()
        return cropped ?: input
    }
}
