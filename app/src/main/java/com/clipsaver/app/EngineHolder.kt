package com.clipsaver.app

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * تهيئة yt-dlp و ffmpeg مرة واحدة فقط على مستوى التطبيق حتى تكون
 * نافذة المشاركة سريعة جداً بدون إعادة تهيئة بكل مرة.
 */
object EngineHolder {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val initMutex = Mutex()

    @Volatile
    private var engineInstance: ClipEngine? = null

    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    @Volatile
    private var updateStarted = false

    fun get(context: Context): ClipEngine {
        return engineInstance ?: synchronized(this) {
            engineInstance ?: ClipEngine(context.applicationContext).also { engineInstance = it }
        }
    }

    fun warmUp(context: Context) {
        if (_ready.value) return
        scope.launch {
            runCatching { ensureReady(context) }
        }
    }

    suspend fun ensureReady(context: Context): ClipEngine {
        val engine = get(context)
        if (_ready.value) return engine

        initMutex.withLock {
            if (_ready.value) return engine
            try {
                engine.init()
                _error.value = null
                _ready.value = true
                if (!updateStarted) {
                    updateStarted = true
                    scope.launch {
                        runCatching { engine.updateEngine() }
                    }
                }
            } catch (e: Throwable) {
                _error.value = "تعذر تشغيل محرك التنزيل: ${e.message.orEmpty().take(120)}"
                throw e
            }
        }
        return engine
    }
}
