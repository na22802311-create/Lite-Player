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
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.rounded.Check
import androidx.media3.common.VideoSize
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.darkColorScheme
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.widthIn
import androidx.media3.common.Player
import com.liteplayer.app.PlayerUi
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

/** Mode tampilan video. [ratio] != null berarti video diregangkan ke rasio tersebut dan diletakkan di tengah layar. */
private enum class AspectMode(val label: String, val ratio: Float? = null) {
    Fit("Cocokkan"),
    Fill("Isi"),
    Original("Asli"),
    Stretch("Rentangkan"),
    R169("16:9", 16f / 9f),
    R43("4:3", 4f / 3f),
    R189("18:9", 18f / 9f),
    R1959("19.5:9", 19.5f / 9f),
    R209("20:9", 20f / 9f),
    R219("21:9", 21f / 9f),
    C185("1.85:1", 1.85f),
    C221("2.21:1", 2.21f),
    C235("2.35:1", 2.35f),
    C239("2.39:1", 2.39f),
}

@Composable
fun VideoPlayerScreen(vm: MainViewModel) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val view = LocalView.current
    val controller by vm.controller.collectAsStateWithLifecycle()
    val ui by vm.player.collectAsStateWithLifecycle()
    val fade by vm.fadeSeconds.collectAsStateWithLifecycle()
    val videos by vm.videos.collectAsStateWithLifecycle()
    val isLandscape = LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE

    var controlsVisible by remember { mutableStateOf(true) }
    var locked by remember { mutableStateOf(false) }
    var boosting by remember { mutableStateOf(false) }
    var panelOpen by remember { mutableStateOf(false) }
    var showEq by remember { mutableStateOf(false) }
    var showTimer by remember { mutableStateOf(false) }
    var showUnlock by remember { mutableStateOf(false) }
    // 0 = otomatis (ikut sensor), 1 = landscape, 2 = portrait
    var rotationMode by remember {
        mutableIntStateOf(
            MediaItems.videoId(controller?.currentMediaItem)
                ?.let { id -> videos.firstOrNull { it.id == id } }
                ?.let { if (it.width > it.height) 1 else 0 } ?: 0
        )
    }
    var aspect by remember { mutableStateOf(AspectMode.Fit) }
    var aspectMenu by remember { mutableStateOf(false) }
    var playerView by remember { mutableStateOf<PlayerView?>(null) }
    var modeApplied by remember { mutableStateOf(false) }
    var videoSize by remember { mutableStateOf(VideoSize.UNKNOWN) }
    DisposableEffect(controller) {
        val c = controller
        if (c != null) videoSize = c.videoSize
        val l = object : Player.Listener {
            override fun onVideoSizeChanged(size: VideoSize) {
                videoSize = size
            }
        }
        c?.addListener(l)
        onDispose { c?.removeListener(l) }
    }
    // Terapkan mode ke PlayerView setiap kali pilihan berubah (atau PlayerView dibuat ulang).
    // Fit = FIT, Isi = ZOOM, sisanya FILL di dalam area yang ukurannya sudah dihitung (lihat di bawah).
    LaunchedEffect(aspect, playerView) {
        val pv = playerView ?: return@LaunchedEffect
        pv.resizeMode = when (aspect) {
            AspectMode.Fit -> AspectRatioFrameLayout.RESIZE_MODE_FIT
            AspectMode.Fill -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            else -> AspectRatioFrameLayout.RESIZE_MODE_FILL
        }
        pv.requestLayout()
        pv.post {
            pv.requestLayout()
            pv.videoSurfaceView?.requestLayout()
            pv.invalidate()
        }
        // Saat video dijeda tidak ada frame baru, sehingga gambar lama tertinggal di ukuran sebelumnya.
        // Seek ke posisi yang sama memaksa satu frame digambar ulang dengan ukuran yang baru.
        if (modeApplied) {
            delay(60)
            val c = controller
            if (c != null && !c.isPlaying && c.currentMediaItem != null) c.seekTo(c.currentPosition)
        }
        modeApplied = true
    }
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

    val applyBrightness: (Float) -> Unit = { value ->
        brightness = value.coerceIn(0.02f, 1f)
        activity?.window?.let { w ->
            w.attributes = w.attributes.also { it.screenBrightness = brightness }
        }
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
    LaunchedEffect(controlsVisible, ui.isPlaying, seeking, speedMenu, subtitleMenu, aspectMenu) {
        if (controlsVisible && ui.isPlaying && !seeking && !speedMenu && !subtitleMenu && !aspectMenu) {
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
        } else if (aspectMenu) {
            aspectMenu = false
        } else if (panelOpen) {
            panelOpen = false
        } else {
            vm.closeVideo()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val density = LocalDensity.current
            val parentW = constraints.maxWidth.toFloat()
            val parentH = constraints.maxHeight.toFloat()
            // Ukuran area video (px). Fit/Isi/Rentangkan memakai seluruh layar; Asli dan rasio tetap
            // memakai area yang dihitung dan diletakkan di tengah (tidak pernah lebih besar dari layar).
            val area: Pair<Float, Float>? = when {
                aspect == AspectMode.Original && videoSize.width > 0 && videoSize.height > 0 -> {
                    val vw = videoSize.width * videoSize.pixelWidthHeightRatio
                    val vh = videoSize.height.toFloat()
                    val scale = minOf(1f, minOf(parentW / vw, parentH / vh))
                    (vw * scale) to (vh * scale)
                }
                aspect.ratio != null -> {
                    val r = aspect.ratio!!
                    if (parentW / parentH > r) (parentH * r) to parentH else parentW to (parentW / r)
                }
                else -> null
            }
            val playerModifier = if (area == null) {
                Modifier.fillMaxSize()
            } else {
                Modifier
                    .align(Alignment.Center)
                    .size(with(density) { area.first.toDp() }, with(density) { area.second.toDp() })
            }
            AndroidView(
                modifier = playerModifier,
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
                    }.also { playerView = it }
                },
                update = { pv ->
                    pv.player = controller
                },
                onRelease = {
                    it.player = null
                    playerView = null
                },
            )
        }

        // Lapisan gesture: ketuk = tampil/sembunyi kontrol, ketuk dua kali = maju/mundur 10 dtk,
        // geser vertikal kiri = brightness, kanan = volume.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    // Lepas setelah tahan 2x dianggap "ketuk" oleh detectTapGestures; tandai agar kontrol tidak muncul.
                    var wasBoost = false
                    detectTapGestures(
                        onPress = {
                            wasBoost = false
                            if (locked) return@detectTapGestures
                            // Tahan layar = 2x selama jari menempel, lepas = kembali normal.
                            coroutineScope {
                                var normal: Float? = null
                                val job = launch {
                                    delay(400)
                                    normal = vm.player.value.speed
                                    vm.setSpeed(2f)
                                    boosting = true
                                    wasBoost = true
                                }
                                tryAwaitRelease()
                                job.cancel()
                                normal?.let { vm.setSpeed(it) }
                                boosting = false
                            }
                        },
                        onTap = {
                            if (wasBoost) return@detectTapGestures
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
            visible = aspectMenu,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            AspectPanel(
                selected = aspect,
                onSelect = { aspect = it },
                onClose = { aspectMenu = false },
            )
        }

        AnimatedVisibility(
            visible = panelOpen,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            VideoSettingsPanel(
                ui = ui,
                vm = vm,
                brightness = brightness,
                onBrightness = applyBrightness,
                audioManager = audioManager,
                onPickSubtitle = {
                    panelOpen = false
                    subtitlePicker.launch(arrayOf("*/*"))
                },
                onOpenEqualizer = { showEq = true },
                onOpenTimer = { showTimer = true },
                onClose = { panelOpen = false },
            )
        }

        if (showEq) {
            EqualizerSheet(
                onPersist = { enabled, levels -> vm.persistEqualizer(enabled, levels) },
                onDismiss = { showEq = false },
            )
        }
        if (showTimer) SleepTimerSheet(fadeSeconds = fade, onDismiss = { showTimer = false })

        val playbackError by vm.playbackError.collectAsStateWithLifecycle()
        playbackError?.let { detail ->
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 32.dp)
                    .background(Color.Black.copy(alpha = 0.75f), RoundedCornerShape(16.dp))
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    "Video tidak bisa diputar di perangkat ini. Kemungkinan kodek video tidak didukung.",
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                Text(
                    detail,
                    color = Color.White.copy(alpha = 0.6f),
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }

        AnimatedVisibility(
            visible = boosting,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 96.dp),
        ) {
            Text(
                "2x ▶▶",
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier
                    .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(50))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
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
                Icon(Icons.Rounded.LockOpen, contentDescription = tr("Buka kunci"), tint = Color.White)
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
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = tr("Kembali"), tint = Color.White)
                    }
                    Text(
                        text = ui.title,
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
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
                            contentDescription = tr("Mode rotasi layar"),
                            tint = Color.White,
                        )
                    }
                    IconButton(onClick = {
                        aspectMenu = true
                        controlsVisible = false
                    }) {
                        Icon(
                            if (aspect == AspectMode.Fit) Icons.Rounded.Fullscreen else Icons.Rounded.FullscreenExit,
                            contentDescription = tr("Rasio layar"),
                            tint = Color.White,
                        )
                    }
                    IconButton(onClick = {
                        panelOpen = true
                        controlsVisible = false
                    }) {
                        Icon(Icons.Rounded.Tune, contentDescription = tr("Pengaturan video"), tint = Color.White)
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
                            contentDescription = tr("Video sebelumnya"),
                            tint = if (ui.hasPrevious) Color.White else Color.White.copy(alpha = 0.35f),
                            modifier = Modifier.size(32.dp),
                        )
                    }
                    IconButton(onClick = { vm.seekBy(-10_000L) }, modifier = Modifier.size(52.dp)) {
                        Icon(Icons.Rounded.Replay10, contentDescription = tr("Mundur 10 detik"), tint = Color.White, modifier = Modifier.size(36.dp))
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
                        Icon(Icons.Rounded.Forward10, contentDescription = tr("Maju 10 detik"), tint = Color.White, modifier = Modifier.size(36.dp))
                    }
                    IconButton(onClick = { vm.next() }, enabled = ui.hasNext, modifier = Modifier.size(48.dp)) {
                        Icon(
                            Icons.Rounded.SkipNext,
                            contentDescription = tr("Video berikutnya"),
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
                            Icon(Icons.Rounded.Lock, contentDescription = tr("Kunci layar"), tint = Color.White)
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

@Composable
private fun PanelLabel(text: String, value: String? = null) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
        if (value != null) {
            Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PanelAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(enabled) { detectTapGestures(onTap = { if (enabled) onClick() }) }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
        )
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.padding(start = 16.dp),
        )
    }
}

