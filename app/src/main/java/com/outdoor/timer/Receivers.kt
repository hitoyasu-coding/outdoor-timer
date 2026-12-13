package com.outdoor.timer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch


/**
 * Runs the stop sequence while holding the broadcast with goAsync(), so the
 * OS does not kill the process before the slow Shizuku shell call completes.
 * Without this, onReceive() returns immediately, the broadcast is considered
 * done, and a background process can be reclaimed mid-write — leaving
 * display_outdoor_mode stuck at 1 after the timer expired.
 */
private fun stopWithBroadcastLease(context: Context, pending: android.content.BroadcastReceiver.PendingResult) {
    // Hold a partial WakeLock so the CPU stays awake while the (blocking)
    // Shizuku shell call runs. goAsync alone does not prevent CPU sleep.
    val pm = context.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
    val lock = pm.newWakeLock(
        android.os.PowerManager.PARTIAL_WAKE_LOCK,
        "OutdoorTimer:stop-lease"
    )
    lock.acquire(60_000L)

    // Launch on IO and call the suspend function directly — do NOT wrap it
    // in runBlocking: launch already runs on an IO thread, and a nested
    // runBlocking(IO) grabs a SECOND IO thread that can deadlock if the
    // pool is saturated. The lease is released in finally only after the
    // verified write completes, so the OS cannot kill us mid-write.
    CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
        try {
            Actions.stopFromReceiver(context.applicationContext)
        } finally {
            pending.finish()
            if (lock.isHeld) lock.release()
        }
    }
}

class AlarmReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_OFF = "com.outdoor.timer.OFF"
        const val ACTION_STOP = "com.outdoor.timer.STOP"
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_STOP) {
            Log.i("OutdoorAlarm", "notification stop -> off")
            stopWithBroadcastLease(context, goAsync())
        } else if (intent.action == ACTION_OFF) {
            Log.i("OutdoorAlarm", "alarm fired -> auto off")
            stopWithBroadcastLease(context, goAsync())
        } else if (intent.action == Scheduler.ACTION_RETRY_OFF) {
            Log.w("OutdoorAlarm", "retry off alarm fired")
            stopWithBroadcastLease(context, goAsync())
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED) return

        val s = TimerState.snapshot(context)
        if (s.active) {
            if (System.currentTimeMillis() >= s.endAt) {
                Log.i("OutdoorBoot", "timer expired during reboot -> off")
                stopWithBroadcastLease(context, goAsync())
            } else {
                Log.i("OutdoorBoot", "restoring alarm")
                Scheduler.scheduleOff(context, s.endAt)
                TimerService.start(context, s.endAt, s.durationMin)
            }
        }
    }
}


/**
 * Dedicated receiver for the notification's "stop outdoor mode" action.
 * Must be exported=true because the broadcast originates from System UI
 * (a different UID) when the user taps the notification action.
 */
class NotificationStopReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Log.i("OutdoorNotif", "notification stop action -> off")
        stopWithBroadcastLease(context, goAsync())
    }
}
