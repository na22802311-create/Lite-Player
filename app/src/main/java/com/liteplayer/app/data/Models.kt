package com.liteplayer.app.data

import android.net.Uri

data class Track(
    val id: Long,
    val uri: Uri,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val dateAdded: Long,
    /** Folder relatif tempat file berada, mis. "Music/arap". Kosong = root penyimpanan. */
    val folder: String = "",
    /** Nama file lengkap dengan ekstensi, dipakai untuk mencocokkan file yang dibuka dari aplikasi lain. */
    val fileName: String = "",
    val sizeBytes: Long = 0L,
)

data class VideoItem(
    val id: Long,
    val uri: Uri,
    val title: String,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val dateAdded: Long,
    /** ID folder (bucket) MediaStore; video sefolder membentuk satu antrean putar. */
    val bucketId: Long = 0L,
    val folder: String = "",
)

data class Playlist(
    val id: String,
    val name: String,
    val trackIds: List<Long>,
)
