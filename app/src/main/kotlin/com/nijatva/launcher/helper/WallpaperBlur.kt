package com.nijatva.launcher.helper

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import android.annotation.SuppressLint

/**
 * The wallpaper, blurred.
 *
 * A launcher window is transparent, so the wallpaper behind it belongs to the system and
 * cannot be blurred in place. This reads the same wallpaper through [WallpaperManager] —
 * no permission needed — shrinks it, blurs the small copy, and lets Compose scale it back.
 *
 * Blurring a 1/8 copy is what makes this cheap: a full-size blur takes about a second on a
 * mid-range phone, this takes tens of milliseconds.
 */
object WallpaperBlur {

    private const val SCALE = 8

    private var cached: ImageBitmap? = null
    private var cachedRadius: Int = -1

    fun clear() {
        cached = null
        cachedRadius = -1
    }

    /**
     * The blurred wallpaper, or null when the device has none we can read.
     *
     * WallpaperManager.getDrawable is documented as needing MANAGE_EXTERNAL_STORAGE, which a
     * launcher must not ask for. The call is wrapped in runCatching and returns null when the
     * platform refuses it, so the home screen simply falls back to a flat surface.
     */
    @SuppressLint("MissingPermission")
    fun bitmap(context: Context, radius: Int): ImageBitmap? {
        if (cached != null && cachedRadius == radius) return cached

        val source = runCatching { WallpaperManager.getInstance(context).drawable }.getOrNull()
            ?: return null
        val width = source.intrinsicWidth
        val height = source.intrinsicHeight
        if (width <= 0 || height <= 0) return null

        val full = runCatching {
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
                val canvas = Canvas(it)
                source.setBounds(0, 0, width, height)
                source.draw(canvas)
            }
        }.getOrNull() ?: return null

        val smallWidth = (width / SCALE).coerceAtLeast(1)
        val smallHeight = (height / SCALE).coerceAtLeast(1)
        val small = Bitmap.createBitmap(smallWidth, smallHeight, Bitmap.Config.ARGB_8888)
        Canvas(small).drawBitmap(full, null, Rect(0, 0, smallWidth, smallHeight), null)
        full.recycle()

        val image = stackBlur(small, radius.coerceIn(1, 25)).asImageBitmap()
        small.recycle()
        cached = image
        cachedRadius = radius
        return image
    }

    /** Three passes of a moving box: close enough to a gaussian at this scale, far cheaper. */
    private fun stackBlur(source: Bitmap, radius: Int): Bitmap {
        val width = source.width
        val height = source.height
        val pixels = IntArray(width * height)
        source.getPixels(pixels, 0, width, 0, 0, width, height)

        boxBlurHorizontal(pixels, width, height, radius)
        boxBlurVertical(pixels, width, height, radius)

        val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, width, 0, 0, width, height)
        return out
    }

    private fun boxBlurHorizontal(pixels: IntArray, width: Int, height: Int, radius: Int) {
        val divisor = radius * 2 + 1
        val row = IntArray(width)
        for (y in 0 until height) {
            val base = y * width
            for (x in 0 until width) row[x] = pixels[base + x]

            var r = 0
            var g = 0
            var b = 0
            for (i in -radius..radius) {
                val c = row[i.coerceIn(0, width - 1)]
                r += (c shr 16) and 0xFF
                g += (c shr 8) and 0xFF
                b += c and 0xFF
            }
            for (x in 0 until width) {
                pixels[base + x] = (0xFF shl 24) or
                    ((r / divisor) shl 16) or ((g / divisor) shl 8) or (b / divisor)
                val out = row[(x - radius).coerceIn(0, width - 1)]
                val into = row[(x + radius + 1).coerceIn(0, width - 1)]
                r += ((into shr 16) and 0xFF) - ((out shr 16) and 0xFF)
                g += ((into shr 8) and 0xFF) - ((out shr 8) and 0xFF)
                b += (into and 0xFF) - (out and 0xFF)
            }
        }
    }

    private fun boxBlurVertical(pixels: IntArray, width: Int, height: Int, radius: Int) {
        val divisor = radius * 2 + 1
        val column = IntArray(height)
        for (x in 0 until width) {
            for (y in 0 until height) column[y] = pixels[y * width + x]

            var r = 0
            var g = 0
            var b = 0
            for (i in -radius..radius) {
                val c = column[i.coerceIn(0, height - 1)]
                r += (c shr 16) and 0xFF
                g += (c shr 8) and 0xFF
                b += c and 0xFF
            }
            for (y in 0 until height) {
                pixels[y * width + x] = (0xFF shl 24) or
                    ((r / divisor) shl 16) or ((g / divisor) shl 8) or (b / divisor)
                val out = column[(y - radius).coerceIn(0, height - 1)]
                val into = column[(y + radius + 1).coerceIn(0, height - 1)]
                r += ((into shr 16) and 0xFF) - ((out shr 16) and 0xFF)
                g += ((into shr 8) and 0xFF) - ((out shr 8) and 0xFF)
                b += (into and 0xFF) - (out and 0xFF)
            }
        }
    }
}
