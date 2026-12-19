package com.liteplayer.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.liteplayer.app.MainViewModel
import com.liteplayer.app.playback.MediaItems
import com.liteplayer.app.playback.SleepTimer
import com.liteplayer.app.playback.TimerPhase

@Composable
fun HomeScreen(
    vm: MainViewModel,
    onOpenMusic: () -> Unit,
    onOpenVideo: () -> Unit,
    onOpenSleepTimer: () -> Unit,
) {
    MediaPermissionGate(onGranted = { vm.refreshLibrary() }) {
        val tracks by vm.tracks.collectAsStateWithLifecycle()
        val videos by vm.videos.collectAsStateWithLifecycle()
        val positions by vm.videoPositions.collectAsStateWithLifecycle()
        val ui by vm.player.collectAsStateWithLifecycle()

        val resumeVideos = androidx.compose.runtime.remember(videos, positions) {
            videos.filter { (positions[it.id] ?: 0L) > 0L }.take(5)
        }
        val recentTracks = androidx.compose.runtime.remember(tracks) {
            tracks.sortedByDescending { it.dateAdded }.take(5)
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 16.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GradientTile(Icons.Rounded.MusicNote, size = 48.dp)
                    Column(modifier = Modifier.padding(start = 14.dp)) {
                        Text("Lite Player", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "Musik dan video offline",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    StatCard(Icons.Rounded.MusicNote, "${tracks.size}", "Lagu", Modifier.weight(1f), onOpenMusic)
                    StatCard(Icons.Rounded.VideoLibrary, "${videos.size}", "Video", Modifier.weight(1f), onOpenVideo)
                }
            }
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .clickable(onClick = onOpenSleepTimer),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        GradientTile(Icons.Rounded.Bedtime, size = 40.dp)
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 16.dp),
                        ) {
                            Text("Sleep Timer", style = MaterialTheme.typography.titleSmall)
                            TimerSubtitle()
                        }
                    }
                }
            }
            if (tracks.isNotEmpty()) {
                item {
                    Button(
                        onClick = { vm.playTrackShuffled(tracks) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = Color.White),
                        contentPadding = PaddingValues(vertical = 14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 16.dp)
                            .background(BrandGradient, RoundedCornerShape(24.dp)),
                    ) {
                        Icon(Icons.Rounded.Shuffle, contentDescription = null)
                        Text("Putar semua acak", modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
            if (resumeVideos.isNotEmpty()) {
                item { SectionHeader("Lanjutkan menonton") }
                items(resumeVideos, key = { "v${it.id}" }) { video ->
                    VideoRow(video = video, resumeMs = positions[video.id], onClick = { vm.playVideo(video) })
                }
            }
            if (recentTracks.isNotEmpty()) {
                item { SectionHeader("Baru ditambahkan") }
                items(recentTracks, key = { "t${it.id}" }) { track ->
                    TrackRow(
                        track = track,
                        isCurrent = ui.mediaId == MediaItems.PREFIX_AUDIO + track.id,
                        onClick = { vm.playTracks(recentTracks, recentTracks.indexOf(track)) },
                    )
                }
            }
            if (tracks.isEmpty() && videos.isEmpty()) {
                item {
                    Text(
                        "Belum ada media di perangkat ini. Salin file musik atau video, lalu buka tab Musik atau Video dan muat ulang.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun StatCard(icon: ImageVector, value: String, label: String, modifier: Modifier, onClick: () -> Unit) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GradientTile(icon, size = 40.dp)
            Column(modifier = Modifier.padding(start = 14.dp)) {
                Text(value, style = MaterialTheme.typography.titleLarge)
                Text(
                    label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun TimerSubtitle() {
    val timer by SleepTimer.state.collectAsStateWithLifecycle()
    Text(
        when (timer.phase) {
            TimerPhase.Idle -> "Hentikan pemutaran otomatis"
            TimerPhase.Running -> "Berhenti dalam ${formatDuration(timer.remainingMs)}"
            TimerPhase.Paused -> "Dijeda · sisa ${formatDuration(timer.remainingMs)}"
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
