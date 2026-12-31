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
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.layout.height
import androidx.compose.material3.SliderDefaults
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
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
    var volumeLevel by remember { mutableFloatStateOf(controller?.volume ?: 1f) }
    var lastVolume by remember { mutableFloatStateOf(1f) }
    val muted = volumeLevel == 0f
    val inPip by vm.inPip.collectAsStateWithLifecycle()
    var audioDialog by remember { mutableStateOf(false) }
    var mp3Sheet by remember { mutableStateOf(false) }
    // A-B Repeat: ulang bagian A..B. Reset otomatis saat berpindah video.
    var abA by remember { mutableStateOf<Long?>(null) }
    var abB by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(ui.title) {
        abA = null
        abB = null
    }
    LaunchedEffect(abA, abB, controller) {
        val a = abA ?: return@LaunchedEffect
        val b = abB ?: return@LaunchedEffect
        val c = controller ?: return@LaunchedEffect
        while (true) {
            kotlinx.coroutines.delay(150)
            // Hanya melompat bila posisi baru saja melewati B; seek manual ke luar rentang tidak dibajak.
            if (c.isPlaying && c.currentPosition in b..(b + 1500)) c.seekTo(a)
        }
    }
    val thumbPreview by vm.thumbPreview.collectAsStateWithLifecycle()
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val screenshotPng by vm.screenshotPng.collectAsStateWithLifecycle()
    val toggleMute: () -> Unit = {
        controller?.let { c ->
            if (c.volume > 0f) {
                lastVolume = c.volume
                c.volume = 0f
            } else {
                c.volume = lastVolume.takeIf { it > 0f } ?: 1f
            }
        }
    }
    val unmute: () -> Unit = { if (muted) controller?.volume = lastVolume.takeIf { it > 0f } ?: 1f }
    // Mute hanya berlaku di layar video: saat keluar, volume pemutar dikembalikan agar musik tidak ikut bisu.
    DisposableEffect(Unit) {
        onDispose {
            vm.controller.value?.let { c -> if (c.volume == 0f) c.volume = lastVolume.takeIf { it > 0f } ?: 1f }
        }
    }
    DisposableEffect(controller) {
        val c = controller
        if (c != null) {
            videoSize = c.videoSize
            volumeLevel = c.volume
        }
        val l = object : Player.Listener {
            override fun onVideoSizeChanged(size: VideoSize) {
                videoSize = size
            }

            override fun onVolumeChanged(volume: Float) {
                volumeLevel = volume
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

    // Screenshot: hanya frame video (bukan kontrol), disimpan ke Pictures/Lite Player.
    val sShotOk = tr("Screenshot disimpan di Galeri (Lite Player)")
    val sShotFail = tr("Screenshot gagal disimpan")
    val sShotPerm = tr("Izin penyimpanan diperlukan untuk screenshot")
    val sShotNotReady = tr("Video belum siap untuk di-screenshot")
    val toast: (String) -> Unit = { android.widget.Toast.makeText(context, it, android.widget.Toast.LENGTH_SHORT).show() }
    val doShot = remember { arrayOf<(() -> Unit)?>(null) }
    val shotPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) doShot[0]?.invoke() else toast(sShotPerm)
    }
    doShot[0] = {
        captureVideoFrame(playerView?.videoSurfaceView) { bmp ->
            if (bmp == null) {
                toast(sShotNotReady)
            } else {
                scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                    val ok = saveScreenshot(context, bmp, screenshotPng)
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { toast(if (ok) sShotOk else sShotFail) }
                }
            }
        }
    }
    val takeScreenshot: () -> Unit = {
        val needPerm = android.os.Build.VERSION.SDK_INT < 29 &&
            androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        if (needPerm) shotPermission.launch(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) else doShot[0]?.invoke()
    }

    // Picture-in-Picture: tombol Putar/Jeda di jendela PiP, dan sembunyikan semua kontrol saat PiP.
    val pipSupported = remember { context.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_PICTURE_IN_PICTURE) }
    DisposableEffect(Unit) {
        val receiver = object : android.content.BroadcastReceiver() {
            override fun onReceive(c: Context, intent: android.content.Intent) {
                if (intent.action == ACTION_PIP_TOGGLE) vm.togglePlayPause()
            }
        }
        androidx.core.content.ContextCompat.registerReceiver(
            context, receiver, android.content.IntentFilter(ACTION_PIP_TOGGLE),
            androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        onDispose { context.unregisterReceiver(receiver) }
    }
    LaunchedEffect(inPip, ui.isPlaying, videoSize) {
        if (inPip) {
            controlsVisible = false
            panelOpen = false
            aspectMenu = false
            activity?.setPictureInPictureParams(pipParams(context, ui.isPlaying, videoSize.width, videoSize.height))
        }
    }
    val startPip: () -> Unit = {
        activity?.let { enterPip(it, pipParams(context, ui.isPlaying, videoSize.width, videoSize.height)) }
    }

    // Simpan posisi saat aplikasi ke background. Audio tetap berjalan (Audio Background);
    // jendela PiP yang ditutup dihentikan di MainActivity.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) vm.persistVideoPosition()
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
                                    unmute()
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
                onVolumeChange = unmute,
                onPickSubtitle = {
                    panelOpen = false
                    subtitlePicker.launch(arrayOf("*/*"))
                },
                onOpenEqualizer = { showEq = true },
                onOpenTimer = { showTimer = true },
                onClose = { panelOpen = false },
            )
        }

        if (audioDialog) AudioTrackDialog(controller = controller, onDismiss = { audioDialog = false })
        if (mp3Sheet) {
            val item = controller?.currentMediaItem
            val src = item?.requestMetadata?.mediaUri ?: item?.localConfiguration?.uri
            if (src != null) {
                VideoToMp3Sheet(
                    vm = vm,
                    source = Mp3Source(src, com.liteplayer.app.playback.MediaItems.videoId(item) ?: -1L, ui.title, controller?.duration?.takeIf { it > 0 } ?: 0L),
                    onDismiss = { mp3Sheet = false },
                )
            } else {
                mp3Sheet = false
            }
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
            visible = controlsVisible && !inPip,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Bar atas: judul + aksi cepat (rotasi, mute, audio, screenshot, PiP)
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.75f), Color.Transparent)))
                        .safeDrawingPadding()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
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
                    Row(
                        modifier = Modifier.padding(start = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        RoundBtn(
                            when (rotationMode) {
                                1 -> Icons.Rounded.ScreenLockLandscape
                                2 -> Icons.Rounded.ScreenLockPortrait
                                else -> Icons.Rounded.ScreenRotation
                            },
                            "Mode rotasi layar",
                        ) {
                            rotationMode = (rotationMode + 1) % 3
                            hint = when (rotationMode) {
                                1 -> "Kunci landscape"
                                2 -> "Kunci portrait"
                                else -> "Rotasi otomatis"
                            }
                            hintTick++
                        }
                        RoundBtn(
                            if (muted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                            if (muted) "Suara dinyalakan" else "Bisukan suara",
                            active = muted,
                            onClick = toggleMute,
                        )
                        RoundBtn(Icons.Rounded.Audiotrack, "Jalur audio") { audioDialog = true }
                        RoundBtn(Icons.Rounded.PhotoCamera, "Screenshot", onClick = takeScreenshot)
                        RoundBtn(Icons.Rounded.LibraryMusic, "Video to MP3") { mp3Sheet = true }
                        if (pipSupported) RoundBtn(Icons.Rounded.PictureInPictureAlt, "Picture-in-Picture", onClick = startPip)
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
                            .size(72.dp)
                            .background(BrandGradient, CircleShape),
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
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f))))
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
                        androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                        val sPointA = tr("Tentukan titik A lebih dulu")
                        AbChip(abA?.let { "A ${formatDuration(it)}" } ?: "A", abA != null) {
                            val pos = controller?.currentPosition ?: 0L
                            abA = pos
                            if ((abB ?: 0L) <= pos) abB = null
                        }
                        AbChip(abB?.let { "B ${formatDuration(it)}" } ?: "B", abB != null) {
                            val pos = controller?.currentPosition ?: 0L
                            val a = abA
                            if (a != null && pos > a) abB = pos else toast(sPointA)
                        }
                        if (abA != null || abB != null) {
                            AbChip("Reset", false) {
                                abA = null
                                abB = null
                            }
                        }
                    }
                    val curItem = controller?.currentMediaItem
                    val previewSrc = if (thumbPreview) curItem?.requestMetadata?.mediaUri ?: curItem?.localConfiguration?.uri else null
                    VideoSeekBar(
                        vm = vm,
                        controller = controller,
                        onSeeking = { seeking = it },
                        previewUri = previewSrc,
                        markA = abA,
                        markB = abB,
                    )
                }
            }
        }
    }
}

