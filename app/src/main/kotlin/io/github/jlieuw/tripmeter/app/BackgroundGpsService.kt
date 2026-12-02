package io.github.jlieuw.tripmeter.app

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat

/**
 * Foreground service of type `location`. It holds no logic: its presence keeps the process (and the
 * repository's location flow) alive at full rate while the app is in the background. The repository
 * decides when it runs ([backgroundServiceWanted]); its notification has a "Stop" action.
 */
class BackgroundGpsService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            // Notification "Stop": sent with startService, so no startForeground is owed. The repository
            // keeps it stopped (and GPS off) until the app is next on screen.
            (application as TripmeterApp).repo.suspendBackgroundGps()
            stopForegroundAndSelf()
            return START_NOT_STICKY
        }
        // Always call startForeground first: the service was launched with startForegroundService, and
        // stopping before startForeground succeeds crashes the app ("did not then call startForeground").
        try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, buildNotification(), foregroundType())
        } catch (e: Exception) {
            // Missing permission or not allowed to start from the background: give up quietly, without
            // stopSelf(). The repository retries when the activity is next started.
            Log.w(TAG, "startForeground failed", e)
            return START_NOT_STICKY
        }
        isForeground = true
        // A stop requested while this start was pending: honour it now that startForeground succeeded.
        // null = the repository has not evaluated yet (e.g. sticky restart): keep running; it will stop
        // the service if needed.
        if ((application as TripmeterApp).repo.backgroundServiceWanted == false) {
            stopForegroundAndSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        isForeground = false
        super.onDestroy()
    }

    private fun stopForegroundAndSelf() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        isForeground = false
        stopSelf()
    }

    private fun foregroundType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0

    private fun buildNotification() = run {
        ensureChannel(this)
        val stop = PendingIntent.getService(
            this,
            0,
            Intent(this, BackgroundGpsService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(R.string.notification_background_gps_active))
            .setOngoing(true)
            .setContentIntent(openApp(this))
            .addAction(R.drawable.ic_notification, getString(R.string.notification_stop), stop)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    companion object {
        /** True between a successful startForeground and onDestroy / self-stop. */
        @Volatile
        var isForeground = false
            private set

        private const val TAG = "BackgroundGpsService"
        private const val CHANNEL_ID = "background_gps"
        private const val NOTIFICATION_ID = 1
        private const val STANDSTILL_NOTIFICATION_ID = 2
        private const val ACTION_STOP = "io.github.jlieuw.tripmeter.STOP_BACKGROUND_GPS"

        private fun ensureChannel(ctx: Context) {
            ctx.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    ctx.getString(R.string.notification_channel_background_gps),
                    NotificationManager.IMPORTANCE_LOW,
                ),
            )
        }

        private fun openApp(ctx: Context): PendingIntent? =
            ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)?.let {
                PendingIntent.getActivity(ctx, 0, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            }

        /** Tells the user background GPS stopped after a standstill (dropped without notification permission). */
        fun showStandstillNotice(ctx: Context) {
            ensureChannel(ctx)
            val n = NotificationCompat.Builder(ctx, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(ctx.getString(R.string.notification_background_gps_stopped))
                .setContentText(ctx.getString(R.string.notification_background_gps_stopped_text))
                .setStyle(NotificationCompat.BigTextStyle().bigText(ctx.getString(R.string.notification_background_gps_stopped_text)))
                .setContentIntent(openApp(ctx))
                .setAutoCancel(true)
                .build()
            try {
                ctx.getSystemService(NotificationManager::class.java).notify(STANDSTILL_NOTIFICATION_ID, n)
            } catch (e: SecurityException) {
                Log.w(TAG, "Standstill notice not shown", e)
            }
        }

        fun cancelStandstillNotice(ctx: Context) {
            ctx.getSystemService(NotificationManager::class.java).cancel(STANDSTILL_NOTIFICATION_ID)
        }
    }
}
