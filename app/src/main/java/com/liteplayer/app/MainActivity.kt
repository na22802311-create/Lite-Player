package com.liteplayer.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import com.liteplayer.app.ui.Text
import com.liteplayer.app.ui.enterPip
import com.liteplayer.app.ui.pipParams
import com.liteplayer.app.ui.AppLanguage
import com.liteplayer.app.ui.provideLanguage
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.liteplayer.app.ui.EqualizerSheet
import com.liteplayer.app.ui.HomeScreen
import com.liteplayer.app.ui.MiniPlayer
import com.liteplayer.app.ui.MusicScreen
import com.liteplayer.app.ui.NowPlayingScreen
import com.liteplayer.app.ui.SettingsScreen
import com.liteplayer.app.ui.SleepTimerSheet
import com.liteplayer.app.ui.VideoPlayerScreen
import com.liteplayer.app.ui.VideoScreen
import com.liteplayer.app.ui.theme.isDarkFor
import com.liteplayer.app.ui.theme.LitePlayerTheme

class MainActivity : ComponentActivity() {

    private val vm: MainViewModel by viewModels()

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        // Tekan Home saat video berjalan → masuk Picture-in-Picture.
        val ui = vm.player.value
        if (vm.pipEnabled.value && ui.isVideo && ui.isPlaying && !inPipNow()) {
            val size = vm.controller.value?.videoSize
            enterPip(this, pipParams(this, true, size?.width ?: 0, size?.height ?: 0))
        }
    }

    private fun inPipNow() = isInPictureInPictureMode

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: android.content.res.Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        vm.inPip.value = isInPictureInPictureMode
        // Jendela PiP ditutup dengan tombol X (activity sudah berhenti): hentikan pemutaran.
        if (!isInPictureInPictureMode && lifecycle.currentState == androidx.lifecycle.Lifecycle.State.CREATED) {
            vm.controller.value?.pause()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleViewIntent(intent)
    }

    /** Membuka file audio/video yang dikirim aplikasi lain (Lite Player sebagai pemutar default). */
    private fun handleViewIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_VIEW) return
        val uri = intent.data ?: return
        vm.openExternal(uri, intent.type)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handleViewIntent(intent)
        setContent {
            val themeMode by vm.themeMode.collectAsStateWithLifecycle()
            val dark = isDarkFor(themeMode)
            LaunchedEffect(dark) {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            val languageChoice by vm.language.collectAsStateWithLifecycle()
            val lang = AppLanguage.resolve(languageChoice)
            CompositionLocalProvider(provideLanguage(lang)) {
                LitePlayerTheme(themeMode) {
                    AppRoot(vm)
                }
            }
        }
    }
}

private enum class Dest(val label: String, val icon: ImageVector) {
    Home("Beranda", Icons.Rounded.Home),
    Music("Musik", Icons.Rounded.MusicNote),
    Video("Video", Icons.Rounded.VideoLibrary),
    Settings("Pengaturan", Icons.Rounded.Settings),
}

/** Navigasi bawah melayang: item aktif berbentuk pill gradient berisi ikon dan label. */
@Composable
private fun FloatingNavBar(selected: Int, onSelect: (Int) -> Unit) {
    androidx.compose.material3.Surface(
        modifier = Modifier
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .fillMaxWidth(),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        androidx.compose.foundation.layout.Row(
            modifier = Modifier.fillMaxWidth().padding(6.dp),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceEvenly,
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            Dest.entries.forEachIndexed { index, dest ->
                val on = index == selected
                androidx.compose.foundation.layout.Row(
                    modifier = Modifier
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(22.dp))
                        .then(if (on) Modifier.background(com.liteplayer.app.ui.BrandGradient) else Modifier)
                        .clickable { onSelect(index) }
                        .padding(horizontal = if (on) 18.dp else 14.dp, vertical = 10.dp),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                ) {
                    Icon(
                        dest.icon,
                        contentDescription = com.liteplayer.app.ui.tr(dest.label),
                        tint = if (on) androidx.compose.ui.graphics.Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (on) {
                        Text(
                            dest.label,
                            color = androidx.compose.ui.graphics.Color.White,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppRoot(vm: MainViewModel) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var destIndex by rememberSaveable { mutableIntStateOf(0) }
    var showNowPlaying by rememberSaveable { mutableStateOf(false) }
    var showTimer by remember { mutableStateOf(false) }
    var showEq by remember { mutableStateOf(false) }

    val ui by vm.player.collectAsStateWithLifecycle()
    val videoOpen by vm.videoScreenOpen.collectAsStateWithLifecycle()
    val fade by vm.fadeSeconds.collectAsStateWithLifecycle()
    val nowPlayingRequest by vm.requestNowPlaying.collectAsStateWithLifecycle()

    LaunchedEffect(nowPlayingRequest) {
        if (nowPlayingRequest) {
            showNowPlaying = true
            vm.consumeNowPlayingRequest()
        }
    }

    // Izin notifikasi (Android 13+) agar kontrol pemutaran muncul di notifikasi.
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    // Jangan menampilkan dialog izin saat aplikasi dibuka dari aplikasi lain untuk memutar file:
    // dialog itu dapat menutup layar pemutar dan menghentikan pemutaran.
    val launchedForView = remember {
        (context as? android.app.Activity)?.intent?.action == android.content.Intent.ACTION_VIEW
    }
    LaunchedEffect(Unit) {
        if (android.os.Build.VERSION.SDK_INT >= 33 && !launchedForView) {
            notifPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    BackHandler(enabled = showNowPlaying && !videoOpen) { showNowPlaying = false }
    BackHandler(enabled = !showNowPlaying && !videoOpen && destIndex != 0) { destIndex = 0 }

    Box(modifier = Modifier.fillMaxSize()) {
        // Layar video penuh menggantikan seluruh UI.
        if (videoOpen) {
            VideoPlayerScreen(vm)
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .statusBarsPadding(),
                ) {
                    androidx.compose.animation.Crossfade(targetState = Dest.entries[destIndex], label = "page") { page ->
                    when (page) {
                        Dest.Home -> HomeScreen(
                            vm = vm,
                            onOpenMusic = { destIndex = Dest.Music.ordinal },
                            onOpenVideo = { destIndex = Dest.Video.ordinal },
                            onOpenSleepTimer = { showTimer = true },
                        )
                        Dest.Music -> MusicScreen(vm)
                        Dest.Video -> VideoScreen(vm)
                        Dest.Settings -> SettingsScreen(
                            vm = vm,
                            onOpenSleepTimer = { showTimer = true },
                            onOpenEqualizer = { showEq = true },
                        )
                    }
                    }
                }
                if (ui.hasItem && !ui.isVideo) {
                    MiniPlayer(ui = ui, vm = vm, onOpen = { showNowPlaying = true })
                }
                FloatingNavBar(selected = destIndex, onSelect = { destIndex = it })
            }

            AnimatedVisibility(
                visible = showNowPlaying && ui.hasItem,
                enter = slideInVertically { it },
                exit = slideOutVertically { it },
            ) {
                NowPlayingScreen(
                    vm = vm,
                    onClose = { showNowPlaying = false },
                    onOpenSleepTimer = { showTimer = true },
                    onOpenEqualizer = { showEq = true },
                )
            }
        }

        if (showTimer) SleepTimerSheet(fadeSeconds = fade, onDismiss = { showTimer = false })
        if (showEq) {
            EqualizerSheet(
                onPersist = { enabled, levels -> vm.persistEqualizer(enabled, levels) },
                onDismiss = { showEq = false },
            )
        }
    }
}
