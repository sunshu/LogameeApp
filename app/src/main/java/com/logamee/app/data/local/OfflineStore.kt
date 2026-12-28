package com.logamee.app.data.local

import android.content.Context
import com.logamee.app.data.remote.NetworkModule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import java.io.File
import java.security.MessageDigest

@Serializable
data class OfflineLessonMeta(
    val lessonId: Int,
    val courseId: Int,
    val courseName: String,
    val chapterTitle: String,
    val lessonTitle: String,
    val hasVideo: Boolean = false,
    val savedAt: Long = System.currentTimeMillis(),
    val sizeBytes: Long = 0L
)

@Serializable
data class ReadingLaterItem(
    val key: String,
    val type: String, // "blog" | "qa"
    val title: String,
    val subtitle: String? = null,
    val slug: String? = null,
    val questionId: Int? = null,
    val savedAt: Long = System.currentTimeMillis()
)

class OfflineStore(context: Context) {

    private val json = NetworkModule.json
    private val rootDir = File(context.filesDir, "offline_data").apply { mkdirs() }
    private val imagesDir = File(rootDir, "images").apply { mkdirs() }
    private val lessonsIndexFile = File(rootDir, "lessons_index.json")
    private val readingLaterFile = File(rootDir, "reading_later.json")

    private val _lessons = MutableStateFlow<List<OfflineLessonMeta>>(emptyList())
    val lessonsFlow: StateFlow<List<OfflineLessonMeta>> = _lessons.asStateFlow()

    private val _downloadedIds = MutableStateFlow<Set<Int>>(emptySet())
    val downloadedLessonIdsFlow: StateFlow<Set<Int>> = _downloadedIds.asStateFlow()

    private val _readingLater = MutableStateFlow<List<ReadingLaterItem>>(emptyList())
    val readingLaterFlow: StateFlow<List<ReadingLaterItem>> = _readingLater.asStateFlow()

    suspend fun loadIndex() = withContext(Dispatchers.IO) {
        if (lessonsIndexFile.exists()) {
            runCatching {
                json.decodeFromString<List<OfflineLessonMeta>>(lessonsIndexFile.readText())
            }.onSuccess { list ->
                _lessons.value = list.sortedByDescending { it.savedAt }
                _downloadedIds.value = list.map { it.lessonId }.toSet()
            }
        }
        if (readingLaterFile.exists()) {
            runCatching {
                json.decodeFromString<List<ReadingLaterItem>>(readingLaterFile.readText())
            }.onSuccess { list ->
                _readingLater.value = list.sortedByDescending { it.savedAt }
            }
        }
    }

    fun isLessonDownloaded(lessonId: Int): Boolean = _downloadedIds.value.contains(lessonId)

    fun isReadingLaterSaved(key: String): Boolean = _readingLater.value.any { it.key == key }

    fun imageFileForUrl(url: String): File {
        val md5 = MessageDigest.getInstance("MD5")
            .digest(url.toByteArray())
            .joinToString("") { "%02x".format(it) }
        val ext = url.substringBefore("?").substringAfterLast('.', "").lowercase()
            .takeIf { it in setOf("png", "jpg", "jpeg", "webp", "gif", "svg") } ?: "img"
        return File(imagesDir, "$md5.$ext")
    }

    private val indexMutex = kotlinx.coroutines.sync.Mutex()

    private fun atomicWrite(target: File, content: String) {
        val tmp = File(target.parentFile, "${target.name}.tmp")
        tmp.writeText(content)
        if (!tmp.renameTo(target)) {
            target.writeText(content)
            tmp.delete()
        }
    }

    private fun lessonMarkdownFile(lessonId: Int): File = File(rootDir, "lesson_$lessonId.md")

    suspend fun saveLesson(meta: OfflineLessonMeta, markdown: String) = withContext(Dispatchers.IO) {
        val mdFile = lessonMarkdownFile(meta.lessonId)
        atomicWrite(mdFile, markdown)
        val updatedMeta = meta.copy(
            savedAt = System.currentTimeMillis(),
            sizeBytes = mdFile.length()
        )
        indexMutex.withLock {
            val updatedList = (_lessons.value.filterNot { it.lessonId == meta.lessonId } + updatedMeta)
                .sortedByDescending { it.savedAt }
            atomicWrite(lessonsIndexFile, json.encodeToString(updatedList))
            _lessons.value = updatedList
            _downloadedIds.value = updatedList.map { it.lessonId }.toSet()
        }
    }

    suspend fun loadLessonMarkdown(lessonId: Int): Pair<OfflineLessonMeta, String>? = withContext(Dispatchers.IO) {
        val meta = _lessons.value.firstOrNull { it.lessonId == lessonId } ?: return@withContext null
        val file = lessonMarkdownFile(lessonId)
        if (!file.exists()) return@withContext null
        meta to file.readText()
    }

    suspend fun deleteLesson(lessonId: Int) = withContext(Dispatchers.IO) {
        indexMutex.withLock {
            lessonMarkdownFile(lessonId).delete()
            val updated = _lessons.value.filterNot { it.lessonId == lessonId }
            atomicWrite(lessonsIndexFile, json.encodeToString(updated))
            _lessons.value = updated
            _downloadedIds.value = updated.map { it.lessonId }.toSet()
        }
    }

    suspend fun toggleReadingLater(item: ReadingLaterItem): Boolean = withContext(Dispatchers.IO) {
        indexMutex.withLock {
            val exists = _readingLater.value.any { it.key == item.key }
            val updated = if (exists) {
                _readingLater.value.filterNot { it.key == item.key }
            } else {
                (listOf(item.copy(savedAt = System.currentTimeMillis())) + _readingLater.value)
            }
            atomicWrite(readingLaterFile, json.encodeToString(updated))
            _readingLater.value = updated
            !exists
        }
    }

    suspend fun removeReadingLater(key: String) = withContext(Dispatchers.IO) {
        indexMutex.withLock {
            val updated = _readingLater.value.filterNot { it.key == key }
            atomicWrite(readingLaterFile, json.encodeToString(updated))
            _readingLater.value = updated
        }
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) {
        indexMutex.withLock {
            rootDir.listFiles()?.forEach { it.deleteRecursively() }
            imagesDir.mkdirs()
            _lessons.value = emptyList()
            _downloadedIds.value = emptySet()
            _readingLater.value = emptyList()
        }
    }

    suspend fun totalOfflineBytes(): Long = withContext(Dispatchers.IO) {
        fun sizeOf(f: File): Long {
            if (!f.exists()) return 0L
            if (f.isFile) return f.length()
            return f.listFiles()?.sumOf { sizeOf(it) } ?: 0L
        }
        sizeOf(rootDir)
    }
}