/** Panel pengaturan di sisi kanan: pengulangan, kecerahan, volume, kecepatan, subtitle, equalizer, timer, muat ulang. */
/** Panel rasio layar di sisi kanan: tiga bagian (Layar, Standar, Sinema) dengan tombol bulat. */
@Composable
private fun AspectPanel(
    selected: AspectMode,
    onSelect: (AspectMode) -> Unit,
    onClose: () -> Unit,
) {
    val accent = Color(0xFF7AB0FF)
    val onAccent = Color(0xFF0A1F44)
    val idle = Color(0xFF202D4D)
    val textIdle = Color(0xFFF3F7FF)

    @Composable
    fun Section(title: String) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = textIdle)
    }

    @Composable
    fun ModeButton(mode: AspectMode, icon: androidx.compose.ui.graphics.vector.ImageVector) {
        val on = mode == selected
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .width(76.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable { onSelect(mode) }
                .padding(vertical = 4.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .background(if (on) accent else idle, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = if (on) onAccent else textIdle)
            }
            Text(
                mode.label,
                style = MaterialTheme.typography.labelMedium,
                color = if (on) accent else textIdle,
                maxLines = 1,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }

    @Composable
    fun RatioChip(mode: AspectMode) {
        val on = mode == selected
        Box(
            modifier = Modifier
                .size(52.dp)
                .background(if (on) accent else idle, CircleShape)
                .clip(CircleShape)
                .clickable { onSelect(mode) },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                mode.label,
                style = MaterialTheme.typography.labelMedium,
                color = if (on) onAccent else textIdle,
                maxLines = 1,
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.35f))
                .pointerInput(Unit) { detectTapGestures(onTap = { onClose() }) },
        )
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .widthIn(max = 420.dp)
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp))
                .background(Color(0xEB111A2E))
                .pointerInput(Unit) { detectTapGestures(onTap = { }) }
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = tr("Kembali"), tint = textIdle)
                }
                Text("Rasio", style = MaterialTheme.typography.titleMedium, color = textIdle)
            }

            Section("Layar")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                ModeButton(AspectMode.Fit, Icons.Rounded.FitScreen)
                ModeButton(AspectMode.Fill, Icons.Rounded.OpenInFull)
                ModeButton(AspectMode.Original, Icons.Rounded.CropFree)
                ModeButton(AspectMode.Stretch, Icons.Rounded.AspectRatio)
            }

            Section("Standar")
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                listOf(
                    AspectMode.R169, AspectMode.R43, AspectMode.R189,
                    AspectMode.R1959, AspectMode.R209, AspectMode.R219,
                ).forEach { RatioChip(it) }
            }

            Section("Sinema")
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                listOf(AspectMode.C185, AspectMode.C221, AspectMode.C235, AspectMode.C239).forEach { RatioChip(it) }
            }
        }
    }
}

