package com.liteplayer.app.playback

import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.naman14.androidlame.AndroidLame
import com.naman14.androidlame.LameBuilder
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.BufferedOutputStream
import java.io.File
import java.io.OutputStream
import java.nio.ByteOrder
import java.util.Locale

class ConvertException(message: String) : Exception(message)

/**
 * Video → MP3 lokal: MediaExtractor + MediaCodec (decode ke PCM) lalu LAME (encode MP3 asli).
 * Tidak ada ExoPlayer tambahan dan tidak ada data yang dikirim ke server.
 */
object Mp3Converter {
    const val FOLDER = "Lite Player"
    private val SUPPORTED_RATES = setOf(8000, 11025, 12000, 16000, 22050, 24000, 32000, 44100, 48000)

    data class AudioTrackInfo(val index: Int, val label: String)

    fun listAudioTracks(context: Context, uri: Uri): List<AudioTrackInfo> {
        val ex = MediaExtractor()
        return try {
            ex.setDataSource(context, uri, null)
            var n = 0
            (0 until ex.trackCount).mapNotNull { i ->
                val f = ex.getTrackFormat(i)
                if (f.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") != true) return@mapNotNull null
                n++
                val lang = if (f.containsKey(MediaFormat.KEY_LANGUAGE)) f.getString(MediaFormat.KEY_LANGUAGE) else null
                val langName = lang?.takeIf { it != "und" }
                    ?.let { Locale.forLanguageTag(it).getDisplayLanguage(Locale.getDefault()).replaceFirstChar { c -> c.uppercase() } }
                AudioTrackInfo(i, langName?.let { "Audio $n · $it" } ?: "Audio $n")
            }
        } catch (_: Exception) {
            emptyList()
        } finally {
            ex.release()
        }
    }

    fun cleanName(raw: String): String =
        raw.replace(Regex("""[\\/:*?"<>|]"""), "_").trim().removeSuffix(".mp3").trim().ifBlank { "Audio" }

    /** Uri file MP3 yang sudah ada dengan nama itu di Music/Lite Player (Android 10+), atau null. */
    fun existing(context: Context, name: String): Uri? {
        val file = "${cleanName(name)}.mp3"
        if (Build.VERSION.SDK_INT < 29) {
            return if (legacyFile(file).exists()) Uri.fromFile(legacyFile(file)) else null
        }
        context.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.Audio.Media._ID),
            "${MediaStore.Audio.Media.DISPLAY_NAME}=? AND ${MediaStore.Audio.Media.RELATIVE_PATH} LIKE ?",
            arrayOf(file, "Music/$FOLDER%"),
            null,
        )?.use { c ->
            if (c.moveToFirst()) return android.content.ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, c.getLong(0))
        }
        return null
    }

    private fun legacyFile(file: String) =
        File(File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), FOLDER), file)

    /** Mengembalikan Uri file hasil. Melempar ConvertException (pesan siap tampil) atau CancellationException. */
    suspend fun convert(
        context: Context,
        source: Uri,
        trackIndex: Int,
        kbps: Int,
        name: String,
        overwrite: Boolean,
        onProgress: (Float) -> Unit,
    ): Uri {
        val fileName = "${cleanName(name)}.mp3"
        if (overwrite) existing(context, name)?.let { old ->
            if (old.scheme == "file") File(old.path!!).delete() else context.contentResolver.delete(old, null, null)
        }

        val resolver = context.contentResolver
        var outUri: Uri? = null
        var outFile: File? = null
        val out: OutputStream = try {
            if (Build.VERSION.SDK_INT >= 29) {
                val values = ContentValues().apply {
                    put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Audio.Media.MIME_TYPE, "audio/mpeg")
                    put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/$FOLDER")
                    put(MediaStore.Audio.Media.IS_PENDING, 1)
                }
                outUri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                BufferedOutputStream(resolver.openOutputStream(outUri!!)!!, 64 * 1024)
            } else {
                outFile = legacyFile(fileName).also { it.parentFile?.mkdirs() }
                BufferedOutputStream(outFile.outputStream(), 64 * 1024)
            }
        } catch (e: Exception) {
            throw ConvertException("Tidak bisa membuat file di Music/Lite Player.")
        }

        var ok = false
        try {
            encode(context, source, trackIndex, kbps, out, onProgress)
            out.flush()
            ok = true
        } catch (e: ConvertException) {
            throw e
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: UnsatisfiedLinkError) {
            throw ConvertException("Encoder MP3 tidak tersedia di perangkat ini.")
        } catch (e: NoClassDefFoundError) {
            throw ConvertException("Encoder MP3 tidak tersedia di perangkat ini.")
        } catch (e: Exception) {
            throw ConvertException("Konversi gagal: ${e.message ?: "kesalahan tidak diketahui"}")
        } finally {
            runCatching { out.close() }
            if (!ok) {
                outUri?.let { runCatching { resolver.delete(it, null, null) } }
                outFile?.delete()
            }
        }

        return if (outUri != null) {
            resolver.update(outUri, ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) }, null, null)
            outUri
        } else {
            val f = outFile!!
            MediaScannerConnection.scanFile(context, arrayOf(f.absolutePath), arrayOf("audio/mpeg"), null)
            Uri.fromFile(f)
        }
    }

    private suspend fun encode(
        context: Context,
        source: Uri,
        trackIndex: Int,
        kbps: Int,
        out: OutputStream,
        onProgress: (Float) -> Unit,
    ) {
        val ex = MediaExtractor()
        var codec: MediaCodec? = null
        var lame: AndroidLame? = null
        try {
            try {
                ex.setDataSource(context, source, null)
            } catch (e: Exception) {
                throw ConvertException("File video tidak bisa dibaca.")
            }
            if (trackIndex !in 0 until ex.trackCount) throw ConvertException("Video ini tidak memiliki audio.")
            ex.selectTrack(trackIndex)
            val fmt = ex.getTrackFormat(trackIndex)
            val mime = fmt.getString(MediaFormat.KEY_MIME) ?: throw ConvertException("Format audio tidak dikenali.")
            val durationUs = if (fmt.containsKey(MediaFormat.KEY_DURATION)) fmt.getLong(MediaFormat.KEY_DURATION) else 0L

            codec = try {
                MediaCodec.createDecoderByType(mime).also {
                    it.configure(fmt, null, null, 0)
                    it.start()
                }
            } catch (e: Exception) {
                throw ConvertException("Format audio ($mime) tidak didukung oleh dekoder perangkat.")
            }

            var channels = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            var rate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var pcmFloat = false
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var wroteAny = false
            var mp3Buf = ByteArray(0)
            val ctx = currentCoroutineContext()

            while (!outputDone) {
                ctx.ensureActive()
                if (!inputDone) {
                    val ii = codec.dequeueInputBuffer(10_000)
                    if (ii >= 0) {
                        val buf = codec.getInputBuffer(ii)!!
                        val n = ex.readSampleData(buf, 0)
                        if (n < 0) {
                            codec.queueInputBuffer(ii, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(ii, 0, n, ex.sampleTime, 0)
                            ex.advance()
                        }
                    }
                }
                val oi = codec.dequeueOutputBuffer(info, 10_000)
                if (oi == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    val f = codec.outputFormat
                    channels = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    rate = f.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    pcmFloat = f.containsKey("pcm-encoding") && f.getInteger("pcm-encoding") == 4 // ENCODING_PCM_FLOAT
                } else if (oi >= 0) {
                    if (info.size > 0) {
                        val bb = codec.getOutputBuffer(oi)!!.order(ByteOrder.nativeOrder())
                        bb.position(info.offset)
                        bb.limit(info.offset + info.size)
                        val total = if (pcmFloat) info.size / 4 else info.size / 2
                        val pcm = ShortArray(total)
                        if (pcmFloat) {
                            val fb = bb.asFloatBuffer()
                            for (i in 0 until total) pcm[i] = (fb.get().coerceIn(-1f, 1f) * 32767f).toInt().toShort()
                        } else {
                            bb.asShortBuffer().get(pcm)
                        }
                        val ch = channels.coerceAtLeast(1)
                        val frames = total / ch
                        if (frames > 0) {
                            if (lame == null) {
                                val outRate = if (rate in SUPPORTED_RATES) rate else 44100
                                lame = LameBuilder()
                                    .setInSampleRate(rate)
                                    .setOutSampleRate(outRate)
                                    .setOutChannels(if (ch == 1) 1 else 2)
                                    .setOutBitrate(kbps)
                                    .build()
                            }
                            // shortcut: audio surround (>2 kanal) hanya mengambil kanal kiri-kanan depan; ganti dengan downmix bila perlu.
                            val left = ShortArray(frames) { pcm[it * ch] }
                            val right = if (ch == 1) left else ShortArray(frames) { pcm[it * ch + 1] }
                            val need = (frames * 1.25 + 7200).toInt()
                            if (mp3Buf.size < need) mp3Buf = ByteArray(need)
                            val n = lame.encode(left, right, frames, mp3Buf)
                            if (n < 0) throw ConvertException("Encoder MP3 gagal (kode $n).")
                            if (n > 0) out.write(mp3Buf, 0, n)
                            wroteAny = true
                        }
                    }
                    if (durationUs > 0) onProgress((info.presentationTimeUs.toFloat() / durationUs).coerceIn(0f, 1f))
                    codec.releaseOutputBuffer(oi, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outputDone = true
                }
            }
            if (!wroteAny || lame == null) throw ConvertException("Video ini tidak memiliki audio yang bisa dikonversi.")
            if (mp3Buf.size < 7200) mp3Buf = ByteArray(7200)
            val tail = lame.invokeFirst(listOf("flush", "lameFlush"), mp3Buf) as? Int ?: 0
            if (tail > 0) out.write(mp3Buf, 0, tail)
            onProgress(1f)
        } finally {
            lame?.invokeFirst(listOf("close"))
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            ex.release()
        }
    }

    // Nama metode pada pustaka pihak ketiga berbeda antar versi (flush / lameFlush), jadi dicari lewat refleksi.
    private fun Any.invokeFirst(names: List<String>, vararg args: Any): Any? {
        val m = javaClass.methods.firstOrNull { it.name in names && it.parameterTypes.size == args.size } ?: return null
        return runCatching { m.invoke(this, *args) }.getOrNull()
    }
}
