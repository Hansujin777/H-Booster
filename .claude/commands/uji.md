---
description: Build, pasang ke HP, jalankan, lalu periksa log
---

1. Jalankan `adb devices`. Jika HP tidak terdeteksi, berhenti dan beri tahu saya cara memperbaikinya.
2. Jalankan `./gradlew.bat assembleDebug`. Jika gagal, perbaiki errornya.
3. Jalankan `adb logcat -c`, lalu `adb install -r app/build/outputs/apk/debug/app-debug.apk`, lalu buka aplikasi dengan `adb shell am start -n com.hansujin.hbooster/.MainActivity`.
4. Tunggu saya mencoba aplikasinya. Setelah saya bilang "selesai", baca `adb logcat -d -s HBooster:V AndroidRuntime:E` dan laporkan error atau peringatan yang penting.
