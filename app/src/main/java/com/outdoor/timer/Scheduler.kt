package com.outdoor.timer

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log

object Scheduler {
    private const val TAG = "OutdoorSched"
    private const val REQ = 1001
    const val ACTION_RETRY_OFF = "com.outdoor.timer.RETRY_OFF"
    private const val REQ_RETRY = 1002

    fun scheduleOff(ctx: Context, triggerAt: Long) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = pendingIntent(ctx)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                Log.w(TAG, "exact not allowed, using inexact")
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                Log.i(TAG, "scheduled off at $triggerAt")
            }
        } catch (t: Throwable) {
            Log.e(TAG, "schedule failed", t)
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        }
    }

    /**
     * Schedule a short-delay retry when the system switch write failed.
     * Uses an inexact alarm so it works without SCHEDULE_EXACT_ALARM and
     * still wakes the device with AND_ALLOW_WHILE_IDLE.
     */
    fun scheduleRetryOff(ctx: Context, delayMs: Long = 15_000L) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(ctx, AlarmReceiver::class.java).apply { action = ACTION_RETRY_OFF }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
        val pi = PendingIntent.getBroadcast(ctx, REQ_RETRY, intent, flags)
        am.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            System.currentTimeMillis() + delayMs,
            pi
        )
        Log.w(TAG, "scheduled off-retry in ${delayMs}ms")
    }

    fun cancelRetry(ctx: Context) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(ctx, AlarmReceiver::class.java).apply { action = ACTION_RETRY_OFF }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
        am.cancel(PendingIntent.getBroadcast(ctx, REQ_RETRY, intent, flags))
    }

    fun cancel(ctx: Context) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(pendingIntent(ctx))
        Log.i(TAG, "cancelled")
    }

    private fun pendingIntent(ctx: Context): PendingIntent {
        val intent = Intent(ctx, AlarmReceiver::class.java).apply { action = AlarmReceiver.ACTION_OFF }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
        return PendingIntent.getBroadcast(ctx, REQ, intent, flags)
    }
}
