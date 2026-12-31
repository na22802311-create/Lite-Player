package com.liteplayer.app.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private val Context.dataStore by preferencesDataStore(name = "lite_player_settings")

object ThemeMode {
    const val SYSTEM = "system"
    const val LIGHT = "light"
    const val DARK = "dark"
}

/** Semua pengaturan dan data ringan pengguna disimpan di DataStore (tanpa database tambahan). */
class SettingsStore(private val context: Context) {

    private val ds get() = context.dataStore

    private companion object {
        val THEME = stringPreferencesKey("theme_mode")
        val LANGUAGE = stringPreferencesKey("language")
        val FADE_SECONDS = longPreferencesKey("fade_seconds")
        val REMEMBER_VIDEO = booleanPreferencesKey("remember_video_position")
        val SCREENSHOT_PNG = booleanPreferencesKey("screenshot_png")
        val MIN_SONG_SECONDS = longPreferencesKey("min_song_seconds")
        val FAVORITES = stringSetPreferencesKey("favorites")
        val HIDDEN_FOLDERS = stringSetPreferencesKey("hidden_folders")
        val PLAYLISTS = stringPreferencesKey("playlists_json")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_LEVELS = stringPreferencesKey("eq_levels")
        val EQ_BASS = intPreferencesKey("eq_bass")
        val EQ_VIRT = intPreferencesKey("eq_virt")
        val PIP_ENABLED = booleanPreferencesKey("pip_enabled")
        val THUMB_PREVIEW = booleanPreferencesKey("thumb_preview")
        const val VIDEO_POS_PREFIX = "vpos_"
    }

    // ---------- Tampilan & umum ----------

    val themeMode: Flow<String> = ds.data.map { it[THEME] ?: ThemeMode.SYSTEM }
    suspend fun setThemeMode(mode: String) = ds.edit { it[THEME] = mode }

    /** Pilihan bahasa: "system", "id", atau "en". */
    val language: Flow<String> = ds.data.map { it[LANGUAGE] ?: "system" }
    suspend fun setLanguage(value: String) = ds.edit { it[LANGUAGE] = value }

    /** Durasi fade out musik sebelum sleep timer selesai (detik). 0 = nonaktif. */
    val fadeSeconds: Flow<Long> = ds.data.map { it[FADE_SECONDS] ?: 10L }
    suspend fun setFadeSeconds(value: Long) = ds.edit { it[FADE_SECONDS] = value }

    val rememberVideoPosition: Flow<Boolean> = ds.data.map { it[REMEMBER_VIDEO] ?: true }
    suspend fun setRememberVideoPosition(value: Boolean) = ds.edit { it[REMEMBER_VIDEO] = value }

    val screenshotPng: Flow<Boolean> = ds.data.map { it[SCREENSHOT_PNG] ?: true }
    suspend fun setScreenshotPng(value: Boolean) = ds.edit { it[SCREENSHOT_PNG] = value }

    /** Lagu lebih pendek dari ini (detik) tidak ditampilkan. 0 = tampilkan semua. */
    val minSongSeconds: Flow<Long> = ds.data.map { it[MIN_SONG_SECONDS] ?: 120L }
    suspend fun setMinSongSeconds(value: Long) = ds.edit { it[MIN_SONG_SECONDS] = value }

    // ---------- Favorit ----------

    val favorites: Flow<Set<Long>> = ds.data.map { prefs ->
        prefs[FAVORITES].orEmpty().mapNotNull { it.toLongOrNull() }.toSet()
    }

    suspend fun toggleFavorite(trackId: Long) {
        ds.edit { prefs ->
            val current = prefs[FAVORITES].orEmpty().toMutableSet()
            val key = trackId.toString()
            if (!current.add(key)) current.remove(key)
            prefs[FAVORITES] = current
        }
    }

    // ---------- Folder musik yang disembunyikan ----------

    val hiddenFolders: Flow<Set<String>> = ds.data.map { it[HIDDEN_FOLDERS].orEmpty() }

    suspend fun hideFolder(folder: String) {
        ds.edit { it[HIDDEN_FOLDERS] = it[HIDDEN_FOLDERS].orEmpty() + folder }
    }

    suspend fun unhideFolder(folder: String) {
        ds.edit { it[HIDDEN_FOLDERS] = it[HIDDEN_FOLDERS].orEmpty() - folder }
    }

    // ---------- Playlist ----------

    val playlists: Flow<List<Playlist>> = ds.data.map { parsePlaylists(it[PLAYLISTS]) }

    suspend fun createPlaylist(name: String, firstTrackId: Long? = null) {
        ds.edit { prefs ->
            val list = parsePlaylists(prefs[PLAYLISTS]).toMutableList()
            list += Playlist(
                id = UUID.randomUUID().toString(),
                name = name.trim().ifBlank { "Playlist baru" },
                trackIds = listOfNotNull(firstTrackId),
            )
            prefs[PLAYLISTS] = encodePlaylists(list)
        }
    }

