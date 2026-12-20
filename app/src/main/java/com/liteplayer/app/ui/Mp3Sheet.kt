package com.liteplayer.app.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Button
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.liteplayer.app.MainViewModel
import com.liteplayer.app.playback.Mp3Converter

/** Info video yang dikonversi: dibaca dari item yang sedang diputar. */
data class Mp3Source(val uri: Uri, val videoId: Long, val title: String, val durationMs: Long)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoToMp3Sheet(vm: MainViewModel, source: Mp3Source, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val state by vm.mp3.collectAsState()
    val running = state is MainViewModel.Mp3State.Running

    val tracks = remember(source.uri) { Mp3Converter.listAudioTracks(context, source.uri) }
    var track by remember { mutableIntStateOf(tracks.firstOrNull()?.index ?: -1) }
    var kbps by remember { mutableIntStateOf(192) }
    var name by remember { mutableStateOf(source.title.substringBeforeLast('.')) }
    var confirmOverwrite by remember { mutableStateOf(false) }
    val noFileManager = tr("Tidak ada aplikasi file manager untuk membuka folder")
    val sizeText = remember(source.uri) { fileSizeText(context, source.uri) }
    val thumb by rememberVideoThumb(source.uri, source.videoId, 160)

    val storagePermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.startMp3(source.uri, track, kbps, name, confirmOverwrite)
    }
    val start: () -> Unit = {
        val needPerm = Build.VERSION.SDK_INT < 29 &&
            androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        if (needPerm) storagePermission.launch(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
        else vm.startMp3(source.uri, track, kbps, name, confirmOverwrite)
    }

    ModalBottomSheet(
        onDismissRequest = {
            // Konversi tetap berjalan di latar jika sheet ditutup; hasil/kegagalan lama dibersihkan.
            vm.resetMp3()
            onDismiss()
        },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Video to MP3", style = MaterialTheme.typography.titleLarge)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(width = 96.dp, height = 60.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
                    thumb?.let { Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize()) }
                }
                Column(Modifier.padding(start = 12.dp)) {
                    Text(source.title, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOfNotNull(formatDuration(source.durationMs), sizeText).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            when (val st = state) {
                is MainViewModel.Mp3State.Running -> {
                    Text("Mengonversi ke MP3…", style = MaterialTheme.typography.bodyMedium)
                    LinearProgressIndicator(progress = { st.progress }, modifier = Modifier.fillMaxWidth())
                    Text("${(st.progress * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
                    OutlinedButton(onClick = { vm.cancelMp3() }, modifier = Modifier.fillMaxWidth()) { Text("Batal") }
                }

                is MainViewModel.Mp3State.Done -> {
                    Text("Konversi selesai", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    Text(st.name, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Disimpan di Music/Lite Player",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            // Dibuka di Lite Player sendiri (video akan digantikan oleh pemutar musik).
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW).setDataAndType(st.uri, "audio/mpeg").setPackage(context.packageName)
                                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
                            )
                            onDismiss()
                        }, modifier = Modifier.weight(1f)) { Text("Putar") }
                        OutlinedButton(onClick = { shareMp3(context, st.uri) }, modifier = Modifier.weight(1f)) { Text("Bagikan") }
                        OutlinedButton(onClick = { openMusicFolder(context, noFileManager) }, modifier = Modifier.weight(1f)) { Text("Buka folder") }
                    }
                    OutlinedButton(onClick = { vm.resetMp3() }, modifier = Modifier.fillMaxWidth()) { Text("Konversi lagi") }
                }

                else -> {
                    if (st is MainViewModel.Mp3State.Failed) {
                        Text(st.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                    }
                    if (tracks.isEmpty()) {
                        Text(
                            "Video ini tidak memiliki audio yang bisa dikonversi.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    } else if (tracks.size == 1) {
                        Label("Audio track: ${tracks[0].label}")
                    } else {
                        Label("Pilih audio track")
                        tracks.forEach { t ->
                            Row(
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { track = t.index }.padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(selected = track == t.index, onClick = null)
                                Text(t.label, modifier = Modifier.padding(start = 12.dp))
                            }
                        }
                    }

                    Label("Bitrate")
                    SegRow(listOf(128 to "128 kbps", 192 to "192 kbps", 320 to "320 kbps"), kbps) { kbps = it }

                    OutlinedTextField(
                        value = name,
                        onValueChange = {
                            name = it
                            confirmOverwrite = false
                        },
                        label = { Text("Nama file MP3") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions.Default,
                    )
                    Label("Lokasi penyimpanan: Music/Lite Player")

                    if (confirmOverwrite) {
                        Text(
                            "File dengan nama ini sudah ada. Ketuk lagi untuk menimpanya.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Batal") }
                        Button(
                            enabled = track >= 0 && name.isNotBlank(),
                            onClick = {
                                if (!confirmOverwrite && Mp3Converter.existing(context, name) != null) confirmOverwrite = true
                                else start()
                            },
                            modifier = Modifier.weight(1.6f),
                        ) { Text(if (confirmOverwrite) "Timpa dan konversi" else "Konversi ke MP3") }
                    }
                }
            }
        }
    }
}

@Composable
private fun Label(text: String) =
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

private fun fileSizeText(context: android.content.Context, uri: Uri): String? = try {
    context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.SIZE), null, null, null)?.use { c ->
        if (c.moveToFirst() && !c.isNull(0)) android.text.format.Formatter.formatShortFileSize(context, c.getLong(0)) else null
    }
} catch (_: Exception) {
    null
}

private fun shareMp3(context: android.content.Context, uri: Uri) {
    val send = Intent(Intent.ACTION_SEND).setType("audio/mpeg")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

private fun openMusicFolder(context: android.content.Context, noFileManager: String) {
    val dir = Uri.parse("content://com.android.externalstorage.documents/document/primary%3AMusic%2FLite%20Player")
    try {
        context.startActivity(
            Intent(Intent.ACTION_VIEW).setDataAndType(dir, "vnd.android.document/directory").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    } catch (_: Exception) {
        android.widget.Toast.makeText(context, noFileManager, android.widget.Toast.LENGTH_SHORT).show()
    }
}
