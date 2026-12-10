package com.hansujin.hbooster.domain

import kotlin.math.roundToInt

/** Scale presets, in percent of the default (physical) resolution. */
val PRESET_PERCENTS = listOf(100, 85, 75, 65, 50)

/** The display's own values, saved the first time the app starts. */
data class DefaultDisplay(val width: Int, val height: Int, val densityDpi: Int)

/** A resolution to apply with `wm size` / `wm density`. */
data class TargetResolution(val width: Int, val height: Int, val densityDpi: Int, val percent: Int)

/** Width/height rounded to an even number; density scaled proportionally, rounded to an integer. */
fun DefaultDisplay.scaled(percent: Int): TargetResolution {
    val f = percent / 100.0
    fun even(v: Double) = ((v / 2.0).roundToInt() * 2)
    return TargetResolution(
        width = even(width * f),
        height = even(height * f),
        densityDpi = (densityDpi * f).roundToInt(),
        percent = percent,
    )
}
