package com.liteplayer.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidedValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import java.util.Locale

/** Kode bahasa pilihan pengguna. */
object AppLanguage {
    const val SYSTEM = "system"
    const val ID = "id"
    const val EN = "en"

    /** Ubah pilihan pengguna (system/id/en) menjadi bahasa efektif (id/en). */
    fun resolve(choice: String): String = when (choice) {
        ID -> ID
        EN -> EN
        else -> if (Locale.getDefault().language in setOf("id", "in")) ID else EN
    }
}

val LocalLang = staticCompositionLocalOf { AppLanguage.ID }

fun provideLanguage(lang: String): ProvidedValue<String> = LocalLang provides lang

/**
 * Teks sumber di kode berbahasa Indonesia. Untuk bahasa lain, teks diterjemahkan saat ditampilkan:
 * pertama dicocokkan persis, lalu lewat pola (angka, nama, dsb).
 */
fun translate(text: String, lang: String): String {
    if (lang == AppLanguage.ID || text.isEmpty()) return text
    EnglishExact[text]?.let { return it }
    var out = text
    for ((regex, replacement) in EnglishPatterns) out = regex.replace(out, replacement)
    return out
}

@Composable
fun tr(text: String): String {
    val lang = LocalLang.current
    return remember(text, lang) { translate(text, lang) }
}

/** Pengganti Text Material3: semua teks UI melewati terjemahan. */
@Composable
fun Text(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null,
    style: TextStyle = LocalTextStyle.current,
) {
    androidx.compose.material3.Text(
        text = tr(text),
        modifier = modifier,
        color = color,
        fontSize = fontSize,
        fontStyle = fontStyle,
        fontWeight = fontWeight,
        fontFamily = fontFamily,
        letterSpacing = letterSpacing,
        textDecoration = textDecoration,
        textAlign = textAlign,
        lineHeight = lineHeight,
        overflow = overflow,
        softWrap = softWrap,
        maxLines = maxLines,
        minLines = minLines,
        onTextLayout = onTextLayout,
        style = style,
    )
}

private val EnglishPatterns: List<Pair<Regex, String>> = listOf(
    Regex("""Audio track: (.+)""") to "Audio track: $1",
    Regex("""Format audio \((.+)\) tidak didukung oleh dekoder perangkat\.""") to "Audio format ($1) is not supported by this device's decoder.",
    Regex("""Konversi gagal: (.+)""") to "Conversion failed: $1",
    Regex("""Encoder MP3 gagal \(kode (-?\d+)\)\.""") to "MP3 encoder failed (code $1).",
    Regex("""Versi sekarang: (.+)""") to "Current version: $1",
    Regex("""Versi terbaru: (.+)""") to "Latest version: $1",
    Regex("""Server GitHub membalas (\d+)\.""") to "GitHub server replied $1.",
    Regex("""Unduhan gagal \((\d+)\)\.""") to "Download failed ($1).",
    Regex("""Playlist "(.*)" akan dihapus\. File lagu tidak ikut terhapus\.""") to "Playlist \"$1\" will be deleted. Song files are not deleted.",
    Regex("""Musik memudar perlahan selama (\d+) detik terakhir, lalu pemutaran berhenti\.""") to "Music fades out over the last $1 seconds, then playback stops.",
    Regex("""(\d+) folder disembunyikan""") to "$1 hidden folders",
    Regex("""Dijeda · sisa (.+)""") to "Paused · $1 left",
    Regex("""Berhenti dalam (.+)""") to "Stops in $1",
    Regex("""Kecerahan (\d+)%""") to "Brightness $1%",
    Regex("""Antrean · """) to "Queue · ",
    Regex("""(\d+) lagu\b""") to "$1 songs",
    Regex("""(\d+) playlist\b""") to "$1 playlists",
    Regex("""(\d+) menit\b""") to "$1 minutes",
    Regex("""(\d+) mnt\b""") to "$1 min",
    Regex("""(\d+) dtk\b""") to "$1 sec",
    Regex(""" · Lanjut """) to " · Resume ",
    Regex("""Artis tidak dikenal""") to "Unknown artist",
    Regex("""Album tidak dikenal""") to "Unknown album",
    Regex("""Tanpa judul""") to "Untitled",
)

