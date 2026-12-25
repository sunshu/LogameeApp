package com.logamee.app.data.remote

import com.logamee.app.data.model.BlogListResponse
import com.logamee.app.data.model.BlogPostDetailDto
import com.logamee.app.data.model.ChapterDto
import com.logamee.app.data.model.CompletedLessonsDto
import com.logamee.app.data.model.CourseDto
import com.logamee.app.data.model.CourseListResponse
import com.logamee.app.data.model.EnrolledCourseDto
import com.logamee.app.data.model.EnrollmentDetailDto
import com.logamee.app.data.model.LoginRequest
import com.logamee.app.data.model.LoginResponse
import com.logamee.app.data.model.QaCommentListResponse
import com.logamee.app.data.model.QaListResponse
import com.logamee.app.data.model.QaQuestionDto
import com.logamee.app.data.model.UserProfileDto
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface LogameeApi {

    @POST("auth/login")
    suspend fun login(@Body request: LoginRequest): LoginResponse

    @GET("auth/me")
    suspend fun getMe(): UserProfileDto

    @GET("users/me/profile")
    suspend fun getMyProfile(): UserProfileDto

    @GET("course-enrollments/my-courses")
    suspend fun getMyCourses(): List<EnrolledCourseDto>

    @GET("courses/public")
    suspend fun getPublicCourses(
        @Query("exclude_free_digital") excludeFreeDigital: Boolean? = null,
        @Query("type") type: String? = null,
        @Query("is_free") isFree: Boolean? = null,
        @Query("skip") skip: Int = 0,
        @Query("limit") limit: Int = 24
    ): CourseListResponse

    @GET("courses/{courseId}")
    suspend fun getCourseDetail(@Path("courseId") courseId: Int): CourseDto

    @GET("courses/public/{courseId}")
    suspend fun getPublicCourseDetail(@Path("courseId") courseId: Int): CourseDto

    @GET("courses/{courseId}/chapters")
    suspend fun getCourseChapters(@Path("courseId") courseId: Int): List<ChapterDto>

    @GET("course-enrollments/course/{courseId}/completed-lessons")
    suspend fun getCompletedLessons(@Path("courseId") courseId: Int): CompletedLessonsDto

    @GET("course-enrollments/by-course/{courseId}")
    suspend fun getEnrollmentByCourse(@Path("courseId") courseId: Int): EnrollmentDetailDto

    @GET("qa/questions")
    suspend fun getQaQuestions(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20,
        @Query("sort_by") sortBy: String = "latest",
        @Query("course_id") courseId: Int? = null
    ): QaListResponse

    @GET("qa/questions/{questionId}")
    suspend fun getQaQuestionDetail(@Path("questionId") questionId: Int): QaQuestionDto

    @GET("qa/{questionId}/comments")
    suspend fun getQaComments(
        @Path("questionId") questionId: Int,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 50
    ): QaCommentListResponse

    @GET("blog/posts")
    suspend fun getBlogPosts(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20
    ): BlogListResponse

    @GET("blog/posts/by-slug/{slug}")
    suspend fun getBlogDetail(@Path("slug") slug: String): BlogPostDetailDto

    @POST("courses/{courseId}/content-crypto-session")
    suspend fun createContentSession(
        @Path("courseId") courseId: Int,
        @Body body: Map<String, String> = emptyMap()
    ): com.logamee.app.data.model.ContentSessionDto

    @GET("courses/lessons/{lessonId}")
    suspend fun getLessonContent(
        @Path("lessonId") lessonId: Int,
        @retrofit2.http.Header("X-Content-Crypto-Session") sessionToken: String,
        @Query("cc_sess") ccSess: String
    ): com.logamee.app.data.model.LessonContentDto
}
