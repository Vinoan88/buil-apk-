# Vnotebooth Native Android (Tahap 3 — v1.2.0 Lengkap)

Versi lengkap **100% Android Native Kotlin + Jetpack Compose + CameraX** tanpa WebView (`versionCode = 3`, `versionName = "1.2.0"`).

## Fitur Lengkap Tahap 1 + 2 + 3
- **Kamera Native (CameraX):** depan/belakang, mirror, flash layar, countdown 3/5/10s dengan suara beep.
- **Layout Strip & Custom Frame Creator:**
  - Built-in **Classic 2×6** dan **Modern Quad 4×6**.
  - **Buat Frame Kustom** langsung di HP: pilih rasio (`2×6` / `4×6`), jumlah foto (`2 / 3 / 4`), warna dasar, teks footer, & **overlay PNG transparan** (tersimpan di memori internal APK, tanpa batas 5 MB).
- **Review, Retake & Editor Strip:** geser, pinch-zoom & putar 2 jari, tombol `Zoom + / - / 180° / Reset`, filter per-slot atau *Pakai Semua*.
- **Cetak Thermal Bluetooth Asli (ESC/POS SPP):** langsung pilih printer yang sudah di-pair di HP, dukungan mode **Dithering (Floyd-Steinberg)** / **Threshold**, dan pengatur kontras.
- **Penyimpanan Asli HP + Cloud QR:** simpan langsung ke `Pictures/Vnotebooth` via `MediaStore`, Galeri thumbnail asli + hapus, upload **Cloudinary**, & QR Code lokal (ZXing).
- **Kiosk Security:** PIN Admin Pengaturan, Auto Kembali ke Home, & Statistik Pemakaian (Foto, Cetak, Sesi).

## Cara Build APK di GitHub
1. Timpa semua file di repository dengan isi zip ini (dari PC drag-and-drop seperti sebelumnya).
2. Buka tab **Actions** → **Build Vnotebooth Native APK** → **Run workflow**.
3. Download artifact **`vnotebooth-native-apk`** → install langsung di HP (otomatis memperbarui versi sebelumnya).
