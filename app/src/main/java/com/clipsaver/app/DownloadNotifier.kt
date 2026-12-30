package com.clipsaver.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import java.util.concurrent.ConcurrentHashMap

class DownloadNotifier(private val context: Context) {

    private val manager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private val lastProgressSent = ConcurrentHashMap<Int, Long>()
    private val lastPercentSent = ConcurrentHashMap<Int, Int>()

    companion object {
        const val CHANNEL_PROGRESS_ID = "clipsaver_progress"
        const val CHANNEL_COMPLETE_ID = "clipsaver_complete"
        const val FOREGROUND_NOTIFICATION_ID = 1000
        private const val THROTTLE_MS = 350L
    }

    init {
        ensureChannels()
    }

    fun ensureChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val progressChannel = NotificationChannel(
                CHANNEL_PROGRESS_ID,
                "تنزيلات جارية",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "شريط التقدم أثناء التنزيل بالخلفية"
                setShowBadge(false)
            }
            val completeChannel = NotificationChannel(
                CHANNEL_COMPLETE_ID,
                "تنزيلات مكتملة",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "إشعار عند اكتمال التنزيل أو حدوث خطأ"
            }
            manager.createNotificationChannel(progressChannel)
            manager.createNotificationChannel(completeChannel)
        }
    }

    fun buildForegroundSummary(activeCount: Int): Notification {
        val openAppIntent = PendingIntent.getActivity(
            context,
            FOREGROUND_NOTIFICATION_ID,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val text = when {
            activeCount <= 1 -> "جاري التنزيل في الخلفية..."
            else -> "جاري تنزيل $activeCount ملفات في الخلفية..."
        }

        return NotificationCompat.Builder(context, CHANNEL_PROGRESS_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("كليب سيفر")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openAppIntent)
            .build()
    }

    fun updateForegroundSummary(activeCount: Int) {
        runCatching {
            manager.notify(FOREGROUND_NOTIFICATION_ID, buildForegroundSummary(activeCount))
        }
    }

    fun showTaskProgress(
        taskId: String,
        notificationId: Int,
        title: String,
        progressFraction: Float,
        speedText: String,
        merging: Boolean,
        force: Boolean = false
    ) {
        val pct = (progressFraction * 100f).toInt().coerceIn(0, 100)
        val now = System.currentTimeMillis()
        val prevTime = lastProgressSent[notificationId] ?: 0L
        val prevPct = lastPercentSent[notificationId] ?: -1

        if (!force && !merging && pct == prevPct && (now - prevTime) < THROTTLE_MS) return
        if (!force && (now - prevTime) < THROTTLE_MS && pct < 100) return

        lastProgressSent[notificationId] = now
        lastPercentSent[notificationId] = pct

        val cancelIntent = Intent(context, DownloadService::class.java).apply {
            action = DownloadService.ACTION_CANCEL
            putExtra(DownloadService.EXTRA_TASK_ID, taskId)
        }
        val cancelPendingIntent = PendingIntent.getService(
            context,
            notificationId,
            cancelIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val indeterminate = merging || progressFraction <= 0f
        val statusText = when {
            merging -> "جاري المعالجة والحفظ..."
            indeterminate -> "جاري البدء..."
            speedText.isNotBlank() -> "$pct% • $speedText"
            else -> "$pct%"
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_PROGRESS_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(statusText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setProgress(100, pct, indeterminate)
            .addAction(0, "إلغاء", cancelPendingIntent)

        runCatching { manager.notify(notificationId, builder.build()) }
    }

    fun showCompleted(notificationId: Int, saved: SavedFile) {
        lastProgressSent.remove(notificationId)
        lastPercentSent.remove(notificationId)

        val openIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(saved.uri, saved.mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_COMPLETE_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("اكتمل التنزيل")
            .setContentText(saved.name)
            .setSubText(saved.folderLabel)
            .setAutoCancel(true)
            .setOngoing(false)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setProgress(0, 0, false)
            .setContentIntent(pendingIntent)

        runCatching { manager.notify(notificationId, builder.build()) }
    }

    fun showFailed(notificationId: Int, title: String, reason: String) {
        lastProgressSent.remove(notificationId)
        lastPercentSent.remove(notificationId)

        val shortReason = reason.lineSequence().firstOrNull().orEmpty().ifBlank { "فشل التنزيل" }
        val builder = NotificationCompat.Builder(context, CHANNEL_COMPLETE_ID)
            .setSmallIcon(android.R.drawable.stat_notify_error)
            .setContentTitle("تعذر تنزيل $title")
            .setContentText(shortReason)
            .setAutoCancel(true)
            .setOngoing(false)
            .setProgress(0, 0, false)

        runCatching { manager.notify(notificationId, builder.build()) }
    }

    fun cancel(notificationId: Int) {
        lastProgressSent.remove(notificationId)
        lastPercentSent.remove(notificationId)
        runCatching { manager.cancel(notificationId) }
    }
}
