package com.clipsaver.app

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import java.io.File

data class ProgressSnapshot(
    val percent: Float,
    val etaSec: Long,
    val speedText: String,
    val merging: Boolean
)

/**
 * محرك التنزيل (yt-dlp + ffmpeg) مع تحسينات للسرعة وحفظ الصوتيات في المجلد المختار من المستخدم.
 * جميع الدوال حاجزة (blocking) ويجب استدعاؤها من Dispatchers.IO.
 */
class ClipEngine(private val app: Context) {

    private val prefs = DownloadPrefs(app)

    fun init() {
        YoutubeDL.getInstance().init(app)
        FFmpeg.getInstance().init(app)
    }

    /** تحديث yt-dlp بصمت لأن المواقع تغيّر أنظمتها باستمرار. */
    fun updateEngine() {
        YoutubeDL.getInstance().updateYoutubeDL(app, YoutubeDL.UpdateChannel.STABLE)
    }

    fun fetchInfo(url: String): ClipInfo {
        val req = YoutubeDLRequest(url).apply {
            addOption("--no-playlist")
            addOption("--no-warnings")
            addOption("--no-check-formats")
            addOption("--socket-timeout", "15")
            addOption("--retries", "3")
        }
        val i = YoutubeDL.getInstance().getInfo(req)
        return ClipInfo(
            title = i.title?.takeIf { it.isNotBlank() } ?: "بدون عنوان",
            uploader = i.uploader ?: "",
            thumbnail = i.thumbnail,
            durationSec = (i.duration as Number?)?.toLong() ?: 0L
        )
    }

    fun cancel(processId: String) {
        YoutubeDL.getInstance().destroyProcessById(processId)
    }

    fun download(
        url: String,
        mode: Mode,
        quality: VideoQuality,
        audio: AudioFormat,
        customFileName: String,
        processId: String,
        onProgress: (ProgressSnapshot) -> Unit
    ): SavedFile {
        val dir = File(app.cacheDir, "dl/$processId").apply { mkdirs() }
        try {
            val req = YoutubeDLRequest(url).apply {
                addOption("--no-playlist")
                addOption("--no-mtime")
                addOption("--no-warnings")
                // تسريع التنزيل عبر تقسيم وتحميل الأجزاء بالتوازي
                addOption("-N", "8")
                addOption("--http-chunk-size", "10M")
                addOption("--buffer-size", "16K")
                addOption("--retries", "5")
                addOption("--fragment-retries", "5")
                addOption("--socket-timeout", "15")
                addOption("-o", "${dir.absolutePath}/%(title).80s.%(ext)s")

                if (mode == Mode.VIDEO) {
                    val h = quality.height
                    val format = if (h == null) {
                        "bv*[ext=mp4]+ba[ext=m4a]/b[ext=mp4]/bv*+ba/b"
                    } else {
                        "bv*[height<=$h][ext=mp4]+ba[ext=m4a]/b[height<=$h][ext=mp4]/" +
                            "bv*[height<=$h]+ba/b[height<=$h]/b"
                    }
                    addOption("-f", format)
                    addOption("--merge-output-format", "mp4")
                } else {
                    if (audio == AudioFormat.M4A) {
                        // اختيار M4A الأصلي مباشرة عند توفره لتجنب إعادة الترميز وتسريع الحفظ
                        addOption("-f", "ba[ext=m4a]/ba/b")
                    } else {
                        addOption("-f", "ba/b")
                    }
                    addOption("-x")
                    addOption("--audio-format", audio.codec)
                    addOption("--audio-quality", "0")
                }
            }

            YoutubeDL.getInstance().execute(req, processId) { progress, eta, line ->
                val text = line.orEmpty()
                val merging = text.contains("[Merger]") ||
                    text.contains("[ExtractAudio]") ||
                    text.contains("[VideoRemuxer]") ||
                    text.contains("[Fixup")
                val speed = parseSpeed(text)
                onProgress(
                    ProgressSnapshot(
                        percent = progress,
                        etaSec = eta,
                        speedText = speed,
                        merging = merging
                    )
                )
            }

            val file = dir.listFiles()
                ?.filter { it.isFile && !it.name.endsWith(".part") && !it.name.endsWith(".ytdl") }
                ?.maxByOrNull { it.length() }
                ?: error("لم يتم العثور على الملف بعد التنزيل")

            val cleanedTitle = sanitizeFileName(customFileName)
            val targetFile = if (cleanedTitle.isNotBlank()) {
                val ext = file.extension.takeIf { it.isNotBlank() }
                val finalName = if (ext != null) "$cleanedTitle.$ext" else cleanedTitle
                val candidate = File(dir, finalName)
                if (candidate.absolutePath != file.absolutePath && file.renameTo(candidate)) {
                    candidate
                } else {
                    file
                }
            } else {
                file
            }

            return if (mode == Mode.AUDIO) {
                saveAudioFile(targetFile)
            } else {
                saveToDownloads(targetFile, "ClipSaver")
            }
        } finally {
            dir.deleteRecursively()
        }
    }

