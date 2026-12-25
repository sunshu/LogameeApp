package com.logamee.app.data.model

import com.logamee.app.data.remote.NetworkModule
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

private val helperJson = Json { ignoreUnknownKeys = true; isLenient = true }

fun resolveAbsoluteUrl(url: String?): String? {
    val raw = url?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return when {
        raw.startsWith("http://") || raw.startsWith("https://") -> raw
        raw.startsWith("/") -> "${NetworkModule.WEB_BASE_URL}$raw"
        else -> "${NetworkModule.WEB_BASE_URL}/$raw"
    }
}

fun extractAnchorHeading(anchor: JsonElement?): String? {
    if (anchor == null) return null
    return when (anchor) {
        is JsonObject -> {
            (anchor["headingId"] as? JsonPrimitive)?.contentOrNull
                ?: (anchor["heading_id"] as? JsonPrimitive)?.contentOrNull
        }
        is JsonPrimitive -> {
            val s = anchor.contentOrNull?.trim().orEmpty()
            if (s.startsWith("{")) {
                runCatching {
                    val obj = helperJson.parseToJsonElement(s).jsonObject
                    (obj["headingId"] as? JsonPrimitive)?.contentOrNull
                        ?: (obj["heading_id"] as? JsonPrimitive)?.contentOrNull
                }.getOrNull()
            } else {
                s.takeIf { it.isNotBlank() }
            }
        }
        else -> null
    }
}

fun extractRoleLabel(role: JsonElement?): String? {
    if (role == null) return null
    return when (role) {
        is JsonPrimitive -> role.contentOrNull?.let { mapRoleName(it) }
        is JsonObject -> {
            val desc = (role["description"] as? JsonPrimitive)?.contentOrNull
            val name = (role["name"] as? JsonPrimitive)?.contentOrNull
            desc?.takeIf { it.isNotBlank() } ?: name?.let { mapRoleName(it) }
        }
        else -> null
    }
}

private fun mapRoleName(raw: String): String = when (raw.lowercase()) {
    "student" -> "学员"
    "teacher" -> "讲师"
    "admin" -> "管理员"
    else -> raw
}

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
data class UserProfileDto(
    val id: Int = 0,
    val username: String? = null,
    val nickname: String? = null,
    val name: String? = null,
    val phone: String? = null,
    val email: String? = null,
    val avatar: String? = null,
    @SerialName("current_exp") val currentExp: Int? = 0,
    @SerialName("total_exp") val totalExp: Int? = 0,
    @SerialName("level_progress") val levelProgress: Int? = 0,
    val role: JsonElement? = null
) {
    val displayName: String
        get() = nickname?.takeIf { it.isNotBlank() }
            ?: name?.takeIf { it.isNotBlank() }
            ?: username?.takeIf { it.isNotBlank() }
            ?: "逻辑帧学员"

    val resolvedAvatar: String?
        get() = resolveAbsoluteUrl(avatar)

    val resolvedRoleLabel: String
        get() = extractRoleLabel(role) ?: "学员"
}

@Serializable
data class AuthorSummaryDto(
    val id: Int? = 0,
    val nickname: String? = null,
    val name: String? = null,
    val username: String? = null,
    val avatar: String? = null,
    val role: JsonElement? = null
) {
    val displayName: String
        get() = nickname?.takeIf { it.isNotBlank() }
            ?: name?.takeIf { it.isNotBlank() }
            ?: username?.takeIf { it.isNotBlank() }
            ?: "逻辑帧用户"

    val resolvedAvatar: String?
        get() = resolveAbsoluteUrl(avatar)

    val resolvedRoleLabel: String?
        get() = extractRoleLabel(role)
}

@Serializable
data class CourseDto(
    val id: Int = 0,
    val name: String = "",
    val subtitle: String? = null,
    @SerialName("cover_image") val coverImageSnake: String? = null,
    val coverImage: String? = null,
    val description: String? = null,
    val type: String? = null,
    @SerialName("is_free") val isFreeSnake: Boolean? = null,
    val isFree: Boolean? = null,
    val price: Double? = 0.0,
    @SerialName("original_price") val originalPrice: Double? = null,
    @SerialName("student_count") val studentCount: Int? = 0,
    @SerialName("comment_count") val commentCount: Int? = 0,
    @SerialName("promotion_display_version") val displayVersion: String? = null,
    @SerialName("promotion_display_update_date") val displayUpdateDate: String? = null,
    @SerialName("theme_color") val themeColor: String? = null,
    val author: AuthorSummaryDto? = null
) {
    val resolvedCoverImage: String?
        get() = resolveAbsoluteUrl(coverImageSnake ?: coverImage)

    val resolvedIsFree: Boolean
        get() = isFreeSnake ?: isFree ?: ((price ?: 0.0) <= 0.0)

    val resolvedVersion: String?
        get() = displayVersion?.trim()?.takeIf { it.isNotEmpty() }?.let { v ->
            if (v.startsWith("v", ignoreCase = true)) v else "v$v"
        }
}

@Serializable
data class CourseListResponse(
    val items: List<CourseDto> = emptyList(),
    val total: Int = 0,
    val page: Int = 1,
    @SerialName("page_size") val pageSize: Int = 12,
    @SerialName("total_pages") val totalPages: Int = 1
)

fun jsonToBool(el: JsonElement?): Boolean {
    val prim = el as? JsonPrimitive ?: return false
    val raw = prim.contentOrNull?.trim()?.lowercase() ?: return false
    return raw == "true" || raw == "1"
}

