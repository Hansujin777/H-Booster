# Progres H-Booster

## Status
- Tahap saat ini: selesai (v0.1.0). Tahap 6 lulus 2026-12-10; Tahap 3 dilewati (Jalur A tidak didukung).
- Rilis: v0.1.0 di https://github.com/Hansujin777/H-Booster/releases/tag/v0.1.0 (repo publik).
- Jalur resolusi: **B** (`wm size` + `wm density`). Jalur A ditolak sistem untuk com.tencent.igfit.

## Hasil uji manual di HP (isi di Tahap 0)
- Versi Android: 13 (SDK 33), Funtouch OS 13, Vivo Y21s
- wm size (bawaan): Physical 720x1600
- wm density (bawaan): Physical 300
- Package PUBG Flash terdeteksi: ya, com.tencent.igfit versi 4.7.0 (versionCode 21745, targetSdk 36);
  tidak ada flag IS_GAME di `dumpsys package`
- Output `cmd game help` (ringkas): sintaks Android 13 standar:
  `mode [--user] <1|2|3|standard|performance|battery> <PKG>`,
  `set --mode <2|3|performance|battery> [--downscale 0.3..0.9|disable] [--fps 30|45|60|90|120|disable] <PKG>`,
  `reset [--mode ..] [--user ..] <PKG>`; `downscale` sudah deprecated
- Hasil uji downscale manual: GAGAL.
  `cmd game mode performance com.tencent.igfit` -> "Game mode: performance not supported by com.tencent.igfit";
  `cmd game set --mode 2 --downscale 0.5 com.tencent.igfit` -> "Game mode: 2 not supported by com.tencent.igfit";
  `dumpsys game` -> "No intervention found for package com.tencent.igfit".
  `cmd game reset` berjalan tanpa error.

## Log tahap
| Tahap | Status | Tanggal | Catatan |
| --- | --- | --- | --- |
| 0 Cek lingkungan | lulus | 2026-12-10 | Build OK, app template terbuka di HP. Jalur B dipilih (cmd game ditolak). |
| 1 Dashboard info perangkat | lulus | 2026-12-10 | 4 kartu (Layar, RAM, Suhu, PUBG Flash) cocok dengan wm/meminfo/dumpsys; RAM berubah saat app lain dibuka. |
| 2 Integrasi Shizuku | lulus | 2026-12-10 | Kartu status 4 keadaan, minta izin, layar debug (judul 5x) cocok dengan `wm size`/`wm density` laptop; tidak crash saat Shizuku dimatikan/dinyalakan ulang. |
| 3 Resolusi Jalur A | dilewati | 2026-12-10 | Jalur A tidak didukung: "Game mode: 2 not supported by com.tencent.igfit". |
| 4 Jalur B + pengaman | lulus | 2026-12-10 | Preset 65% (468x1040/195) turun saat PUBG Flash di depan, kembali ~2 dtk setelah keluar. Reset di app, Tile (juga saat app di-force-stop), tombol Reset notifikasi, uji force-stop (watchdog) dan uji restart semuanya lulus. |
| 5 Aplikasi latar, mode fokus, Boost & Play | lulus | 2026-12-10 | Daftar aplikasi 1 jam terakhir (tanpa sistem/Shizuku/launcher/keyboard/game/H-Booster), force-stop + RAM sebelum/sesudah, DND nyala saat game dan kembali setelahnya (tidak menimpa perubahan manual), Boost & Play satu ketukan membuka game dengan resolusi+DND aktif, semua kembali normal setelah game ditutup; Tile ikut mengembalikan DND. |
| 6 Rapikan dan rilis | lulus | 2026-12-10 | Review kode (backup dimatikan, UserService debuggable hanya di debug, kutip string), onboarding 3 layar + Panduan, ikon vektor baru, README + screenshot, APK release v0.1.0 bertanda tangan (V2). Checklist uji akhir lulus dengan APK release, termasuk 1 match penuh, uji force-stop dan restart. |

## Hasil uji performa (preset vs kesan FPS vs suhu)
| Preset | Jalur | Kesan FPS | Suhu baterai setelah 1 match | Catatan |
| --- | --- | --- | --- | --- |

