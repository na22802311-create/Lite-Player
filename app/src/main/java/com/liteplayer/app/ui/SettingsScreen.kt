package com.liteplayer.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Surface
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.Color
import com.liteplayer.app.data.Updater
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.liteplayer.app.BuildConfig
import com.liteplayer.app.MainViewModel
import com.liteplayer.app.data.ThemeMode

private val MinSongOptions = listOf(0L to "Semua", 10L to "10 dtk", 30L to "30 dtk", 60L to "1 mnt", 120L to "2 mnt")
private val FadeOptions = listOf(0L to "Mati", 5L to "5 dtk", 10L to "10 dtk", 20L to "20 dtk", 30L to "30 dtk")

@Composable
fun SettingsScreen(vm: MainViewModel, onOpenSleepTimer: () -> Unit, onOpenEqualizer: () -> Unit) {
    val theme by vm.themeMode.collectAsStateWithLifecycle()
    val fade by vm.fadeSeconds.collectAsStateWithLifecycle()
    val minSong by vm.minSongSeconds.collectAsStateWithLifecycle()
    val language by vm.language.collectAsStateWithLifecycle()
    val rememberPos by vm.rememberVideo.collectAsStateWithLifecycle()
    val screenshotPng by vm.screenshotPng.collectAsStateWithLifecycle()
    val pipEnabled by vm.pipEnabled.collectAsStateWithLifecycle()
    val thumbPreview by vm.thumbPreview.collectAsStateWithLifecycle()
    var confirmReset by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Text(
            "Pengaturan",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(start = 20.dp, top = 8.dp),
        )

        Group("Tampilan") {
            Label("Tema")
            SegRow(
                listOf(ThemeMode.SYSTEM to "Sistem", ThemeMode.LIGHT to "Terang", ThemeMode.DARK to "Gelap"),
                theme,
            ) { vm.setThemeMode(it) }
            Label("Bahasa")
            SegRow(
                listOf(AppLanguage.SYSTEM to "Sistem", AppLanguage.ID to "Indonesia", AppLanguage.EN to "English"),
                language,
            ) { vm.setLanguage(it) }
        }

        Group("Audio") {
            Label("Durasi minimum lagu di daftar musik (hanya file MP3)")
            SegRow(MinSongOptions, minSong) { vm.setMinSongSeconds(it) }
            ActionRow(Icons.Rounded.Equalizer, "Equalizer", "Atur frekuensi suara", onOpenEqualizer)
            ActionRow(Icons.Rounded.Bedtime, "Sleep Timer", "Hentikan pemutaran otomatis", onOpenSleepTimer)
            Label("Fade out sebelum timer selesai")
            SegRow(FadeOptions, fade) { vm.setFadeSeconds(it) }
        }

        Group("Video") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Ingat posisi terakhir", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "Lanjutkan video dari posisi terakhir ditonton",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = rememberPos, onCheckedChange = { vm.setRememberVideo(it) })
            }
            SwitchRow(
                "Picture-in-Picture otomatis",
                "Masuk PiP saat menekan Home ketika video diputar",
                pipEnabled,
            ) { vm.setPipEnabled(it) }
            SwitchRow(
                "Preview thumbnail timeline",
                "Tampilkan cuplikan saat menggeser bilah posisi",
                thumbPreview,
            ) { vm.setThumbPreview(it) }
            Label("Format screenshot video")
            SegRow(listOf(true to "PNG", false to "JPEG"), screenshotPng) { vm.setScreenshotPng(it) }
            Text(
                "Hapus riwayat posisi video",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { confirmClear = true }
                    .padding(vertical = 8.dp),
            )
        }

        Group("Tentang") {
            Text("Lite Player ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleMedium)
            Text(
                "Pemutar musik dan video offline yang ringan. Tanpa login, tanpa iklan, tanpa pengumpulan data.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            UpdateSection()
            Text(
                "Atur ulang pengaturan",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { confirmReset = true }
                    .padding(vertical = 8.dp),
            )
        }
    }

    if (confirmReset) {
        ConfirmDialog(
            title = "Atur ulang pengaturan?",
            message = "Tema, bahasa, equalizer, dan opsi lain kembali ke bawaan. Playlist, favorit, dan posisi video tidak dihapus.",
            confirmLabel = "Atur ulang",
            onConfirm = {
                vm.resetPreferences()
                confirmReset = false
            },
            onDismiss = { confirmReset = false },
        )
    }

    if (confirmClear) {
        ConfirmDialog(
            title = "Hapus riwayat posisi?",
            message = "Semua video akan diputar dari awal.",
            confirmLabel = "Hapus",
            onConfirm = {
                vm.clearVideoHistory()
                confirmClear = false
            },
            onDismiss = { confirmClear = false },
        )
    }
}

/** Kartu pengaturan: judul bagian di atas, isi di dalam kartu bersudut bulat. */
@Composable
private fun Group(title: String, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content,
            )
        }
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun Label(text: String) =
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

/** Pilihan segmen: lebar dibagi rata, satu baris, pilihan aktif berisi biru. */
@Composable
fun <T> SegRow(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { (value, label) ->
            val on = value == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .then(if (on) Modifier.background(BrandGradient) else Modifier)
                    .clickable { onSelect(value) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (on) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun ActionRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GradientTile(icon, 40.dp)
        Column(modifier = Modifier.padding(start = 14.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val release: Updater.Release) : UpdateState
    data object BrowserOpened : UpdateState
    data class Error(val message: String) : UpdateState
}

@Composable
private fun UpdateSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<UpdateState>(UpdateState.Idle) }
    var latestVersion by remember { mutableStateOf<String?>(null) }

    Label("Versi sekarang: ${BuildConfig.VERSION_NAME}")
    latestVersion?.let { Label("Versi terbaru: $it") }

    when (val st = state) {
        UpdateState.Checking -> Label("Memeriksa pembaruan…")
        UpdateState.UpToDate -> Label("Aplikasi sudah versi terbaru.")
        UpdateState.BrowserOpened -> Label("Unduh APK di browser, lalu buka file-nya untuk memasang pembaruan.")
        is UpdateState.Error -> Text(st.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        else -> {}
    }

    if (state !is UpdateState.Checking) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(BrandGradient)
                .clickable {
                    scope.launch {
                        state = UpdateState.Checking
                        state = try {
                            val r = Updater.latest()
                            latestVersion = r.version
                            if (Updater.isNewer(r.version, BuildConfig.VERSION_NAME)) UpdateState.Available(r) else UpdateState.UpToDate
                        } catch (e: Exception) {
                            UpdateState.Error(e.message ?: "Gagal memeriksa pembaruan.")
                        }
                    }
                }
                .padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = Color.White)
            Text("Cek Pembaruan", color = Color.White, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 8.dp))
        }
    }

    (state as? UpdateState.Available)?.let { st ->
        AlertDialog(
            onDismissRequest = { state = UpdateState.Idle },
            title = { Text("Pembaruan tersedia") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Versi sekarang: ${BuildConfig.VERSION_NAME}")
                    Text("Versi terbaru: ${st.release.version}")
                    Text("Data, playlist, pengaturan, dan riwayat tontonan tetap aman.", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    // Unduhan lewat browser: aplikasi tidak butuh izin "pasang aplikasi".
                    context.startActivity(
                        android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(st.release.apkUrl))
                            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                    state = UpdateState.BrowserOpened
                }) { Text("Update Sekarang") }
            },
            dismissButton = { TextButton(onClick = { state = UpdateState.Idle }) { Text("Nanti") } },
        )
    }
}
