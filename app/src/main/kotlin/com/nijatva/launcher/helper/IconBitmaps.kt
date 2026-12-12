package com.nijatva.launcher.helper

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import com.nijatva.launcher.data.AppEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Icons as bitmaps, converted once and kept.
 *
 * A `Drawable` has to be drawn into a bitmap before Compose can show it, and doing that for
 * every tile during composition is what makes a drawer stutter on first open. This converts
 * them ahead of time on an IO thread and hands back the same bitmap afterwards.
 *
 * The key includes the pixel size, so the home grid at 56dp and the drawer at 48dp keep
 * their own copies instead of rescaling one.
 */
object IconBitmaps {

    private val cache = HashMap<String, ImageBitmap>()

    private fun key(entry: AppEntry, px: Int) = "${entry.key}@$px"

    /** The bitmap if it has already been converted, otherwise null. */
    fun peek(entry: AppEntry, px: Int): ImageBitmap? = cache[key(entry, px)]

    /** Converts now, on the calling thread, and caches the result. */
    fun load(entry: AppEntry, px: Int): ImageBitmap? {
        val id = key(entry, px)
        cache[id]?.let { return it }
        val bitmap = runCatching {
            entry.icon?.toBitmap(width = px, height = px)?.asImageBitmap()
        }.getOrNull() ?: return null
        cache[id] = bitmap
        return bitmap
    }

    /**
     * Warms the cache for a whole list, off the main thread.
     *
     * Cancelled by the caller when the list changes, which is what keeps a fast scroll from
     * queueing conversions nobody will look at.
     */
    suspend fun preload(entries: List<AppEntry>, px: Int) = withContext(Dispatchers.Default) {
        for (entry in entries) {
            if (peek(entry, px) == null) load(entry, px)
        }
    }

    /** Drops everything, for a theme or icon-pack change. */
    fun clear() = cache.clear()
}
