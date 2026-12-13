package com.outdoor.timer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class TimerService : Service() {

    companion object {
        private const val CHANNEL = "outdoor_status"
        private const val NOTIF_ID = 771
        const val ACTION_END = "end_at"
        const val ACTION_DURATION = "duration"
        private const val NOTIF_ACTION_STOP = "com.outdoor.timer.STOP"

        fun start(ctx: Context, endAt: Long, duration: Int) {
            val i = Intent(ctx, TimerService::class.java)
                .putExtra(ACTION_END, endAt)
                .putExtra(ACTION_DURATION, duration)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ctx.startForegroundService(i)
            else ctx.startService(i)
        }

        fun stop(ctx: Context) {
            ctx.stopService(Intent(ctx, TimerService::class.java))
        }
    }

    private var job: Job? = null
    private var endAt = 0L

    override fun onCreate() {
        super.onCreate()
        createChannel()
        startForeground(NOTIF_ID, buildNotification("户外模式已开启"))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        endAt = intent?.getLongExtra(ACTION_END, 0L) ?: TimerState.endAt(this)
        job?.cancel()
        job = CoroutineScope(Dispatchers.Main).launch {
            while (true) {
                val remain = endAt - System.currentTimeMillis()
                if (remain <= 0) {
                    // Timer expired. Shut down through the verified path.
                    // stopVerified() only stops this service after the system
                    // switch is confirmed off; on failure it keeps the timer
                    // alive and schedules a retry, so we do NOT break here.
                    val stopped = withContext(Dispatchers.IO) {
                        Actions.stopVerified(this@TimerService)
                    }
                    if (stopped) break
                    // Write failed: keep the countdown loop running (remain is
                    // still <= 0) so it retries on the next tick as a fallback
                    // in addition to the scheduled retry alarm.
                    delay(15_000L)
                }
                updateNotification(formatRemain(remain))
                delay(1000L)
            }
        }
        return START_STICKY
    }

    private fun formatRemain(ms: Long): String {
        val totalSec = ms / 1000
        val h = totalSec / 3600
        val m = (totalSec % 3600) / 60
        val s = totalSec % 60
        return if (h > 0) String.format("%d:%02d:%02d", h, m, s)
               else String.format("%d:%02d", m, s)
    }

    private fun buildNotification(text: String): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or
                (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
        )
        // Native notification action: stop outdoor mode directly from shade.
        val stopIntent = Intent(this, NotificationStopReceiver::class.java).setAction(NOTIF_ACTION_STOP)
        val stopPending = PendingIntent.getBroadcast(
            this, 1, stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
        )
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        return builder
            .setSmallIcon(R.drawable.ic_stat_sun)
            .setContentTitle("户外模式运行中")
            .setContentText(text)
            .setContentIntent(open)
            .addAction(android.R.drawable.ic_delete, "停用户外模式", stopPending)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    private fun updateNotification(text: String) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIF_ID, buildNotification(text))
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL, getString(R.string.notif_channel), NotificationManager.IMPORTANCE_LOW)
                )
            }
        }
    }

    override fun onDestroy() {
        job?.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
