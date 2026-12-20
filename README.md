# Lite Player

Pemutar musik dan video **offline** yang ringan, minimalis, dan modern. Tanpa login dan tanpa iklan. Internet hanya dipakai untuk memeriksa pembaruan. Dibuat dengan Kotlin dan Jetpack Compose.

## Fitur

**Musik**
- Pemutaran di latar belakang dengan kontrol di notifikasi dan layar kunci
- Daftar lagu, folder, playlist, dan favorit
- Antrean lagu, acak, dan ulangi
- Cover album dan info lagu
- Equalizer
- Sembunyikan folder yang bukan musik
- Batas durasi minimum lagu yang bisa diatur

**Video**
- Daftar video per folder, episode diurutkan otomatis (Ep 2 sebelum Ep 10)
- Layar penuh dengan gestur: geser untuk kecerahan dan volume, ketuk dua kali untuk maju atau mundur 10 detik, tahan layar untuk 2x
- Rasio layar: Cocokkan, Isi, Asli, Rentangkan, rasio standar dan sinema
- Kecepatan putar, subtitle, rotasi layar otomatis, dan kunci layar
- Pilih jalur audio, mute dan unmute tanpa mengubah volume sistem
- Screenshot frame video ke Galeri (Pictures/Lite Player), format PNG atau JPEG
- Picture-in-Picture dan audio tetap berjalan di latar belakang, dengan tombol Stop di notifikasi
- Video to MP3: ubah audio video menjadi MP3 asli (128, 192, atau 320 kbps) langsung di perangkat, disimpan di Music/Lite Player
- Melanjutkan dari posisi terakhir
- Otomatis lanjut ke video berikutnya di folder yang sama
- Mendukung video 10-bit (Hi10P) lewat dekoder FFmpeg
- Bisa menjadi pemutar default saat membuka file dari pengelola file

**Sleep Timer**
- Pilihan 5, 10, 15, 30, 45, 60 menit atau waktu sendiri
- Hitung mundur langsung, fade out musik, jeda, dan batal
- Tetap berjalan di latar belakang

**Pembaruan**
- Pengaturan > Tentang > Cek Pembaruan membandingkan versi dengan GitHub Releases
- APK diunduh lewat browser dan dipasang di atas versi lama, tanpa menghapus data

**Tampilan**
- Pilihan bahasa: Indonesia, English, atau ikuti bahasa sistem
- Mode terang dan gelap
- Tema Midnight Blue: latar navy gelap, aksen biru, navigasi bawah melayang
- Ukuran aplikasi kecil dan hemat memori

## Format yang didukung

**Musik:** MP3, WAV, FLAC, AAC, M4A, OGG

**Video:** MP4, MKV, AVI, MOV, WEBM, 3GP

Daftar musik di aplikasi hanya menampilkan file MP3 supaya tidak tercampur audio game atau aplikasi. Format musik lain tetap bisa diputar dengan membukanya dari pengelola file.

## Dukungan Android

Android **8.0 (Oreo) ke atas** (API 26+). Dioptimalkan untuk Android 15.