    suspend fun renamePlaylist(id: String, name: String) {
        updatePlaylists { list ->
            list.map { if (it.id == id) it.copy(name = name.trim().ifBlank { it.name }) else it }
        }
    }

    suspend fun deletePlaylist(id: String) {
        updatePlaylists { list -> list.filterNot { it.id == id } }
    }

    suspend fun addToPlaylist(id: String, trackId: Long) {
        updatePlaylists { list ->
            list.map {
                if (it.id == id && trackId !in it.trackIds) it.copy(trackIds = it.trackIds + trackId) else it
            }
        }
    }

    suspend fun removeFromPlaylist(id: String, trackId: Long) {
        updatePlaylists { list ->
            list.map { if (it.id == id) it.copy(trackIds = it.trackIds - trackId) else it }
        }
    }

    private suspend fun updatePlaylists(transform: (List<Playlist>) -> List<Playlist>) {
        ds.edit { prefs ->
            prefs[PLAYLISTS] = encodePlaylists(transform(parsePlaylists(prefs[PLAYLISTS])))
        }
    }

    private fun parsePlaylists(json: String?): List<Playlist> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(json)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val ids = o.getJSONArray("tracks")
                Playlist(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    trackIds = (0 until ids.length()).map { ids.getLong(it) },
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun encodePlaylists(list: List<Playlist>): String {
        val arr = JSONArray()
        list.forEach { p ->
            arr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("tracks", JSONArray(p.trackIds))
                }
            )
        }
        return arr.toString()
    }

    // ---------- Posisi terakhir video ----------

    val videoPositions: Flow<Map<Long, Long>> = ds.data.map { prefs ->
        prefs.asMap().mapNotNull { (key, value) ->
            val name = key.name
            if (name.startsWith(VIDEO_POS_PREFIX) && value is Long) {
                name.removePrefix(VIDEO_POS_PREFIX).toLongOrNull()?.let { it to value }
            } else null
        }.toMap()
    }

    suspend fun saveVideoPosition(videoId: Long, positionMs: Long) {
        ds.edit { it[longPreferencesKey("$VIDEO_POS_PREFIX$videoId")] = positionMs }
    }

    suspend fun clearVideoPosition(videoId: Long) {
        ds.edit { it.remove(longPreferencesKey("$VIDEO_POS_PREFIX$videoId")) }
    }

    suspend fun clearAllVideoPositions() {
        ds.edit { prefs ->
            val keys: List<Preferences.Key<*>> =
                prefs.asMap().keys.filter { it.name.startsWith(VIDEO_POS_PREFIX) }
            @Suppress("UNCHECKED_CAST")
            keys.forEach { prefs.remove(it as Preferences.Key<Any>) }
        }
    }

    // ---------- Equalizer ----------

    val eqEnabled: Flow<Boolean> = ds.data.map { it[EQ_ENABLED] ?: false }
    suspend fun setEqEnabled(value: Boolean) = ds.edit { it[EQ_ENABLED] = value }

    val eqBass: Flow<Int> = ds.data.map { it[EQ_BASS] ?: 0 }
    val eqVirt: Flow<Int> = ds.data.map { it[EQ_VIRT] ?: 0 }
    suspend fun setEqEffects(bass: Int, virt: Int) = ds.edit {
        it[EQ_BASS] = bass
        it[EQ_VIRT] = virt
    }

    val pipEnabled: Flow<Boolean> = ds.data.map { it[PIP_ENABLED] ?: true }
    suspend fun setPipEnabled(value: Boolean) = ds.edit { it[PIP_ENABLED] = value }

    val thumbPreview: Flow<Boolean> = ds.data.map { it[THUMB_PREVIEW] ?: true }
    suspend fun setThumbPreview(value: Boolean) = ds.edit { it[THUMB_PREVIEW] = value }

    /** Atur ulang pengaturan ke bawaan. Playlist, favorit, folder tersembunyi, dan posisi video tidak disentuh. */
    suspend fun resetPreferences() = ds.edit {
        listOf(THEME, LANGUAGE, EQ_LEVELS).forEach { k -> it.remove(k) }
        listOf(FADE_SECONDS, MIN_SONG_SECONDS).forEach { k -> it.remove(k) }
        listOf(REMEMBER_VIDEO, SCREENSHOT_PNG, EQ_ENABLED, PIP_ENABLED, THUMB_PREVIEW).forEach { k -> it.remove(k) }
        it.remove(EQ_BASS)
        it.remove(EQ_VIRT)
    }

    /** Level per band (milibel) dipisahkan koma. */
    val eqLevels: Flow<List<Int>> = ds.data.map { prefs ->
        prefs[EQ_LEVELS].orEmpty().split(',').mapNotNull { it.trim().toIntOrNull() }
    }

    suspend fun setEqLevels(levels: List<Int>) = ds.edit { it[EQ_LEVELS] = levels.joinToString(",") }
}
