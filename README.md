<div align="center">

# 🎱 Garis Bola Ngawi
### Pool Line Overlay for Android

**Aim Lines · Bank Shots · Pocket Guides · Stickers**

Overlay pendamping latihan 8 Ball Pool di Android.

![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Java](https://img.shields.io/badge/Java-17-ED8B00?logo=openjdk&logoColor=white)
![Build](https://img.shields.io/badge/Build-GitHub%20Actions-2088FF?logo=githubactions&logoColor=white)
![Offline](https://img.shields.io/badge/Mode-Offline-00B894)

[✨ Fitur](#-fitur-utama) · [📦 Instalasi](#-instalasi) · [🎮 Cara pakai](#-cara-pakai) · [🛠️ Build](#️-build-proyek) · [📁 Struktur](#-struktur-kode)

</div>

---

## ✨ Fitur utama

### 🎯 Garis bidik dan pantulan
- Garis bidik bola putih dan target dengan indikator ghost ball.
- Panduan pantulan 0–4 rail dengan perhitungan radius bola terhadap ban.
- Tombol **LINE** untuk menyembunyikan panduan garis dan **AIM** untuk menyisakan sticker.

### ⛳ Panduan 6 lubang
- Garis menuju mulut lubang yang meredup jika celah terlalu sempit.
- Sorotan lubang terbaik berdasarkan celah yang tersedia.
- HUD sudut potong dan tingkat kesulitan.

### 📐 Sticker bantu
| Mode | Fungsi |
| --- | --- |
| STK1–STK4 | Pola satu pantulan dengan tingkat kerapatan berbeda |
| STK5 | Pola jalur menuju enam lubang |

Warna, ketebalan, dan transparansi sticker dapat diatur.

### 🗺️ Mapping meja
- Dua sudut meja dapat digeser sesuai tampilan game.
- Kunci meja untuk menjaga posisi dan ukuran.
- Penyimpanan otomatis posisi meja, bola, dan status kunci.
- Tombol **RST** untuk mengembalikan posisi meja ke tengah layar.

### 🎛️ Menu mengambang
- Menu dapat digeser agar tidak menutupi tombol game.
- Tombol **H** melipat menu menjadi gelembung yang dapat dipindahkan.
- Tombol mata untuk menyembunyikan overlay.
- Pengaturan tombol Lock, Warna, AIM, LINE, dan STK.

### 🎨 Personalisasi
- Color picker dengan pilihan warna dan kode HEX.
- Pengaturan hue, saturasi, dan kecerahan.
- Ketebalan garis, glow, outline, serta transparansi.
- Area sentuh bola yang dapat disesuaikan.

### ⚡ Ringan dan offline
- Overlay tidak memerlukan koneksi internet.
- Mode ringan saat menggeser bola.

---

## 📱 Screenshot
<!-- Tambahkan screenshot ke docs/screenshot.png, lalu aktifkan baris berikut. -->
<!-- ![Tampilan aplikasi](docs/screenshot.png) -->

---

## 📦 Instalasi
1. Buka tab **Actions** pada repository ini.
2. Pilih build terbaru yang berhasil.
3. Unduh artifact **PoolLineOverlay-APK** jika tersedia.
4. Ekstrak ZIP dan pasang `app-debug.apk` di Android.
5. Izinkan pemasangan dari sumber tersebut jika diminta.

> Minimum Android 8.0 (API 26).

---

## 🎮 Cara pakai
1. Buka aplikasi dan tekan **NYALAKAN**.
2. Berikan izin **Tampil di atas aplikasi lain**.
3. Buka game dan sesuaikan dua sudut kotak putih dengan meja.
4. Kunci meja menggunakan tombol gembok.
5. Geser indikator bola putih dan bola target sesuai posisi bola.
6. Sesuaikan warna, ketebalan, dan fitur melalui pengaturan.

> Tips: Jika panduan lubang terlalu sering meredup, periksa pengaturan lebar mulut lubang dan kesesuaian mapping meja.

---

## 🛠️ Build proyek
Build otomatis menggunakan GitHub Actions pada branch `main`.

Untuk build lokal melalui terminal Windows:

```powershell
cd C:\poolline
.\gradlew.bat assembleDebug
```

APK hasil build: `app/build/outputs/apk/debug/app-debug.apk`.

| Komponen | Versi |
| --- | --- |
| Android Gradle Plugin | 8.5.2 |
| Gradle | 8.7 |
| Java | 17 |
| compileSdk / targetSdk | 34 |
| minSdk | 26 |

---

## 📁 Struktur kode
```text
app/src/main/java/com/leo/poolline/
├── MainActivity.java
├── OverlayService.java
├── LineOverlayView.java
└── StickerRenderer.java
```

| File | Fungsi |
| --- | --- |
| `MainActivity.java` | Pengaturan aplikasi dan color picker |
| `OverlayService.java` | Menu mengambang dan area sentuh |
| `LineOverlayView.java` | Rendering garis, pantulan, dan panduan lubang |
| `StickerRenderer.java` | Rendering pola sticker |

---

## ⚠️ Catatan penggunaan
Proyek hobi untuk belajar pemrograman overlay Android. Tidak berafiliasi dengan Miniclip atau 8 Ball Pool.

Penggunaan alat bantu bidik dalam game online dapat melanggar aturan permainan dan berisiko menyebabkan pemblokiran akun. Periksa aturan game sebelum menggunakan aplikasi.

---

<div align="center">

**🎱 Garis Bola Ngawi**

Made for learning Android development.

</div>
