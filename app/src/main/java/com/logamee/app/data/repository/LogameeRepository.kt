package com.logamee.app.data.repository

import android.content.Context
import com.logamee.app.data.local.LocalCacheStore
import com.logamee.app.data.local.TokenStore
import com.logamee.app.data.model.BlogPostDetailDto
import com.logamee.app.data.model.BlogPostSummaryDto
import com.logamee.app.data.model.ChapterDto
import com.logamee.app.data.model.CompletedLessonsDto
import com.logamee.app.data.model.CourseDto
import com.logamee.app.data.model.EnrolledCourseDto
import com.logamee.app.data.model.EnrollmentDetailDto
import com.logamee.app.data.model.LoginRequest
import com.logamee.app.data.model.QaCommentDto
import com.logamee.app.data.model.QaQuestionDto
import com.logamee.app.data.model.UserProfileDto
import com.logamee.app.data.remote.LogameeApi
import com.logamee.app.data.remote.NetworkModule
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString

@Serializable
data class CourseDirectoryBundle(
    val course: CourseDto,
    val chapters: List<ChapterDto>,
    val completedLessons: CompletedLessonsDto?,
    val enrollment: EnrollmentDetailDto?,
    val qaQuestions: List<QaQuestionDto>,
    val qaTotal: Int
)

@Serializable
data class QaDetailBundle(
    val question: QaQuestionDto,
    val comments: List<QaCommentDto>
)

