---
description: Laporkan bug yang ditemukan di HP (contoh: /bug tombol reset tidak mengembalikan density)
argument-hint: [deskripsi bug]
---

Saya menemukan bug saat menguji di HP: $ARGUMENTS

1. Baca `adb logcat -d -s HBooster:V AndroidRuntime:E` dan cari petunjuk yang relevan.
2. Telusuri kode yang terkait dan jelaskan penyebab yang paling mungkin, dalam 2-3 kalimat.
3. Usulkan perbaikan, lalu TUNGGU persetujuan saya sebelum mengubah kode.
4. Setelah disetujui: perbaiki, build, pasang ke HP, dan beri tahu saya cara menguji ulang.
5. Catat bug dan perbaikannya di bagian "Keputusan dan temuan" di PROGRESS.md.
