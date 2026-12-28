package com.logamee.app.data.offline

import android.util.Base64
import com.logamee.app.data.local.OfflineLessonMeta
import com.logamee.app.data.local.OfflineStore
import com.logamee.app.data.model.ChapterDto
import com.logamee.app.data.model.CipherBlockDto
import com.logamee.app.data.model.LessonSummaryDto
import com.logamee.app.data.model.resolveAbsoluteUrl
import com.logamee.app.data.remote.LogameeApi
import com.logamee.app.data.remote.NetworkModule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

class OfflineLessonDownloader(
    private val api: LogameeApi,
    private val offlineStore: OfflineStore
) {
    private val imageClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .build()
    }

    private val mdImageRegex = Regex("""!\[([^\]]*)]\(([^)\s]+)(?:\s+"[^"]*")?\)""")

    private fun unpackBlock(keyBase64: String, block: CipherBlockDto?): String? {
        val ivStr = block?.iv ?: return null
        val ctStr = block.ct ?: return null
        val keyBytes = Base64.decode(keyBase64, Base64.DEFAULT)
        val ivBytes = Base64.decode(ivStr, Base64.DEFAULT)
        val ctBytes = Base64.decode(ctStr, Base64.DEFAULT)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(128, ivBytes))
        return String(cipher.doFinal(ctBytes), Charsets.UTF_8)
    }

    suspend fun downloadLesson(
        courseId: Int,
        courseName: String,
        chapterTitle: String,
        lesson: LessonSummaryDto,
        existingSession: Pair<String, String>? = null
    ): Pair<String, String> = withContext(Dispatchers.IO) {
        val session = existingSession ?: fetchSession(courseId)
        val (sessionToken, contentKey) = session

        val detail = api.getLessonContent(
            lessonId = lesson.id,
            sessionToken = sessionToken,
            ccSess = System.currentTimeMillis().toString()
        )

        val parts = mutableListOf<String>()
        val topText = detail.content?.takeIf { it.isNotBlank() }
            ?: unpackBlock(contentKey, detail.resolvedCipher)?.takeIf { it.isNotBlank() }
        if (topText != null) {
            parts.add(topText)
        } else {
            detail.resolvedItems.forEach { item ->
                val text = item.content?.takeIf { it.isNotBlank() }
                    ?: unpackBlock(contentKey, item.resolvedCipher)?.takeIf { it.isNotBlank() }
                if (text != null) {
                    parts.add(text)
                }
            }
        }

        val rawMarkdown = parts.joinToString("\n\n").trim()
        if (rawMarkdown.isBlank()) {
            error("该小节暂无可离线缓存的正文内容")
        }

        val localizedMarkdown = cacheMarkdownImages(rawMarkdown)
        val meta = OfflineLessonMeta(
            lessonId = lesson.id,
            courseId = courseId,
            courseName = courseName,
            chapterTitle = chapterTitle,
            lessonTitle = lesson.title,
            hasVideo = lesson.contentTypes.contains("video")
        )
        offlineStore.saveLesson(meta, localizedMarkdown)
        session
    }

    suspend fun downloadChapter(
        courseId: Int,
        courseName: String,
        chapter: ChapterDto,
        onProgress: (done: Int, total: Int) -> Unit
    ): Int = withContext(Dispatchers.IO) {
        val lessons = chapter.lessons
        if (lessons.isEmpty()) return@withContext 0
        var session = fetchSession(courseId)
        var successCount = 0
        lessons.forEachIndexed { idx, lesson ->
            try {
                session = downloadLesson(courseId, courseName, chapter.title, lesson, session)
                successCount++
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Throwable) {
                // Retry once with a fresh session in case the session expired mid-chapter
                try {
                    session = fetchSession(courseId)
                    session = downloadLesson(courseId, courseName, chapter.title, lesson, session)
                    successCount++
                } catch (ce: kotlinx.coroutines.CancellationException) {
                    throw ce
                } catch (_: Throwable) {
                    // skip failed lesson
                }
            }
            onProgress(idx + 1, lessons.size)
        }
        successCount
    }

    private suspend fun fetchSession(courseId: Int): Pair<String, String> {
        val sess = api.createContentSession(courseId)
        val tok = sess.resolvedSessionToken ?: error("无法建立离线缓存会话，请确认已登录并拥有该课程权限")
        val key = sess.resolvedContentKey ?: error("课程内容会话参数缺失")
        return tok to key
    }

    private fun cacheMarkdownImages(markdown: String): String {
        return mdImageRegex.replace(markdown) { match ->
            val alt = match.groupValues[1]
            val rawUrl = match.groupValues[2]
            val absUrl = resolveAbsoluteUrl(rawUrl) ?: return@replace match.value
            val localFile = offlineStore.imageFileForUrl(absUrl)
            if (!localFile.exists() || localFile.length() == 0L) {
                runCatching {
                    val req = Request.Builder()
                        .url(absUrl)
                        .header("Referer", "${NetworkModule.WEB_BASE_URL}/")
                        .build()
                    imageClient.newCall(req).execute().use { resp ->
                        if (resp.isSuccessful) {
                            resp.body?.byteStream()?.use { input ->
                                FileOutputStream(localFile).use { output ->
                                    input.copyTo(output)
                                }
                            }
                        }
                    }
                }
            }
            if (localFile.exists() && localFile.length() > 0L) {
                "![$alt](file://${localFile.absolutePath})"
            } else {
                "![$alt]($absUrl)"
            }
        }
    }
}
