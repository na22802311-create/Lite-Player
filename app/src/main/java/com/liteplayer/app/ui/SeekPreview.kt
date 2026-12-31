package com.liteplayer.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Cuplikan frame untuk preview timeline. Satu retriever per video, cache LRU per blok 2 detik
 * (maks 24 frame kecil ≈ 3,5 MB) sehingga menggeser bolak-balik tidak men-decode ulang.
 * Dekode berjalan di thread IO dan terpisah dari ExoPlayer, jadi pemutaran tidak tersendat.
 */
class FramePreview(context: Context, uri: Uri) {
    private val lock = Any()
    private val cache = LruCache<Long, Bitmap>(24)
    private var released = false
    private val retriever: MediaMetadataRetriever? = try {
        MediaMetadataRetriever().apply { setDataSource(context.applicationContext, uri) }
    } catch (_: Exception) {
        null
    }

    suspend fun frameAt(posMs: Long): Bitmap? = withContext(Dispatchers.IO) {
        val bucket = posMs / 2000
        cache.get(bucket)?.let { return@withContext it }
        synchronized(lock) {
            if (released) return@synchronized null
            val r = retriever ?: return@synchronized null
            try {
                val us = bucket * 2_000_000L
                val bmp = if (Build.VERSION.SDK_INT >= 27) {
                    r.getScaledFrameAtTime(us, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, W, H)
                } else {
                    r.getFrameAtTime(us, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)?.let { Bitmap.createScaledBitmap(it, W, H, true) }
                }
                bmp?.also { cache.put(bucket, it) }
            } catch (_: Exception) {
                null
            }
        }
    }

    fun release() {
        // Di thread lain agar UI tidak menunggu dekode yang sedang berjalan.
        Thread {
            synchronized(lock) {
                released = true
                runCatching { retriever?.release() }
                cache.evictAll()
            }
        }.start()
    }

    private companion object {
        const val W = 256
        const val H = 144
    }
}
