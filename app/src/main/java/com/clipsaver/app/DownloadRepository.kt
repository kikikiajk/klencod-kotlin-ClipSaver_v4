package com.clipsaver.app

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicInteger

/**
 * حالة التنزيلات النشطة والأخيرة — مشتركة بين الخدمة الخلفية والشاشة الرئيسية.
 */
object DownloadRepository {

    private const val MAX_HISTORY = 12
    private val nextNotifId = AtomicInteger(2000)

    private val _tasks = MutableStateFlow<List<DownloadTask>>(emptyList())
    val tasks: StateFlow<List<DownloadTask>> = _tasks.asStateFlow()

    fun allocateNotificationId(): Int = nextNotifId.incrementAndGet()

    fun add(task: DownloadTask) {
        _tasks.update { current ->
            (listOf(task) + current).take(MAX_HISTORY)
        }
    }

    fun update(taskId: String, transform: (DownloadTask) -> DownloadTask) {
        _tasks.update { list ->
            list.map { if (it.id == taskId) transform(it) else it }
        }
    }

    fun get(taskId: String): DownloadTask? = _tasks.value.firstOrNull { it.id == taskId }

    fun remove(taskId: String) {
        _tasks.update { list -> list.filterNot { it.id == taskId } }
    }

    fun clearFinished() {
        _tasks.update { list ->
            list.filter {
                it.status == TaskStatus.QUEUED ||
                    it.status == TaskStatus.DOWNLOADING ||
                    it.status == TaskStatus.MERGING
            }
        }
    }

    fun activeCount(): Int = _tasks.value.count {
        it.status == TaskStatus.QUEUED ||
            it.status == TaskStatus.DOWNLOADING ||
            it.status == TaskStatus.MERGING
    }
}
