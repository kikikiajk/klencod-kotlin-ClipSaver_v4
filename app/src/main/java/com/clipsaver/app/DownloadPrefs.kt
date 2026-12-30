package com.clipsaver.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract

/**
 * تخزين بسيط للإعدادات: مجلد الصوتيات الدائم + آخر اختيارات المستخدم (النوع، الدقة، الصيغة).
 */
class DownloadPrefs(context: Context) {

    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    companion object {
        private const val PREFS_NAME = "clipsaver_prefs"
        private const val KEY_AUDIO_TREE_URI = "audio_tree_uri"
        private const val KEY_AUDIO_FOLDER_LABEL = "audio_folder_label"
        private const val KEY_LAST_MODE = "last_mode"
        private const val KEY_LAST_QUALITY = "last_quality"
        private const val KEY_LAST_AUDIO_FORMAT = "last_audio_format"
    }

    fun saveAudioFolder(treeUri: Uri): String {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching {
            app.contentResolver.takePersistableUriPermission(treeUri, flags)
        }
        val label = extractReadableFolderName(treeUri)
        prefs.edit()
            .putString(KEY_AUDIO_TREE_URI, treeUri.toString())
            .putString(KEY_AUDIO_FOLDER_LABEL, label)
            .apply()
        return label
    }

    fun getAudioFolderUri(): Uri? {
        val raw = prefs.getString(KEY_AUDIO_TREE_URI, null)?.takeIf { it.isNotBlank() } ?: return null
        val uri = Uri.parse(raw)
        val stillPersisted = app.contentResolver.persistedUriPermissions.any {
            it.uri == uri && it.isWritePermission
        }
        return if (stillPersisted) uri else null
    }

    fun getAudioFolderLabel(): String? {
        val uri = getAudioFolderUri() ?: return null
        return prefs.getString(KEY_AUDIO_FOLDER_LABEL, null)?.takeIf { it.isNotBlank() }
            ?: extractReadableFolderName(uri)
    }

    fun hasValidAudioFolder(): Boolean = getAudioFolderUri() != null

    fun clearAudioFolder() {
        prefs.edit()
            .remove(KEY_AUDIO_TREE_URI)
            .remove(KEY_AUDIO_FOLDER_LABEL)
            .apply()
    }

    fun saveLastMode(mode: Mode) {
        prefs.edit().putString(KEY_LAST_MODE, mode.name).apply()
    }

    fun getLastMode(): Mode =
        prefs.getString(KEY_LAST_MODE, null)?.let { name ->
            runCatching { Mode.valueOf(name) }.getOrNull()
        } ?: Mode.VIDEO

    fun saveLastQuality(quality: VideoQuality) {
        prefs.edit().putString(KEY_LAST_QUALITY, quality.name).apply()
    }

    fun getLastQuality(): VideoQuality =
        prefs.getString(KEY_LAST_QUALITY, null)?.let { name ->
            runCatching { VideoQuality.valueOf(name) }.getOrNull()
        } ?: VideoQuality.Q720

    fun saveLastAudioFormat(format: AudioFormat) {
        prefs.edit().putString(KEY_LAST_AUDIO_FORMAT, format.name).apply()
    }

    fun getLastAudioFormat(): AudioFormat =
        prefs.getString(KEY_LAST_AUDIO_FORMAT, null)?.let { name ->
            runCatching { AudioFormat.valueOf(name) }.getOrNull()
        } ?: AudioFormat.MP3

    private fun extractReadableFolderName(treeUri: Uri): String {
        val docId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
        if (!docId.isNullOrBlank()) {
            val parts = docId.split(":", limit = 2)
            val path = if (parts.size == 2 && parts[1].isNotBlank()) parts[1] else docId
            val clean = path.trim('/')
            if (clean.isNotBlank()) {
                return clean.split("/").takeLast(2).joinToString(" / ")
            }
        }
        return "مجلد مخصص"
    }
}
