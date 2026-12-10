package com.hansujin.hbooster.data

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.util.DisplayMetrics
import android.util.Log
import android.view.Display
import com.hansujin.hbooster.domain.BatteryInfo
import com.hansujin.hbooster.domain.DisplayInfo
import com.hansujin.hbooster.domain.GameAppInfo
import com.hansujin.hbooster.domain.PUBG_FLASH_PACKAGE
import com.hansujin.hbooster.domain.RamInfo
import com.hansujin.hbooster.domain.ThermalInfo
import com.hansujin.hbooster.domain.ThermalLevel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow

private const val TAG = "HBooster"

class DeviceInfoRepository(context: Context) {

    private val appContext = context.applicationContext
    private val displayManager = appContext.getSystemService(DisplayManager::class.java)
    private val activityManager = appContext.getSystemService(ActivityManager::class.java)
    private val powerManager = appContext.getSystemService(PowerManager::class.java)

    // ---- Display -------------------------------------------------------------------------

    /** Emits display info now and again whenever the default display changes (e.g. `wm size`). */
    fun displayInfo(): Flow<DisplayInfo> = callbackFlow {
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) = Unit
            override fun onDisplayRemoved(displayId: Int) = Unit
            override fun onDisplayChanged(displayId: Int) {
                if (displayId == Display.DEFAULT_DISPLAY) currentDisplayInfo()?.let { trySend(it) }
            }
        }
        currentDisplayInfo()?.let { trySend(it) }
        displayManager.registerDisplayListener(listener, null)
        awaitClose { displayManager.unregisterDisplayListener(listener) }
    }.distinctUntilChanged()

    /** One-off read of the current display values. */
    fun currentDisplayInfo(): DisplayInfo? {
        val display = displayManager.getDisplay(Display.DEFAULT_DISPLAY) ?: return null
        val mode = display.mode
        val physShort = minOf(mode.physicalWidth, mode.physicalHeight)
        val physLong = maxOf(mode.physicalWidth, mode.physicalHeight)

        // Logical display metrics reflect `wm size` / `wm density` overrides.
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        display.getRealMetrics(metrics)
        val curShort = minOf(metrics.widthPixels, metrics.heightPixels)
        val curLong = maxOf(metrics.widthPixels, metrics.heightPixels)

        return DisplayInfo(
            defaultWidth = physShort,
            defaultHeight = physLong,
            // Density from ro.sf.lcd_density, unaffected by `wm density`.
            defaultDensityDpi = DisplayMetrics.DENSITY_DEVICE_STABLE,
            currentWidth = curShort,
            currentHeight = curLong,
            currentDensityDpi = metrics.densityDpi,
        ).also { Log.d(TAG, "Display: $it") }
    }

    // ---- RAM -----------------------------------------------------------------------------

    fun ramInfo(intervalMs: Long = 2_000): Flow<RamInfo> = flow {
        while (true) { // delay() is cancellable, so this stops when collection stops
            val info = ActivityManager.MemoryInfo()
            activityManager.getMemoryInfo(info)
            emit(RamInfo(info.totalMem, info.availMem, info.lowMemory))
            delay(intervalMs)
        }
    }

    // ---- Battery -------------------------------------------------------------------------

    fun batteryInfo(): Flow<BatteryInfo> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                trySend(parseBattery(intent))
            }
        }
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        // ACTION_BATTERY_CHANGED is sticky: the current value is returned immediately.
        val sticky = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            appContext.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            appContext.registerReceiver(receiver, filter)
        }
        sticky?.let { trySend(parseBattery(it)) }
        awaitClose { appContext.unregisterReceiver(receiver) }
    }.distinctUntilChanged()

    private fun parseBattery(intent: Intent): BatteryInfo {
        // EXTRA_TEMPERATURE is in tenths of a degree Celsius.
        val raw = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
        return BatteryInfo(if (raw == Int.MIN_VALUE) null else raw / 10f)
    }

    // ---- Thermal -------------------------------------------------------------------------

    fun thermalInfo(): Flow<ThermalInfo> = callbackFlow {
        val listener = PowerManager.OnThermalStatusChangedListener { status ->
            trySend(toThermalInfo(status))
        }
        trySend(toThermalInfo(powerManager.currentThermalStatus))
        powerManager.addThermalStatusListener(appContext.mainExecutor, listener)
        awaitClose { powerManager.removeThermalStatusListener(listener) }
    }.distinctUntilChanged()

    private fun toThermalInfo(status: Int): ThermalInfo {
        val (level, name) = when (status) {
            PowerManager.THERMAL_STATUS_NONE -> ThermalLevel.NORMAL to "NONE"
            PowerManager.THERMAL_STATUS_LIGHT -> ThermalLevel.WARM to "LIGHT"
            PowerManager.THERMAL_STATUS_MODERATE -> ThermalLevel.WARM to "MODERATE"
            PowerManager.THERMAL_STATUS_SEVERE -> ThermalLevel.HOT to "SEVERE"
            PowerManager.THERMAL_STATUS_CRITICAL -> ThermalLevel.CRITICAL to "CRITICAL"
            PowerManager.THERMAL_STATUS_EMERGENCY -> ThermalLevel.CRITICAL to "EMERGENCY"
            PowerManager.THERMAL_STATUS_SHUTDOWN -> ThermalLevel.CRITICAL to "SHUTDOWN"
            else -> ThermalLevel.NORMAL to "UNKNOWN($status)"
        }
        Log.d(TAG, "Thermal status: $name")
        return ThermalInfo(status, level, name)
    }

    // ---- PUBG Mobile Flash ---------------------------------------------------------------

    /** Reads install state once per collection (re-read each time the screen becomes visible). */
    fun gameAppInfo(): Flow<GameAppInfo> = flow { emit(readGameAppInfo()) }

    private fun readGameAppInfo(): GameAppInfo = try {
        val pm = appContext.packageManager
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(PUBG_FLASH_PACKAGE, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(PUBG_FLASH_PACKAGE, 0)
        }
        GameAppInfo.Installed(info.versionName, info.longVersionCode)
    } catch (e: PackageManager.NameNotFoundException) {
        GameAppInfo.NotInstalled
    }.also { Log.d(TAG, "Game app: $it") }
}
