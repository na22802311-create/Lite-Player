package com.liteplayer.app.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import android.provider.OpenableColumns
import android.provider.Settings
import android.view.View
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.ScreenLockLandscape
import androidx.compose.material.icons.rounded.ScreenLockPortrait
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.liteplayer.app.MainViewModel
import com.liteplayer.app.playback.MediaItems
import kotlinx.coroutines.delay

private val SpeedOptions = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun queryDisplayName(context: Context, uri: Uri): String {
    return try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        } ?: uri.lastPathSegment.orEmpty()
    } catch (_: Exception) {
        uri.lastPathSegment.orEmpty()
    }
}

@Composable
fun VideoPlayerScreen(vm: MainViewModel) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val view = LocalView.current
    val controller by vm.controller.collectAsStateWithLifecycle()
    val ui by vm.player.collectAsStateWithLifecycle()
    val videos by vm.videos.collectAsStateWithLifecycle()
    val isLandscape = LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE

    var controlsVisible by remember { mutableStateOf(true) }
    var locked by remember { mutableStateOf(false) }
    var showUnlock by remember { mutableStateOf(false) }
    // 0 = otomatis (ikut sensor), 1 = landscape, 2 = portrait
    var rotationMode by remember {
        mutableIntStateOf(
            MediaItems.videoId(controller?.currentMediaItem)
                ?.let { id -> videos.firstOrNull { it.id == id } }
                ?.let { if (it.width > it.height) 1 else 0 } ?: 0
        )
    }
    var fillScreen by remember { mutableStateOf(false) }
    var speedMenu by remember { mutableStateOf(false) }
    var subtitleMenu by remember { mutableStateOf(false) }
    var seeking by remember { mutableStateOf(false) }
    var hint by remember { mutableStateOf<String?>(null) }
    var hintTick by remember { mutableIntStateOf(0) }

    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    var brightness by remember {
        mutableFloatStateOf(
            activity?.window?.attributes?.screenBrightness?.takeIf { it >= 0f } ?: try {
                Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f
            } catch (_: Exception) {
                0.5f
            }
        )
    }

    val subtitlePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.loadSubtitle(uri, queryDisplayName(context, uri))
    }

    // Fullscreen imersif, brightness, orientasi: diterapkan saat masuk dan dipulihkan saat keluar.
    DisposableEffect(activity) {
        val window = activity?.window
        val insets = window?.let { WindowCompat.getInsetsController(it, view) }
        insets?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insets?.hide(WindowInsetsCompat.Type.systemBars())
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        onDispose {
            insets?.show(WindowInsetsCompat.Type.systemBars())
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            window?.let { w ->
                w.attributes = w.attributes.also {
                    it.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                }
            }
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // Jeda dan simpan posisi saat aplikasi ke background.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        var pausedByStop = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    vm.persistVideoPosition()
                    val c = vm.controller.value
                    val rotating = activity?.isChangingConfigurations == true
                    if (c != null && c.isPlaying && !rotating) {
                        c.pause()
                        pausedByStop = true
                    }
                }
                Lifecycle.Event.ON_START -> {
                    // Lanjutkan otomatis jika video dijeda karena aplikasi sempat tertutup (mis. dialog izin).
                    if (pausedByStop) {
                        pausedByStop = false
                        vm.controller.value?.play()
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Pastikan video langsung berputar saat layar dibuka (termasuk saat dibuka dari aplikasi lain).
    LaunchedEffect(Unit) {
        vm.controller.value?.let { c ->
            if (c.playbackState == androidx.media3.common.Player.STATE_IDLE) c.prepare()
            if (!c.isPlaying) c.play()
        }
    }

    // Simpan posisi tiap 5 detik.
    LaunchedEffect(Unit) {
        while (true) {
            delay(5_000)
            vm.persistVideoPosition()
        }
    }

    // Sembunyikan kontrol otomatis saat video berjalan.
    LaunchedEffect(controlsVisible, ui.isPlaying, seeking, speedMenu, subtitleMenu) {
        if (controlsVisible && ui.isPlaying && !seeking && !speedMenu && !subtitleMenu) {
            delay(3_500)
            controlsVisible = false
        }
    }

    // Petunjuk gesture (volume / brightness) hilang setelah 800 ms.
    LaunchedEffect(hintTick) {
        if (hint != null) {
            delay(800)
            hint = null
        }
    }

    LaunchedEffect(rotationMode) {
        activity?.requestedOrientation = when (rotationMode) {
            1 -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            2 -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            else -> ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
        }
    }

    // Tombol buka kunci otomatis hilang setelah 3 detik.
    LaunchedEffect(showUnlock, locked) {
        if (locked && showUnlock) {
            delay(3_000)
            showUnlock = false
        }
    }

    BackHandler {
        if (locked) {
            showUnlock = true
        } else {
            vm.closeVideo()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                    setBackgroundColor(android.graphics.Color.BLACK)
                    layoutParams = android.view.ViewGroup.LayoutParams(
                        android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                        android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                }
            },
            update = { pv ->
                pv.player = controller
                pv.resizeMode = if (fillScreen) AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                else AspectRatioFrameLayout.RESIZE_MODE_FIT
            },
            onRelease = { it.player = null },
        )

        // Lapisan gesture: ketuk = tampil/sembunyi kontrol, ketuk dua kali = maju/mundur 10 dtk,
        // geser vertikal kiri = brightness, kanan = volume.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = {
                            if (locked) showUnlock = !showUnlock else controlsVisible = !controlsVisible
                        },
                        onDoubleTap = { offset ->
                            if (locked) return@detectTapGestures
                            if (offset.x < size.width / 2) {
                                vm.seekBy(-10_000L)
                                hint = "−10 dtk"
                            } else {
                                vm.seekBy(10_000L)
                                hint = "+10 dtk"
                            }
                            hintTick++
                        },
                    )
                }
                .pointerInput(Unit) {
                    var leftSide = true
                    var volumeAccum = 0f
                    detectVerticalDragGestures(
                        onDragStart = { offset ->
                            leftSide = offset.x < size.width / 2
                            volumeAccum = 0f
                        },
                        onVerticalDrag = { change, dragAmount ->
                            if (locked) return@detectVerticalDragGestures
                            change.consume()
                            val fraction = -dragAmount / size.height.toFloat()
                            if (leftSide) {
                                brightness = (brightness + fraction * 1.2f).coerceIn(0.02f, 1f)
                                activity?.window?.let { w ->
                                    w.attributes = w.attributes.also { it.screenBrightness = brightness }
                                }
                                hint = "Kecerahan ${(brightness * 100).toInt()}%"
                            } else {
                                val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                                volumeAccum += fraction * max * 1.2f
                                val steps = volumeAccum.toInt()
                                if (steps != 0) {
                                    volumeAccum -= steps
                                    val current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                    audioManager.setStreamVolume(
                                        AudioManager.STREAM_MUSIC,
                                        (current + steps).coerceIn(0, max),
                                        0,
                                    )
                                }
                                val now = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                hint = "Volume ${now * 100 / max}%"
                            }
                            hintTick++
                        },
                    )
                },
        )

        hint?.let { text ->
            Text(
                text = text,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }

        AnimatedVisibility(
            visible = locked && showUnlock,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.CenterStart),
        ) {
            IconButton(
                onClick = {
                    locked = false
                    showUnlock = false
                    controlsVisible = true
                },
                modifier = Modifier
                    .padding(start = 24.dp)
                    .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(50)),
            ) {
                Icon(Icons.Rounded.LockOpen, contentDescription = "Buka kunci", tint = Color.White)
            }
        }

        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Bar atas
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.45f))
                        .safeDrawingPadding()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { vm.closeVideo() }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali", tint = Color.White)
                    }
                    Text(
                        text = ui.title,
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Box {
                        IconButton(onClick = { subtitleMenu = true }) {
                            Icon(Icons.Rounded.Subtitles, contentDescription = "Subtitle", tint = Color.White)
                        }
                        DropdownMenu(expanded = subtitleMenu, onDismissRequest = { subtitleMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Muat file subtitle…") },
                                onClick = {
                                    subtitleMenu = false
                                    subtitlePicker.launch(arrayOf("*/*"))
                                },
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        when {
                                            !ui.hasSubtitles -> "Tidak ada subtitle aktif"
                                            ui.subtitlesEnabled -> "Matikan subtitle"
                                            else -> "Nyalakan subtitle"
                                        }
                                    )
                                },
                                enabled = ui.hasSubtitles,
                                onClick = {
                                    subtitleMenu = false
                                    vm.setSubtitlesEnabled(!ui.subtitlesEnabled)
                                },
                            )
                        }
                    }
                    Box {
                        IconButton(onClick = { speedMenu = true }) {
                            Icon(Icons.Rounded.Speed, contentDescription = "Kecepatan", tint = Color.White)
                        }
                        DropdownMenu(expanded = speedMenu, onDismissRequest = { speedMenu = false }) {
                            SpeedOptions.forEach { s ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            (if (s == 1f) "Normal" else "${s}x") +
                                                if (ui.speed == s) "  ✓" else ""
                                        )
                                    },
                                    onClick = {
                                        speedMenu = false
                                        vm.setSpeed(s)
                                    },
                                )
                            }
                        }
                    }
                    IconButton(onClick = {
                        rotationMode = (rotationMode + 1) % 3
                        hint = when (rotationMode) {
                            1 -> "Kunci landscape"
                            2 -> "Kunci portrait"
                            else -> "Rotasi otomatis"
                        }
                        hintTick++
                    }) {
                        Icon(
                            when (rotationMode) {
                                1 -> Icons.Rounded.ScreenLockLandscape
                                2 -> Icons.Rounded.ScreenLockPortrait
                                else -> Icons.Rounded.ScreenRotation
                            },
                            contentDescription = "Mode rotasi layar",
                            tint = Color.White,
                        )
                    }
                    IconButton(onClick = { fillScreen = !fillScreen }) {
                        Icon(
                            if (fillScreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                            contentDescription = if (fillScreen) "Sesuaikan layar" else "Isi layar penuh",
                            tint = Color.White,
                        )
                    }
                }

                // Kontrol tengah
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    IconButton(onClick = { vm.previousVideo() }, enabled = ui.hasPrevious, modifier = Modifier.size(48.dp)) {
                        Icon(
                            Icons.Rounded.SkipPrevious,
                            contentDescription = "Video sebelumnya",
                            tint = if (ui.hasPrevious) Color.White else Color.White.copy(alpha = 0.35f),
                            modifier = Modifier.size(32.dp),
                        )
                    }
                    IconButton(onClick = { vm.seekBy(-10_000L) }, modifier = Modifier.size(52.dp)) {
                        Icon(Icons.Rounded.Replay10, contentDescription = "Mundur 10 detik", tint = Color.White, modifier = Modifier.size(36.dp))
                    }
                    IconButton(
                        onClick = { vm.togglePlayPause() },
                        modifier = Modifier
                            .size(68.dp)
                            .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(50)),
                    ) {
                        Icon(
                            if (ui.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (ui.isPlaying) "Jeda" else "Putar",
                            tint = Color.White,
                            modifier = Modifier.size(40.dp),
                        )
                    }
                    IconButton(onClick = { vm.seekBy(10_000L) }, modifier = Modifier.size(56.dp)) {
                        Icon(Icons.Rounded.Forward10, contentDescription = "Maju 10 detik", tint = Color.White, modifier = Modifier.size(36.dp))
                    }
                    IconButton(onClick = { vm.next() }, enabled = ui.hasNext, modifier = Modifier.size(48.dp)) {
                        Icon(
                            Icons.Rounded.SkipNext,
                            contentDescription = "Video berikutnya",
                            tint = if (ui.hasNext) Color.White else Color.White.copy(alpha = 0.35f),
                            modifier = Modifier.size(32.dp),
                        )
                    }
                }

                // Bar bawah
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.45f))
                        .safeDrawingPadding()
                        .padding(horizontal = 16.dp),
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = {
                            locked = true
                            controlsVisible = false
                            showUnlock = true
                            hint = "Layar dikunci"
                            hintTick++
                        }) {
                            Icon(Icons.Rounded.Lock, contentDescription = "Kunci layar", tint = Color.White)
                        }
                    }
                    VideoSeekBar(vm = vm, controller = controller, onSeeking = { seeking = it })
                }
            }
        }
    }
}

/** Bilah posisi video; hanya komposabel ini yang di-recompose tiap 500 ms. */
@Composable
private fun VideoSeekBar(
    vm: MainViewModel,
    controller: androidx.media3.session.MediaController?,
    onSeeking: (Boolean) -> Unit,
) {
    val position by rememberPlaybackPosition(controller, active = true)
    var seeking by remember { mutableStateOf(false) }
    var seekValue by remember { mutableFloatStateOf(0f) }
    val duration = position.second
    val shown = if (seeking) seekValue.toLong() else position.first
    val max = duration.coerceAtLeast(1L).toFloat()

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(formatDuration(shown), color = Color.White, style = MaterialTheme.typography.labelMedium)
        Slider(
            value = shown.toFloat().coerceIn(0f, max),
            onValueChange = {
                if (!seeking) {
                    seeking = true
                    onSeeking(true)
                }
                seekValue = it
            },
            onValueChangeFinished = {
                vm.seekTo(seekValue.toLong())
                seeking = false
                onSeeking(false)
            },
            valueRange = 0f..max,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp),
        )
        Text(formatDuration(duration), color = Color.White, style = MaterialTheme.typography.labelMedium)
    }
}
