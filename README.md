# H-Booster

Aplikasi Android "pre-game optimizer" untuk **PUBG Mobile Flash** (`com.tencent.igfit`).
Menyiapkan HP sebelum main: menurunkan resolusi layar selama game di depan, menyalakan
Jangan Ganggu, dan menghentikan aplikasi latar yang Anda pilih. Semua perubahan dikembalikan
setelah game ditutup.

> H-Booster **tidak** menjanjikan FPS lebih tinggi. Aplikasi ini menampilkan data apa adanya
> (RAM, suhu, status thermal) dan hanya memakai perintah sistem resmi Android. Hasilnya tergantung
> HP Anda; ukur sendiri.

| Tentang | Shizuku | Izin |
| --- | --- | --- |
| ![Tentang](docs/screenshots/1-tentang.png) | ![Shizuku](docs/screenshots/2-shizuku.png) | ![Izin](docs/screenshots/3-izin.png) |

| Dashboard | Info perangkat | Resolusi |
| --- | --- | --- |
| ![Dashboard](docs/screenshots/4-dashboard.png) | ![Info perangkat](docs/screenshots/5-info-perangkat.png) | ![Resolusi](docs/screenshots/6-resolusi.png) |

## Fitur

- **Dashboard info perangkat**: resolusi dan density bawaan/aktif, RAM (diperbarui tiap 2 detik),
  suhu baterai, status thermal, dan versi PUBG Flash.
- **Resolusi game (mode otomatis)**: saat PUBG Flash di depan, resolusi dan density diturunkan
  ke preset 85/75/65/50% (`wm size` + `wm density`). Dikembalikan 2 detik setelah aplikasi lain
  di depan.
- **Pengaman resolusi berlapis**: tombol Reset, tile Quick Settings "Reset Resolusi" (berfungsi
  walau aplikasi tertutup), tombol Reset di notifikasi, watchdog di proses Shizuku (mengembalikan
  resolusi jika H-Booster di-force-stop atau crash), pengembalian sebelum HP dimatikan dan setelah
  HP menyala.
- **Aplikasi latar**: daftar aplikasi yang dipakai 1 jam terakhir, force-stop yang dicentang,
  dengan RAM tersedia sebelum dan sesudah. Aplikasi sistem, Shizuku, launcher, keyboard,
  PUBG Flash, dan H-Booster tidak pernah dihentikan.
- **Mode fokus**: Jangan Ganggu (Prioritas) selama main, lalu kembali ke mode semula. Perubahan
  Jangan Ganggu yang Anda buat sendiri tidak ditimpa.
- **Boost & Play**: satu ketukan untuk force-stop aplikasi terpilih, menyalakan Jangan Ganggu,
  menerapkan resolusi, dan membuka PUBG Flash.

## Kebutuhan

- Android 10 atau lebih baru (diuji di Vivo Y21s, Funtouch OS 13 / Android 13).
- [Shizuku](https://shizuku.rikka.app/) yang sedang berjalan (lewat Wireless debugging, tanpa root).
- PUBG Mobile Flash terpasang.

## Cara instal

1. Unduh `H-Booster-v0.1.0.apk` dari halaman [Releases](../../releases).
2. Buka file APK di HP dan izinkan pemasangan dari sumber tersebut.
3. Nyalakan Shizuku:
   1. Pasang Shizuku dari Play Store atau [GitHub RikkaApps/Shizuku](https://github.com/RikkaApps/Shizuku/releases).
   2. Aktifkan **Opsi pengembang**, lalu **Wireless debugging** (HP tersambung ke Wi-Fi).
   3. Buka Shizuku → **Mulai via Wireless debugging** → pasangkan dengan kode pairing.
      Panduan resmi: <https://shizuku.rikka.app/guide/setup/>.
4. Buka H-Booster dan ikuti panduan awal: izinkan Shizuku, Usage Access, notifikasi, dan
   (untuk mode fokus) Akses Jangan Ganggu.

Shizuku mati setiap HP restart; nyalakan lagi setelah reboot.

## Izin yang dipakai

| Izin | Untuk apa |
| --- | --- |
| Shizuku | Menjalankan `wm size`, `wm density`, dan `am force-stop` sebagai shell. |
| Usage Access | Mengetahui aplikasi yang sedang di depan dan aplikasi yang dipakai 1 jam terakhir. |
| Notifikasi | Notifikasi status (dengan tombol Reset) dan peringatan. |
| Akses Jangan Ganggu | Mode fokus. |
| Foreground service, mulai saat boot | Memantau game, dan mengembalikan resolusi setelah HP menyala. |

Tidak ada izin internet. Tidak ada data yang dikirim ke mana pun.

## Peringatan

- **Jika resolusi tertahan** (layar tampak terlalu besar/kecil): ketuk tile Quick Settings
  **Reset Resolusi**, atau jalankan dari komputer:
  ```
  adb shell wm size reset
  adb shell wm density reset
  ```
- Jangan memakai aplikasi lain (mis. aShell) untuk mengubah `wm size`/`wm density` selama
  H-Booster dipakai; keduanya akan saling menimpa.
- Aplikasi yang di-force-stop **tidak menerima pesan/notifikasi** sampai dibuka lagi
  (mis. WhatsApp).
- Perubahan resolusi memengaruhi seluruh layar selama game di depan, termasuk notifikasi yang
  muncul di atas game.
- Manajemen baterai beberapa HP bisa menghentikan service pemantau. Jika itu terjadi, atur baterai
  H-Booster ke "Tanpa batasan".
- H-Booster tidak membaca atau mengubah file game, tidak menyuntik proses game, dan tidak
  berafiliasi dengan pembuat PUBG Mobile.

## Build dari kode sumber

```
./gradlew assembleDebug
```

Untuk build release bertanda tangan, salin `keystore.properties.example` menjadi
`keystore.properties` (sudah di-.gitignore), isi path keystore dan kata sandinya, lalu:

```
./gradlew assembleRelease
```

Stack: Kotlin, Jetpack Compose (Material 3), MVVM + StateFlow, Shizuku API (UserService),
DataStore Preferences. minSdk 29.