## Keputusan dan temuan
- 2026-12-10: Jalur B dipilih. PUBG Flash tidak mendeklarasikan dukungan Game Mode, jadi `cmd game set`
  ditolak. Tahap 3 (Jalur A) dilewati.
- 2026-12-10: Opsi `device_config put game_overlay ...` untuk memaksa Jalur A sengaja TIDAK dipakai:
  tidak termasuk perintah yang diizinkan di CLAUDE.md, dan nilainya bisa ditimpa sinkronisasi server.
- 2026-12-10: Saat Tahap 0 ditemukan override aktif 600x1334 / density 250, dibuat sendiri oleh
  pengguna lewat aplikasi aShell. Sudah di-reset (`wm size reset`, `wm density reset`).
  Konsekuensi: nilai bawaan HARUS diambil dari baris "Physical" (bukan "Override"), dan jangan
  memakai aShell atau aplikasi lain untuk mengubah `wm size`/`wm density` selama H-Booster dipakai,
  karena keduanya akan saling menimpa dan auto-restore bisa mengembalikan nilai yang salah.
- 2026-12-10: core-ktx diturunkan 1.19.0 -> 1.17.0 karena 1.19.0 butuh compileSdk 37
  (SDK terpasang: 34, 36, 36.1).
- 2026-12-10 (Tahap 1): resolusi bawaan dibaca dari `Display.mode.physicalWidth/Height`, density bawaan
  dari `DisplayMetrics.DENSITY_DEVICE_STABLE`; keduanya tidak terpengaruh override `wm`. Nilai aktif
  dari `Display.getRealMetrics` (ikut override). Perubahan display dipantau lewat DisplayListener.
- 2026-12-10 (Tahap 1): Funtouch melaporkan thermal status NONE (Normal) saat suhu baterai 36,6 °C.
  Perlu dilihat lagi apakah status berubah saat main lama.
- 2026-12-10 (Tahap 1): `<queries>` untuk com.tencent.igfit wajib ada di manifest agar PackageManager
  bisa melihat PUBG Flash (Android 11+).
- 2026-12-10: HP memakai `log.tag=E` sehingga Log.d/i dibuang. Solusi: `adb shell setprop log.tag.HBooster V`
  (disetujui pengguna; hilang saat HP restart, jalankan ulang setelah reboot).
- 2026-12-10 (Tahap 2): Shizuku API/provider 13.1.5 (rilis terakhir library, Sep 2023) kompatibel dengan
  aplikasi Shizuku 13.6.0 di HP. Shizuku berjalan sebagai shell (uid 2000), server v13.
- 2026-12-10 (Tahap 2): UserService `ShellUserService` (proses `:shell`, daemon=false). Versi UserService
  diambil dari `lastUpdateTime` APK agar kode service tidak basi setelah reinstall.
  `ShizukuManager.exec()` tidak pernah melempar exception: error dikembalikan sebagai ShellResult
  (exit -1 = belum siap, -2 = error/binder putus, -3 = timeout 15 dtk).
- 2026-12-10 (Tahap 2): layar debug sengaja hanya berisi tombol perintah baca-saja (id, wm size,
  wm density, getprop sdk), tanpa input teks bebas.
- 2026-12-10 (Tahap 2): aShell juga memakai Shizuku yang sama; mematikan Shizuku memutus keduanya.
- 2026-12-10 (Tahap 2): log peristiwa Shizuku mati/nyala tidak tercatat di logcat walau uji lulus secara
  visual (buffer crash kosong). Cek ulang keandalan log di Tahap 4.
- 2026-12-10 (Tahap 4): log kejadian kini juga ditulis ke file `filesDir/events.log` (300 baris terakhir),
  ditampilkan di layar Debug. Tidak bergantung pada `log.tag` logcat.
- 2026-12-10 (Tahap 4): UserService kini `daemon(true)` + watchdog: `armRestore(clientToken, cmd)` memasang
  `linkToDeath` pada binder milik proses app. Jika app di-force-stop/crash/reinstall saat resolusi turun,
  proses shell menjalankan `wm size reset; wm density reset`. Restore selalu memakai `reset`, bukan angka.
