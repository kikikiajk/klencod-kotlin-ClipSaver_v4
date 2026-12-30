package com.clipsaver.app

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class DownloadViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = DownloadPrefs(app)

    private val _state = MutableStateFlow(
        UiState(
            engineReady = EngineHolder.ready.value,
            engineError = EngineHolder.error.value,
            mode = prefs.getLastMode(),
            quality = prefs.getLastQuality(),
            audioFormat = prefs.getLastAudioFormat(),
            audioFolderUri = prefs.getAudioFolderUri()?.toString(),
            audioFolderLabel = prefs.getAudioFolderLabel()
        )
    )
    val state: StateFlow<UiState> = _state.asStateFlow()

    val tasks: StateFlow<List<DownloadTask>> = DownloadRepository.tasks

    private var fetchJob: Job? = null

    init {
        viewModelScope.launch {
            EngineHolder.ready.collect { ready ->
                _state.update { it.copy(engineReady = ready) }
            }
        }
        viewModelScope.launch {
            EngineHolder.error.collect { err ->
                _state.update { it.copy(engineError = err) }
            }
        }
        EngineHolder.warmUp(app)
    }

    // ---------- مدخلات الواجهة ----------

    fun onUrlChange(text: String) {
        _state.update { it.copy(url = text, error = null) }
    }

    fun onCustomFileNameChange(name: String) {
        _state.update { it.copy(customFileName = name) }
    }

    fun onSharedText(text: String) {
        val link = extractUrl(text) ?: text.trim()
        _state.update {
            it.copy(
                url = link,
                link = link,
                info = null,
                customFileName = "",
                error = null
            )
        }
        analyze()
    }

    fun setMode(mode: Mode) {
        prefs.saveLastMode(mode)
        _state.update { it.copy(mode = mode) }
    }

    fun setQuality(q: VideoQuality) {
        prefs.saveLastQuality(q)
        _state.update { it.copy(quality = q) }
    }

    fun setAudioFormat(f: AudioFormat) {
        prefs.saveLastAudioFormat(f)
        _state.update { it.copy(audioFormat = f) }
    }

    fun refreshAudioFolder() {
        _state.update {
            it.copy(
                audioFolderUri = prefs.getAudioFolderUri()?.toString(),
                audioFolderLabel = prefs.getAudioFolderLabel()
            )
        }
    }

    fun hasValidAudioFolder(): Boolean = prefs.hasValidAudioFolder()

    fun saveAudioFolder(treeUri: Uri): String {
        val label = prefs.saveAudioFolder(treeUri)
        _state.update {
            it.copy(
                audioFolderUri = treeUri.toString(),
                audioFolderLabel = label
            )
        }
        return label
    }

    fun resetInput() {
        fetchJob?.cancel()
        _state.update {
            it.copy(
                url = "",
                link = "",
                stage = Stage.IDLE,
                info = null,
                customFileName = "",
                error = null
            )
        }
    }

    // ---------- تحليل الرابط ----------

    fun analyze() {
        val link = extractUrl(_state.value.url)
        if (link == null) {
            _state.update { it.copy(error = "أدخل رابطاً صحيحاً يبدأ بـ http أو https") }
            return
        }
        fetchJob?.cancel()
        _state.update {
            it.copy(
                stage = Stage.LOADING,
                link = link,
                info = null,
                customFileName = "",
                error = null
            )
        }
        fetchJob = viewModelScope.launch {
            try {
                val info = withContext(Dispatchers.IO) {
                    val engine = EngineHolder.ensureReady(getApplication())
                    engine.fetchInfo(link)
                }
                _state.update {
                    it.copy(
                        stage = Stage.READY,
                        info = info,
                        customFileName = info.title
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                _state.update { it.copy(stage = Stage.IDLE, error = friendly(e)) }
            }
        }
    }

    // ---------- بدء التنزيل في الخلفية ----------

    fun needsAudioFolderSelection(): Boolean {
        return _state.value.mode == Mode.AUDIO && !prefs.hasValidAudioFolder()
    }

    fun enqueueBackgroundDownload(): DownloadTask? {
        val st = _state.value
        val link = st.link.ifBlank { extractUrl(st.url).orEmpty() }
        if (link.isBlank() || st.info == null) return null

        val displayTitle = st.customFileName.trim().ifBlank { st.info.title }
        return DownloadService.enqueue(
            context = getApplication(),
            url = link,
            title = displayTitle,
            thumbnail = st.info.thumbnail,
            mode = st.mode,
            quality = st.quality,
            audioFormat = st.audioFormat
        )
    }

    fun cancelTask(taskId: String) {
        DownloadService.cancelTask(getApplication(), taskId)
    }

    fun clearFinishedTasks() {
        DownloadRepository.clearFinished()
    }

    // ---------- أدوات ----------

    private fun extractUrl(text: String): String? =
        URL_REGEX.find(text)?.value?.trimEnd('.', ',', ')', '"', '\'')

    private fun friendly(e: Throwable): String {
        val m = e.message.orEmpty()
        return when {
            "Unable to resolve host" in m || "Network is unreachable" in m || "timed out" in m ->
                "تأكد من اتصال الإنترنت وحاول مرة ثانية."
            "Private" in m || "Sign in" in m || "login" in m ->
                "هذا المقطع خاص أو يحتاج تسجيل دخول."
            "Unsupported URL" in m ->
                "هذا الرابط غير مدعوم."
            else -> {
                val last = m.lineSequence().lastOrNull { it.isNotBlank() }.orEmpty().take(140)
                "تعذر جلب معلومات الرابط.\n$last"
            }
        }
    }

    companion object {
        private val URL_REGEX = Regex("https?://\\S+")
    }
}
