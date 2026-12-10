package com.hansujin.hbooster.shell

import android.content.Context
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
 * Shizuku instantiates it by reflection; it must keep a public no-arg or Context constructor.
 */
class ShellUserService() : IShellService.Stub() {

    @Suppress("unused")
    constructor(context: Context) : this()

    init {
        Log.i(TAG, "ShellUserService started, pid=${android.os.Process.myPid()} uid=${android.os.Process.myUid()}")
    }

    override fun destroy() {
        Log.i(TAG, "ShellUserService destroy")
        exitProcess(0)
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
