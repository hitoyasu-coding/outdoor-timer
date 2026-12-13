package com.outdoor.timer

import android.content.Context
import android.content.SharedPreferences

/**
 * Persists the active timer so it survives process death and reboots.
 * The AlarmManager is the source of truth for the auto-off moment.
 */
object TimerState {
    private const val PREF = "outdoor_timer_state"
    private const val KEY_END = "end_at"
    private const val KEY_DURATION = "duration_min"
    private const val KEY_ACTIVE = "active"

    private fun sp(ctx: Context): SharedPreferences =
        ctx.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    fun start(ctx: Context, durationMin: Int, endAt: Long) {
        sp(ctx).edit()
            .putBoolean(KEY_ACTIVE, true)
            .putLong(KEY_END, endAt)
            .putInt(KEY_DURATION, durationMin)
            .apply()
    }

    fun clear(ctx: Context) {
        sp(ctx).edit()
            .putBoolean(KEY_ACTIVE, false)
            .putLong(KEY_END, 0L)
            .putInt(KEY_DURATION, 0)
            .apply()
    }

    fun isActive(ctx: Context): Boolean = sp(ctx).getBoolean(KEY_ACTIVE, false)
    fun endAt(ctx: Context): Long = sp(ctx).getLong(KEY_END, 0L)
    fun durationMin(ctx: Context): Int = sp(ctx).getInt(KEY_DURATION, 0)

    data class Snapshot(val active: Boolean, val endAt: Long, val durationMin: Int)
    fun snapshot(ctx: Context): Snapshot = Snapshot(isActive(ctx), endAt(ctx), durationMin(ctx))
}