- 2026-12-10 (Tahap 4): lapisan pengaman restore: watchdog shell, `onDestroy` service, receiver
  ACTION_SHUTDOWN (blocking), UncaughtExceptionHandler (blocking), receiver BOOT_COMPLETED (notifikasi +
  coba restore), restore saat Shizuku siap (`recoverIfNeeded`), Quick Settings Tile, tombol Reset di
  notifikasi dan di app. Reset/Tile/notifikasi mematikan mode otomatis.
- 2026-12-10 (Tahap 4): deteksi foreground lewat `UsageStatsManager.queryEvents` (poll 1 dtk, ACTIVITY_RESUMED
  terakhir). Restore setelah app lain di depan 2 dtk; gagal -> coba lagi tiap 10 dtk.
  Foreground service tipe `specialUse`. Butuh izin Usage Access dan notifikasi.
- 2026-12-10 (Tahap 4): crash handler belum diuji langsung (tidak ada cara memicu crash tanpa kode khusus);
  jalur yang sama dengan uji force-stop (watchdog) tetap menjadi pengaman.
- 2026-12-10 (Tahap 5): daftar aplikasi dari `UsageStatsManager.queryEvents` (1 jam). Visibilitas paket lewat
  `<queries>` intent LAUNCHER/HOME/InputMethod, tanpa `QUERY_ALL_PACKAGES`. Force-stop memakai
  `am force-stop <pkg>` via Shizuku; nama paket divalidasi regex dan dicek ulang (bukan sistem/dikecualikan)
  sebelum dikirim ke shell. Pilihan centang disimpan di DataStore; Boost & Play hanya menghentikan yang
  dicentang DAN masih ada di daftar 1 jam terakhir.
- 2026-12-10 (Tahap 5): mode fokus memakai `NotificationManager.setInterruptionFilter(PRIORITY)` (izin
  Akses Jangan Ganggu, tanpa Shizuku). Filter semula disimpan sebelum DND dinyalakan; dikembalikan hanya jika
  filter masih PRIORITY (perubahan manual pengguna tidak ditimpa). Jika DND sudah aktif dari pengguna, tidak
  diubah. Pemulihan DND: game keluar, service berhenti, Reset/Tile/notifikasi, boot, proses app dimulai.
  DND tidak dijaga watchdog shell (tidak berbahaya; pulih saat app dibuka lagi).
- 2026-12-10 (Tahap 5): Boost & Play menerapkan resolusi SEBELUM membuka game (game mulai langsung di
  resolusi rendah, tanpa resize saat berjalan), dengan jeda 15 dtk agar service tidak restore selama game
  dibuka. Boost & Play menyalakan Mode otomatis dan membiarkannya aktif.
- 2026-12-10 (Tahap 6): `allowBackup=false` dan aturan backup/transfer mengecualikan semua domain: setelan berisi
  nilai bawaan layar HP ini dan flag "sedang diturunkan", tidak boleh dipulihkan ke HP lain.
- 2026-12-10 (Tahap 6): UserService Shizuku `debuggable` hanya jika APK debuggable. R8/minify sengaja mati
  (ShellUserService dibuat Shizuku lewat refleksi).
- 2026-12-10 (Tahap 6): signing release dari `keystore.properties` di root repo (di-.gitignore bersama `*.jks`,
  `*.keystore`); keystore di luar repo (`C:/Users/HP/keystores/hbooster-release.jks`, alias hbooster). Tanpa file
  itu, build release tidak bertanda tangan. Pembaruan aplikasi wajib memakai keystore yang sama.
- 2026-12-10 (Tahap 6): string di strings.xml yang memuat `"` wajib di-escape (`\"`), kalau tidak Android membuangnya.
- 2026-12-10 (Tahap 6): APK release dan debug beda tanda tangan: pindah antar keduanya butuh `adb uninstall`
  (setelan, log, izin Shizuku/Usage Access/DND ikut hilang).
- 2026-12-10 (Tahap 6): sebelum push publik, email author/committer semua commit ditulis ulang ke email noreply
  GitHub; `user.email` repo ini diset ke noreply agar commit berikutnya tidak memuat email pribadi.
