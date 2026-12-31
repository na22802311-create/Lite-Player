package com.liteplayer.app.playback

import android.os.SystemClock
import androidx.media3.common.Player
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class TimerPhase { Idle, Running, Paused }

data class SleepTimerState(
    val phase: TimerPhase = TimerPhase.Idle,
    val remainingMs: Long = 0L,
    val totalMs: Long = 0L,
    /** true = berhenti setelah lagu/video saat ini selesai (tanpa hitung mundur waktu tetap). */
    val endOfItem: Boolean = false,
)

/**
 * Sleep timer untuk musik dan video.
 *
 * Waktu dihitung dari [SystemClock.elapsedRealtime] (tetap berjalan saat layar mati), sehingga
 * sisa waktu selalu akurat. Selama pemutaran berlangsung, PlaybackService berjalan sebagai
 * foreground service sehingga timer tetap hidup di background sesuai kebijakan Android.
 */
object SleepTimer {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(SleepTimerState())
    val state: StateFlow<SleepTimerState> = _state.asStateFlow()

    private var job: Job? = null
    private var player: Player? = null
    private var fadeMs: Long = 10_000L
    private var deadline: Long = 0L
    private var fadeApplied = false

    private val endListener = object : Player.Listener {
        override fun onPlaybackStateChanged(state: Int) {
            if (state == Player.STATE_ENDED) finishEndOfItem()
        }

        override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) {
            // Item berikutnya (atau ulang) dimulai: berarti item sebelumnya sudah selesai.
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO || reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT) {
                finishEndOfItem()
            }
        }
    }

    private fun finishEndOfItem() {
        if (!_state.value.endOfItem) return
        stopLoop(restoreVolume = true)
        player?.removeListener(endListener)
        player?.pause()
        _state.value = SleepTimerState()
    }

    /** Berhenti setelah item yang sedang diputar selesai. */
    fun startAfterCurrent() {
        val p = player ?: return
        stopLoop(restoreVolume = true)
        val total = p.duration.takeIf { it > 0 } ?: 0L
        _state.value = SleepTimerState(TimerPhase.Running, (total - p.currentPosition).coerceAtLeast(0L), total, endOfItem = true)
        p.addListener(endListener)
        job = scope.launch {
            while (true) {
                val d = p.duration.takeIf { it > 0 } ?: 0L
                _state.update { it.copy(remainingMs = (d - p.currentPosition).coerceAtLeast(0L), totalMs = d) }
                delay(1000L)
            }
        }
    }

    fun attach(player: Player) {
        this.player = player
    }

    fun detach(player: Player) {
        if (this.player === player) this.player = null
    }

    fun setFadeSeconds(seconds: Long) {
        fadeMs = seconds.coerceAtLeast(0L) * 1000L
    }

    fun start(durationMs: Long) {
        if (durationMs <= 0L) return
        player?.removeListener(endListener)
        stopLoop(restoreVolume = true)
        _state.value = SleepTimerState(TimerPhase.Running, durationMs, durationMs)
        runLoop(durationMs)
    }

    fun pause() {
        val s = _state.value
        if (s.phase != TimerPhase.Running) return
        val left = (deadline - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
        stopLoop(restoreVolume = true)
        _state.value = s.copy(phase = TimerPhase.Paused, remainingMs = left)
    }

    fun resume() {
        val s = _state.value
        if (s.phase != TimerPhase.Paused || s.remainingMs <= 0L) return
        _state.value = s.copy(phase = TimerPhase.Running)
        runLoop(s.remainingMs)
    }

    fun cancel() {
        player?.removeListener(endListener)
        stopLoop(restoreVolume = true)
        _state.value = SleepTimerState()
    }

    private fun runLoop(remainingMs: Long) {
        deadline = SystemClock.elapsedRealtime() + remainingMs
        job = scope.launch {
            while (true) {
                val left = deadline - SystemClock.elapsedRealtime()
                if (left <= 0L) {
                    finish()
                    break
                }
                // Emit ke UI paling banyak sekali per detik agar layar tidak sering di-recompose.
                val shown = (left + 999L) / 1000L * 1000L
                if (_state.value.remainingMs != shown) _state.update { it.copy(remainingMs = shown) }
                applyFade(left)
                val fading = fadeMs > 0L && left < fadeMs
                delay(minOf(if (fading) 100L else 500L, left))
            }
        }
    }

    private fun applyFade(leftMs: Long) {
        val p = player ?: return
        val isVideo = p.currentMediaItem?.mediaMetadata?.extras?.getBoolean(MediaItems.KEY_IS_VIDEO, false) ?: false
        if (fadeMs > 0L && !isVideo && leftMs < fadeMs) {
            p.volume = (leftMs.toFloat() / fadeMs.toFloat()).coerceIn(0f, 1f)
            fadeApplied = true
        } else if (fadeApplied) {
            // Hanya kembalikan volume jika memang pernah diubah oleh fade; jangan membatalkan mute pengguna.
            p.volume = 1f
            fadeApplied = false
        }
    }

    private fun finish() {
        job = null
        player?.let {
            it.pause()
            if (fadeApplied) it.volume = 1f
        }
        fadeApplied = false
        _state.value = SleepTimerState()
    }

    private fun stopLoop(restoreVolume: Boolean) {
        job?.cancel()
        job = null
        if (restoreVolume && fadeApplied) player?.volume = 1f
        fadeApplied = false
    }
}
