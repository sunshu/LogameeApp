package com.logamee.app.audio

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
import androidx.core.app.NotificationCompat
import com.logamee.app.MainActivity
import com.logamee.app.R

class AudiobookForegroundService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        ensureChannel(this)
    }

    override fun onDestroy() {
        isRunning = false
        super.onDestroy()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_NOTIFICATION_CLOSE -> {
                AudiobookController.stopAndClose()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE -> {
                if (AudiobookController.state.value.paragraphs.isEmpty()) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    return START_NOT_STICKY
                }
                AudiobookController.togglePlayPause(applicationContext)
            }
            ACTION_NEXT -> {
                if (AudiobookController.state.value.paragraphs.isEmpty()) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    return START_NOT_STICKY
                }
                AudiobookController.next(applicationContext)
            }
            else -> {
                val title = intent?.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "逻辑帧听书" }
                val subtitle = intent?.getStringExtra(EXTRA_SUBTITLE).orEmpty().ifBlank { "正在朗读…" }
                val isPlaying = intent?.getBooleanExtra(EXTRA_PLAYING, true) ?: true
                val notification = buildNotification(this, title, subtitle, isPlaying)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(
                        NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                    )
                } else {
                    startForeground(NOTIFICATION_ID, notification)
                }
            }
        }
        return START_NOT_STICKY
    }

    companion object {
        private const val CHANNEL_ID = "logamee_audiobook"
        private const val NOTIFICATION_ID = 4201
        private const val ACTION_TOGGLE = "com.logamee.app.audio.TOGGLE"
        private const val ACTION_NEXT = "com.logamee.app.audio.NEXT"
        private const val ACTION_STOP = "com.logamee.app.audio.STOP"
        private const val ACTION_NOTIFICATION_CLOSE = "com.logamee.app.audio.NOTIFICATION_CLOSE"
        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_SUBTITLE = "extra_subtitle"
        private const val EXTRA_PLAYING = "extra_playing"

        @Volatile
        private var isRunning = false

        private fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                    val channel = NotificationChannel(
                        CHANNEL_ID,
                        "逻辑帧听书播放",
                        NotificationManager.IMPORTANCE_LOW
                    ).apply {
                        description = "后台听书朗读控制"
                        setSound(null, null)
                    }
                    nm.createNotificationChannel(channel)
                }
            }
        }

        private fun buildNotification(
            context: Context,
            title: String,
            subtitle: String,
            isPlaying: Boolean
        ): Notification {
            val openIntent = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val togglePending = PendingIntent.getService(
                context,
                1,
                Intent(context, AudiobookForegroundService::class.java).setAction(ACTION_TOGGLE),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val nextPending = PendingIntent.getService(
                context,
                2,
                Intent(context, AudiobookForegroundService::class.java).setAction(ACTION_NEXT),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val stopPending = PendingIntent.getService(
                context,
                3,
                Intent(context, AudiobookForegroundService::class.java).setAction(ACTION_NOTIFICATION_CLOSE),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            return NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_logamee_logo)
                .setContentTitle(title)
                .setContentText(subtitle)
                .setContentIntent(openIntent)
                .setOngoing(isPlaying)
                .setOnlyAlertOnce(true)
                .addAction(0, if (isPlaying) "暂停" else "继续", togglePending)
                .addAction(0, "下一段", nextPending)
                .addAction(0, "关闭", stopPending)
                .build()
        }

        fun updateNotification(context: Context, title: String, subtitle: String, isPlaying: Boolean) {
            runCatching {
                ensureChannel(context)
                // If already running or pausing/finishing in background, update notification directly
                // without calling startForegroundService() (avoids ForegroundServiceStartNotAllowedException on API 31+)
                if (isRunning || !isPlaying) {
                    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    nm.notify(NOTIFICATION_ID, buildNotification(context, title, subtitle, isPlaying))
                    return
                }
                val intent = Intent(context, AudiobookForegroundService::class.java).apply {
                    putExtra(EXTRA_TITLE, title)
                    putExtra(EXTRA_SUBTITLE, subtitle)
                    putExtra(EXTRA_PLAYING, true)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        fun stop(context: Context) {
            runCatching {
                isRunning = false
                context.stopService(Intent(context, AudiobookForegroundService::class.java))
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.cancel(NOTIFICATION_ID)
            }
        }
    }
}
