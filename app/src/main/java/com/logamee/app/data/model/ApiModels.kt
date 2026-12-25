package com.logamee.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class LoginRequest(
    val account: String,
    val password: String
)

@Serializable
data class LoginResponse(
    @SerialName("access_token") val accessToken: String,
    @SerialName("token_type") val tokenType: String = "bearer",
    @SerialName("refresh_token") val refreshToken: String? = null
)

@Serializable
data class LevelProgressDto(
    val level: Int = 1,
    val title: String? = null,
    @SerialName("current_exp") val currentExp: Int = 0,
    @SerialName("next_level_exp") val nextLevelExp: Int = 0,
    val progress: Double = 0.0
)

@Serializable
data class UserProfileDto(
    val id: Int = 0,
    val username: String? = null,
    val nickname: String? = null,
    val phone: String? = null,
    val email: String? = null,
    val avatar: String? = null,
    @SerialName("current_exp") val currentExp: Int = 0,
    @SerialName("total_exp") val totalExp: Int = 0,
    val role: String? = null
) {
    val displayName: String
        get() = nickname?.takeIf { it.isNotBlank() }
            ?: username?.takeIf { it.isNotBlank() }
            ?: "逻辑帧学员"
}

@Serializable
data class AuthorSummaryDto(
    val id: Int = 0,
    val nickname: String? = null,
    val username: String? = null,
    val avatar: String? = null,
    val role: String? = null
) {
    val displayName: String
        get() = nickname?.takeIf { it.isNotBlank() }
            ?: username?.takeIf { it.isNotBlank() }
            ?: "匿名用户"
}

@Serializable
data class CourseDto(
    val id: Int = 0,
    val name: String = "",
    val subtitle: String? = null,
    @SerialName("cover_image") val coverImage: String? = null,
    val description: String? = null,
    val type: String? = null,
    @SerialName("is_free") val isFree: Boolean = false,
    val price: Double = 0.0,
    @SerialName("original_price") val originalPrice: Double? = null,
    @SerialName("student_count") val studentCount: Int = 0,
    @SerialName("comment_count") val commentCount: Int = 0,
    @SerialName("promotion_display_version") val displayVersion: String? = null,
    @SerialName("promotion_display_update_date") val displayUpdateDate: String? = null,
    @SerialName("theme_color") val themeColor: String? = null,
    val author: AuthorSummaryDto? = null
)

@Serializable
data class CourseListResponse(
    val items: List<CourseDto> = emptyList(),
    val total: Int = 0,
    val page: Int = 1,
    @SerialName("page_size") val pageSize: Int = 12,
    @SerialName("total_pages") val totalPages: Int = 1
)

@Serializable
data class EnrolledCourseDto(
    val id: Int = 0,
    val courseId: Int = 0,
    val progress: Double = 0.0,
    val lastLessonId: Int? = null,
    val lastStudyAnchor: String? = null,
    val lastStudyTime: String? = null,
    val completedCount: Int = 0,
    val totalLessons: Int = 0,
    val isCompleted: Boolean = false,
    val course: CourseDto? = null
)

@Serializable
data class EnrollmentDetailDto(
    val id: Int = 0,
    @SerialName("course_id") val courseId: Int = 0,
    val progress: Double = 0.0,
    @SerialName("last_lesson_id") val lastLessonId: Int? = null,
    @SerialName("last_study_anchor") val lastStudyAnchor: String? = null,
    @SerialName("last_study_time") val lastStudyTime: String? = null,
    @SerialName("completed_count") val completedCount: Int = 0,
    @SerialName("total_lessons") val totalLessons: Int = 0,
    @SerialName("is_completed") val isCompleted: Boolean = false
)

@Serializable
data class CompletedLessonsDto(
    @SerialName("course_id") val courseId: Int = 0,
    @SerialName("completed_lessons") val completedLessons: List<Int> = emptyList(),
    val progress: Double = 0.0,
    @SerialName("total_completed") val totalCompleted: Int = 0,
    @SerialName("total_lessons") val totalLessons: Int = 0
)

