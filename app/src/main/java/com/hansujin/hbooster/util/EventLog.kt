package com.hansujin.hbooster.util

import android.content.Context
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAG = "HBooster"
private const val KEEP_LINES = 300
private const val TRIM_AT_LINES = 360

/**
 * Small persistent event log (app-internal file), viewable on the debug screen.
 * Used as evidence that apply/restore really happened, independent of logcat.
 */
class EventLog(context: Context) {

    private val file = File(context.applicationContext.filesDir, "events.log")
    private val format = SimpleDateFormat("MM-dd HH:mm:ss", Locale.US)
    private var lineCount = -1

    private val _version = MutableStateFlow(0)
    /** Increments on every change, so the UI knows when to re-read. */
    val version: StateFlow<Int> = _version.asStateFlow()

    @Synchronized
    fun add(message: String) {
        Log.i(TAG, message)
        try {
            if (lineCount < 0) lineCount = if (file.exists()) file.readLines().size else 0
            file.appendText("${format.format(Date())} $message\n")
            lineCount++
            if (lineCount > TRIM_AT_LINES) {
                val kept = file.readLines().takeLast(KEEP_LINES)
                file.writeText(kept.joinToString(separator = "\n", postfix = "\n"))
                lineCount = kept.size
            }
        } catch (e: Exception) {
            Log.e(TAG, "EventLog write failed", e)
        }
        _version.value++
    }

    @Synchronized
    fun lines(): List<String> = try {
        if (file.exists()) file.readLines() else emptyList()
    } catch (e: Exception) {
        emptyList()
    }

    @Synchronized
    fun clear() {
        file.delete()
        lineCount = 0
        _version.value++
    }
}