@Serializable
data class EnrolledCourseDto(
    val id: Int = 0,
    val courseId: Int = 0,
    val progress: Double? = 0.0,
    val lastLessonId: Int? = null,
    val lastStudyAnchor: JsonElement? = null,
    val lastStudyTime: String? = null,
    val completedCount: Int? = 0,
    val totalLessons: Int? = 0,
    val isCompleted: JsonElement? = null,
    val course: CourseDto? = null
) {
    val resolvedAnchorHeading: String?
        get() = extractAnchorHeading(lastStudyAnchor)

    val resolvedIsCompleted: Boolean
        get() = jsonToBool(isCompleted)
}

@Serializable
data class EnrollmentDetailDto(
    val id: Int = 0,
    @SerialName("course_id") val courseId: Int = 0,
    val progress: Double? = 0.0,
    @SerialName("last_lesson_id") val lastLessonId: Int? = null,
    @SerialName("last_study_anchor") val lastStudyAnchor: JsonElement? = null,
    @SerialName("last_study_time") val lastStudyTime: String? = null,
    @SerialName("completed_count") val completedCount: Int? = 0,
    @SerialName("total_lessons") val totalLessons: Int? = 0,
    @SerialName("is_completed") val isCompleted: JsonElement? = null
) {
    val resolvedAnchorHeading: String?
        get() = extractAnchorHeading(lastStudyAnchor)

    val resolvedIsCompleted: Boolean
        get() = jsonToBool(isCompleted)
}

@Serializable
data class CompletedLessonsDto(
    @SerialName("course_id") val courseId: Int = 0,
    @SerialName("completed_lessons") val completedLessons: List<Int> = emptyList(),
    val progress: Double? = 0.0,
    @SerialName("total_completed") val totalCompleted: Int? = 0,
    @SerialName("total_lessons") val totalLessons: Int? = 0
)

@Serializable
data class LessonSummaryDto(
    val id: Int = 0,
    val title: String = "",
    @SerialName("sort_order") val sortOrder: Int? = 0,
    @SerialName("is_trial_available") val isTrialAvailable: Boolean? = false,
    @SerialName("is_published") val isPublished: Boolean? = true,
    val difficulty: String? = null,
    val duration: JsonElement? = null,
    @SerialName("word_count") val wordCount: Int? = null,
    @SerialName("content_types") val contentTypes: List<String> = emptyList(),
    @SerialName("subscription_new_badge") val subscriptionNewBadge: Boolean? = false
) {
    val resolvedDuration: String?
        get() = (duration as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
}

@Serializable
data class ChapterDto(
    val id: Int = 0,
    val title: String = "",
    val description: String? = null,
    @SerialName("sort_order") val sortOrder: Int? = 0,
    @SerialName("subscription_new_badge") val subscriptionNewBadge: Boolean? = false,
    val lessons: List<LessonSummaryDto> = emptyList()
)

@Serializable
data class QaQuestionDto(
    val id: Int = 0,
    val title: String = "",
    val content: String = "",
    val category: String? = null,
    val author: AuthorSummaryDto? = null,
    @SerialName("is_top") val isTop: Boolean? = false,
    @SerialName("is_pinned") val isPinned: Boolean? = false,
    @SerialName("views_count") val viewsCount: Int? = 0,
    @SerialName("replies_count") val repliesCount: Int? = 0,
    @SerialName("comments_count") val commentsCount: Int? = null,
    @SerialName("likes_count") val likesCount: Int? = 0,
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
    @SerialName("likes_count") val likesCount: Int? = 0,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("is_accepted") val isAccepted: Boolean? = false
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
    @SerialName("likes_count") val likesCount: Int? = 0,
    @SerialName("comments_count") val commentsCount: Int? = 0,
    @SerialName("view_count") val viewCount: Int? = 0,
    @SerialName("published_at") val publishedAt: String? = null
) {
    val resolvedCoverImage: String?
        get() = resolveAbsoluteUrl(coverImageUrl)
}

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
    @SerialName("likes_count") val likesCount: Int? = 0,
    @SerialName("comments_count") val commentsCount: Int? = 0,
    @SerialName("view_count") val viewCount: Int? = 0,
    @SerialName("published_at") val publishedAt: String? = null,
    @SerialName("body_markdown") val bodyMarkdown: String = ""
)

@Serializable
data class ContentSessionDto(
    @SerialName("session_token") val sessionTokenSnake: String? = null,
    val sessionToken: String? = null,
    @SerialName("content_key") val contentKeySnake: String? = null,
    val contentKey: String? = null
) {
    val resolvedSessionToken: String? get() = sessionToken ?: sessionTokenSnake
    val resolvedContentKey: String? get() = contentKey ?: contentKeySnake
}

@Serializable
data class CipherBlockDto(
    val iv: String? = null,
    val ct: String? = null
)

@Serializable
data class LessonContentItemDto(
    val id: Int = 0,
    val type: String? = null,
    val content: String? = null,
    @SerialName("content_cipher") val contentCipherSnake: CipherBlockDto? = null,
    val contentCipher: CipherBlockDto? = null
) {
    val resolvedCipher: CipherBlockDto? get() = contentCipher ?: contentCipherSnake
}

@Serializable
data class LessonContentDto(
    val id: Int = 0,
    val title: String = "",
    val content: String? = null,
    @SerialName("content_cipher") val contentCipherSnake: CipherBlockDto? = null,
    val contentCipher: CipherBlockDto? = null,
    @SerialName("content_items") val contentItemsSnake: List<LessonContentItemDto> = emptyList(),
    val contentItems: List<LessonContentItemDto> = emptyList()
) {
    val resolvedCipher: CipherBlockDto? get() = contentCipher ?: contentCipherSnake
    val resolvedItems: List<LessonContentItemDto>
        get() = contentItems.ifEmpty { contentItemsSnake }
}
