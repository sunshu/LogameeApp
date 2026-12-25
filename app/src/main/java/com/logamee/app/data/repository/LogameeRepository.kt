package com.logamee.app.data.repository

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
import kotlinx.serialization.encodeToString

data class CourseDirectoryBundle(
    val course: CourseDto,
    val chapters: List<ChapterDto>,
    val completedLessons: CompletedLessonsDto?,
    val enrollment: EnrollmentDetailDto?,
    val qaQuestions: List<QaQuestionDto>,
    val qaTotal: Int
)

class LogameeRepository(
    private val api: LogameeApi,
    private val tokenStore: TokenStore
) {
    val accessToken: String?
        get() = tokenStore.cachedAccessToken

    val refreshToken: String?
        get() = tokenStore.cachedRefreshToken

    val currentUserJson: String?
        get() = tokenStore.cachedCurrentUserJson

    suspend fun init() {
        tokenStore.loadInitialTokens()
        if (!accessToken.isNullOrBlank() && currentUserJson.isNullOrBlank()) {
            runCatching { getMyProfile() }
        }
    }

    suspend fun login(account: String, password: String): UserProfileDto {
        val resp = api.login(LoginRequest(account = account.trim(), password = password))
        tokenStore.saveTokens(resp.accessToken, resp.refreshToken)
        return runCatching {
            val user = api.getMe()
            tokenStore.saveCurrentUserJson(NetworkModule.json.encodeToString(user))
            user
        }.getOrElse { UserProfileDto(username = account.trim()) }
    }

    suspend fun logout() {
        tokenStore.clear()
    }

    suspend fun getMe(): UserProfileDto {
        val user = api.getMe()
        tokenStore.saveCurrentUserJson(NetworkModule.json.encodeToString(user))
        return user
    }

    suspend fun getMyProfile(): UserProfileDto {
        val user = runCatching { api.getMyProfile() }.getOrElse { api.getMe() }
        tokenStore.saveCurrentUserJson(NetworkModule.json.encodeToString(user))
        return user
    }

    suspend fun getMyCourses(): List<EnrolledCourseDto> = api.getMyCourses()

    suspend fun getPaidCourses(): List<CourseDto> =
        api.getPublicCourses(excludeFreeDigital = true, skip = 0, limit = 30).items

    suspend fun getFreeCourses(): List<CourseDto> =
        api.getPublicCourses(type = "digital", isFree = true, skip = 0, limit = 48).items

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

        return CourseDirectoryBundle(
            course = course,
            chapters = chapters,
            completedLessons = completed,
            enrollment = enrollment,
            qaQuestions = qaResp?.items.orEmpty(),
            qaTotal = qaResp?.total ?: 0
        )
    }

    suspend fun getQaQuestions(page: Int = 1, sortBy: String = "latest", courseId: Int? = null): List<QaQuestionDto> =
        api.getQaQuestions(page = page, limit = 20, sortBy = sortBy, courseId = courseId).items

    suspend fun getQaDetail(questionId: Int): Pair<QaQuestionDto, List<QaCommentDto>> {
        val detail = api.getQaQuestionDetail(questionId)
        val comments = runCatching { api.getQaComments(questionId).items }.getOrDefault(emptyList())
        return detail to comments
    }

    suspend fun getBlogPosts(page: Int = 1): List<BlogPostSummaryDto> =
        api.getBlogPosts(page = page, limit = 30).items

    suspend fun getBlogDetail(slug: String): BlogPostDetailDto =
        api.getBlogDetail(slug)
}
