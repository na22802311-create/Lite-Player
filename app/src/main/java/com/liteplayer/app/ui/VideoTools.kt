package com.liteplayer.app.ui

import android.app.Activity
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Rational
import android.view.PixelCopy
import android.view.SurfaceView
import android.view.TextureView
import android.view.View
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.TrackSelectionOverride
import com.liteplayer.app.R
import java.io.File
import java.util.Locale

// ---------- Screenshot ----------

/** Ambil frame video saja (tanpa kontrol Compose) dari surface PlayerView. Hasil lewat callback di main thread. */
fun captureVideoFrame(surface: View?, onResult: (Bitmap?) -> Unit) {
    when {
        surface is SurfaceView && surface.width > 0 && surface.height > 0 -> {
            val bmp = Bitmap.createBitmap(surface.width, surface.height, Bitmap.Config.ARGB_8888)
            PixelCopy.request(surface, bmp, { code ->
                onResult(if (code == PixelCopy.SUCCESS) bmp else null)
            }, Handler(Looper.getMainLooper()))
        }
        surface is TextureView && surface.isAvailable -> onResult(surface.bitmap)
        else -> onResult(null)
    }
}

/** Simpan ke galeri: Pictures/Lite Player. Mengembalikan true jika berhasil. */
fun saveScreenshot(context: Context, bmp: Bitmap, png: Boolean): Boolean = try {
    val ext = if (png) "png" else "jpg"
    val mime = if (png) "image/png" else "image/jpeg"
    val name = "LitePlayer_${System.currentTimeMillis()}.$ext"
    val format = if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
    if (Build.VERSION.SDK_INT >= 29) {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, mime)
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Lite Player")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)!!
        val ok = resolver.openOutputStream(uri)!!.use { bmp.compress(format, 95, it) }
        if (!ok) {
            resolver.delete(uri, null, null)
            false
        } else {
            resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
            true
        }
    } else {
        // Android 8–9: tulis file langsung (butuh izin WRITE_EXTERNAL_STORAGE) lalu pindai ke galeri.
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Lite Player")
        dir.mkdirs()
        val file = File(dir, name)
        val ok = file.outputStream().use { bmp.compress(format, 95, it) }
        if (ok) MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf(mime), null)
        ok
    }
} catch (_: Exception) {
    false
}

// ---------- Picture-in-Picture ----------

const val ACTION_PIP_TOGGLE = "com.liteplayer.app.PIP_TOGGLE"

fun pipParams(context: Context, isPlaying: Boolean, width: Int, height: Int): PictureInPictureParams {
    val intent = PendingIntent.getBroadcast(
        context, 0,
        Intent(ACTION_PIP_TOGGLE).setPackage(context.packageName),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
    val label = if (isPlaying) "Jeda" else "Putar"
    val action = RemoteAction(
        Icon.createWithResource(
            context,
            if (isPlaying) R.drawable.ic_pip_pause else R.drawable.ic_pip_play,
        ),
        label, label, intent,
    )
    val b = PictureInPictureParams.Builder().setActions(listOf(action))
    // Rasio yang diizinkan Android: 1:2.39 sampai 2.39:1.
    if (width > 0 && height > 0) {
        val r = width.toFloat() / height
        if (r in 0.42f..2.39f) b.setAspectRatio(Rational(width, height))
    }
    return b.build()
}

fun enterPip(activity: Activity, params: PictureInPictureParams) {
    try {
        activity.enterPictureInPictureMode(params)
    } catch (_: Exception) {
        // Perangkat/ROM tidak mengizinkan PiP: abaikan.
    }
}

// ---------- Jalur audio ----------

private data class AudioOption(val group: Tracks.Group, val index: Int, val name: String, val selected: Boolean)

private fun audioOptions(tracks: Tracks): List<AudioOption> {
    val out = ArrayList<AudioOption>()
    var n = 0
    for (g in tracks.groups) {
        if (g.type != C.TRACK_TYPE_AUDIO) continue
        for (i in 0 until g.length) {
            if (!g.isTrackSupported(i)) continue
            n++
            val f = g.getTrackFormat(i)
            val lang = f.language?.takeIf { it != "und" }
                ?.let { Locale.forLanguageTag(it).getDisplayLanguage(Locale.getDefault()).replaceFirstChar { c -> c.uppercase() } }
            val name = listOfNotNull(f.label, lang).distinct().joinToString(" · ").ifBlank { "Audio $n" }
            val ch = f.channelCount.takeIf { it > 0 }?.let { " ($it ch)" }.orEmpty()
            out += AudioOption(g, i, name + ch, g.isTrackSelected(i))
        }
    }
    return out
}

/** Pilihan audio asli dari file video (Media3 TrackSelection). Mengganti jalur tidak mengubah posisi. */
@Composable
fun AudioTrackDialog(controller: Player?, onDismiss: () -> Unit) {
    var tracks by remember { mutableStateOf(controller?.currentTracks ?: Tracks.EMPTY) }
    DisposableEffect(controller) {
        val l = object : Player.Listener {
            override fun onTracksChanged(t: Tracks) {
                tracks = t
            }
        }
        controller?.addListener(l)
        onDispose { controller?.removeListener(l) }
    }
    val options = audioOptions(tracks)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Jalur audio") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                when {
                    options.isEmpty() -> Text("Video ini tidak memiliki jalur audio.")
                    options.size == 1 -> {
                        Text("Video ini hanya memiliki satu jalur audio:")
                        Text(options[0].name, style = MaterialTheme.typography.titleSmall)
                    }
                    else -> options.forEach { o ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    controller?.let { c ->
                                        c.trackSelectionParameters = c.trackSelectionParameters.buildUpon()
                                            .setOverrideForType(TrackSelectionOverride(o.group.mediaTrackGroup, o.index))
                                            .build()
                                    }
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = o.selected, onClick = null)
                            Text(o.name, modifier = Modifier.padding(start = 12.dp))
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Tutup") } },
    )
}