/** Bilah posisi video; hanya komposabel ini yang di-recompose tiap 500 ms. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun VideoSeekBar(
    vm: MainViewModel,
    controller: androidx.media3.session.MediaController?,
    onSeeking: (Boolean) -> Unit,
    previewUri: android.net.Uri? = null,
    markA: Long? = null,
    markB: Long? = null,
) {
    val position by rememberPlaybackPosition(controller, active = true)
    var seeking by remember { mutableStateOf(false) }
    var seekValue by remember { mutableFloatStateOf(0f) }
    val duration = position.second
    val shown = if (seeking) seekValue.toLong() else position.first
    val max = duration.coerceAtLeast(1L).toFloat()

    val context = LocalContext.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val preview = remember(previewUri) { previewUri?.let { FramePreview(context, it) } }
    DisposableEffect(preview) { onDispose { preview?.release() } }
    var frame by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    LaunchedEffect(seeking, preview) {
        if (!seeking || preview == null) {
            frame = null
            return@LaunchedEffect
        }
        androidx.compose.runtime.snapshotFlow { seekValue.toLong() }.collectLatest { pos ->
            kotlinx.coroutines.delay(60)
            preview.frameAt(pos)?.let { frame = it }
        }
    }
    var rowW by remember { mutableIntStateOf(0) }
    var sliderX by remember { mutableIntStateOf(0) }
    var sliderW by remember { mutableIntStateOf(0) }

    Column(modifier = Modifier.onGloballyPositioned { rowW = it.size.width }) {
        val f = frame
        if (seeking && f != null) {
            val wPx = with(density) { 160.dp.toPx() }
            val frac = (seekValue / max).coerceIn(0f, 1f)
            val x = (sliderX + sliderW * frac - wPx / 2).coerceIn(0f, (rowW - wPx).coerceAtLeast(0f))
            Column(
                modifier = Modifier
                    .offset { androidx.compose.ui.unit.IntOffset(x.toInt(), 0) }
                    .width(160.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                androidx.compose.foundation.Image(
                    bitmap = f.asImageBitmap(),
                    contentDescription = null,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.size(width = 160.dp, height = 90.dp).clip(RoundedCornerShape(10.dp)),
                )
                Text(formatDuration(seekValue.toLong()), color = Color.White, style = MaterialTheme.typography.labelMedium)
            }
        }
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
                    .padding(horizontal = 8.dp)
                    .onGloballyPositioned {
                        sliderX = it.positionInParent().x.toInt()
                        sliderW = it.size.width
                    },
                colors = SliderDefaults.colors(thumbColor = Color.White),
                track = { st ->
                    val frac = ((st.value - st.valueRange.start) / (st.valueRange.endInclusive - st.valueRange.start)).coerceIn(0f, 1f)
                    Box(Modifier.fillMaxWidth().height(14.dp), contentAlignment = Alignment.Center) {
                        Box(Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.25f))) {
                            Box(Modifier.fillMaxWidth(frac).height(5.dp).background(BrandGradient))
                        }
                        // Penanda titik A dan B (A-B Repeat).
                        listOfNotNull(markA, markB).forEach { m ->
                            // CenterStart: tanpa ini Box lebar-pecahan ikut terpusat sehingga penanda bergeser ke kanan.
                            Box(Modifier.align(Alignment.CenterStart).fillMaxWidth((m / max).coerceIn(0f, 1f)).height(14.dp)) {
                                Box(Modifier.align(Alignment.CenterEnd).width(3.dp).height(14.dp).background(Color(0xFFFFC857)))
                            }
                        }
                    }
                },
            )
            Text(formatDuration(duration), color = Color.White, style = MaterialTheme.typography.labelMedium)
        }
    }
}

/** Tombol kecil bentuk pil untuk A-B Repeat. */
@Composable
private fun AbChip(label: String, active: Boolean, onClick: () -> Unit) {
    Text(
        text = label,
        color = Color.White,
        style = MaterialTheme.typography.labelLarge,
        maxLines = 1,
        modifier = Modifier
            .padding(start = 6.dp)
            .clip(RoundedCornerShape(50))
            .background(if (active) Color(0xFF2563EB) else Color(0x99101828))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    )
}

