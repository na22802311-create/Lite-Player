package com.liteplayer.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
    var confirmClear by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        Text(
            "Pengaturan",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(start = 20.dp, top = 8.dp, bottom = 8.dp),
        )

        SectionHeader("Tampilan")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(ThemeMode.SYSTEM to "Sistem", ThemeMode.LIGHT to "Terang", ThemeMode.DARK to "Gelap").forEach { (mode, label) ->
                FilterChip(
                    selected = theme == mode,
                    onClick = { vm.setThemeMode(mode) },
                    label = { Text(label) },
                )
            }
        }

        Text(
            "Bahasa",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 8.dp),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(AppLanguage.SYSTEM to "Sistem", AppLanguage.ID to "Indonesia", AppLanguage.EN to "English").forEach { (code, label) ->
                FilterChip(
                    selected = language == code,
                    onClick = { vm.setLanguage(code) },
                    label = { Text(label) },
                )
            }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp, horizontal = 20.dp), color = MaterialTheme.colorScheme.outlineVariant)

        SectionHeader("Audio")
        Text(
            "Durasi minimum lagu di daftar musik (hanya file MP3)",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(start = 20.dp, top = 4.dp, bottom = 8.dp),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MinSongOptions.forEach { (seconds, label) ->
                FilterChip(
                    selected = minSong == seconds,
                    onClick = { vm.setMinSongSeconds(seconds) },
                    label = { Text(label) },
                )
            }
        }
        ActionRow(Icons.Rounded.Equalizer, "Equalizer", "Atur frekuensi suara", onOpenEqualizer)
        ActionRow(Icons.Rounded.Bedtime, "Sleep Timer", "Hentikan pemutaran otomatis", onOpenSleepTimer)
        Text(
            "Fade out sebelum timer selesai",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(start = 20.dp, top = 12.dp, bottom = 8.dp),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FadeOptions.forEach { (seconds, label) ->
                FilterChip(
                    selected = fade == seconds,
                    onClick = { vm.setFadeSeconds(seconds) },
                    label = { Text(label) },
                )
            }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp, horizontal = 20.dp), color = MaterialTheme.colorScheme.outlineVariant)

        SectionHeader("Video")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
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
        Text(
            "Hapus riwayat posisi video",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { confirmClear = true }
                .padding(horizontal = 20.dp, vertical = 14.dp),
        )

        HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp, horizontal = 20.dp), color = MaterialTheme.colorScheme.outlineVariant)

        SectionHeader("Tentang")
        Text(
            "Lite Player ${BuildConfig.VERSION_NAME}",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        Text(
            "Pemutar musik dan video offline yang ringan. Tanpa login, tanpa iklan, tanpa pengumpulan data.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 24.dp),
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

@Composable
private fun ActionRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Column(modifier = Modifier.padding(start = 16.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
