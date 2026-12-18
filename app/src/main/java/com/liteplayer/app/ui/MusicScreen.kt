package com.liteplayer.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.liteplayer.app.MainViewModel
import com.liteplayer.app.data.Playlist
import com.liteplayer.app.data.Track
import com.liteplayer.app.playback.MediaItems

private val TabTitles = listOf("Lagu", "Folder", "Playlist", "Favorit")

@Composable
fun MusicScreen(vm: MainViewModel) {
    MediaPermissionGate(onGranted = { vm.refreshLibrary() }) {
        MusicContent(vm)
    }
}

@Composable
private fun MusicContent(vm: MainViewModel) {
    val tracks by vm.tracks.collectAsStateWithLifecycle()
    val favorites by vm.favorites.collectAsStateWithLifecycle()
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    val ui by vm.player.collectAsStateWithLifecycle()
    val hiddenFolders by vm.hiddenFolders.collectAsStateWithLifecycle()

    var tab by rememberSaveable { mutableIntStateOf(0) }
    var openPlaylistId by rememberSaveable { mutableStateOf<String?>(null) }
    val openPlaylist = playlists.firstOrNull { it.id == openPlaylistId }
    var openFolderKey by rememberSaveable { mutableStateOf<String?>(null) }
    val openFolder = openFolderKey

    BackHandler(enabled = openPlaylist != null || openFolder != null) {
        if (openFolder != null) openFolderKey = null else openPlaylistId = null
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            "Musik",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(start = 20.dp, top = 8.dp, bottom = 8.dp),
        )
        TabRow(
            selectedTabIndex = tab,
            containerColor = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.primary,
        ) {
            TabTitles.forEachIndexed { index, title ->
                Tab(
                    selected = tab == index,
                    onClick = {
                        tab = index
                        openPlaylistId = null
                        openFolderKey = null
                    },
                    text = { Text(title) },
                )
            }
        }

        when {
            tab == 0 -> SongsTab(vm, tracks, favorites, playlists, ui.mediaId)
            tab == 1 && openFolder != null -> FolderDetail(
                vm = vm,
                folder = openFolder,
                tracks = tracks,
                favorites = favorites,
                playlists = playlists,
                currentMediaId = ui.mediaId,
                onBack = { openFolderKey = null },
            )
            tab == 1 -> FoldersTab(
                tracks = tracks,
                hidden = hiddenFolders,
                onOpen = { openFolderKey = it },
                onHide = { vm.hideFolder(it) },
                onUnhide = { vm.unhideFolder(it) },
            )
            tab == 2 && openPlaylist != null -> PlaylistDetail(
                vm = vm,
                playlist = openPlaylist,
                tracks = tracks,
                favorites = favorites,
                playlists = playlists,
                currentMediaId = ui.mediaId,
                onBack = { openPlaylistId = null },
            )
            tab == 2 -> PlaylistsTab(vm, playlists, onOpen = { openPlaylistId = it.id })
            else -> {
                val favTracks = tracks.filter { it.id in favorites }
                TrackList(
                    vm = vm,
                    tracks = favTracks,
                    favorites = favorites,
                    playlists = playlists,
                    currentMediaId = ui.mediaId,
                    emptyTitle = "Belum ada favorit",
                    emptyMessage = "Ketuk ikon hati pada lagu untuk menambahkannya ke sini.",
                    header = null,
                )
            }
        }
    }
}

@Composable
private fun SongsTab(
    vm: MainViewModel,
    tracks: List<Track>,
    favorites: Set<Long>,
    playlists: List<Playlist>,
    currentMediaId: String?,
) {
    val loading by vm.loading.collectAsStateWithLifecycle()
    TrackList(
        vm = vm,
        tracks = tracks,
        favorites = favorites,
        playlists = playlists,
        currentMediaId = currentMediaId,
        emptyTitle = if (loading) "Memuat…" else "Tidak ada lagu",
        emptyMessage = if (loading) "Membaca pustaka musik." else "Salin file musik ke perangkat, lalu muat ulang daftar.",
        header = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "${tracks.size} lagu",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                FilledTonalButton(onClick = { vm.playTrackShuffled(tracks) }, enabled = tracks.isNotEmpty()) {
                    Icon(Icons.Rounded.Shuffle, contentDescription = null)
                    Text("Acak", modifier = Modifier.padding(start = 6.dp))
                }
                IconButton(onClick = { vm.refreshLibrary() }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Muat ulang")
                }
            }
        },
    )
}

