package io.github.jlieuw.tripmeter.app

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat

/**
 * Foreground service of type `location`. It holds no logic: its presence keeps the process (and the
 * repository's location flow) alive at full rate while the app is in the background.
 */
class BackgroundGpsService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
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
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, getString(R.string.notification_channel_background_gps), NotificationManager.IMPORTANCE_LOW),
        )
        val open = packageManager.getLaunchIntentForPackage(packageName)?.let {
            PendingIntent.getActivity(this, 0, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(R.string.notification_background_gps_active))
            .setOngoing(true)
            .setContentIntent(open)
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
    }
}