private val EnglishExact: Map<String, String> = mapOf(
    // Tahap 1 pembaruan besar
    "Picture-in-Picture otomatis" to "Automatic Picture-in-Picture",
    "Masuk PiP saat menekan Home ketika video diputar" to "Enter PiP when you press Home while a video is playing",
    "Preview thumbnail timeline" to "Timeline thumbnail preview",
    "Tampilkan cuplikan saat menggeser bilah posisi" to "Show a preview while dragging the seek bar",
    "Atur ulang pengaturan" to "Reset settings",
    "Atur ulang pengaturan?" to "Reset settings?",
    "Tema, bahasa, equalizer, dan opsi lain kembali ke bawaan. Playlist, favorit, dan posisi video tidak dihapus." to "Theme, language, equalizer and other options return to defaults. Playlists, favorites and video positions are kept.",
    "Tentukan titik A lebih dulu" to "Set point A first",
    "Berhenti setelah lagu/video ini selesai" to "Stop after this song/video ends",
    "Berhenti setelah media ini selesai" to "Stops after this media ends",
    "Sebagian efek (Bass Boost / Virtualizer) tidak didukung perangkat ini." to "Some effects (Bass Boost / Virtualizer) are not supported on this device.",
    "Reset" to "Reset",
    // Video to MP3
    "Bagikan" to "Share",
    "Buka folder" to "Open folder",
    "Konversi ke MP3" to "Convert to MP3",
    "Video to MP3" to "Video to MP3",
    "Mengonversi ke MP3…" to "Converting to MP3…",
    "Konversi selesai" to "Conversion complete",
    "Disimpan di Music/Lite Player" to "Saved to Music/Lite Player",
    "Konversi lagi" to "Convert again",
    "Pilih audio track" to "Choose audio track",
    "Nama file MP3" to "MP3 file name",
    "Lokasi penyimpanan: Music/Lite Player" to "Save location: Music/Lite Player",
    "File dengan nama ini sudah ada. Ketuk lagi untuk menimpanya." to "A file with this name already exists. Tap again to overwrite it.",
    "Timpa dan konversi" to "Overwrite and convert",
    "Video ini tidak memiliki audio yang bisa dikonversi." to "This video has no audio that can be converted.",
    "Tidak ada aplikasi file manager untuk membuka folder" to "No file manager app to open the folder",
    "Tidak bisa membuat file di Music/Lite Player." to "Could not create the file in Music/Lite Player.",
    "Encoder MP3 tidak tersedia di perangkat ini." to "The MP3 encoder is not available on this device.",
    "File video tidak bisa dibaca." to "The video file could not be read.",
    "Video ini tidak memiliki audio." to "This video has no audio.",
    "Format audio tidak dikenali." to "Unknown audio format.",
    // Video v2
    "Screenshot disimpan di Galeri (Lite Player)" to "Screenshot saved to Gallery (Lite Player)",
    "Screenshot gagal disimpan" to "Screenshot could not be saved",
    "Izin penyimpanan diperlukan untuk screenshot" to "Storage permission is required for screenshots",
    "Video belum siap untuk di-screenshot" to "The video is not ready for a screenshot",
    "Format screenshot video" to "Video screenshot format",
    "Jalur audio" to "Audio track",
    "Video ini tidak memiliki jalur audio." to "This video has no audio track.",
    "Video ini hanya memiliki satu jalur audio:" to "This video has only one audio track:",
    "Bisukan suara" to "Mute",
    "Suara dinyalakan" to "Unmute",
    "Picture-in-Picture" to "Picture-in-Picture",
    "Pemutaran" to "Playback",
    "Ulangi dan acak daftar video" to "Repeat and shuffle the video list",
    "Tampilan dan suara" to "Display and sound",
    "Kecerahan layar dan volume" to "Screen brightness and volume",
    "Lainnya" to "More",
    "Subtitle, equalizer, timer" to "Subtitles, equalizer, timer",
    // Pembaruan
    "Tema" to "Theme",
    "Cek Pembaruan" to "Check for Updates",
    "Update Sekarang" to "Update Now",
    "Nanti" to "Later",
    "Pembaruan tersedia" to "Update available",
    "Memeriksa pembaruan…" to "Checking for updates…",
    "Aplikasi sudah versi terbaru." to "The app is up to date.",
    "Data, playlist, pengaturan, dan riwayat tontonan tetap aman." to "Your data, playlists, settings and watch history stay safe.",
    "Unduh APK di browser, lalu buka file-nya untuk memasang pembaruan." to "Download the APK in your browser, then open the file to install the update.",
    "Rilis tidak ditemukan atau repositori privat." to "Release not found, or the repository is private.",
    "Rilis tidak berisi file APK." to "The release has no APK file.",
    "Unduhan harus lewat HTTPS." to "Downloads must use HTTPS.",
    "Unduhan tidak lengkap." to "Download incomplete.",
    "Gagal memeriksa pembaruan." to "Could not check for updates.",
    "Unduhan gagal." to "Download failed.",
    // Navigasi
    "Beranda" to "Home",
    "Musik" to "Music",
    "Video" to "Video",
    "Pengaturan" to "Settings",
    // Beranda
    "Lite Player" to "Lite Player",
    "Musik dan video offline" to "Offline music and video",
    "Lanjutkan menonton" to "Continue watching",
    "Baru ditambahkan" to "Recently added",
    "Putar semua acak" to "Shuffle all",
    "Lagu" to "Songs",
    "Belum ada media di perangkat ini. Salin file musik atau video, lalu buka tab Musik atau Video dan muat ulang." to
        "No media on this device yet. Copy music or video files, then open the Music or Video tab and reload.",
    // Musik
    "Folder" to "Folders",
    "Playlist" to "Playlists",
    "Favorit" to "Favorites",
    "Tidak ada lagu" to "No songs",
    "Salin file musik ke perangkat, lalu muat ulang daftar." to "Copy music files to the device, then reload the list.",
    "Membaca pustaka musik." to "Reading music library.",
    "Memuat…" to "Loading…",
    "Muat ulang" to "Reload",
    "Belum ada favorit" to "No favorites yet",
    "Ketuk ikon hati pada lagu untuk menambahkannya ke sini." to "Tap the heart icon on a song to add it here.",
    "Belum ada folder musik" to "No music folders yet",
    "Folder yang berisi musik akan muncul di sini." to "Folders that contain music will appear here.",
    "Folder kosong" to "Empty folder",
    "Tidak ada musik di folder ini." to "There is no music in this folder.",
    "Penyimpanan internal" to "Internal storage",
    "Sembunyikan folder" to "Hide folder",
    "Opsi folder" to "Folder options",
    "Opsi" to "Options",
    "Kelola" to "Manage",
    "Tampilkan" to "Show",
    "Folder disembunyikan" to "Hidden folders",
    "Tidak ada folder yang disembunyikan." to "No hidden folders.",
    "Tutup" to "Close",
    "Belum ada playlist" to "No playlists yet",
    "Buat playlist untuk mengelompokkan lagu favorit Anda." to "Create a playlist to group your favorite songs.",
    "Playlist kosong" to "Empty playlist",
    "Tambahkan lagu dari tab Lagu lewat menu ⋮." to "Add songs from the Songs tab using the ⋮ menu.",
    "Playlist baru" to "New playlist",
    "Nama playlist" to "Playlist name",
    "Ganti nama playlist" to "Rename playlist",
    "Ganti nama" to "Rename",
    "Hapus playlist" to "Delete playlist",
    "Hapus playlist?" to "Delete playlist?",
    "Hapus dari playlist" to "Remove from playlist",
    "Tambahkan ke playlist" to "Add to playlist",
    "Tambah ke playlist" to "Add to playlist",
    "Simpan" to "Save",
    "Buat" to "Create",
    "Batal" to "Cancel",
    "Hapus" to "Delete",
    "Acak" to "Shuffle",
    // Sedang diputar
    "Sedang diputar" to "Now playing",
    "Antrean lagu" to "Song queue",
    "Sebelumnya" to "Previous",
    "Berikutnya" to "Next",
    "Putar" to "Play",
    "Jeda" to "Pause",
    "Ulangi" to "Repeat",
    // Video
    "Tidak ada video" to "No videos",
    "Salin file video ke perangkat, lalu muat ulang daftar." to "Copy video files to the device, then reload the list.",
    "Membaca pustaka video." to "Reading video library.",
    "Muat ulang video" to "Reload video",
    "Kembali" to "Back",
    "Layar dikunci" to "Screen locked",
    "Buka kunci" to "Unlock",
    "Kunci layar" to "Lock screen",
    "Isi layar penuh" to "Fill screen",
    "Sesuaikan layar" to "Fit screen",
    "Rotasi otomatis" to "Auto rotate",
    "Kunci landscape" to "Lock landscape",
    "Kunci portrait" to "Lock portrait",
    "Mode rotasi layar" to "Screen rotation mode",
    "Pengaturan video" to "Video settings",
    "Video sebelumnya" to "Previous video",
    "Video berikutnya" to "Next video",
    "Mundur 10 detik" to "Rewind 10 seconds",
    "Rasio layar" to "Aspect ratio",
    "Cocokkan" to "Fit",
    "Rasio" to "Ratio",
    "Layar" to "Screen",
    "Standar" to "Standard",
    "Sinema" to "Cinema",
    "Isi" to "Fill",
    "Asli" to "Original",
    "Rentangkan" to "Stretch",
    "Rasio standar" to "Standard ratios",
    "Rasio sinema" to "Cinema ratios",
    "Video tidak bisa diputar di perangkat ini. Kemungkinan kodek video tidak didukung." to
        "This video can't be played on this device. The video codec may not be supported.",
    "Maju 10 detik" to "Forward 10 seconds",
    "Mode pengulangan" to "Repeat mode",
    "Mati" to "Off",
    "Semua" to "All",
    "Satu" to "One",
    "Ulangi satu" to "Repeat one",
    "Ulangi semua" to "Repeat all",
    "Kecerahan" to "Brightness",
    "Kecepatan" to "Speed",
    "Normal" to "Normal",
    "Muat file subtitle…" to "Load subtitle file…",
    "Matikan subtitle" to "Turn off subtitles",
    "Nyalakan subtitle" to "Turn on subtitles",
    "Tidak ada subtitle aktif" to "No active subtitles",
    // Equalizer & timer
    "Equalizer" to "Equalizer",
    "Atur ulang" to "Reset",
    "Equalizer belum tersedia. Putar lagu terlebih dahulu, atau perangkat ini tidak mendukung equalizer." to
        "Equalizer is not available. Play a song first, or this device does not support an equalizer.",
    "Sleep Timer" to "Sleep Timer",
    "Sleep timer" to "Sleep timer",
    "Atur manual (menit)" to "Set manually (minutes)",
    "Mulai" to "Start",
    "Batalkan" to "Cancel",
    "Lanjutkan" to "Resume",
    "Berjalan" to "Running",
    "Dijeda" to "Paused",
    "Pemutaran berhenti otomatis saat waktu habis." to "Playback stops automatically when time runs out.",
    // Pengaturan
    "Tampilan" to "Appearance",
    "Bahasa" to "Language",
    "Sistem" to "System",
    "Terang" to "Light",
    "Gelap" to "Dark",
    "Audio" to "Audio",
    "Atur frekuensi suara" to "Adjust sound frequencies",
    "Hentikan pemutaran otomatis" to "Stop playback automatically",
    "Fade out sebelum timer selesai" to "Fade out before the timer ends",
    "Durasi minimum lagu di daftar musik (hanya file MP3)" to "Minimum song length in the music list (MP3 files only)",
    "Ingat posisi terakhir" to "Remember last position",
    "Lanjutkan video dari posisi terakhir ditonton" to "Resume videos from where you left off",
    "Hapus riwayat posisi video" to "Clear video position history",
    "Hapus riwayat posisi?" to "Clear position history?",
    "Semua video akan diputar dari awal." to "All videos will play from the start.",
    "Tentang" to "About",
    "Pemutar musik dan video offline yang ringan. Tanpa login, tanpa iklan, tanpa pengumpulan data." to
        "A lightweight offline music and video player. No login, no ads, no data collection.",
    // Izin
    "Izinkan akses media" to "Allow media access",
    "Lite Player membaca musik dan video di perangkat Anda secara offline. Tidak ada data yang dikirim ke mana pun." to
        "Lite Player reads the music and video on your device offline. No data is sent anywhere.",
    "Berikan izin" to "Grant permission",
    "Buka pengaturan aplikasi" to "Open app settings",
)
