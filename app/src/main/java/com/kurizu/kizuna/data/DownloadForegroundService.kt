package com.kurizu.kizuna.data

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
import androidx.core.content.ContextCompat
import com.kurizu.kizuna.MainActivity
import com.kurizu.kizuna.R

/**
 * Lightweight bridge allowing the Foreground Download Service notification buttons
 * (Pause/Resume & Cancel All) to control the active download queue cleanly.
 */
object DownloadServiceBridge {
    @Volatile
    var onTogglePause: (() -> Unit)? = null

    @Volatile
    var onCancelAll: (() -> Unit)? = null
}

/**
 * Keeps chapter batch downloads alive when the user switches apps or locks the screen,
 * showing a live progress bar with Pause/Resume and Cancel actions in the notification shade.
 */
class DownloadForegroundService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE_PAUSE -> {
                DownloadServiceBridge.onTogglePause?.invoke()
                return START_NOT_STICKY
            }
            ACTION_CANCEL_ALL -> {
                DownloadServiceBridge.onCancelAll?.invoke()
                stopSelfSafe()
                return START_NOT_STICKY
            }
            ACTION_STOP -> {
                stopSelfSafe()
                return START_NOT_STICKY
            }
        }

        val mangaTitle = intent?.getStringExtra(EXTRA_MANGA_TITLE).orEmpty().ifBlank { "Kizuna" }
        val chapterTitle = intent?.getStringExtra(EXTRA_CHAPTER_TITLE).orEmpty()
        val completed = intent?.getIntExtra(EXTRA_COMPLETED, 0) ?: 0
        val total = intent?.getIntExtra(EXTRA_TOTAL, 0) ?: 0
        val page = intent?.getIntExtra(EXTRA_PAGE, 0) ?: 0
        val totalPages = intent?.getIntExtra(EXTRA_TOTAL_PAGES, 0) ?: 0
        val queued = intent?.getIntExtra(EXTRA_QUEUED, 0) ?: 0
        val paused = intent?.getBooleanExtra(EXTRA_PAUSED, false) ?: false

        ensureChannel()
        val notif = buildNotification(
            mangaTitle = mangaTitle,
            chapterTitle = chapterTitle,
            completed = completed,
            total = total,
            page = page,
            totalPages = totalPages,
            queued = queued,
            paused = paused
        )

        if (!foregroundStarted) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(
                        NOTIFICATION_ID,
                        notif,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                    )
                } else {
                    startForeground(NOTIFICATION_ID, notif)
                }
                foregroundStarted = true
            }
        } else {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            runCatching { nm?.notify(NOTIFICATION_ID, notif) }
        }
        return START_NOT_STICKY
    }

    private fun stopSelfSafe() {
        foregroundStarted = false
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
        }
        stopSelf()
    }

    override fun onDestroy() {
        foregroundStarted = false
        super.onDestroy()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Offline Downloads",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows progress while saving manga and light novel chapters offline"
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(
        mangaTitle: String,
        chapterTitle: String,
        completed: Int,
        total: Int,
        page: Int,
        totalPages: Int,
        queued: Int,
        paused: Boolean
    ): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPi = PendingIntent.getActivity(
            this,
            NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val pauseIntent = Intent(this, DownloadForegroundService::class.java).apply {
            action = ACTION_TOGGLE_PAUSE
        }
        val pausePi = PendingIntent.getService(
            this,
            NOTIFICATION_ID + 1,
            pauseIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val cancelIntent = Intent(this, DownloadForegroundService::class.java).apply {
            action = ACTION_CANCEL_ALL
        }
        val cancelPi = PendingIntent.getService(
            this,
            NOTIFICATION_ID + 2,
            cancelIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (paused) {
            "Downloads paused · $mangaTitle"
        } else {
            "Downloading $mangaTitle ($completed/${total.coerceAtLeast(1)})"
        }

        val subtitle = buildString {
            if (paused) {
                append("Tap Resume to continue")
            } else {
                append(chapterTitle.ifBlank { "Saving chapter" })
                if (totalPages > 0) append(" · $page/$totalPages")
            }
            if (queued > 0) append(" · $queued queued")
        }

        val maxProgress: Int
        val curProgress: Int
        val indeterminate: Boolean
        if (total > 0) {
            maxProgress = total * 100
            val pageFrac = if (totalPages > 0) (page * 100 / totalPages).coerceIn(0, 100) else 0
            curProgress = (completed * 100 + pageFrac).coerceIn(0, maxProgress)
            indeterminate = false
        } else {
            maxProgress = 100
            curProgress = 0
            indeterminate = true
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setOngoing(!paused)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setProgress(maxProgress, curProgress, indeterminate && !paused)
            .setContentIntent(openPi)
            .addAction(
                0,
                if (paused) "Resume" else "Pause",
                pausePi
            )
            .addAction(
                0,
                "Cancel",
                cancelPi
            )
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "kizuna_downloads"
        private const val NOTIFICATION_ID = 7002
        private const val ACTION_UPDATE = "com.kurizu.kizuna.DL_UPDATE"
        private const val ACTION_STOP = "com.kurizu.kizuna.DL_STOP"
        private const val ACTION_TOGGLE_PAUSE = "com.kurizu.kizuna.DL_TOGGLE_PAUSE"
        private const val ACTION_CANCEL_ALL = "com.kurizu.kizuna.DL_CANCEL_ALL"

        private const val EXTRA_MANGA_TITLE = "manga_title"
        private const val EXTRA_CHAPTER_TITLE = "chapter_title"
        private const val EXTRA_COMPLETED = "completed"
        private const val EXTRA_TOTAL = "total"
        private const val EXTRA_PAGE = "page"
        private const val EXTRA_TOTAL_PAGES = "total_pages"
        private const val EXTRA_QUEUED = "queued"
        private const val EXTRA_PAUSED = "paused"

        @Volatile
        private var foregroundStarted = false

        @Volatile
        private var lastNotifyAt = 0L

        fun syncProgress(
            context: Context,
            mangaTitle: String,
            chapterTitle: String,
            completed: Int,
            total: Int,
            page: Int,
            totalPages: Int,
            queued: Int,
            paused: Boolean,
            force: Boolean = false
        ) {
            val now = System.currentTimeMillis()
            if (!force && foregroundStarted && now - lastNotifyAt < 450L) return
            lastNotifyAt = now
            val intent = Intent(context, DownloadForegroundService::class.java).apply {
                action = ACTION_UPDATE
                putExtra(EXTRA_MANGA_TITLE, mangaTitle)
                putExtra(EXTRA_CHAPTER_TITLE, chapterTitle)
                putExtra(EXTRA_COMPLETED, completed)
                putExtra(EXTRA_TOTAL, total)
                putExtra(EXTRA_PAGE, page)
                putExtra(EXTRA_TOTAL_PAGES, totalPages)
                putExtra(EXTRA_QUEUED, queued)
                putExtra(EXTRA_PAUSED, paused)
            }
            runCatching {
                if (!foregroundStarted) {
                    ContextCompat.startForegroundService(context, intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        fun stop(context: Context) {
            if (!foregroundStarted) return
            lastNotifyAt = 0L
            val intent = Intent(context, DownloadForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.startService(intent) }
        }
    }
}
