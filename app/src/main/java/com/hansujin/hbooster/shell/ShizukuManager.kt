package com.hansujin.hbooster.shell

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Binder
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku
import kotlin.concurrent.thread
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

    /** Lives as long as this process; the watchdog in the shell process links to its death. */
    private val clientToken = Binder()

    private val userServiceArgs: Shizuku.UserServiceArgs by lazy {
        Shizuku.UserServiceArgs(ComponentName(appContext.packageName, ShellUserService::class.java.name))
            // Daemon: the service survives the app process, so the watchdog can restore the display.
            .daemon(true)
            .processNameSuffix("shell")
            .debuggable(appContext.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0)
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

    /** Waits until Shizuku is ready (e.g. right after the process started). */
    suspend fun awaitReady(timeoutMs: Long): Boolean {
        refresh()
        return withTimeoutOrNull(timeoutMs) { status.first { it is ShizukuStatus.Ready } } != null
    }

    /** Runs [cmd] as the Shizuku user. Safe to call in any state. */
    suspend fun exec(cmd: String): ShellResult = withService(
        onError = { ShellResult.error(it, if (it.startsWith(NOT_READY)) ShellResult.EXIT_NOT_READY else ShellResult.EXIT_ERROR) },
    ) { it.exec(cmd) }

    /** Arms the watchdog in the shell process. Returns false if it could not be armed. */
    suspend fun armRestore(restoreCmd: String): Boolean =
        withService(onError = { false }) { it.armRestore(clientToken, restoreCmd); true }

    suspend fun disarmRestore(): Boolean =
        withService(onError = { false }) { it.disarmRestore(); true }

    /**
     * For the crash handler: uses an already-connected service only (no binding, no coroutines).
     * Returns null when there is no connection or the call did not finish within [timeoutMs].
     */
    fun execBlocking(cmd: String, timeoutMs: Long): ShellResult? {
        val svc = service ?: return null
        var result: ShellResult? = null
        val t = thread(name = "shell-blocking") {
            result = try {
                svc.exec(cmd)
            } catch (e: Exception) {
                null
            }
        }
        t.join(timeoutMs)
        return result
    }

    private suspend fun <T> withService(onError: (String) -> T, block: (IShellService) -> T): T =
        withContext(Dispatchers.IO) {
            refresh()
            if (_status.value !is ShizukuStatus.Ready) {
                return@withContext onError("$NOT_READY ${_status.value}")
            }
            val svc = try {
                obtainService()
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "bindUserService timed out")
                return@withContext onError("Gagal terhubung ke Shizuku (timeout)")
            } catch (e: Exception) {
                Log.e(TAG, "bindUserService failed", e)
                return@withContext onError("Gagal terhubung ke Shizuku: ${e.message}")
            }
            try {
                block(svc)
            } catch (e: Exception) {
                // DeadObjectException when Shizuku or the service process died mid-call.
                Log.e(TAG, "call over binder failed", e)
                service = null
                refresh()
                onError("Koneksi ke Shizuku terputus: ${e.javaClass.simpleName}")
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

    private companion object {
        const val NOT_READY = "Shizuku belum siap:"
    }
}
