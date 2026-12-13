package com.outdoor.timer

import android.content.Context
import android.content.Intent
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Central place that keeps system state, persisted state and alarm in sync. */
object Actions {
    private const val TAG = "OutdoorActions"
    const val ACTION_STATE_CHANGED = "com.outdoor.timer.STATE_CHANGED"

    /** Notify the running UI (if any) that timer state changed from outside. */
    fun notifyStateChanged(ctx: Context) {
        ctx.sendBroadcast(Intent(ACTION_STATE_CHANGED).setPackage(ctx.packageName))
    }

    fun start(ctx: Context, durationMin: Int, onDone: (Boolean, String) -> Unit) {
        CoroutineScope(Dispatchers.Main).launch {
            val result = withContext(Dispatchers.IO) { SystemBridge.setOutdoor(true) }
            when (result) {
                is SystemBridge.Result.Success -> {
                    val endAt = System.currentTimeMillis() + durationMin * 60_000L
                    TimerState.start(ctx, durationMin, endAt)
                    Scheduler.scheduleOff(ctx, endAt)
                    TimerService.start(ctx, endAt, durationMin)
                    Log.i(TAG, "started ${durationMin}min")
                    notifyStateChanged(ctx)
                    onDone(true, "")
                }
                is SystemBridge.Result.Failure -> {
                    Log.e(TAG, "start failed: ${result.message}")
                    onDone(false, result.message)
                }
            }
        }
    }

    /**
     * Single source of truth for turning the system switch off.
     *
     * CRITICAL: local state (TimerState / alarm / service) is committed ONLY
     * after the system write is verified. Previously the write result was
     * discarded and local state was cleared unconditionally — so a failed
     * write (Shizuku binder dead, process killed mid-write, permission lost)
     * left display_outdoor_mode=1 while the app believed it had stopped.
     * No alarm remained to retry, so the screen stayed bright until battery
     * died. This ordering bug was the root cause.
     *
     * @return true only when the system switch is confirmed off.
     */
    suspend fun stopVerified(ctx: Context): Boolean {
        val result = withContext(Dispatchers.IO) { SystemBridge.setOutdoor(false) }
        return when (result) {
            is SystemBridge.Result.Success -> {
                TimerState.clear(ctx)
                Scheduler.cancel(ctx)
                Scheduler.cancelRetry(ctx)
                TimerService.stop(ctx)
                notifyStateChanged(ctx)
                Log.i(TAG, "stopped and verified")
                true
            }
            is SystemBridge.Result.Failure -> {
                // Keep TimerState / alarm intact so the timer stays active and
                // a retry can still happen. Schedule a short-delay retry.
                Log.e(TAG, "stop FAILED: ${result.message}; keeping state and retrying")
                Scheduler.scheduleRetryOff(ctx)
                false
            }
        }
    }

    fun stop(ctx: Context, onDone: ((Boolean) -> Unit)? = null) {
        CoroutineScope(Dispatchers.Main).launch {
            val ok = stopVerified(ctx)
            onDone?.invoke(ok)
        }
    }

    /** Called from the alarm / boot receiver. */
    /**
     * Suspending variant for receivers: callers MUST await this before
     * releasing a goAsync() lease. Never wrap in another detached launch —
     * that returns immediately and releases the broadcast lease while the
     * write is still in flight, letting the OS kill the process mid-write.
     */
    suspend fun stopFromReceiver(ctx: Context) {
        stopVerified(ctx)
    }
}