@Serializable
data class LessonSummaryDto(
    val id: Int = 0,
    val title: String = "",
    @SerialName("sort_order") val sortOrder: Int = 0,
    @SerialName("is_trial_available") val isTrialAvailable: Boolean = false,
    @SerialName("is_published") val isPublished: Boolean = true,
    val difficulty: String? = null,
    val duration: String? = null,
    @SerialName("word_count") val wordCount: Int? = null,
    @SerialName("content_types") val contentTypes: List<String> = emptyList(),
    @SerialName("subscription_new_badge") val subscriptionNewBadge: Boolean = false
)

@Serializable
data class ChapterDto(
    val id: Int = 0,
    val title: String = "",
    val description: String? = null,
    @SerialName("sort_order") val sortOrder: Int = 0,
    @SerialName("subscription_new_badge") val subscriptionNewBadge: Boolean = false,
    val lessons: List<LessonSummaryDto> = emptyList()
)

@Serializable
data class QaQuestionDto(
    val id: Int = 0,
    val title: String = "",
    val content: String = "",
    val category: String? = null,
    val author: AuthorSummaryDto? = null,
    @SerialName("is_top") val isTop: Boolean = false,
    @SerialName("is_pinned") val isPinned: Boolean = false,
    @SerialName("views_count") val viewsCount: Int = 0,
    @SerialName("replies_count") val repliesCount: Int = 0,
    @SerialName("comments_count") val commentsCount: Int? = null,
    @SerialName("likes_count") val likesCount: Int = 0,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("course_id") val courseId: Int? = null,
    @SerialName("course_display_name") val courseDisplayName: String? = null,
    @SerialName("course_name") val courseName: String? = null,
    @SerialName("section_title") val sectionTitle: String? = null,
    @SerialName("section_name") val sectionName: String? = null,
    val tags: List<String> = emptyList()
) {
    val resolvedCourseName: String?
        get() = courseDisplayName?.takeIf { it.isNotBlank() } ?: courseName?.takeIf { it.isNotBlank() }

    val cleanedContent: String
        get() = content
            .split("<<<LF_QA_FIELDS_SEP_v1>>>")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n\n")
}

@Serializable
data class QaListResponse(
    val items: List<QaQuestionDto> = emptyList(),
    val total: Int = 0,
    val page: Int = 1,
    val limit: Int = 10,
    val pages: Int = 1
)

@Serializable
data class QaCommentDto(
    val id: Int = 0,
    val content: String = "",
    val author: AuthorSummaryDto? = null,
    @SerialName("likes_count") val likesCount: Int = 0,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("is_accepted") val isAccepted: Boolean = false
)

@Serializable
data class QaCommentListResponse(
    val items: List<QaCommentDto> = emptyList()
)

@Serializable
data class BlogPostSummaryDto(
    val id: Int = 0,
    val slug: String = "",
    val title: String = "",
    val subtitle: String? = null,
    val excerpt: String? = null,
    @SerialName("cover_image_url") val coverImageUrl: String? = null,
    val author: AuthorSummaryDto? = null,
    @SerialName("likes_count") val likesCount: Int = 0,
    @SerialName("comments_count") val commentsCount: Int = 0,
    @SerialName("view_count") val viewCount: Int = 0,
    @SerialName("published_at") val publishedAt: String? = null
)

@Serializable
data class BlogListResponse(
    val items: List<BlogPostSummaryDto> = emptyList(),
    val total: Int = 0,
    val page: Int = 1,
    val limit: Int = 20,
    val pages: Int = 1
)

@Serializable
data class BlogPostDetailDto(
    val id: Int = 0,
    val slug: String = "",
    val title: String = "",
    val subtitle: String? = null,
    val excerpt: String? = null,
    @SerialName("cover_image_url") val coverImageUrl: String? = null,
    val author: AuthorSummaryDto? = null,
    @SerialName("likes_count") val likesCount: Int = 0,
    @SerialName("comments_count") val commentsCount: Int = 0,
    @SerialName("view_count") val viewCount: Int = 0,
    @SerialName("published_at") val publishedAt: String? = null,
    @SerialName("body_markdown") val bodyMarkdown: String = ""
)
