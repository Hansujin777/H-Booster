package com.hansujin.hbooster.shell

import android.content.Context
import android.os.IBinder
import android.os.RemoteException
import android.util.Log
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.system.exitProcess

private const val TAG = "HBooster"
private const val TIMEOUT_SECONDS = 15L
private const val MAX_OUTPUT_BYTES = 256 * 1024

/**
 * Runs inside a process started by Shizuku with the Shizuku user's identity (shell, uid 2000).
 * Started as a daemon, so it outlives the app process; this is what lets the watchdog restore
 * the display after the app is force-stopped. Shizuku instantiates it by reflection; it must
 * keep a public no-arg or Context constructor.
 */
class ShellUserService() : IShellService.Stub() {

    @Suppress("unused")
    constructor(context: Context) : this()

    private val lock = Any()
    private var armedToken: IBinder? = null
    private var armedCmd: String? = null
    private val deathRecipient = IBinder.DeathRecipient { onClientDied() }

    init {
        Log.i(TAG, "ShellUserService started, pid=${android.os.Process.myPid()} uid=${android.os.Process.myUid()}")
    }

    override fun destroy() {
        // Shizuku is replacing or removing this service. Never leave the display lowered.
        val pending = synchronized(lock) { takeArmedLocked() }
        if (pending != null) {
            Log.w(TAG, "Watchdog: destroy while armed, running restore")
            exec(pending)
        }
        Log.i(TAG, "ShellUserService destroy")
        exitProcess(0)
    }

    override fun armRestore(clientToken: IBinder, restoreCmd: String) {
        synchronized(lock) {
            takeArmedLocked()
            try {
                clientToken.linkToDeath(deathRecipient, 0)
            } catch (e: RemoteException) {
                // Client is already dead: restore right away.
                Log.w(TAG, "Watchdog: client already dead while arming, running restore")
                exec(restoreCmd)
                return
            }
            armedToken = clientToken
            armedCmd = restoreCmd
        }
        Log.i(TAG, "Watchdog armed")
    }

    override fun disarmRestore() {
        val wasArmed = synchronized(lock) { takeArmedLocked() != null }
        if (wasArmed) Log.i(TAG, "Watchdog disarmed")
    }

    override fun isArmed(): Boolean = synchronized(lock) { armedToken != null }

    /** Unlinks and clears the current arm; returns its restore command, if any. */
    private fun takeArmedLocked(): String? {
        val cmd = armedCmd
        armedToken?.let {
            try {
                it.unlinkToDeath(deathRecipient, 0)
            } catch (_: Exception) {
            }
        }
        armedToken = null
        armedCmd = null
        return cmd
    }

    private fun onClientDied() {
        val cmd = synchronized(lock) {
            val c = armedCmd
            armedToken = null
            armedCmd = null
            c
        } ?: return
        Log.w(TAG, "Watchdog: app process died while display lowered, running restore")
        val r = exec(cmd)
        Log.i(TAG, "Watchdog restore exit=${r.exitCode} err=${r.stderr.trim()}")
    }

    override fun exec(cmd: String): ShellResult {
        Log.d(TAG, "exec: $cmd")
        val process = try {
            ProcessBuilder("sh", "-c", cmd).start()
        } catch (e: Exception) {
            Log.e(TAG, "exec failed to start: $cmd", e)
            return ShellResult.error("Gagal menjalankan: ${e.message}")
        }
        process.outputStream.close()

        val stdout = ByteArrayOutputStream()
        val stderr = ByteArrayOutputStream()
        val outReader = thread(name = "shell-stdout") { drain(process.inputStream, stdout) }
        val errReader = thread(name = "shell-stderr") { drain(process.errorStream, stderr) }

        val finished = process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        if (!finished) process.destroyForcibly()
        outReader.join(2_000)
        errReader.join(2_000)

        val result = if (finished) {
            ShellResult(stdout.toString(), stderr.toString(), process.exitValue())
        } else {
            ShellResult(
                stdout.toString(),
                stderr.toString() + "\n[dihentikan: lebih dari $TIMEOUT_SECONDS detik]",
                ShellResult.EXIT_TIMEOUT,
            )
        }
        Log.d(TAG, "exec done: exit=${result.exitCode} out=${result.stdout.length}B err=${result.stderr.length}B")
        return result
    }

    /** Reads the whole stream (so the process never blocks) but keeps at most MAX_OUTPUT_BYTES. */
    private fun drain(input: InputStream, out: ByteArrayOutputStream) {
        val buf = ByteArray(8 * 1024)
        try {
            input.use {
                while (true) {
                    val n = it.read(buf)
                    if (n < 0) break
                    val room = MAX_OUTPUT_BYTES - out.size()
                    if (room > 0) out.write(buf, 0, minOf(n, room))
                }
            }
        } catch (_: Exception) {
            // Stream closed because the process was killed; keep what we have.
        }
    }
}