    private fun parseSpeed(line: String): String {
        val match = SPEED_REGEX.find(line) ?: return ""
        return match.value.trim()
    }

    private fun sanitizeFileName(raw: String): String {
        val cleaned = raw
            .replace(INVALID_FILENAME_CHARS, " ")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
        return cleaned.take(90)
    }

    private fun saveAudioFile(file: File): SavedFile {
        val treeUri = prefs.getAudioFolderUri()
        if (treeUri != null) {
            val savedToTree = runCatching { saveToTreeUri(file, treeUri) }.getOrNull()
            if (savedToTree != null) return savedToTree
        }
        // احتياطي آمن إذا حُذف المجلد أو أُلغيت صلاحيته
        return saveToDownloads(file, "ClipSaver/Audio")
    }

    private fun saveToTreeUri(file: File, treeUri: Uri): SavedFile {
        val resolver = app.contentResolver
        val ext = file.extension.lowercase()
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
            ?: "audio/*"
        val parentDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)

        val uniqueName = resolveUniqueTreeName(treeUri, parentDocId, file.name)
        val targetUri = DocumentsContract.createDocument(resolver, parentDocUri, mime, uniqueName)
            ?: error("تعذر إنشاء الملف داخل مجلد الصوتيات")

        resolver.openOutputStream(targetUri)?.use { out ->
            file.inputStream().use { input -> input.copyTo(out) }
        } ?: error("تعذر كتابة الملف في المجلد المختار")

        val folderLabel = prefs.getAudioFolderLabel() ?: "مجلد الصوتيات"
        return SavedFile(uri = targetUri, name = uniqueName, mime = mime, folderLabel = folderLabel)
    }

    private fun resolveUniqueTreeName(treeUri: Uri, parentDocId: String, desiredName: String): String {
        val existing = mutableSetOf<String>()
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        runCatching {
            app.contentResolver.query(
                childrenUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                val idx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                while (cursor.moveToNext() && idx >= 0) {
                    cursor.getString(idx)?.let { existing.add(it) }
                }
            }
        }
        if (desiredName !in existing) return desiredName

        val dot = desiredName.lastIndexOf('.')
        val base = if (dot > 0) desiredName.substring(0, dot) else desiredName
        val ext = if (dot > 0) desiredName.substring(dot) else ""
        var counter = 1
        while (counter < 200) {
            val candidate = "$base ($counter)$ext"
            if (candidate !in existing) return candidate
            counter++
        }
        return "${base}_${System.currentTimeMillis()}$ext"
    }

    /** حفظ في التنزيلات/ClipSaver بدون الحاجة لصلاحيات تخزين. */
    private fun saveToDownloads(file: File, subFolder: String): SavedFile {
        val ext = file.extension.lowercase()
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
            ?: "application/octet-stream"

        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(
                MediaStore.MediaColumns.RELATIVE_PATH,
                "${Environment.DIRECTORY_DOWNLOADS}/$subFolder"
            )
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }

        val resolver = app.contentResolver
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: error("تعذر إنشاء الملف في التنزيلات")

        resolver.openOutputStream(uri)?.use { out ->
            file.inputStream().use { input -> input.copyTo(out) }
        } ?: error("تعذر كتابة الملف")

        values.clear()
        values.put(MediaStore.MediaColumns.IS_PENDING, 0)
        resolver.update(uri, values, null, null)

        val readableFolder = "التنزيلات / ${subFolder.replace("/", " / ")}"
        return SavedFile(uri = uri, name = file.name, mime = mime, folderLabel = readableFolder)
    }

    companion object {
        private val INVALID_FILENAME_CHARS = Regex("[\\\\/:*?\"<>|]")
        private val MULTI_SPACE_REGEX = Regex("\\s+")
        private val SPEED_REGEX = Regex("\\d+(?:\\.\\d+)?(?:[KMGT]i?B)/s")
    }
}
