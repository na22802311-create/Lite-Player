package com.liteplayer.app.data

import android.content.ContentUris
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Ekstensi musik yang umum dipakai. */
private val MusicExtensions = listOf("mp3")

/** Folder yang berisi audio non-musik: voice note, rekaman, nada dering, data aplikasi/game. */
private val ExcludedFolders = listOf(
    "WhatsApp", "Voice Notes", "Recordings", "Recorder", "Call", "Ringtones",
    "Notifications", "Alarms", "Android/data", "Android/media", "Sounds",
)


/** Membaca file audio dan video perangkat lewat MediaStore. */
class MediaRepository(private val context: Context) {

    suspend fun loadTracks(minDurationMs: Long = 0L): List<Track> = withContext(Dispatchers.IO) {
        val collection = if (Build.VERSION.SDK_INT >= 29) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }
        @Suppress("DEPRECATION")
        val pathColumn = if (Build.VERSION.SDK_INT >= 29) MediaStore.Audio.Media.RELATIVE_PATH else MediaStore.Audio.Media.DATA
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.SIZE,
            pathColumn,
        )
        // Semua folder dan subfolder ikut terbaca (MediaStore bersifat rekursif), tetapi hanya format musik
        // umum, bukan semua file audio (voice note, rekaman, nada dering, efek suara game).
        val extClause = MusicExtensions.joinToString(" OR ") { "${MediaStore.Audio.Media.DISPLAY_NAME} LIKE ?" }
        // IS NULL: file di root penyimpanan bisa tidak punya path; jangan ikut tersaring.
        val pathClause = ExcludedFolders.joinToString(" AND ") { "($pathColumn IS NULL OR $pathColumn NOT LIKE ?)" }
        // Kolom flag bisa NULL pada file yang belum selesai dipindai; NULL dianggap bukan nada dering/alarm.
        val selection = "(${MediaStore.Audio.Media.IS_RINGTONE} IS NULL OR ${MediaStore.Audio.Media.IS_RINGTONE} = 0) AND " +
            "(${MediaStore.Audio.Media.IS_ALARM} IS NULL OR ${MediaStore.Audio.Media.IS_ALARM} = 0) AND " +
            "(${MediaStore.Audio.Media.IS_NOTIFICATION} IS NULL OR ${MediaStore.Audio.Media.IS_NOTIFICATION} = 0) AND " +
            "${MediaStore.Audio.Media.DURATION} >= $minDurationMs AND " +
            "(${MediaStore.Audio.Media.MIME_TYPE} = 'audio/mpeg' OR ${MediaStore.Audio.Media.MIME_TYPE} IS NULL) AND " +
            "($extClause) AND ($pathClause)"
        val selectionArgs = (MusicExtensions.map { "%.$it" } + ExcludedFolders.map { "%$it%" }).toTypedArray()
        val order = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

        val result = ArrayList<Track>()
        try {
            context.contentResolver.query(collection, projection, selection, selectionArgs, order)?.use { c ->
                val idCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val dateCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val pathCol = c.getColumnIndexOrThrow(pathColumn)
                val nameCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                val sizeCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                while (c.moveToNext()) {
                    val id = c.getLong(idCol)
                    val rawPath = c.getString(pathCol).orEmpty()
                    val folder = if (Build.VERSION.SDK_INT >= 29) {
                        rawPath.trim('/')
                    } else {
                        rawPath.substringBeforeLast('/', "").removePrefix("/storage/emulated/0").trim('/')
                    }
                    result += Track(
                        id = id,
                        uri = ContentUris.withAppendedId(collection, id),
                        title = c.getString(titleCol).cleanOr("Tanpa judul"),
                        artist = c.getString(artistCol).cleanOr("Artis tidak dikenal"),
                        album = c.getString(albumCol).cleanOr("Album tidak dikenal"),
                        albumId = c.getLong(albumIdCol),
                        durationMs = c.getLong(durCol),
                        dateAdded = c.getLong(dateCol),
                        folder = folder,
                        fileName = c.getString(nameCol).orEmpty(),
                        sizeBytes = c.getLong(sizeCol),
                    )
                }
            }
        } catch (_: SecurityException) {
            // Izin belum diberikan: kembalikan daftar kosong.
        }
        result
    }

    suspend fun loadVideos(): List<VideoItem> = withContext(Dispatchers.IO) {
        val collection = if (Build.VERSION.SDK_INT >= 29) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DATE_ADDED,
            MediaStore.Video.Media.BUCKET_ID,
            MediaStore.Video.Media.BUCKET_DISPLAY_NAME,
        )
        val order = "${MediaStore.Video.Media.DATE_ADDED} DESC"

        val result = ArrayList<VideoItem>()
        try {
            context.contentResolver.query(collection, projection, null, null, order)?.use { c ->
                val idCol = c.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val durCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val wCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
                val hCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
                val sizeCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val dateCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
                val bucketCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_ID)
                val bucketNameCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                while (c.moveToNext()) {
                    val id = c.getLong(idCol)
                    result += VideoItem(
                        id = id,
                        uri = ContentUris.withAppendedId(collection, id),
                        title = c.getString(nameCol).orEmpty().substringBeforeLast('.').ifBlank { "Video" },
                        durationMs = c.getLong(durCol),
                        width = c.getInt(wCol),
                        height = c.getInt(hCol),
                        sizeBytes = c.getLong(sizeCol),
                        dateAdded = c.getLong(dateCol),
                        bucketId = c.getLong(bucketCol),
                        folder = c.getString(bucketNameCol).orEmpty().ifBlank { "Video" },
                    )
                }
            }
        } catch (_: SecurityException) {
            // Izin belum diberikan.
        }
        result
    }

    private fun String?.cleanOr(fallback: String): String {
        val v = this?.trim().orEmpty()
        return if (v.isEmpty() || v == "<unknown>") fallback else v
    }
}
