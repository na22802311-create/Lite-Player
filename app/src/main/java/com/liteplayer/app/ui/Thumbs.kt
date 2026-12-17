package com.liteplayer.app.ui

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/** Pemuat gambar kecil (album art & thumbnail video) dengan cache memori terbatas agar RAM tetap rendah. */
object Thumbs {

    private val cache = object : LruCache<String, Bitmap>(
        (Runtime.getRuntime().maxMemory() / 16L).toInt().coerceAtLeast(2 * 1024 * 1024)
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    // Batasi decoding paralel agar scroll daftar tetap mulus dan RAM stabil.
    private val gate = Semaphore(3)

    private val albumArtBase: Uri = Uri.parse("content://media/external/audio/albumart")

    suspend fun audioArt(context: Context, trackUri: Uri, albumId: Long, px: Int): Bitmap? {
        val key = "a:$trackUri:$px"
        cache.get(key)?.let { return it }
        val bmp = gate.withPermit { withContext(Dispatchers.IO) {
            try {
                if (Build.VERSION.SDK_INT >= 29) {
                    context.contentResolver.loadThumbnail(trackUri, Size(px, px), null)
                } else {
                    val art = ContentUris.withAppendedId(albumArtBase, albumId)
                    decodeSampled(context, art, px)
                }
            } catch (_: Exception) {
                null
            }
        } }
        if (bmp != null) cache.put(key, bmp)
        return bmp
    }

    @Suppress("DEPRECATION")
    suspend fun videoThumb(context: Context, videoUri: Uri, videoId: Long, px: Int): Bitmap? {
        val key = "v:$videoUri:$px"
        cache.get(key)?.let { return it }
        val bmp = gate.withPermit { withContext(Dispatchers.IO) {
            try {
                if (Build.VERSION.SDK_INT >= 29) {
                    context.contentResolver.loadThumbnail(videoUri, Size(px, px), null)
                } else {
                    MediaStore.Video.Thumbnails.getThumbnail(
                        context.contentResolver, videoId, MediaStore.Video.Thumbnails.MINI_KIND, null
                    )
                }
            } catch (_: Exception) {
                null
            }
        } }
        if (bmp != null) cache.put(key, bmp)
        return bmp
    }

    private fun decodeSampled(context: Context, uri: Uri, px: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= px && bounds.outHeight / (sample * 2) >= px) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
    }
}

@Composable
fun rememberAudioArt(trackUri: Uri?, albumId: Long, px: Int): State<ImageBitmap?> {
    val context = LocalContext.current.applicationContext
    return produceState<ImageBitmap?>(initialValue = null, trackUri, albumId, px) {
        value = if (trackUri == null) null else Thumbs.audioArt(context, trackUri, albumId, px)?.asImageBitmap()
    }
}

@Composable
fun rememberVideoThumb(videoUri: Uri?, videoId: Long, px: Int): State<ImageBitmap?> {
    val context = LocalContext.current.applicationContext
    return produceState<ImageBitmap?>(initialValue = null, videoUri, videoId, px) {
        value = if (videoUri == null) null else Thumbs.videoThumb(context, videoUri, videoId, px)?.asImageBitmap()
    }
}
