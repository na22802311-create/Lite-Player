package com.liteplayer.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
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

        var openBucket by rememberSaveable { mutableStateOf<Long?>(null) }
        val groups = remember(videos) {
            videos.groupBy { it.bucketId }.values.sortedBy { it.first().folder.lowercase() }
        }
        val open = groups.firstOrNull { g -> g.first().bucketId == openBucket }
        BackHandler(enabled = open != null) { openBucket = null }
        val shown = remember(open) { open?.sortedWith(compareBy(naturalOrder<String>()) { naturalKey(it.title) }) }

        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (open != null) {
                    IconButton(onClick = { openBucket = null }) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = tr("Kembali"))
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        open?.first()?.folder ?: "Video",
                        style = MaterialTheme.typography.headlineMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "${(open ?: videos).size} video",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { vm.refreshLibrary() }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = tr("Muat ulang"))
                }
            }
            if (videos.isEmpty()) {
                EmptyState(
                    Icons.Rounded.VideoLibrary,
                    if (loading) "Memuat…" else "Tidak ada video",
                    if (loading) "Membaca pustaka video." else "Salin file video ke perangkat, lalu muat ulang daftar.",
                )
            } else if (shown == null) {
                LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
                    items(groups, key = { it.first().bucketId }) { g ->
                        val first = g.first()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .clickable { openBucket = first.bucketId }
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            GradientTile(Icons.Rounded.Folder, 48.dp)
                            Column(modifier = Modifier.weight(1f).padding(start = 14.dp)) {
                                Text(first.folder, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${g.size} video",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            } else {
                LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
                    items(shown, key = { it.id }) { video ->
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

/** Urutan alami: "Ep 2" sebelum "Ep 10". */
private fun naturalKey(s: String): String =
    Regex("\\d+").replace(s.lowercase()) { it.value.padStart(8, '0') }
