package com.hansujin.hbooster.domain

const val PUBG_FLASH_PACKAGE = "com.tencent.igfit"

/**
 * Display values. "Default" values come from the physical panel and are not affected by
 * `wm size` / `wm density` overrides; "current" values are what the system uses right now.
 * Sizes are normalized to portrait (short side x long side).
 */
data class DisplayInfo(
    val defaultWidth: Int,
    val defaultHeight: Int,
    val defaultDensityDpi: Int,
    val currentWidth: Int,
    val currentHeight: Int,
    val currentDensityDpi: Int,
) {
    val isOverridden: Boolean
        get() = defaultWidth != currentWidth ||
            defaultHeight != currentHeight ||
            defaultDensityDpi != currentDensityDpi
}

data class RamInfo(
    val totalBytes: Long,
    val availableBytes: Long,
    val lowMemory: Boolean,
) {
    val usedBytes: Long get() = (totalBytes - availableBytes).coerceAtLeast(0)
    val usedFraction: Float
        get() = if (totalBytes > 0) usedBytes.toFloat() / totalBytes else 0f
}

data class BatteryInfo(
    /** Battery temperature in degrees Celsius, or null when the system does not report it. */
    val temperatureCelsius: Float?,
)

enum class ThermalLevel { NORMAL, WARM, HOT, CRITICAL }

data class ThermalInfo(
    /** Raw value from PowerManager.currentThermalStatus (THERMAL_STATUS_*). */
    val rawStatus: Int,
    val level: ThermalLevel,
    val rawName: String,
)

sealed interface GameAppInfo {
    data object NotInstalled : GameAppInfo
    data class Installed(val versionName: String?, val versionCode: Long) : GameAppInfo
}
