# Rencana H-Booster

Spesifikasi tiap tahap. Kerjakan berurutan. Sebuah tahap selesai hanya jika semua
kriteria "Selesai jika" lulus diuji di HP dan saya menyatakannya lulus.

---

## Tahap 0: Cek lingkungan
Tujuan: memastikan build dan pemasangan ke HP berjalan, dan menentukan jalur resolusi.

Kerjakan:
1. Jalankan `java -version`, `adb devices`, `./gradlew.bat assembleDebug`.
2. Pasang APK ke HP dan jalankan.
3. Minta saya menempelkan hasil uji manual (getprop versi, wm size, wm density,
   pm list packages igfit, cmd game help, hasil uji downscale manual).
4. Simpulkan jalur A atau B, isi PROGRESS.md, perbarui bagian Resolusi di CLAUDE.md.
5. Belum ada fitur yang dibuat.

Selesai jika: aplikasi template terbuka di HP dan PROGRESS.md terisi.

---

## Tahap 1: Dashboard info perangkat (tanpa Shizuku)
Layar utama Compose, tema gelap, berisi kartu:
1. Layar: resolusi fisik dan density bawaan (WindowMetrics / DisplayMetrics).
2. RAM: total, terpakai, tersedia (ActivityManager.MemoryInfo), refresh tiap 2 detik.
3. Suhu baterai (BatteryManager, broadcast ACTION_BATTERY_CHANGED) dan status thermal
   (PowerManager.currentThermalStatus) dalam bahasa manusia (Normal, Hangat, Panas, Kritis).
4. Status PUBG Flash: terpasang atau tidak, versi aplikasinya.
Struktur: ui/, data/, domain/ sederhana; ViewModel dengan StateFlow.

Selesai jika: semua angka tampil benar dan RAM berubah saat aplikasi lain dibuka.

---

## Tahap 2: Integrasi Shizuku
1. Tambahkan Shizuku API sesuai README resmi RikkaApps/Shizuku-API (cek versi terbaru).
2. ShellService berbasis UserService: `exec(cmd): ShellResult(stdout, stderr, exitCode)`.
3. Kartu status Shizuku: belum terpasang / belum berjalan / belum diberi izin / siap,
   dengan tombol minta izin dan tautan cara menyalakan Shizuku.
4. Layar debug tersembunyi (ketuk judul 5x) untuk menjalankan perintah baca-saja
   seperti `wm size` dan menampilkan hasilnya.

Selesai jika: layar debug menampilkan `wm size` yang sama dengan hasil dari laptop,
dan aplikasi tidak crash saat Shizuku dimatikan.

---

## Tahap 3: Resolution changer Jalur A (Game Mode API)
1. Layar Resolusi untuk com.tencent.igfit: resolusi bawaan, daftar preset
   100/85/75/65/50% beserta resolusi hasilnya (dibulatkan ke angka genap).
2. Tombol Terapkan: jalankan perintah `cmd game` sesuai output `cmd game help`
   yang dicatat di PROGRESS.md, lalu `am force-stop com.tencent.igfit`,
   lalu beri tahu pengguna untuk membuka ulang game.
3. Tombol Reset: kembalikan ke bawaan (`cmd game reset` atau setara).
4. Simpan preset terpilih di DataStore. Tampilkan preset aktif.
Jika di Tahap 0 terbukti Jalur A tidak berfungsi, lewati tahap ini dan catat alasannya.

Selesai jika: preset 65% membuat PUBG Flash tampil lebih rendah resolusinya
dan Reset mengembalikannya.

---

## Tahap 4: Jalur B dan pengaman
1. Foreground service + UsageStatsManager (polling 1 detik) mendeteksi kapan
   com.tencent.igfit ada di depan. Minta izin Usage Access dengan penjelasan jelas.
2. Saat game di depan: terapkan `wm size WxH` dan `wm density D` (density diskalakan
   proporsional). Saat keluar: kembalikan nilai bawaan yang disimpan di Tahap 1.
3. Pengaman wajib:
   - Quick Settings Tile "Reset Resolusi" (berfungsi walau aplikasi tertutup)
   - Reset saat service dihentikan (onDestroy) dan saat aplikasi crash
     (UncaughtExceptionHandler)
   - Reset saat HP selesai booting (BOOT_COMPLETED) jika flag "sedang diturunkan" tersimpan
4. Pengaturan: pilih Jalur A atau B.

Selesai jika: lulus uji force-stop dan uji restart di checklist.

---

## Tahap 5: Aplikasi latar, mode fokus, Boost & Play
1. Daftar aplikasi yang dipakai 1 jam terakhir (UsageStatsManager) dengan centang,
   tombol force-stop via Shizuku. Kecualikan aplikasi sistem, Shizuku, launcher,
   keyboard, dan aplikasi ini. Tampilkan RAM tersedia sebelum dan sesudah.
2. Mode fokus: aktifkan Do Not Disturb (izin Notification Policy Access) saat main,
   kembalikan mode semula setelah game ditutup.
3. Tombol "Boost & Play": force-stop terpilih -> DND -> terapkan resolusi -> buka PUBG Flash.

Selesai jika: satu ketukan Boost & Play membuka game dengan semua setelan aktif,
dan semuanya kembali normal setelah game ditutup.

---

## Tahap 6: Rapikan dan rilis
1. Review seluruh kode: bug, kebocoran service/receiver, perintah shell yang tidak aman,
   string yang di-hardcode.
2. Onboarding 3 layar: apa itu aplikasi ini, cara menyalakan Shizuku, izin yang dibutuhkan.
3. Ikon aplikasi, README.md (fitur, screenshot, cara instal, peringatan).
4. Build release bertanda tangan (keystore di luar repo, tambahkan ke .gitignore).
5. Rilis v0.1.0 di GitHub Releases.

---

## Checklist uji akhir
- [ ] Aplikasi tidak crash dengan Shizuku mati
- [ ] Resolusi/density bawaan terbaca sama dengan `adb shell wm size` / `wm density`
- [ ] RAM dan suhu berubah wajar selama 5 menit main
- [ ] Preset berlaku di PUBG Flash setelah game dibuka ulang
- [ ] Aplikasi lain tetap normal saat game tidak dibuka
- [ ] Reset mengembalikan resolusi DAN density
- [ ] Quick Settings Tile berfungsi walau aplikasi tertutup
- [ ] Uji force-stop H-Booster saat Jalur B aktif: resolusi kembali normal
- [ ] Uji restart HP saat resolusi diturunkan: setelah menyala resolusi normal
- [ ] Mode fokus menyala saat main dan mati setelahnya
- [ ] Boost & Play lengkap dalam satu ketukan
- [ ] Satu match penuh tanpa crash
