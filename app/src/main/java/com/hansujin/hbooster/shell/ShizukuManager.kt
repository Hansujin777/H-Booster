package com.hansujin.hbooster.shell

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import android.util.Log
import com.hansujin.hbooster.domain.SHIZUKU_PACKAGE
import com.hansujin.hbooster.domain.ShizukuStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import rikka.shizuku.Shizuku
import kotlin.coroutines.resume

private const val TAG = "HBooster"
private const val PERMISSION_REQUEST_CODE = 4201
private const val BIND_TIMEOUT_MS = 10_000L

/**
 * Tracks Shizuku availability and runs shell commands through a Shizuku UserService.
 * Never throws to callers: problems are reported as status or as an error ShellResult.
 */
class ShizukuManager(context: Context) {

    private val appContext = context.applicationContext

    private val _status = MutableStateFlow(computeStatus())
    val status: StateFlow<ShizukuStatus> = _status.asStateFlow()

    private val bindMutex = Mutex()
    @Volatile private var service: IShellService? = null
    @Volatile private var connection: ServiceConnection? = null

    private val userServiceArgs: Shizuku.UserServiceArgs by lazy {
        Shizuku.UserServiceArgs(ComponentName(appContext.packageName, ShellUserService::class.java.name))
            .daemon(false)
            .processNameSuffix("shell")
            .debuggable(true)
            // Changes on every APK install, so Shizuku never keeps running old service code.
            .version(apkVersionTag())
    }

    init {
        Shizuku.addBinderReceivedListenerSticky {
            Log.i(TAG, "Shizuku binder received")
            refresh()
        }
        Shizuku.addBinderDeadListener {
            Log.w(TAG, "Shizuku binder dead")
            service = null
            connection = null
            refresh()
        }
        Shizuku.addRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == PERMISSION_REQUEST_CODE) {
                Log.i(TAG, "Shizuku permission result: granted=${grantResult == PackageManager.PERMISSION_GRANTED}")
                refresh()
            }
        }
    }

    /** Re-reads the status (call on resume: install state can change while we are in background). */
    fun refresh() {
        val new = computeStatus()
        if (new != _status.value) Log.i(TAG, "Shizuku status: $new")
        _status.value = new
    }

    fun requestPermission() {
        try {
            if (Shizuku.pingBinder()) Shizuku.requestPermission(PERMISSION_REQUEST_CODE)
        } catch (e: Exception) {
            Log.e(TAG, "requestPermission failed", e)
        }
        refresh()
    }

    /** Runs [cmd] as the Shizuku user. Safe to call in any state. */
    suspend fun exec(cmd: String): ShellResult = withContext(Dispatchers.IO) {
        refresh()
        if (_status.value !is ShizukuStatus.Ready) {
            return@withContext ShellResult.error("Shizuku belum siap: ${_status.value}", ShellResult.EXIT_NOT_READY)
        }
        val svc = try {
            obtainService()
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "bindUserService timed out")
            return@withContext ShellResult.error("Gagal terhubung ke Shizuku (timeout)")
        } catch (e: Exception) {
            Log.e(TAG, "bindUserService failed", e)
            return@withContext ShellResult.error("Gagal terhubung ke Shizuku: ${e.message}")
        }
        try {
            svc.exec(cmd)
        } catch (e: Exception) {
            // DeadObjectException when Shizuku or the service process died mid-command.
            Log.e(TAG, "exec over binder failed: $cmd", e)
            service = null
            refresh()
            ShellResult.error("Koneksi ke Shizuku terputus: ${e.javaClass.simpleName}")
        }
    }

    private suspend fun obtainService(): IShellService = bindMutex.withLock {
        service?.takeIf { it.asBinder().pingBinder() }?.let { return it }
        withTimeout(BIND_TIMEOUT_MS) {
            withContext(Dispatchers.Main) {
                suspendCancellableCoroutine { cont ->
                    val conn = object : ServiceConnection {
                        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
                            if (binder == null || !binder.pingBinder()) {
                                Log.e(TAG, "UserService connected with dead binder")
                                return
                            }
                            Log.i(TAG, "UserService connected")
                            val s = IShellService.Stub.asInterface(binder)
                            service = s
                            if (cont.isActive) cont.resume(s)
                        }

                        override fun onServiceDisconnected(name: ComponentName?) {
                            Log.w(TAG, "UserService disconnected")
                            service = null
                        }
                    }
                    connection = conn
                    Shizuku.bindUserService(userServiceArgs, conn)
                }
            }
        }
    }

    private fun computeStatus(): ShizukuStatus = try {
        when {
            !Shizuku.pingBinder() ->
                if (isShizukuInstalled()) ShizukuStatus.NotRunning else ShizukuStatus.NotInstalled
            Shizuku.isPreV11() -> ShizukuStatus.NotRunning
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED ->
                ShizukuStatus.Ready(Shizuku.getUid(), Shizuku.getVersion())
            else -> ShizukuStatus.NoPermission(Shizuku.shouldShowRequestPermissionRationale())
        }
    } catch (e: Exception) {
        // Binder can die between pingBinder() and the next call.
        Log.w(TAG, "computeStatus failed: ${e.message}")
        if (isShizukuInstalled()) ShizukuStatus.NotRunning else ShizukuStatus.NotInstalled
    }

    private fun isShizukuInstalled(): Boolean = try {
        packageInfo(SHIZUKU_PACKAGE)
        true
    } catch (e: PackageManager.NameNotFoundException) {
        false
    }

    private fun apkVersionTag(): Int =
        ((packageInfo(appContext.packageName).lastUpdateTime / 1000) % Int.MAX_VALUE).toInt()

    private fun packageInfo(pkg: String) =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            appContext.packageManager.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            appContext.packageManager.getPackageInfo(pkg, 0)
        }
}
