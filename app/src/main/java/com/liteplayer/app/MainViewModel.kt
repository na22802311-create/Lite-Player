package com.liteplayer.app

import android.app.Application
import android.content.ComponentName
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.liteplayer.app.data.Playlist
import com.liteplayer.app.data.ThemeMode
import com.liteplayer.app.data.Track
import com.liteplayer.app.data.VideoItem
import com.liteplayer.app.playback.MediaItems
import com.liteplayer.app.playback.PlaybackService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Ringkasan status pemutar yang dibaca UI. */
data class PlayerUi(
    val hasItem: Boolean = false,
    val isPlaying: Boolean = false,
    val mediaId: String? = null,
    val title: String = "",
    val artist: String = "",
    val albumId: Long = 0L,
    val trackUri: Uri? = null,
    val isVideo: Boolean = false,
    val shuffle: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val speed: Float = 1f,
    val hasNext: Boolean = false,
    val hasPrevious: Boolean = false,
    val hasSubtitles: Boolean = false,
    val subtitlesEnabled: Boolean = true,
    val currentIndex: Int = 0,
)

data class QueueItem(val index: Int, val title: String, val artist: String)

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val lite = app as LiteApp
    private val settings = lite.settings
    private val repository = lite.mediaRepository

    // ---------- Library ----------
    private val _tracks = MutableStateFlow<List<Track>>(emptyList())
    val hiddenFolders: StateFlow<Set<String>> =
        settings.hiddenFolders.stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    /** Lagu dari semua folder kecuali yang disembunyikan pengguna. */
    val tracks: StateFlow<List<Track>> = combine(_tracks, hiddenFolders) { all, hidden ->
        if (hidden.isEmpty()) all else all.filter { it.folder !in hidden }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun hideFolder(folder: String) {
        viewModelScope.launch { settings.hideFolder(folder) }
    }

    fun unhideFolder(folder: String) {
        viewModelScope.launch { settings.unhideFolder(folder) }
    }

    private val _videos = MutableStateFlow<List<VideoItem>>(emptyList())
    val videos: StateFlow<List<VideoItem>> = _videos.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    // ---------- Settings & data pengguna ----------
    val themeMode: StateFlow<String> =
        settings.themeMode.stateIn(viewModelScope, SharingStarted.Eagerly, ThemeMode.SYSTEM)
    val fadeSeconds: StateFlow<Long> =
        settings.fadeSeconds.stateIn(viewModelScope, SharingStarted.Eagerly, 10L)
    val language: StateFlow<String> =
        settings.language.stateIn(viewModelScope, SharingStarted.Eagerly, "system")
    val minSongSeconds: StateFlow<Long> =
        settings.minSongSeconds.stateIn(viewModelScope, SharingStarted.Eagerly, 120L)
    val screenshotPng: StateFlow<Boolean> =
        settings.screenshotPng.stateIn(viewModelScope, SharingStarted.Eagerly, true)

    fun setScreenshotPng(value: Boolean) {
        viewModelScope.launch { settings.setScreenshotPng(value) }
    }

    // ---------- Video → MP3 ----------
    sealed interface Mp3State {
        data object Idle : Mp3State
        data class Running(val progress: Float, val name: String) : Mp3State
        data class Done(val uri: Uri, val name: String) : Mp3State
        data class Failed(val message: String) : Mp3State
    }

    private val _mp3 = MutableStateFlow<Mp3State>(Mp3State.Idle)
    val mp3: StateFlow<Mp3State> = _mp3.asStateFlow()
    private var mp3Job: kotlinx.coroutines.Job? = null

    /** Berjalan di viewModelScope: tetap lanjut saat sheet ditutup atau layar berputar. Tidak menyentuh player. */
    fun startMp3(source: Uri, trackIndex: Int, kbps: Int, name: String, overwrite: Boolean) {
        if (mp3Job?.isActive == true) return
        val clean = com.liteplayer.app.playback.Mp3Converter.cleanName(name)
        _mp3.value = Mp3State.Running(0f, clean)
        mp3Job = viewModelScope.launch {
            try {
                val uri = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                    com.liteplayer.app.playback.Mp3Converter.convert(
                        getApplication(), source, trackIndex, kbps, clean, overwrite,
                    ) { p -> _mp3.value = Mp3State.Running(p, clean) }
                }
                _mp3.value = Mp3State.Done(uri, "$clean.mp3")
            } catch (e: kotlinx.coroutines.CancellationException) {
                _mp3.value = Mp3State.Idle
                throw e
            } catch (e: com.liteplayer.app.playback.ConvertException) {
                _mp3.value = Mp3State.Failed(e.message ?: "Konversi gagal.")
            } catch (e: Exception) {
                _mp3.value = Mp3State.Failed("Konversi gagal: ${e.message}")
            }
        }
    }

    fun cancelMp3() {
        mp3Job?.cancel()
    }

    fun resetMp3() {
        if (mp3Job?.isActive != true) _mp3.value = Mp3State.Idle
    }

    /** true saat Activity berada dalam jendela Picture-in-Picture. */
    val inPip = MutableStateFlow(false)

    val rememberVideo: StateFlow<Boolean> =
        settings.rememberVideoPosition.stateIn(viewModelScope, SharingStarted.Eagerly, true)
    val favorites: StateFlow<Set<Long>> =
        settings.favorites.stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())
    val playlists: StateFlow<List<Playlist>> =
        settings.playlists.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val videoPositions: StateFlow<Map<Long, Long>> =
        settings.videoPositions.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())
    val eqEnabled: StateFlow<Boolean> =
        settings.eqEnabled.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    // ---------- Player ----------
    private val _player = MutableStateFlow(PlayerUi())
    val player: StateFlow<PlayerUi> = _player.asStateFlow()

    private val _controller = MutableStateFlow<MediaController?>(null)
    val controller: StateFlow<MediaController?> = _controller.asStateFlow()

    private var externalVideo: VideoItem? = null
    private var pendingExternal: Pair<Uri, String?>? = null

    /** Menjadi true saat musik dibuka dari aplikasi lain, agar layar Sedang Diputar tampil. */
    private val _requestNowPlaying = MutableStateFlow(false)
    val requestNowPlaying: StateFlow<Boolean> = _requestNowPlaying.asStateFlow()
    fun consumeNowPlayingRequest() {
        _requestNowPlaying.value = false
    }

    private val _queue = MutableStateFlow<List<QueueItem>>(emptyList())
    val queue: StateFlow<List<QueueItem>> = _queue.asStateFlow()

    private fun refreshQueue() {
        val c = _controller.value ?: return
        _queue.value = (0 until c.mediaItemCount).map { i ->
            val md = c.getMediaItemAt(i).mediaMetadata
            QueueItem(i, md.title?.toString().orEmpty(), md.artist?.toString().orEmpty())
        }
    }

    fun skipToQueueItem(index: Int) {
        val c = _controller.value ?: return
        if (index !in 0 until c.mediaItemCount) return
        c.seekToDefaultPosition(index)
        c.play()
    }

    private val _videoScreenOpen = MutableStateFlow(false)
    val videoScreenOpen: StateFlow<Boolean> = _videoScreenOpen.asStateFlow()

    private val _playbackError = MutableStateFlow<String?>(null)
    /** Pesan error pemutaran (mis. kodek tidak didukung); null jika tidak ada. */
    val playbackError: StateFlow<String?> = _playbackError.asStateFlow()

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            if (events.contains(Player.EVENT_TIMELINE_CHANGED)) refreshQueue()
            if (player.isPlaying) _playbackError.value = null
            refreshPlayerState()
        }

        override fun onPlayerError(error: PlaybackException) {
            val detail = error.cause?.message ?: error.message.orEmpty()
            _playbackError.value = "${error.errorCodeName}: $detail".take(220)
        }

        /** Pindah ke video lain (Next/Previous/auto-next): lanjutkan dari posisi terakhir jika sudah pernah ditonton. */
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            _playbackError.value = null
            if (reason != Player.MEDIA_ITEM_TRANSITION_REASON_AUTO &&
                reason != Player.MEDIA_ITEM_TRANSITION_REASON_SEEK
            ) return
            val id = MediaItems.videoId(mediaItem) ?: return
            if (!rememberVideo.value) return
            val saved = videoPositions.value[id] ?: return
            val duration = _videos.value.firstOrNull { it.id == id }?.durationMs ?: 0L
            if (saved > 2_000L && (duration <= 0L || saved < duration - 3_000L)) {
                _controller.value?.seekTo(saved)
            }
        }
    }

    init {
        connectController()
        refreshLibrary()
    }

    private fun connectController() {
        val context = getApplication<Application>()
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener({
            try {
                val c = future.get()
                c.addListener(playerListener)
                _controller.value = c
                refreshQueue()
                refreshPlayerState()
                pendingExternal?.let {
                    pendingExternal = null
                    openExternal(it.first, it.second)
                }
            } catch (_: Exception) {
                // Koneksi ke service gagal; UI tetap berjalan tanpa kontrol.
            }
        }, ContextCompat.getMainExecutor(context))
    }

    private fun refreshPlayerState() {
        val c = _controller.value ?: return
        val item = c.currentMediaItem
        val md = item?.mediaMetadata
        val tracks = c.currentTracks
        _player.value = PlayerUi(
            hasItem = item != null,
            currentIndex = c.currentMediaItemIndex,
            isPlaying = c.isPlaying,
            mediaId = item?.mediaId,
            title = md?.title?.toString().orEmpty(),
            artist = md?.artist?.toString().orEmpty(),
            albumId = md?.extras?.getLong(MediaItems.KEY_ALBUM_ID, 0L) ?: 0L,
            trackUri = item?.requestMetadata?.mediaUri,
            isVideo = MediaItems.isVideo(item),
            shuffle = c.shuffleModeEnabled,
            repeatMode = c.repeatMode,
            speed = c.playbackParameters.speed,
            hasNext = c.hasNextMediaItem(),
            hasPrevious = c.hasPreviousMediaItem(),
            hasSubtitles = tracks.containsType(C.TRACK_TYPE_TEXT),
            subtitlesEnabled = !c.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT),
        )
    }

    // ---------- Library ----------
    fun refreshLibrary() {
        viewModelScope.launch {
            _loading.value = true
            _tracks.value = repository.loadTracks(settings.minSongSeconds.first() * 1000L)
            // Urutan alami (episode 2 sebelum episode 10) agar tombol Next berurutan.
            _videos.value = repository.loadVideos().sortedWith { a, b -> naturalCompare(a.title, b.title) }
            _loading.value = false
        }
    }

    // ---------- Dibuka dari aplikasi lain (pemutar default) ----------
    fun openExternal(uri: Uri, mimeHint: String?) {
        if (_controller.value == null) {
            pendingExternal = uri to mimeHint
            return
        }
        val context = getApplication<Application>()
        val mime = (try {
            context.contentResolver.getType(uri)
        } catch (_: Exception) {
            null
        }) ?: mimeHint
        val name = displayNameOf(uri)
        // ID negatif supaya tidak bentrok dengan ID MediaStore.
        val id = -((uri.toString().hashCode().toLong() and 0x7fffffffL) + 1L)
        val isVideo = mime?.startsWith("video/") == true || mime?.contains("matroska") == true
        if (isVideo) {
            viewModelScope.launch {
                // Cari file ini di pustaka agar video lain di folder yang sama menjadi antrean (Next / auto-next).
                val size = externalSizeOf(uri)
                val library = _videos.value.ifEmpty {
                    repository.loadVideos()
                        .sortedWith { a, b -> naturalCompare(a.title, b.title) }
                        .also { _videos.value = it }
                }
                val matches = library.filter { it.title.equals(name, ignoreCase = true) }
                val match = matches.firstOrNull { size > 0L && it.sizeBytes == size } ?: matches.singleOrNull()
                if (match != null) {
                    playVideo(match)
                } else {
                    val video = VideoItem(id, uri, name, 0L, 0, 0, 0L, 0L)
                    externalVideo = video
                    playVideo(video)
                }
            }
        } else {
            viewModelScope.launch {
                // Cari lagu ini di pustaka; semua lagu di folder yang sama menjadi antrean.
                val rawName = rawDisplayNameOf(uri)
                val size = externalSizeOf(uri)
                val library = _tracks.value.ifEmpty {
                    repository.loadTracks(settings.minSongSeconds.first() * 1000L).also { _tracks.value = it }
                }
                val matches = library.filter { it.fileName.equals(rawName, ignoreCase = true) }
                val match = matches.firstOrNull { size > 0L && it.sizeBytes == size } ?: matches.singleOrNull()
                if (match != null) {
                    val queue = library.filter { it.folder == match.folder }
                        .sortedWith { a, b -> naturalCompare(a.fileName, b.fileName) }
                    playTracks(queue, queue.indexOfFirst { it.id == match.id }.coerceAtLeast(0))
                } else {
                    playTracks(listOf(Track(id, uri, name, "", "", 0L, 0L, 0L)), 0)
                }
                _requestNowPlaying.value = true
            }
        }
    }

    private fun rawDisplayNameOf(uri: Uri): String = try {
        getApplication<Application>().contentResolver
            .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
    } catch (_: Exception) {
        null
    } ?: uri.lastPathSegment.orEmpty().substringAfterLast('/')

    private fun externalSizeOf(uri: Uri): Long = try {
        getApplication<Application>().contentResolver
            .query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else 0L
            } ?: 0L
    } catch (_: Exception) {
        0L
    }

    private fun displayNameOf(uri: Uri): String {
        val raw = try {
            getApplication<Application>().contentResolver
                .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) c.getString(0) else null
                }
        } catch (_: Exception) {
            null
        } ?: uri.lastPathSegment.orEmpty()
        return raw.substringAfterLast('/').substringBeforeLast('.').ifBlank { "Media" }
    }

    // ---------- Musik ----------
    fun playTracks(list: List<Track>, startIndex: Int) {
        val c = _controller.value ?: return
        if (list.isEmpty()) return
        c.setPlaybackSpeed(1f)
        c.setMediaItems(list.map { MediaItems.fromTrack(it) }, startIndex.coerceIn(0, list.lastIndex), 0L)
        c.prepare()
        c.play()
    }

    fun playTrackShuffled(list: List<Track>) {
        val c = _controller.value ?: return
        if (list.isEmpty()) return
        c.shuffleModeEnabled = true
        playTracks(list, list.indices.random())
    }

    fun togglePlayPause() {
        val c = _controller.value ?: return
        if (c.isPlaying) {
            c.pause()
        } else {
            if (c.playbackState == Player.STATE_IDLE) c.prepare()
            c.play()
        }
    }

    fun next() {
        persistVideoPosition() // simpan progres video yang ditinggalkan
        _controller.value?.seekToNextMediaItem()
    }

    fun previous() {
        val c = _controller.value ?: return
        // Perilaku umum: jika sudah lewat 3 detik, kembali ke awal lagu.
        if (c.currentPosition > 3_000L || !c.hasPreviousMediaItem()) c.seekTo(0L) else c.seekToPreviousMediaItem()
    }

    fun seekTo(positionMs: Long) {
        _controller.value?.seekTo(positionMs)
    }

    fun seekBy(deltaMs: Long) {
        val c = _controller.value ?: return
        val target = (c.currentPosition + deltaMs).coerceAtLeast(0L)
        val duration = c.duration
        c.seekTo(if (duration != C.TIME_UNSET) target.coerceAtMost(duration) else target)
    }

    fun toggleShuffle() {
        val c = _controller.value ?: return
        c.shuffleModeEnabled = !c.shuffleModeEnabled
    }

    fun cycleRepeat() {
        val c = _controller.value ?: return
        c.repeatMode = when (c.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    // ---------- Video ----------
    fun playVideo(video: VideoItem) {
        val c = _controller.value ?: return
        val saved = videoPositions.value[video.id] ?: 0L
        val start = if (rememberVideo.value && saved > 2_000L && (video.durationMs <= 0L || saved < video.durationMs - 3_000L)) saved else 0L
        c.shuffleModeEnabled = false
        c.repeatMode = Player.REPEAT_MODE_OFF
        c.setPlaybackParameters(PlaybackParameters(1f))
        c.trackSelectionParameters = c.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .build()
        // Antrean berisi semua video agar tombol Next/Previous berfungsi; file eksternal diputar sendiri.
        val queue = _videos.value.filter { it.bucketId == video.bucketId }
            .sortedBy { v -> Regex("\\d+").replace(v.title.lowercase()) { it.value.padStart(8, '0') } }
        val index = if (video.id >= 0L) queue.indexOfFirst { it.id == video.id } else -1
        if (index >= 0) {
            c.setMediaItems(queue.map { MediaItems.fromVideo(it) }, index, start)
        } else {
            c.setMediaItem(MediaItems.fromVideo(video), start)
        }
        c.prepare()
        c.play()
        _videoScreenOpen.value = true
    }

    fun closeVideo() {
        val c = _controller.value
        persistVideoPosition()
        c?.pause()
        c?.stop()
        c?.clearMediaItems()
        _videoScreenOpen.value = false
    }

    /** Menyimpan posisi video yang sedang diputar; posisi dihapus jika video sudah hampir selesai. */
    fun persistVideoPosition() {
        val c = _controller.value ?: return
        val item = c.currentMediaItem ?: return
        val id = MediaItems.videoId(item) ?: return
        val position = c.currentPosition
        val duration = c.duration
        viewModelScope.launch {
            if (!rememberVideo.value) return@launch
            if (duration != C.TIME_UNSET && position >= duration - 3_000L) {
                settings.clearVideoPosition(id)
            } else if (position > 2_000L) {
                settings.saveVideoPosition(id, position)
            }
        }
    }

    fun setSpeed(speed: Float) {
        _controller.value?.setPlaybackSpeed(speed)
    }

    fun setSubtitlesEnabled(enabled: Boolean) {
        val c = _controller.value ?: return
        c.trackSelectionParameters = c.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !enabled)
            .build()
    }

    /** Memuat file subtitle eksternal (.srt / .vtt / .ass) ke video yang sedang diputar. */
    fun loadSubtitle(uri: Uri, displayName: String) {
        val c = _controller.value ?: return
        val videoId = MediaItems.videoId(c.currentMediaItem) ?: return
        val video = externalVideo?.takeIf { it.id == videoId }
            ?: _videos.value.firstOrNull { it.id == videoId } ?: return
        val mime = when (displayName.substringAfterLast('.', "").lowercase()) {
            "vtt" -> MimeTypes.TEXT_VTT
            "ass", "ssa" -> MimeTypes.TEXT_SSA
            "ttml", "xml", "dfxp" -> MimeTypes.APPLICATION_TTML
            else -> MimeTypes.APPLICATION_SUBRIP
        }
        val position = c.currentPosition
        val wasPlaying = c.playWhenReady
        c.trackSelectionParameters = c.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .build()
        val index = c.currentMediaItemIndex
        c.replaceMediaItem(index, MediaItems.fromVideo(video, uri, mime))
        c.seekTo(index, position)
        c.prepare()
        c.playWhenReady = wasPlaying
    }

    fun setRepeat(mode: Int) {
        _controller.value?.repeatMode = mode
    }

    /** Memuat ulang video yang sedang diputar dari posisi terakhir (berguna jika macet atau layar hitam). */
    fun reloadCurrent() {
        val c = _controller.value ?: return
        val position = c.currentPosition
        c.stop()
        c.seekTo(position)
        c.prepare()
        c.play()
    }

    fun previousVideo() {
        persistVideoPosition()
        _controller.value?.seekToPreviousMediaItem()
    }

    private fun naturalCompare(a: String, b: String): Int {
        var i = 0
        var j = 0
        while (i < a.length && j < b.length) {
            val ca = a[i]
            val cb = b[j]
            if (ca.isDigit() && cb.isDigit()) {
                var ie = i
                while (ie < a.length && a[ie].isDigit()) ie++
                var je = j
                while (je < b.length && b[je].isDigit()) je++
                val na = a.substring(i, ie).trimStart('0')
                val nb = b.substring(j, je).trimStart('0')
                if (na.length != nb.length) return na.length - nb.length
                val c = na.compareTo(nb)
                if (c != 0) return c
                i = ie
                j = je
            } else {
                val c = ca.lowercaseChar().compareTo(cb.lowercaseChar())
                if (c != 0) return c
                i++
                j++
            }
        }
        return (a.length - i) - (b.length - j)
    }

    // ---------- Favorit & Playlist ----------
    fun toggleFavorite(trackId: Long) {
        viewModelScope.launch { settings.toggleFavorite(trackId) }
    }

    fun createPlaylist(name: String, firstTrackId: Long? = null) {
        viewModelScope.launch { settings.createPlaylist(name, firstTrackId) }
    }

    fun renamePlaylist(id: String, name: String) {
        viewModelScope.launch { settings.renamePlaylist(id, name) }
    }

    fun deletePlaylist(id: String) {
        viewModelScope.launch { settings.deletePlaylist(id) }
    }

    fun addToPlaylist(playlistId: String, trackId: Long) {
        viewModelScope.launch { settings.addToPlaylist(playlistId, trackId) }
    }

    fun removeFromPlaylist(playlistId: String, trackId: Long) {
        viewModelScope.launch { settings.removeFromPlaylist(playlistId, trackId) }
    }

    // ---------- Pengaturan ----------
    fun setThemeMode(mode: String) {
        viewModelScope.launch { settings.setThemeMode(mode) }
    }

    fun setLanguage(value: String) {
        viewModelScope.launch { settings.setLanguage(value) }
    }

    fun setMinSongSeconds(seconds: Long) {
        viewModelScope.launch {
            settings.setMinSongSeconds(seconds)
            refreshLibrary()
        }
    }

    fun setFadeSeconds(seconds: Long) {
        viewModelScope.launch { settings.setFadeSeconds(seconds) }
    }

    fun setRememberVideo(value: Boolean) {
        viewModelScope.launch { settings.setRememberVideoPosition(value) }
    }

    fun clearVideoHistory() {
        viewModelScope.launch { settings.clearAllVideoPositions() }
    }

    fun persistEqualizer(enabled: Boolean, levels: List<Int>) {
        viewModelScope.launch {
            settings.setEqEnabled(enabled)
            settings.setEqLevels(levels)
            settings.setEqEffects(
                com.liteplayer.app.playback.EqualizerManager.bass.value,
                com.liteplayer.app.playback.EqualizerManager.virt.value,
            )
        }
    }

    val pipEnabled: StateFlow<Boolean> =
        settings.pipEnabled.stateIn(viewModelScope, SharingStarted.Eagerly, true)

    fun setPipEnabled(value: Boolean) {
        viewModelScope.launch { settings.setPipEnabled(value) }
    }

    val thumbPreview: StateFlow<Boolean> =
        settings.thumbPreview.stateIn(viewModelScope, SharingStarted.Eagerly, true)

    fun setThumbPreview(value: Boolean) {
        viewModelScope.launch { settings.setThumbPreview(value) }
    }

    fun resetPreferences() {
        viewModelScope.launch { settings.resetPreferences() }
    }

    override fun onCleared() {
        _controller.value?.run {
            removeListener(playerListener)
            release()
        }
        _controller.value = null
        super.onCleared()
    }
}