class LogameeRepository(
    private val context: Context,
    private val api: LogameeApi,
    private val tokenStore: TokenStore,
    private val cacheStore: LocalCacheStore,
    val offlineStore: com.logamee.app.data.local.OfflineStore
) {
    private val json = NetworkModule.json

    @Volatile
    var webAuthSyncedInSession: Boolean = false

    val accessToken: String?
        get() = tokenStore.cachedAccessToken

    val refreshToken: String?
        get() = tokenStore.cachedRefreshToken

    val currentUserJson: String?
        get() = tokenStore.cachedCurrentUserJson

    val ignoredUpdateTag: String?
        get() = tokenStore.cachedIgnoredUpdateTag

    suspend fun ignoreUpdateVersion(tag: String) {
        tokenStore.saveIgnoredUpdateTag(tag)
    }

    suspend fun init() {
        runCatching { tokenStore.loadInitialTokens() }
            .onFailure { e ->
                com.logamee.app.telemetry.BuglyReporter.reportNonFatal("Startup", "loadInitialTokens failed", e)
            }
        runCatching { offlineStore.loadIndex() }
            .onFailure { e ->
                com.logamee.app.telemetry.BuglyReporter.reportNonFatal("Startup", "loadIndex failed", e)
            }
    }

    suspend fun refreshProfileIfNeeded() {
        if (!accessToken.isNullOrBlank() && currentUserJson.isNullOrBlank()) {
            runCatching { getMyProfile() }
        }
    }

    suspend fun login(account: String, password: String): UserProfileDto {
        val resp = api.login(LoginRequest(account = account.trim(), password = password))
        tokenStore.saveTokens(resp.accessToken, resp.refreshToken)
        webAuthSyncedInSession = false
        return runCatching {
            val user = api.getMe()
            tokenStore.saveCurrentUserJson(json.encodeToString(user))
            cacheStore.put("my_profile", json.encodeToString(user))
            user
        }.getOrElse { UserProfileDto(username = account.trim()) }
    }

    suspend fun logout() {
        tokenStore.clear()
        cacheStore.clearAll()
        offlineStore.clearAll()
        webAuthSyncedInSession = false
        clearWebViewAuthStorage()
    }

    suspend fun clearSessionOnly() {
        tokenStore.clear()
        webAuthSyncedInSession = false
        clearWebViewAuthStorage()
    }

    private fun clearWebViewAuthStorage() {
        runCatching {
            android.webkit.CookieManager.getInstance().apply {
                removeAllCookies(null)
                flush()
            }
            android.webkit.WebStorage.getInstance().deleteAllData()
        }
    }

    suspend fun getCacheSizeLabel(): String {
        val bytes = cacheStore.totalCacheBytes(context.cacheDir)
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
            else -> String.format(java.util.Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
        }
    }

    suspend fun clearAllCaches() {
        cacheStore.clearAll()
        runCatching {
            val loader = coil.Coil.imageLoader(context)
            loader.memoryCache?.clear()
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                loader.diskCache?.clear()
                listOf("http_cache", "api_json_cache", "tts_audio", "updates").forEach { name ->
                    val dir = java.io.File(context.cacheDir, name)
                    if (dir.exists()) dir.deleteRecursively()
                }
            }
        }
    }

    // --- Profile ---
    suspend fun getCachedMyProfile(): UserProfileDto? =
        cacheStore.get("my_profile")?.let { runCatching { json.decodeFromString<UserProfileDto>(it) }.getOrNull() }

    suspend fun getMyProfile(): UserProfileDto {
        val user = runCatching { api.getMyProfile() }.getOrElse { api.getMe() }
        val encoded = json.encodeToString(user)
        tokenStore.saveCurrentUserJson(encoded)
        cacheStore.put("my_profile", encoded)
        return user
    }

    // --- Courses ---
    suspend fun getCachedMyCourses(): List<EnrolledCourseDto>? =
        cacheStore.get("my_courses")?.let { runCatching { json.decodeFromString<List<EnrolledCourseDto>>(it) }.getOrNull() }

    suspend fun getMyCourses(): List<EnrolledCourseDto> {
        val list = api.getMyCourses()
        cacheStore.put("my_courses", json.encodeToString(list))
        return list
    }

    suspend fun getCachedPaidCourses(): List<CourseDto>? =
        cacheStore.get("paid_courses")?.let { runCatching { json.decodeFromString<List<CourseDto>>(it) }.getOrNull() }

    suspend fun getPaidCourses(): List<CourseDto> {
        val list = api.getPublicCourses(excludeFreeDigital = true, skip = 0, limit = 30).items
        cacheStore.put("paid_courses", json.encodeToString(list))
        return list
    }

    suspend fun getCachedFreeCourses(): List<CourseDto>? =
        cacheStore.get("free_courses")?.let { runCatching { json.decodeFromString<List<CourseDto>>(it) }.getOrNull() }

    suspend fun getFreeCourses(): List<CourseDto> {
        val list = api.getPublicCourses(type = "digital", isFree = true, skip = 0, limit = 48).items
        cacheStore.put("free_courses", json.encodeToString(list))
        return list
    }

    // --- Course Directory ---
    suspend fun getCachedCourseDirectory(courseId: Int): CourseDirectoryBundle? =
        cacheStore.get("course_dir_$courseId")?.let {
            runCatching { json.decodeFromString<CourseDirectoryBundle>(it) }.getOrNull()
        }

    suspend fun getCourseDirectory(courseId: Int): CourseDirectoryBundle {
        val isLoggedIn = !accessToken.isNullOrBlank()
        val course = if (isLoggedIn) {
            runCatching { api.getCourseDetail(courseId) }.getOrElse { api.getPublicCourseDetail(courseId) }
        } else {
            api.getPublicCourseDetail(courseId)
        }
        val chapters = runCatching { api.getCourseChapters(courseId) }.getOrDefault(emptyList())
        val completed = if (isLoggedIn) {
            runCatching { api.getCompletedLessons(courseId) }.getOrNull()
        } else null
        val enrollment = if (isLoggedIn) {
            runCatching { api.getEnrollmentByCourse(courseId) }.getOrNull()
        } else null
        val qaResp = runCatching {
            api.getQaQuestions(page = 1, limit = 20, sortBy = "latest", courseId = courseId)
        }.getOrNull()

        val bundle = CourseDirectoryBundle(
            course = course,
            chapters = chapters,
            completedLessons = completed,
            enrollment = enrollment,
            qaQuestions = qaResp?.items.orEmpty(),
            qaTotal = qaResp?.total ?: 0
        )
        cacheStore.put("course_dir_$courseId", json.encodeToString(bundle))
        return bundle
    }

    // --- Q&A ---
    suspend fun getCachedQaQuestions(sortBy: String): List<QaQuestionDto>? =
        cacheStore.get("qa_list_$sortBy")?.let {
            runCatching { json.decodeFromString<List<QaQuestionDto>>(it) }.getOrNull()
        }

    suspend fun getQaQuestions(page: Int = 1, sortBy: String = "latest", courseId: Int? = null): List<QaQuestionDto> {
        val items = api.getQaQuestions(page = page, limit = 20, sortBy = sortBy, courseId = courseId).items
        if (page == 1 && courseId == null) {
            cacheStore.put("qa_list_$sortBy", json.encodeToString(items))
        }
        return items
    }

    suspend fun getCachedQaDetail(questionId: Int): QaDetailBundle? =
        cacheStore.get("qa_detail_$questionId")?.let {
            runCatching { json.decodeFromString<QaDetailBundle>(it) }.getOrNull()
        }

    suspend fun getQaDetail(questionId: Int): QaDetailBundle {
        val detail = api.getQaQuestionDetail(questionId)
        val comments = runCatching { api.getQaComments(questionId).items }.getOrDefault(emptyList())
        val bundle = QaDetailBundle(detail, comments)
        cacheStore.put("qa_detail_$questionId", json.encodeToString(bundle))
        return bundle
    }

    // --- Blog ---
    suspend fun getCachedBlogPosts(): List<BlogPostSummaryDto>? =
        cacheStore.get("blog_list")?.let {
            runCatching { json.decodeFromString<List<BlogPostSummaryDto>>(it) }.getOrNull()
        }

    suspend fun getBlogPosts(page: Int = 1): List<BlogPostSummaryDto> {
        val items = api.getBlogPosts(page = page, limit = 30).items
        if (page == 1) {
            cacheStore.put("blog_list", json.encodeToString(items))
        }
        return items
    }

    suspend fun getCachedBlogDetail(slug: String): BlogPostDetailDto? =
        cacheStore.get("blog_detail_$slug")?.let {
            runCatching { json.decodeFromString<BlogPostDetailDto>(it) }.getOrNull()
        }

    suspend fun getBlogDetail(slug: String): BlogPostDetailDto {
        val detail = api.getBlogDetail(slug)
        cacheStore.put("blog_detail_$slug", json.encodeToString(detail))
        return detail
    }

    // --- Offline Download ---
    private val offlineDownloader by lazy {
        com.logamee.app.data.offline.OfflineLessonDownloader(api, offlineStore)
    }

    suspend fun downloadLessonOffline(
        courseId: Int,
        courseName: String,
        chapterTitle: String,
        lesson: com.logamee.app.data.model.LessonSummaryDto
    ) {
        offlineDownloader.downloadLesson(courseId, courseName, chapterTitle, lesson)
    }

    suspend fun downloadChapterOffline(
        courseId: Int,
        courseName: String,
        chapter: ChapterDto,
        onProgress: (done: Int, total: Int) -> Unit
    ): Int {
        return offlineDownloader.downloadChapter(courseId, courseName, chapter, onProgress)
    }

    suspend fun getOfflineSizeLabel(): String {
        val bytes = offlineStore.totalOfflineBytes()
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
            else -> String.format("%.1f MB", bytes / (1024.0 * 1024.0))
        }
    }
}
