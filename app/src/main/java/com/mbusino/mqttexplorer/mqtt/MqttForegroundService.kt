package com.mbusino.mqttexplorer.mqtt

import android.app.Notification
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
import androidx.core.content.ContextCompat
import com.mbusino.mqttexplorer.MainActivity
import com.mbusino.mqttexplorer.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Optional foreground service (#11, v1.26): keeps the process (and therefore the
 * MqttManager singleton connection) alive while the app is in the background.
 * It never opens a connection itself and only shows a persistent notification
 * reflecting the current connection state.
 */
class MqttForegroundService : Service() {

    companion object {
        private const val TAG = "MqttForegroundService"
        const val CHANNEL_ID = "mqtt_background"
        const val NOTIFICATION_ID = 1001
        const val ACTION_DISCONNECT = "com.mbusino.mqttexplorer.action.DISCONNECT"

        /** Starts (or keeps) the service. Never throws: background-start limits are ignored safely. */
        fun start(context: Context) {
            try {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, MqttForegroundService::class.java)
                )
            } catch (e: Exception) {
                Log.w(TAG, "Could not start foreground service", e)
            }
        }

        fun stop(context: Context) {
            try {
                context.stopService(Intent(context, MqttForegroundService::class.java))
            } catch (e: Exception) {
                Log.w(TAG, "Could not stop foreground service", e)
            }
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var stateJob: Job? = null
    private val manager by lazy { MqttManager.getInstance() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_DISCONNECT) {
            Log.i(TAG, "Disconnect action from notification")
            manager.disconnect()
            stopSelf()
            return START_NOT_STICKY
        }

        // Must call startForeground promptly after startForegroundService().
        val notification = buildNotification(manager.connectionState.value)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (e: Exception) {
            // e.g. ForegroundServiceStartNotAllowedException / missing permission on OEM builds
            Log.w(TAG, "startForeground failed, stopping service", e)
            stopSelf()
            return START_NOT_STICKY
        }

        if (stateJob == null) {
            stateJob = scope.launch {
                manager.connectionState.collectLatest { state ->
                    val nm = getSystemService(NotificationManager::class.java)
                    nm?.notify(NOTIFICATION_ID, buildNotification(state))
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        stateJob?.cancel()
        stateJob = null
        scope.cancel()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        super.onDestroy()
    }

    /**
     * The user swiped the app out of recents. Without this the foreground service would
     * keep the process — and with it the old history — alive. End the session cleanly:
     * drop the history and stop the service (issue #11 follow-up).
     */
    override fun onTaskRemoved(rootIntent: Intent?) {
        Log.i(TAG, "Task removed — clearing history and stopping background service")
        manager.clearHistory()
        manager.disconnect()
        stopSelf()
        super.onTaskRemoved(rootIntent)
    }

    private fun createChannel() {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_description)
            setShowBadge(false)
        }
        nm.createNotificationChannel(channel)
    }

    private fun buildNotification(state: ConnectionState): Notification {
        val connection = manager.currentConnection.value
        val target = connection?.let { "${it.brokerUrl}:${it.port}" }
        val statusText = when (state) {
            ConnectionState.CONNECTED ->
                if (target != null) "Connected to $target" else "Connected"
            ConnectionState.CONNECTING -> "Connecting…"
            ConnectionState.ERROR -> "Connection error — waiting for reconnect"
            ConnectionState.DISCONNECTED ->
                if (target != null) "Waiting for connection to $target" else "Waiting for connection"
        }

        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val disconnectIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, MqttForegroundService::class.java).apply {
                action = ACTION_DISCONNECT
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(statusText)
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, getString(R.string.notification_disconnect), disconnectIntent)
            .build()
    }
}
