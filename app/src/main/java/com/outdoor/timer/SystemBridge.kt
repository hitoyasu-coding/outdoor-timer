package com.outdoor.timer

import android.content.Context
import android.util.Log
import rikka.shizuku.Shizuku
import java.io.DataOutputStream

/**
 * Writes the Samsung outdoor-mode system setting as the shell user via Shizuku.
 *
 * Verified on device: `settings put system display_outdoor_mode 1/0` toggles
 * DisplayPowerController.isOutdoorMode and screen brightness. No app-side
 * special permission (WRITE_SETTINGS) is needed when running as shell.
 */
object SystemBridge {

    private const val TAG = "OutdoorSys"
    private const val KEY = "display_outdoor_mode"

    sealed interface Result {
        data object Success : Result
        data class Failure(val message: String) : Result
    }

    fun available(): Boolean = try {
        Shizuku.pingBinder() && Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED
    } catch (t: Throwable) {
        Log.w(TAG, "shizuku unavailable", t)
        false
    }

    fun uid(): Int = try { Shizuku.getUid() } catch (_: Throwable) { -1 }

    /**
     * Tri-state read: null means the value could NOT be confirmed.
     *
     * Bug fixed here: the old isOn() collapsed a read failure into `false`.
     * MainActivity.refresh() then treated that as "switch confirmed off" and
     * cleared TimerState / cancelled the auto-off alarm / stopped the service
     * while the system switch could still be ON — leaving the screen stuck
     * bright with no alarm to turn it off. Read failure must never be treated
     * as a confirmed off state.
     */
    fun readOn(): Boolean? = try {
        when (exec(arrayOf("settings", "get", "system", KEY)).trim()) {
            "1" -> true
            "0" -> false
            else -> null
        }
    } catch (t: Throwable) {
        Log.w(TAG, "read failed", t)
        null
    }

    fun setOutdoor(enable: Boolean): Result = try {
        val value = if (enable) "1" else "0"
        exec(arrayOf("settings", "put", "system", KEY, value))
        // Verify by reading back. `settings put` can return silently without
        // actually persisting (binder race, permission loss, process killed
        // mid-write). Never report success on command exit alone.
        val confirmed = exec(arrayOf("settings", "get", "system", KEY)).trim() == value
        if (confirmed) {
            Log.i(TAG, "set $KEY=$value verified")
            Result.Success
        } else {
            val actual = try { exec(arrayOf("settings", "get", "system", KEY)).trim() } catch (_: Throwable) { "?" }
            Log.e(TAG, "set $KEY=$value FAILED, actual=$actual")
            Result.Failure("verify failed: expected $value got $actual")
        }
    } catch (t: Throwable) {
        Log.e(TAG, "set failed", t)
        Result.Failure(t.message ?: t.toString())
    }

    /**
     * Runs a command in a process owned by the Shizuku service (shell/root).
     * Uses the public ShizukuRemoteProcess surface returned by the hidden
     * IShizukuService.newProcess, accessed reflectively so we compile against
     * the stable public API only.
     */
    private fun exec(command: Array<String>): String {
        val service = Shizuku::class.java
            .getDeclaredMethod("requireService")
            .apply { isAccessible = true }
            .invoke(null)
            ?: throw IllegalStateException("Shizuku service not ready")

        val remote = service.javaClass
            .getMethod("newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java)
            .invoke(service, command, null, null)

        val procClass = Class.forName("rikka.shizuku.ShizukuRemoteProcess")
        val ctor = procClass.getDeclaredConstructor(
            Class.forName("moe.shizuku.server.IRemoteProcess")
        ).apply { isAccessible = true }
        val process = ctor.newInstance(remote) as Process

        val output = process.inputStream.bufferedReader().use { it.readText() }
        val error = process.errorStream.bufferedReader().use { it.readText() }
        val code = try { process.waitFor() } catch (_: Throwable) { -1 }
        process.destroy()
        if (code != 0 && error.isNotBlank()) throw RuntimeException(error)
        return output.ifBlank { error }
    }
}
