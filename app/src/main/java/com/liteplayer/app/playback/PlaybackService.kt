package com.liteplayer.app.playback

import android.content.Intent
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.DefaultRenderersFactory
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.NextRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.liteplayer.app.LiteApp
import com.liteplayer.app.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Service pemutaran untuk musik dan video. Satu ExoPlayer dipakai bersama sehingga background
 * playback, notifikasi, kontrol headset, dan Sleep Timer bekerja seragam.
 */
class PlaybackService : MediaSessionService() {
    private companion object {
        const val STOP_ACTION = "com.liteplayer.app.STOP"
        val STOP_COMMAND = androidx.media3.session.SessionCommand(STOP_ACTION, android.os.Bundle.EMPTY)
    }

    private var session: MediaSession? = null
    private var player: ExoPlayer? = null
    @Volatile private var preferSoftwareDecoder = false
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        val settings = (application as LiteApp).settings

        // Dekoder bawaan HP kadang gagal di tengah pemutaran (mis. H.264 10-bit pada OMX.qcom / c2.android).
        // Saat itu terjadi, dekoder video bawaan dilewati dan video dicoba lagi dengan dekoder FFmpeg
        // dari posisi yang sama.
        val selector = MediaCodecSelector { mimeType, secure, tunneling ->
            if (preferSoftwareDecoder && MimeTypes.isVideo(mimeType)) emptyList()
            else MediaCodecSelector.DEFAULT.getDecoderInfos(mimeType, secure, tunneling)
        }
        val renderers = NextRenderersFactory(this)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
            .setEnableDecoderFallback(true)
            .setMediaCodecSelector(selector)
        val exo = ExoPlayer.Builder(this, renderers)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        player = exo

        exo.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                val codecFailure = error.errorCode == PlaybackException.ERROR_CODE_DECODING_FAILED ||
                    error.errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED
                if (codecFailure && !preferSoftwareDecoder) {
                    preferSoftwareDecoder = true
                    exo.prepare()
                    exo.play()
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                preferSoftwareDecoder = false // video berikutnya mulai lagi dengan hardware
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                attachEqualizer(audioSessionId)
            }
        })
        if (exo.audioSessionId != C.AUDIO_SESSION_ID_UNSET) attachEqualizer(exo.audioSessionId)

        SleepTimer.attach(exo)
        scope.launch { settings.fadeSeconds.collect { SleepTimer.setFadeSeconds(it) } }

        // Ketuk notifikasi / kartu layar kunci → buka aplikasi.
        val openApp = android.app.PendingIntent.getActivity(
            this,
            0,
            Intent(this, com.liteplayer.app.MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stopButton = androidx.media3.session.CommandButton.Builder(androidx.media3.session.CommandButton.ICON_STOP)
            .setDisplayName("Stop")
            .setSessionCommand(STOP_COMMAND)
            .build()
        session = MediaSession.Builder(this, exo)
            .setCallback(SessionCallback())
            .setCustomLayout(com.google.common.collect.ImmutableList.of(stopButton))
            .setSessionActivity(openApp)
            .build()

        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this).build().also {
                it.setSmallIcon(R.drawable.ic_notification)
            }
        )
    }

    private fun attachEqualizer(audioSessionId: Int) {
        val settings = (application as LiteApp).settings
        scope.launch {
            val enabled = settings.eqEnabled.first()
            val levels = settings.eqLevels.first()
            EqualizerManager.attach(audioSessionId, enabled, levels, settings.eqBass.first(), settings.eqVirt.first())
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = session?.player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        player?.let { SleepTimer.detach(it) }
        EqualizerManager.release()
        session?.release()
        session = null
        player?.release()
        player = null
        scope.cancel()
        super.onDestroy()
    }

    private inner class SessionCallback : MediaSession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult {
            val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon().add(STOP_COMMAND).build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(commands)
                .build()
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: androidx.media3.session.SessionCommand,
            args: android.os.Bundle,
        ): ListenableFuture<androidx.media3.session.SessionResult> {
            if (customCommand.customAction == STOP_ACTION) {
                session.player.stop()
                session.player.clearMediaItems()
                return Futures.immediateFuture(androidx.media3.session.SessionResult(androidx.media3.session.SessionResult.RESULT_SUCCESS))
            }
            return Futures.immediateFuture(androidx.media3.session.SessionResult(androidx.media3.session.SessionError.ERROR_NOT_SUPPORTED))
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
        ): ListenableFuture<MutableList<MediaItem>> {
            val resolved = mediaItems.map { item ->
                val builder = item.buildUpon()
                val uri = item.requestMetadata.mediaUri ?: item.localConfiguration?.uri
                if (uri != null) builder.setUri(uri)

                val extras = item.mediaMetadata.extras
                val subUri = extras?.getString(MediaItems.KEY_SUB_URI)
                if (subUri != null) {
                    val mime = extras?.getString(MediaItems.KEY_SUB_MIME) ?: MimeTypes.APPLICATION_SUBRIP
                    builder.setSubtitleConfigurations(
                        listOf(
                            MediaItem.SubtitleConfiguration.Builder(Uri.parse(subUri))
                                .setMimeType(mime)
                                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                                .build()
                        )
                    )
                }
                builder.build()
            }.toMutableList()
            return Futures.immediateFuture(resolved)
        }
    }
}
