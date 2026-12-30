package com.clipsaver.app

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.concurrent.ConcurrentHashMap

/**
 * خدمة خلفية (Foreground Service) لتشغيل التنزيلات حتى بعد إغلاق نافذة المشاركة أو التطبيق.
 * تدعم تنزيل ملفين بالتوازي عبر Semaphore(2).
 */
class DownloadService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val notifier by lazy { DownloadNotifier(this) }
    private val concurrencyLimit = Semaphore(2)

    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val canceledTasks = ConcurrentHashMap.newKeySet<String>()

    companion object {
        const val ACTION_START = "com.clipsaver.app.action.START_DOWNLOAD"
        const val ACTION_CANCEL = "com.clipsaver.app.action.CANCEL_DOWNLOAD"

        const val EXTRA_TASK_ID = "task_id"
        private const val EXTRA_URL = "url"
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_THUMBNAIL = "thumbnail"
        private const val EXTRA_MODE = "mode"
        private const val EXTRA_QUALITY = "quality"
        private const val EXTRA_AUDIO_FORMAT = "audio_format"

        fun enqueue(
            context: Context,
            url: String,
            title: String,
            thumbnail: String?,
            mode: Mode,
            quality: VideoQuality,
            audioFormat: AudioFormat
        ): DownloadTask {
            val taskId = "dl_${System.currentTimeMillis()}_${(100..999).random()}"
            val notifId = DownloadRepository.allocateNotificationId()
            val task = DownloadTask(
                id = taskId,
                notificationId = notifId,
                url = url,
                title = title.ifBlank { "مقطع جديد" },
                thumbnail = thumbnail,
                mode = mode,
                quality = quality,
                audioFormat = audioFormat,
                status = TaskStatus.QUEUED
            )
            DownloadRepository.add(task)

            val intent = Intent(context, DownloadService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_TASK_ID, task.id)
                putExtra(EXTRA_URL, task.url)
                putExtra(EXTRA_TITLE, task.title)
                putExtra(EXTRA_THUMBNAIL, task.thumbnail)
                putExtra(EXTRA_MODE, task.mode.name)
                putExtra(EXTRA_QUALITY, task.quality.name)
                putExtra(EXTRA_AUDIO_FORMAT, task.audioFormat.name)
            }
            ContextCompat.startForegroundService(context, intent)
            return task
        }

        fun cancelTask(context: Context, taskId: String) {
            val intent = Intent(context, DownloadService::class.java).apply {
                action = ACTION_CANCEL
                putExtra(EXTRA_TASK_ID, taskId)
            }
            runCatching { context.startService(intent) }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val taskId = intent.getStringExtra(EXTRA_TASK_ID) ?: return START_NOT_STICKY
                val task = DownloadRepository.get(taskId) ?: run {
                    val url = intent.getStringExtra(EXTRA_URL) ?: return START_NOT_STICKY
                    val title = intent.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "مقطع جديد" }
                    val mode = intent.getStringExtra(EXTRA_MODE)
                        ?.let { runCatching { Mode.valueOf(it) }.getOrNull() } ?: Mode.VIDEO
                    val quality = intent.getStringExtra(EXTRA_QUALITY)
                        ?.let { runCatching { VideoQuality.valueOf(it) }.getOrNull() } ?: VideoQuality.Q720
                    val audioFormat = intent.getStringExtra(EXTRA_AUDIO_FORMAT)
                        ?.let { runCatching { AudioFormat.valueOf(it) }.getOrNull() } ?: AudioFormat.MP3
                    DownloadTask(
                        id = taskId,
                        notificationId = DownloadRepository.allocateNotificationId(),
                        url = url,
                        title = title,
                        thumbnail = intent.getStringExtra(EXTRA_THUMBNAIL),
                        mode = mode,
                        quality = quality,
                        audioFormat = audioFormat
                    ).also { DownloadRepository.add(it) }
                }

                startInForeground()
                launchDownload(task)
            }

            ACTION_CANCEL -> {
                val taskId = intent.getStringExtra(EXTRA_TASK_ID)
                if (taskId != null) {
                    cancelDownload(taskId)
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun startInForeground() {
        val notification = notifier.buildForegroundSummary(activeCount = maxOf(1, DownloadRepository.activeCount()))
        val fgType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else {
            0
        }
        ServiceCompat.startForeground(
            this,
            DownloadNotifier.FOREGROUND_NOTIFICATION_ID,
            notification,
            fgType
        )
    }

    private fun launchDownload(task: DownloadTask) {
        if (activeJobs.containsKey(task.id)) return

        notifier.showTaskProgress(
            taskId = task.id,
            notificationId = task.notificationId,
            title = task.title,
            progressFraction = 0f,
            speedText = "",
            merging = false,
            force = true
        )

        val job = scope.launch {
            try {
                concurrencyLimit.withPermit {
                    if (canceledTasks.contains(task.id)) throw CancellationException()

                    val engine = EngineHolder.ensureReady(applicationContext)
                    DownloadRepository.update(task.id) {
                        it.copy(status = TaskStatus.DOWNLOADING, progress = 0f, error = null)
                    }

                    val saved = engine.download(
                        url = task.url,
                        mode = task.mode,
                        quality = task.quality,
                        audio = task.audioFormat,
                        customFileName = task.title,
                        processId = task.id
                    ) { snapshot ->
                        val fraction = (snapshot.percent / 100f).coerceIn(0f, 1f)
                        DownloadRepository.update(task.id) {
                            it.copy(
                                status = if (snapshot.merging) TaskStatus.MERGING else TaskStatus.DOWNLOADING,
                                progress = if (snapshot.merging) maxOf(it.progress, 0.98f) else fraction,
                                etaSec = snapshot.etaSec,
                                speedText = if (snapshot.merging) "" else snapshot.speedText
                            )
                        }
                        notifier.showTaskProgress(
                            taskId = task.id,
                            notificationId = task.notificationId,
                            title = task.title,
                            progressFraction = fraction,
                            speedText = snapshot.speedText,
                            merging = snapshot.merging
                        )
                    }

                    DownloadRepository.update(task.id) {
                        it.copy(
                            status = TaskStatus.COMPLETED,
                            progress = 1f,
                            speedText = "",
                            etaSec = 0L,
                            saved = saved
                        )
                    }
                    notifier.showCompleted(task.notificationId, saved)
                }
            } catch (_: CancellationException) {
                DownloadRepository.update(task.id) {
                    it.copy(status = TaskStatus.CANCELED, speedText = "", etaSec = 0L)
                }
                notifier.cancel(task.notificationId)
            } catch (e: Throwable) {
                if (canceledTasks.contains(task.id)) {
                    DownloadRepository.update(task.id) {
                        it.copy(status = TaskStatus.CANCELED, speedText = "", etaSec = 0L)
                    }
                    notifier.cancel(task.notificationId)
                } else {
                    val msg = friendlyError(e)
                    DownloadRepository.update(task.id) {
                        it.copy(status = TaskStatus.FAILED, error = msg, speedText = "", etaSec = 0L)
                    }
                    notifier.showFailed(task.notificationId, task.title, msg)
                }
            } finally {
                canceledTasks.remove(task.id)
                activeJobs.remove(task.id)
                checkStopSelf()
            }
        }
        activeJobs[task.id] = job
        notifier.updateForegroundSummary(activeJobs.size)
    }

    private fun cancelDownload(taskId: String) {
        canceledTasks.add(taskId)
        scope.launch {
            runCatching { EngineHolder.get(applicationContext).cancel(taskId) }
        }
        activeJobs[taskId]?.cancel()
        DownloadRepository.get(taskId)?.let { task ->
            DownloadRepository.update(taskId) {
                it.copy(status = TaskStatus.CANCELED, speedText = "", etaSec = 0L)
            }
            notifier.cancel(task.notificationId)
        }
        checkStopSelf()
    }

    private fun checkStopSelf() {
        val remaining = activeJobs.size
        if (remaining <= 0) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
        } else {
            notifier.updateForegroundSummary(remaining)
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun friendlyError(e: Throwable): String {
        val m = e.message.orEmpty()
        return when {
            "Unable to resolve host" in m || "Network is unreachable" in m || "timed out" in m ->
                "تأكد من اتصال الإنترنت وحاول مرة ثانية."
            "Private" in m || "Sign in" in m || "login" in m ->
                "هذا المقطع خاص أو يحتاج تسجيل دخول."
            "Unsupported URL" in m ->
                "هذا الرابط غير مدعوم."
            else -> {
                val last = m.lineSequence().lastOrNull { it.isNotBlank() }.orEmpty().take(120)
                "تعذر التنزيل: $last"
            }
        }
    }
}