@Composable
private fun TrackList(
    vm: MainViewModel,
    tracks: List<Track>,
    favorites: Set<Long>,
    playlists: List<Playlist>,
    currentMediaId: String?,
    emptyTitle: String,
    emptyMessage: String,
    header: @Composable (() -> Unit)?,
    onRemove: ((Track) -> Unit)? = null,
) {
    var pickFor by remember { mutableStateOf<Track?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        header?.invoke()
        if (tracks.isEmpty()) {
            EmptyState(Icons.Rounded.MusicNote, emptyTitle, emptyMessage)
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 16.dp),
            ) {
                itemsIndexed(tracks, key = { _, t -> t.id }) { index, track ->
                    TrackRow(
                        track = track,
                        isCurrent = currentMediaId == MediaItems.PREFIX_AUDIO + track.id,
                        onClick = { vm.playTracks(tracks, index) },
                        trailing = {
                            TrackActions(
                                isFavorite = track.id in favorites,
                                onToggleFavorite = { vm.toggleFavorite(track.id) },
                                onAddToPlaylist = { pickFor = track },
                                onRemove = onRemove?.let { remove -> { remove(track) } },
                            )
                        },
                    )
                }
            }
        }
    }

    pickFor?.let { track ->
        AddToPlaylistDialog(
            playlists = playlists,
            onPick = {
                vm.addToPlaylist(it.id, track.id)
                pickFor = null
            },
            onCreateNew = {
                vm.createPlaylist(it, track.id)
                pickFor = null
            },
            onDismiss = { pickFor = null },
        )
    }
}