/** Tombol aksi cepat bulat di bawah judul. */
@Composable
private fun RoundBtn(icon: ImageVector, description: String, active: Boolean = false, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(44.dp)
            .background(if (active) Color(0xFF2563EB) else Color(0x99101828), CircleShape),
    ) {
        Icon(icon, contentDescription = tr(description), tint = Color.White)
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

/** Panel pengaturan video di sisi kanan, dikelompokkan dalam kartu bertema. */
@Composable
private fun VideoSettingsPanel(
    ui: PlayerUi,
    vm: MainViewModel,
    brightness: Float,
    onBrightness: (Float) -> Unit,
    audioManager: AudioManager,
    onVolumeChange: () -> Unit,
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
            surfaceContainer = Color(0xFF18233D),
            surfaceContainerHigh = Color(0xFF202D4D),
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
                    .widthIn(max = 360.dp)
                    .fillMaxWidth(0.9f)
                    .clip(RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp))
                    .background(Color(0xF2111A2E))
                    .pointerInput(Unit) { detectTapGestures(onTap = { }) }
                    .safeDrawingPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Pengaturan video",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f).padding(start = 4.dp),
                    )
                    IconButton(onClick = onClose) {
                        Icon(Icons.Rounded.Close, contentDescription = tr("Tutup"), tint = MaterialTheme.colorScheme.onSurface)
                    }
                }

                PanelCard(Icons.Rounded.Repeat, "Pemutaran", "Ulangi dan acak daftar video") {
                    val mode = when {
                        ui.shuffle -> 3
                        ui.repeatMode == Player.REPEAT_MODE_ALL -> 1
                        ui.repeatMode == Player.REPEAT_MODE_ONE -> 2
                        else -> 0
                    }
                    SegRow(listOf(0 to "Mati", 1 to "Semua", 2 to "Satu", 3 to "Acak"), mode) { m ->
                        if (m == 3) {
                            if (!ui.shuffle) vm.toggleShuffle()
                        } else {
                            if (ui.shuffle) vm.toggleShuffle()
                            vm.setRepeat(
                                when (m) {
                                    1 -> Player.REPEAT_MODE_ALL
                                    2 -> Player.REPEAT_MODE_ONE
                                    else -> Player.REPEAT_MODE_OFF
                                },
                            )
                        }
                    }
                }

                PanelCard(Icons.Rounded.Brightness6, "Tampilan dan suara", "Kecerahan layar dan volume") {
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
                            if (volume > 0) onVolumeChange()
                            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, volume, 0)
                        },
                        valueRange = 0f..maxVolume.toFloat(),
                    )
                }

                PanelCard(Icons.Rounded.Speed, "Kecepatan", if (ui.speed == 1f) "Normal" else "${ui.speed}x") {
                    SpeedOptions.chunked(3).forEach { row ->
                        SegRow(row.map { it to if (it == 1f) "1x" else "${it}x" }, ui.speed) { vm.setSpeed(it) }
                    }
                }

                PanelCard(Icons.Rounded.Subtitles, "Lainnya", "Subtitle, equalizer, timer") {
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
}

@Composable
private fun PanelCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GradientTile(icon, 36.dp)
            Column(modifier = Modifier.padding(start = 12.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        content()
    }
}
