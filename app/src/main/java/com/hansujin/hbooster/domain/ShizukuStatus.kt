package com.hansujin.hbooster.domain

const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
const val SHIZUKU_GUIDE_URL = "https://shizuku.rikka.app/guide/setup/"

sealed interface ShizukuStatus {
    data object NotInstalled : ShizukuStatus
    data object NotRunning : ShizukuStatus

    /** @param permanentlyDenied true when the user chose "deny and don't ask again". */
    data class NoPermission(val permanentlyDenied: Boolean) : ShizukuStatus

    /** @param uid 2000 = shell (adb / Wireless debugging), 0 = root. */
    data class Ready(val uid: Int, val serverVersion: Int) : ShizukuStatus
}