@Composable
private fun TrackActions(
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onRemove: (() -> Unit)?,
) {
    var menu by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onToggleFavorite) {
            Icon(
                if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = "Favorit",
                tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Box {
            IconButton(onClick = { menu = true }) {
                Icon(Icons.Rounded.MoreVert, contentDescription = "Opsi", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text("Tambah ke playlist") },
                    onClick = {
                        menu = false
                        onAddToPlaylist()
                    },
                )
                if (onRemove != null) {
                    DropdownMenuItem(
                        text = { Text("Hapus dari playlist") },
                        onClick = {
                            menu = false
                            onRemove()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaylistsTab(vm: MainViewModel, playlists: List<Playlist>, onOpen: (Playlist) -> Unit) {
    var creating by remember { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "${playlists.size} playlist",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            FilledTonalButton(onClick = { creating = true }) { Text("Playlist baru") }
        }
        if (playlists.isEmpty()) {
            EmptyState(
                Icons.AutoMirrored.Rounded.QueueMusic,
                "Belum ada playlist",
                "Buat playlist untuk mengelompokkan lagu favorit Anda.",
            )
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
                itemsIndexed(playlists, key = { _, p -> p.id }) { _, p ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpen(p) }
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.QueueMusic,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 16.dp),
                        ) {
                            Text(p.name, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "${p.trackIds.size} lagu",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
    if (creating) {
        TextInputDialog(
            title = "Playlist baru",
            initial = "",
            confirmLabel = "Buat",
            onConfirm = {
                vm.createPlaylist(it)
                creating = false
            },
            onDismiss = { creating = false },
        )
    }
}

@Composable
private fun PlaylistDetail(
    vm: MainViewModel,
    playlist: Playlist,
    tracks: List<Track>,
    favorites: Set<Long>,
    playlists: List<Playlist>,
    currentMediaId: String?,
    onBack: () -> Unit,
) {
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val byId = remember(tracks) { tracks.associateBy { it.id } }
    val items = playlist.trackIds.mapNotNull { byId[it] }

    TrackList(
        vm = vm,
        tracks = items,
        favorites = favorites,
        playlists = playlists,
        currentMediaId = currentMediaId,
        emptyTitle = "Playlist kosong",
        emptyMessage = "Tambahkan lagu dari tab Lagu lewat menu ⋮.",
        onRemove = { vm.removeFromPlaylist(playlist.id, it.id) },
        header = {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali")
                    }
                    Text(
                        playlist.name,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                    )
                    IconButton(onClick = { renaming = true }) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Ganti nama")
                    }
                    IconButton(onClick = { deleting = true }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Hapus playlist")
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledTonalButton(onClick = { vm.playTracks(items, 0) }, enabled = items.isNotEmpty()) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Text("Putar", modifier = Modifier.padding(start = 6.dp))
                    }
                    TextButton(onClick = { vm.playTrackShuffled(items) }, enabled = items.isNotEmpty()) {
                        Icon(Icons.Rounded.Shuffle, contentDescription = null)
                        Text("Acak", modifier = Modifier.padding(start = 6.dp))
                    }
                }
            }
        },
    )

    if (renaming) {
        TextInputDialog(
            title = "Ganti nama playlist",
            initial = playlist.name,
            confirmLabel = "Simpan",
            onConfirm = {
                vm.renamePlaylist(playlist.id, it)
                renaming = false
            },
            onDismiss = { renaming = false },
        )
    }
    if (deleting) {
        ConfirmDialog(
            title = "Hapus playlist?",
            message = "Playlist \"${playlist.name}\" akan dihapus. File lagu tidak ikut terhapus.",
            confirmLabel = "Hapus",
            onConfirm = {
                vm.deletePlaylist(playlist.id)
                deleting = false
                onBack()
            },
            onDismiss = { deleting = false },
        )
    }
}

private fun folderTitle(folder: String): String =
    if (folder.isBlank()) "Penyimpanan internal" else folder.trim('/').substringAfterLast('/')

/** Daftar folder yang berisi musik (termasuk subfolder). Folder yang bukan musik bisa disembunyikan. */
@Composable
private fun FoldersTab(
    tracks: List<Track>,
    hidden: Set<String>,
    onOpen: (String) -> Unit,
    onHide: (String) -> Unit,
    onUnhide: (String) -> Unit,
) {
    val groups = remember(tracks) {
        tracks.groupBy { it.folder }.entries.sortedBy { folderTitle(it.key).lowercase() }
    }
    var manage by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        if (hidden.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { manage = true }
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "${hidden.size} folder disembunyikan",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Text("Kelola", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
        }
        if (groups.isEmpty()) {
            EmptyState(Icons.Rounded.Folder, "Belum ada folder musik", "Folder yang berisi musik akan muncul di sini.")
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 16.dp),
            ) {
                itemsIndexed(groups, key = { _, g -> g.key }) { _, g ->
                    var menu by remember { mutableStateOf(false) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpen(g.key) }
                            .padding(start = 20.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 16.dp),
                        ) {
                            Text(folderTitle(g.key), style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                            Text(
                                "${g.value.size} lagu" + if (g.key.isNotBlank()) " · ${g.key}" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                        Box {
                            IconButton(onClick = { menu = true }) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = "Opsi folder", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(
                                    text = { Text("Sembunyikan folder") },
                                    onClick = {
                                        menu = false
                                        onHide(g.key)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (manage) {
        AlertDialog(
            onDismissRequest = { manage = false },
            title = { Text("Folder disembunyikan") },
            text = {
                Column {
                    if (hidden.isEmpty()) Text("Tidak ada folder yang disembunyikan.")
                    hidden.sorted().forEach { folder ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                if (folder.isBlank()) "Penyimpanan internal" else folder,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { onUnhide(folder) }) { Text("Tampilkan") }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { manage = false }) { Text("Tutup") } },
        )
    }
}

@Composable
private fun FolderDetail(
    vm: MainViewModel,
    folder: String,
    tracks: List<Track>,
    favorites: Set<Long>,
    playlists: List<Playlist>,
    currentMediaId: String?,
    onBack: () -> Unit,
) {
    val items = remember(tracks, folder) { tracks.filter { it.folder == folder } }
    TrackList(
        vm = vm,
        tracks = items,
        favorites = favorites,
        playlists = playlists,
        currentMediaId = currentMediaId,
        emptyTitle = "Folder kosong",
        emptyMessage = "Tidak ada musik di folder ini.",
        header = {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali")
                    }
                    Text(
                        folderTitle(folder),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledTonalButton(onClick = { vm.playTracks(items, 0) }, enabled = items.isNotEmpty()) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Text("Putar", modifier = Modifier.padding(start = 6.dp))
                    }
                    TextButton(onClick = { vm.playTrackShuffled(items) }, enabled = items.isNotEmpty()) {
                        Icon(Icons.Rounded.Shuffle, contentDescription = null)
                        Text("Acak", modifier = Modifier.padding(start = 6.dp))
                    }
                }
            }
        },
    )
}
