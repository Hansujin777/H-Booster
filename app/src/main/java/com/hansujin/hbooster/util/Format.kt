package com.hansujin.hbooster.util

import java.util.Locale

val ID_LOCALE: Locale = Locale.forLanguageTag("id-ID")

fun formatBytes(bytes: Long): String {
    val gb = bytes / (1024.0 * 1024.0 * 1024.0)
    return if (gb >= 1.0) {
        String.format(ID_LOCALE, "%.2f GB", gb)
    } else {
        String.format(ID_LOCALE, "%.0f MB", bytes / (1024.0 * 1024.0))
    }
}

/** "+120 MB" / "−35 MB". */
fun formatSignedBytes(bytes: Long): String =
    (if (bytes >= 0) "+" else "−") + formatBytes(kotlin.math.abs(bytes))