@Composable
private fun VideoSettingsPanel(
    ui: PlayerUi,
    vm: MainViewModel,
    brightness: Float,
    onBrightness: (Float) -> Unit,
    audioManager: AudioManager,
    onPickSubtitle: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenTimer: () -> Unit,
    onClose: () -> Unit,
) {
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var volume by remember { mutableIntStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)) }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color(0xFF7AB0FF),
            onPrimary = Color(0xFF0A1F44),
            secondaryContainer = Color(0xFF1E3A6E),
            onSecondaryContainer = Color(0xFFE3EEFF),
            surface = Color(0xFF111A2E),
            onSurface = Color(0xFFF3F7FF),
            onSurfaceVariant = Color(0xFFA3AEC4),
            outline = Color(0xFF2A3A5C),
        ),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Ketuk area gelap di luar panel untuk menutup.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.35f))
                    .pointerInput(Unit) { detectTapGestures(onTap = { onClose() }) },
            )
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .widthIn(max = 340.dp)
                    .fillMaxWidth(0.9f)
                    .clip(RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp))
                    .background(Color(0xEB111A2E))
                    .pointerInput(Unit) { detectTapGestures(onTap = { }) }
                    .safeDrawingPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Pengaturan video",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onClose) {
                        Icon(Icons.Rounded.Close, contentDescription = tr("Tutup"), tint = MaterialTheme.colorScheme.onSurface)
                    }
                }

                val repeatLabel = when {
                    ui.shuffle -> "Acak"
                    ui.repeatMode == Player.REPEAT_MODE_ALL -> "Ulangi semua"
                    ui.repeatMode == Player.REPEAT_MODE_ONE -> "Ulangi satu"
                    else -> "Mati"
                }
                PanelLabel("Mode pengulangan", repeatLabel)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !ui.shuffle && ui.repeatMode == Player.REPEAT_MODE_OFF,
                        onClick = {
                            vm.setRepeat(Player.REPEAT_MODE_OFF)
                            if (ui.shuffle) vm.toggleShuffle()
                        },
                        label = { Text("Mati") },
                    )
                    FilterChip(
                        selected = ui.repeatMode == Player.REPEAT_MODE_ALL,
                        onClick = { vm.setRepeat(Player.REPEAT_MODE_ALL) },
                        label = { Text("Semua") },
                    )
                    FilterChip(
                        selected = ui.repeatMode == Player.REPEAT_MODE_ONE,
                        onClick = { vm.setRepeat(Player.REPEAT_MODE_ONE) },
                        label = { Text("Satu") },
                    )
                    FilterChip(
                        selected = ui.shuffle,
                        onClick = { vm.toggleShuffle() },
                        label = { Text("Acak") },
                    )
                }

                PanelLabel("Kecerahan", "${(brightness * 100).toInt()}%")
                Slider(
                    value = brightness.coerceIn(0.02f, 1f),
                    onValueChange = onBrightness,
                    valueRange = 0.02f..1f,
                )

                PanelLabel("Volume", "${volume * 100 / maxVolume}%")
                Slider(
                    value = volume.toFloat(),
                    onValueChange = {
                        volume = it.toInt()
                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, volume, 0)
                    },
                    valueRange = 0f..maxVolume.toFloat(),
                )

                PanelLabel("Kecepatan", if (ui.speed == 1f) "Normal" else "${ui.speed}x")
                SpeedOptions.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { s ->
                            FilterChip(
                                selected = ui.speed == s,
                                onClick = { vm.setSpeed(s) },
                                label = { Text(if (s == 1f) "1x" else "${s}x") },
                            )
                        }
                    }
                }

                PanelAction(Icons.Rounded.Subtitles, "Muat file subtitle…", onClick = onPickSubtitle)
                PanelAction(
                    Icons.Rounded.Subtitles,
                    when {
                        !ui.hasSubtitles -> "Tidak ada subtitle aktif"
                        ui.subtitlesEnabled -> "Matikan subtitle"
                        else -> "Nyalakan subtitle"
                    },
                    enabled = ui.hasSubtitles,
                    onClick = { vm.setSubtitlesEnabled(!ui.subtitlesEnabled) },
                )
                PanelAction(Icons.Rounded.Equalizer, "Equalizer", onClick = onOpenEqualizer)
                PanelAction(Icons.Rounded.Bedtime, "Sleep timer", onClick = onOpenTimer)
                PanelAction(Icons.Rounded.Refresh, "Muat ulang video") {
                    vm.reloadCurrent()
                    onClose()
                }
            }
        }
    }
}
