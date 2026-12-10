# H-Booster

Aplikasi Android "pre-game optimizer" untuk PUBG Mobile Flash (package: com.tencent.igfit).
Bahasa komunikasi: Bahasa Indonesia. Kode, nama variabel, dan commit message: bahasa Inggris.

Dokumen penting (baca di awal setiap sesi):
- docs/RENCANA.md  -> spesifikasi lengkap tiap tahap dan kriteria selesai
- PROGRESS.md      -> status terakhir, temuan di HP, keputusan yang sudah diambil

## Perangkat uji
- Vivo Y21s, Funtouch OS 13 (Android 13 / API 33)
- Shizuku terpasang, dijalankan via Wireless debugging
- Terhubung ke laptop Windows via adb (USB)

## Stack
- Kotlin, Jetpack Compose (Material 3), satu modul :app
- Arsitektur: MVVM + StateFlow, DI manual sederhana (tanpa Hilt)
- Shizuku API (dev.rikka.shizuku:api + provider). Jalankan perintah shell lewat
  Shizuku UserService (bindUserService), bukan Shizuku.newProcess.
- Penyimpanan setelan: DataStore Preferences
- minSdk 29, targetSdk terbaru yang didukung Android Studio

## Perintah (terminal Claude Code di Windows memakai Git Bash)
- Build debug: ./gradlew.bat assembleDebug
- Pasang ke HP: adb install -r app/build/outputs/apk/debug/app-debug.apk
- Jalankan:    adb shell am start -n com.hansujin.hbooster/.MainActivity
- Log:         adb logcat -d -s HBooster:V AndroidRuntime:E
- Bersihkan log sebelum uji: adb logcat -c
- Aktifkan log aplikasi (HP memakai log.tag=E, hilang setelah reboot; sudah disetujui, boleh dijalankan
  tanpa bertanya): adb shell setprop log.tag.HBooster V
- Pengguna menjalankan perintah uji manual di PowerShell: pakai findstr, bukan grep.
- Tag log aplikasi selalu "HBooster"

## Aturan keras
- JANGAN membaca/menulis file di Android/data, Android/obb, atau file milik game mana pun.
- JANGAN menyuntik, memodifikasi, atau berinteraksi dengan proses game selain lewat
  perintah sistem resmi (cmd game, wm, am force-stop, Do Not Disturb).
- Setiap perubahan resolusi WAJIB punya jalur pengembalian: tombol Reset, Quick Settings Tile,
  dan auto-restore saat game keluar dari foreground, service mati, atau HP restart.
- Sebelum menjalankan perintah adb yang mengubah setelan HP (wm size, wm density, cmd game set),
  tanyakan dulu ke saya.
- Jangan klaim fitur "boost" yang tidak terukur. Tampilkan data apa adanya.
- Jangan mengerjakan tahap berikutnya sebelum tahap sekarang saya nyatakan lulus uji.

## Resolusi
- Jalur yang dipakai: **Jalur B** (`wm size` + `wm density` saat game di foreground,
  dikembalikan saat keluar). Diputuskan di Tahap 0, lihat PROGRESS.md.
- Jalur A (Game Mode API via `cmd game`) TIDAK berfungsi untuk com.tencent.igfit di HP uji:
  "Game mode: 2 not supported". Tahap 3 dilewati. Jangan memakai `device_config` untuk memaksanya.
- Bawaan HP uji: 720x1600, density 300. Nilai bawaan selalu dibaca dari baris "Physical"
  output `wm size` / `wm density`, bukan "Override".
- Density diskalakan proporsional dengan resolusi, dibulatkan ke integer. Resolusi dibulatkan ke angka genap.
- Preset skala: 100%, 85%, 75%, 65%, 50% dari resolusi bawaan. Simpan nilai bawaan saat pertama dibuka.

## Boost dan mode fokus
- Force-stop hanya lewat `am force-stop <pkg>` via Shizuku, nama paket divalidasi regex. Jangan pernah
  menghentikan aplikasi sistem, Shizuku, launcher, keyboard, PUBG Flash, atau H-Booster.
- Visibilitas paket lewat `<queries>` (LAUNCHER/HOME/InputMethod), bukan `QUERY_ALL_PACKAGES`.
- Mode fokus: Jangan Ganggu level Prioritas lewat NotificationManager. Simpan filter semula sebelum
  mengubah; jangan menimpa perubahan DND yang dibuat pengguna sendiri.
- Boost & Play menerapkan resolusi sebelum membuka game (jeda 15 dtk) dan membiarkan Mode otomatis aktif.

## Cara kerja
- Satu tahap per sesi. Mulai dengan rencana singkat, tunggu persetujuan saya.
- Setelah tiap perubahan: build, perbaiki error sampai build berhasil, pasang ke HP.
- Beri saya daftar langkah uji manual yang jelas, lalu tunggu hasil uji saya.
- Setelah saya nyatakan lulus: perbarui PROGRESS.md, lalu commit dengan pesan jelas.
- Jika ada keputusan teknis baru, perbarui file ini.
