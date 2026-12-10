---
description: Kerjakan satu tahap dari docs/RENCANA.md (contoh: /tahap 1)
argument-hint: [nomor tahap]
---

Kita mengerjakan Tahap $ARGUMENTS.

1. Baca CLAUDE.md, PROGRESS.md, dan bagian Tahap $ARGUMENTS di docs/RENCANA.md.
2. Pastikan tahap sebelumnya sudah berstatus "lulus" di PROGRESS.md. Jika belum, berhenti dan beri tahu saya.
3. Periksa kode yang sudah ada yang berkaitan dengan tahap ini.
4. Tulis rencana singkat: file yang akan dibuat/diubah, dependensi baru, izin Android baru, dan risiko. Lalu TUNGGU persetujuan saya.
5. Setelah saya setujui: implementasikan, jalankan `./gradlew.bat assembleDebug`, dan perbaiki sampai build berhasil.
6. Pasang ke HP (`adb install -r ...`) dan jalankan aplikasinya.
7. Beri saya daftar langkah uji manual bernomor sesuai kriteria "Selesai jika", lalu tunggu hasil uji saya.
8. Jika saya melaporkan masalah: baca `adb logcat -d -s HBooster:V AndroidRuntime:E`, perbaiki, ulangi langkah 5-7.
9. Setelah saya menyatakan lulus: perbarui PROGRESS.md (status, tanggal, catatan), lalu commit.
