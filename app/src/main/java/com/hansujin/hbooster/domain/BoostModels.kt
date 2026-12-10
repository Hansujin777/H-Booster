package com.hansujin.hbooster.domain

/** A user app that was in front during the last hour. */
data class RecentApp(
    val packageName: String,
    val label: String,
    val lastUsedMs: Long,
)

/** Result of force-stopping the selected apps, with RAM measured as-is before and after. */
data class ForceStopResult(
    val stopped: List<String>,
    val failed: List<String>,
    val skipped: List<String>,
    val availBeforeBytes: Long,
    val availAfterBytes: Long,
) {
    val deltaBytes: Long get() = availAfterBytes - availBeforeBytes
}
