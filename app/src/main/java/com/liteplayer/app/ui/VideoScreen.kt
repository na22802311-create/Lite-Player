package com.liteplayer.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.liteplayer.app.MainViewModel

@Composable
fun VideoScreen(vm: MainViewModel) {
    MediaPermissionGate(onGranted = { vm.refreshLibrary() }) {
        val videos by vm.videos.collectAsStateWithLifecycle()
        val positions by vm.videoPositions.collectAsStateWithLifecycle()
        val loading by vm.loading.collectAsStateWithLifecycle()

        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Video", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "${videos.size} video",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { vm.refreshLibrary() }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Muat ulang")
                }
            }
            if (videos.isEmpty()) {
                EmptyState(
                    Icons.Rounded.VideoLibrary,
                    if (loading) "Memuat…" else "Tidak ada video",
                    if (loading) "Membaca pustaka video." else "Salin file video ke perangkat, lalu muat ulang daftar.",
                )
            } else {
                LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
                    items(videos, key = { it.id }) { video ->
                        VideoRow(
                            video = video,
                            resumeMs = positions[video.id],
                            onClick = { vm.playVideo(video) },
                        )
                    }
                }
            }
        }
    }
}
