package com.liteplayer.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.liteplayer.app.playback.SleepTimer
import com.liteplayer.app.playback.TimerPhase

private val Presets = listOf(5, 10, 15, 30, 45, 60)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SleepTimerSheet(fadeSeconds: Long, onDismiss: () -> Unit) {
    val state by SleepTimer.state.collectAsStateWithLifecycle()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Bedtime, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    "Sleep Timer",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(start = 10.dp),
                )
            }
            if (state.phase == TimerPhase.Idle) {
                TimerSetup(fadeSeconds = fadeSeconds, onStarted = onDismiss)
            } else {
                TimerRunning(
                    remainingMs = state.remainingMs,
                    totalMs = state.totalMs,
                    paused = state.phase == TimerPhase.Paused,
                    endOfItem = state.endOfItem,
                )
            }
        }
    }
}

@Composable
private fun TimerSetup(fadeSeconds: Long, onStarted: () -> Unit) {
    var selected by remember { mutableStateOf<Int?>(15) }
    var manual by remember { mutableStateOf("") }
    val manualMinutes = manual.toIntOrNull()
    val minutes = manualMinutes ?: selected ?: 0

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Presets.chunked(3).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                row.forEach { m ->
                    FilterChip(
                        selected = manualMinutes == null && selected == m,
                        onClick = {
                            selected = m
                            manual = ""
                        },
                        label = { Text("$m menit") },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        OutlinedTextField(
            value = manual,
            onValueChange = { input ->
                manual = input.filter { it.isDigit() }.take(3)
            },
            label = { Text("Atur manual (menit)") },
            placeholder = { Text("1 – 720") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
        )
        val fadeText = if (fadeSeconds > 0) {
            "Musik memudar perlahan selama $fadeSeconds detik terakhir, lalu pemutaran berhenti."
        } else {
            "Pemutaran berhenti otomatis saat waktu habis."
        }
        Text(
            fadeText,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FilterChip(
            selected = false,
            onClick = {
                SleepTimer.startAfterCurrent()
                onStarted()
            },
            label = { Text("Berhenti setelah lagu/video ini selesai") },
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = {
                SleepTimer.start(minutes.coerceIn(1, 720) * 60_000L)
                onStarted()
            },
            enabled = minutes in 1..720,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Mulai")
        }
    }
}

@Composable
private fun TimerRunning(remainingMs: Long, totalMs: Long, paused: Boolean, endOfItem: Boolean = false) {
    val target = if (totalMs > 0) remainingMs.toFloat() / totalMs.toFloat() else 0f
    val progress by animateFloatAsState(target.coerceIn(0f, 1f), label = "timerProgress")
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = formatDuration(remainingMs),
            style = MaterialTheme.typography.displayMedium,
            color = if (paused) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = if (endOfItem) "Berhenti setelah media ini selesai" else if (paused) "Dijeda" else "Berjalan",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp, bottom = 16.dp),
        )
        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (endOfItem) {
                // Mode "setelah selesai" tidak bisa dijeda: hanya dibatalkan.
            } else if (paused) {
                FilledTonalButton(onClick = { SleepTimer.resume() }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Text("Lanjutkan", modifier = Modifier.padding(start = 6.dp))
                }
            } else {
                FilledTonalButton(onClick = { SleepTimer.pause() }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Pause, contentDescription = null)
                    Text("Jeda", modifier = Modifier.padding(start = 6.dp))
                }
            }
            OutlinedButton(onClick = { SleepTimer.cancel() }, modifier = Modifier.weight(1f)) {
                Text("Batalkan")
            }
        }
    }
}
