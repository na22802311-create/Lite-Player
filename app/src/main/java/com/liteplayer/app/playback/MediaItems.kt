package com.liteplayer.app.playback

import android.content.ContentUris
import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.liteplayer.app.data.Track
import com.liteplayer.app.data.VideoItem

/** Pembuat MediaItem. Data tambahan disimpan di extras agar ikut melewati IPC controller → session. */
object MediaItems {
    const val KEY_IS_VIDEO = "isVideo"
    const val KEY_ALBUM_ID = "albumId"
    const val KEY_SUB_URI = "subUri"
    const val KEY_SUB_MIME = "subMime"

    const val PREFIX_AUDIO = "a:"
    const val PREFIX_VIDEO = "v:"

    private val albumArtBase: Uri = Uri.parse("content://media/external/audio/albumart")

    fun fromTrack(t: Track): MediaItem {
        val extras = Bundle().apply {
            putBoolean(KEY_IS_VIDEO, false)
            putLong(KEY_ALBUM_ID, t.albumId)
        }
        val metadata = MediaMetadata.Builder()
            .setTitle(t.title)
            .setArtist(t.artist)
            .setAlbumTitle(t.album)
            .setArtworkUri(ContentUris.withAppendedId(albumArtBase, t.albumId))
            .setIsPlayable(true)
            .setExtras(extras)
            .build()
        return MediaItem.Builder()
            .setMediaId(PREFIX_AUDIO + t.id)
            .setUri(t.uri)
            .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(t.uri).build())
            .setMediaMetadata(metadata)
            .build()
    }

    fun fromVideo(v: VideoItem, subtitleUri: Uri? = null, subtitleMime: String? = null): MediaItem {
        val extras = Bundle().apply {
            putBoolean(KEY_IS_VIDEO, true)
            if (subtitleUri != null) {
                putString(KEY_SUB_URI, subtitleUri.toString())
                putString(KEY_SUB_MIME, subtitleMime)
            }
        }
        val metadata = MediaMetadata.Builder()
            .setTitle(v.title)
            .setIsPlayable(true)
            .setExtras(extras)
            .build()
        return MediaItem.Builder()
            .setMediaId(PREFIX_VIDEO + v.id)
            .setUri(v.uri)
            .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(v.uri).build())
            .setMediaMetadata(metadata)
            .build()
    }

    fun isVideo(item: MediaItem?): Boolean =
        item?.mediaMetadata?.extras?.getBoolean(KEY_IS_VIDEO, false) ?: false

    fun audioId(item: MediaItem?): Long? =
        item?.mediaId?.takeIf { it.startsWith(PREFIX_AUDIO) }?.removePrefix(PREFIX_AUDIO)?.toLongOrNull()

    fun videoId(item: MediaItem?): Long? =
        item?.mediaId?.takeIf { it.startsWith(PREFIX_VIDEO) }?.removePrefix(PREFIX_VIDEO)?.toLongOrNull()
}
