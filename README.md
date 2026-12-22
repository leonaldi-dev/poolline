cd C:\poolline
$utf8NoBom = New-Object System.Text.UTF8Encoding($false)
$readme = @'
# :8ball: Garis Bola Ngawi

**Overlay garis bidik ringan untuk 8 Ball Pool di Android.** Garis bidik, pantulan, jalur ke lubang, dan sticker bantu tampil di atas game, tanpa menghalangi sentuhan ke layar.

![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Java](https://img.shields.io/badge/Java-17-orange?logo=openjdk&logoColor=white)
![Build](https://img.shields.io/badge/Build-GitHub%20Actions-2088FF?logo=githubactions&logoColor=white)
![Privasi](https://img.shields.io/badge/Tanpa%20internet-tanpa%20data-00E88F)

<!-- Tambahkan screenshot di folder docs/ lalu aktifkan baris di bawah:
![Tampilan overlay](docs/screenshot.png)
-->

## :sparkles: Fitur

### :dart: Garis bidik dan pantulan
- Garis dari bola putih ke bola target, lengkap dengan lingkaran arah (ghost ball).
- Pantulan ban 0 sampai 4 rail, dihitung dari **tepi luar bola** terhadap ban, bukan titik tengahnya, dan boleh keluar dari kotak meja.
- Tombol **LINE** menyembunyikan seluruh panduan pantulan (lingkaran arah sampai garis pantul) dalam satu ketukan.
- Tombol **AIM** menyembunyikan garis bidik dan menyisakan sticker saja.

### :golf: Jalur ke 6 lubang
- Garis diarahkan ke **mulut lubang**, bukan ke satu titik di dalam lubang, jadi bola yang mepet ban tidak ikut menyenggol bibir lubang.
- Garis meredup otomatis kalau celah terlalu sempit untuk bola.
- **Sorot lubang terbaik**: lubang dengan celah terlebar tampil paling terang.
- **HUD sudut potong dan tingkat kesulitan**, misalnya `Potong 42 > L2 | Sedang`.

### :straight_ruler: Sticker (plastik bantu)
- **STK1 sampai STK4**: pola 1 pantulan yang makin rapat di tiap level.
- **STK5**: garis bola masuk penuh ke 6 lubang dari berbagai titik meja.
- Warna sticker: ikut warna garis, merah + biru, biru, merah, hitam, putih, atau warna-warni. Ketebalan dan transparansi bisa diatur.

### :world_map: Mapping meja
- Kotak putih dengan dua sudut yang digeser sampai pas dengan meja game.
- **Kunci meja** supaya ukuran tidak berubah, dan kotak putih otomatis disembunyikan saat dikunci.
- **Auto save**: posisi dan ukuran meja, posisi bola, dan status kunci tersimpan otomatis. Tetap ada walau overlay dimatikan, aplikasi ditutup, atau HP di-restart.
- Tombol **RST** untuk mengembalikan meja ke tengah layar (ketuk dua kali supaya tidak kepencet).

### :point_up: Area geser bola
- Kotak atau lingkaran tipis di sekeliling bola putih dan bola target sebagai area sentuh untuk menggeser.
- Bentuk, ukuran, dan transparansi bisa diatur.
- Layar di luar area geser tetap tembus ke game.

### :control_knobs: Menu mengambang
- Bisa digeser ke mana saja supaya tidak menutupi tombol game.
- **H** melipat menu jadi bulatan kecil, ketuk bulatan untuk membukanya lagi.
- Mata menyembunyikan semuanya, dan tombolnya bisa diaktifkan atau dinonaktifkan satu per satu dari aplikasi.
- Tombol Lock, Warna, AIM, LINE, dan STK menyala saat aktif dan redup saat mati.

### :art: Warna dan gaya garis
- Color picker lengkap: 10 warna jadi (termasuk hitam dan putih), slider Hue, Saturasi, Kecerahan, dan kode `#RRGGBB`.
- Ketebalan dan transparansi garis dalam, garis luar (glow), serta outline yang otomatis kontras (garis gelap dapat outline putih).

### :zap: Ringan
- Tanpa animasi yang menguras baterai dan dirancang supaya HP tidak cepat panas.
- **Mode ringan saat geser**: glow dan outline disembunyikan sementara saat bola digeser.
- Tidak butuh internet dan tidak mengumpulkan data apa pun.

## :package: Instalasi
1. Buka tab **Actions** di repo ini, pilih build terbaru, lalu unduh artifact **PoolLineOverlay-APK**.
2. Ekstrak file zip dan pasang `app-debug.apk` di HP. Izinkan pemasangan dari sumber ini kalau diminta.
3. Butuh Android 8.0 (API 26) atau lebih baru.

## :joystick: Cara pakai
1. Buka aplikasi, tekan **NYALAKAN**, lalu izinkan **Tampil di atas aplikasi lain**.
2. Buka 8 Ball Pool. Geser dua sudut kotak putih sampai pas dengan tepi meja, lalu tekan gembok untuk mengunci.
3. Geser bola putih dan bola target, lalu baca garis bidik, pantulan, dan jalur ke lubang.
4. Atur warna, ketebalan, dan tombol menu lewat aplikasi kapan saja. Perubahan langsung terlihat di overlay.

Tips: kalau garis ke lubang sering redup padahal bola bisa masuk, naikkan **Lebar Mulut Lubang** di pengaturan.

## :hammer_and_wrench: Build
Build otomatis lewat GitHub Actions setiap push ke branch `main` (JDK 17, Gradle 8.7). Untuk build manual:
