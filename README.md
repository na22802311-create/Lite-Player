# Lite Player

Pemutar musik dan video offline untuk Android: minimalis, ringan, tanpa login, tanpa iklan.
Dibuat dengan Kotlin, Jetpack Compose, dan AndroidX Media3 ExoPlayer.

## Fitur

**Musik** — MP3, WAV, FLAC, AAC, M4A, OGG, dan format lain yang didukung perangkat.
Play/Pause, Next/Previous, Shuffle, Repeat (mati / semua / satu), Playlist, Favorit, Equalizer
(jika didukung perangkat), kontrol lewat notifikasi, pemutaran di background, album art dan info lagu.

**Video** — MP4, MKV, AVI, MOV, WEBM, 3GP, dan format lain yang didukung decoder perangkat.
Fullscreen, gesture geser vertikal (kiri = kecerahan, kanan = volume), ketuk dua kali untuk maju/mundur
10 detik, kecepatan 0.5x–2x, ingat posisi terakhir, subtitle (.srt/.vtt/.ass), rotasi layar.

**Sleep Timer** — preset 5/10/15/30/45/60 menit atau input manual, hitung mundur real-time,
Start/Pause/Cancel, fade out musik sebelum berhenti, playback berhenti otomatis saat waktu habis.
Waktu dihitung dengan `elapsedRealtime`, dan timer hidup di dalam `PlaybackService` (foreground
service) sehingga tetap berjalan saat aplikasi di background selama pemutaran aktif.

**Tampilan** — Light/Dark/Sistem, warna netral dengan aksen biru lembut, navigasi bawah
Home · Music · Video · Settings.

**Pemutar default** — Lite Player terdaftar untuk membuka file audio dan video dari aplikasi lain
(file manager, browser, WhatsApp, dll). Ketuk sebuah file, pilih **Lite Player**, lalu **Selalu** untuk
menjadikannya default. Jika ingin mengganti default: Pengaturan Android → Aplikasi → Aplikasi default →
atau Info aplikasi pemutar lama → *Hapus default*.

## Kompatibilitas

- minSdk 26 (Android 8.0), targetSdk / compileSdk 35.
- Izin media sesuai versi: `READ_MEDIA_AUDIO` + `READ_MEDIA_VIDEO` + `POST_NOTIFICATIONS` (Android 13+),
  `READ_EXTERNAL_STORAGE` (Android 12 ke bawah).
- Tidak ada permission internet. Semua fitur bekerja offline.

## Struktur proyek

```
LitePlayer/
├── app/src/main/
│   ├── java/com/liteplayer/app/
│   │   ├── MainActivity.kt, MainViewModel.kt, LiteApp.kt
│   │   ├── data/       MediaStore, DataStore, model
│   │   ├── playback/   PlaybackService, SleepTimer, Equalizer
│   │   └── ui/         layar Compose dan tema
│   ├── res/
│   └── AndroidManifest.xml
├── gradle/             version catalog + wrapper properties
├── .github/workflows/android-build.yml
├── build.gradle.kts, settings.gradle.kts, gradle.properties
└── README.md, .gitignore
```

## Menjalankan di komputer

Syarat: Android Studio terbaru (Ladybug atau lebih baru) dan JDK 17.

1. Buka folder proyek di Android Studio, tunggu Gradle sync selesai.
2. Colok perangkat Android (USB debugging aktif) atau jalankan emulator, lalu klik **Run**.

Lewat terminal (dengan Gradle 8.10+ terpasang, atau `./gradlew` jika Anda membuat wrapper):

```bash
gradle assembleDebug
# hasil: app/build/outputs/apk/debug/app-debug.apk
```

Untuk membuat file wrapper (`gradlew`, `gradle-wrapper.jar`) sekali saja, lalu commit:

```bash
gradle wrapper --gradle-version 8.10.2
```

## Menghubungkan ke GitHub

```bash
cd LitePlayer
git init -b main
git add .
git commit -m "Initial commit: Lite Player"
git remote add origin https://github.com/na22802311-create/Lite-Player.git
git push -u origin main
```

Push ke `main` otomatis memicu workflow **Android Build**.

## Mengunduh APK hasil build

1. Buka repository di GitHub → tab **Actions** → pilih run **Android Build** terbaru.
2. Gulir ke bagian **Artifacts**, unduh **LitePlayer-debug-apk** (zip), ekstrak.
3. Salin `app-debug.apk` ke ponsel, buka, dan izinkan "Install dari sumber ini" jika diminta.

Workflow juga bisa dijalankan manual: Actions → Android Build → **Run workflow**.

## Release bertanda tangan (GitHub Secrets)

1. Buat keystore (simpan baik-baik, jangan di-commit):

   ```bash
   keytool -genkeypair -v -keystore release.jks -alias liteplayer \
     -keyalg RSA -keysize 2048 -validity 10000
   base64 -w0 release.jks > release.jks.b64     # macOS: base64 -i release.jks
   ```

2. Di GitHub: **Settings → Secrets and variables → Actions → New repository secret**:

   | Secret | Isi |
   |---|---|
   | `KEYSTORE_BASE64` | isi file `release.jks.b64` |
   | `KEYSTORE_PASSWORD` | password keystore |
   | `KEY_ALIAS` | `liteplayer` (alias yang Anda pilih) |
   | `KEY_PASSWORD` | password key |

3. Actions → Android Build → **Run workflow** → centang **build_release**.
   Unduh artifact **LitePlayer-release-apk**.

Build lokal bertanda tangan: buat `keystore.properties` di root (sudah di `.gitignore`) berisi
`storeFile`, `storePassword`, `keyAlias`, `keyPassword`.
Tanpa signing config, `assembleRelease` menghasilkan APK **unsigned** yang tidak bisa dipasang.

## Catatan teknis

- Satu `ExoPlayer` di `PlaybackService` melayani musik dan video; UI terhubung lewat `MediaController`.
- Tanpa Hilt/Room agar ukuran APK kecil. Playlist, favorit, dan posisi video disimpan di DataStore.
- Cache gambar dibatasi 1/16 dari heap; release build memakai R8 dan shrink resources.
- Notifikasi pemutaran memakai `DefaultMediaNotificationProvider` bawaan Media3.
- Fade out hanya untuk audio; video langsung dihentikan saat timer habis.
