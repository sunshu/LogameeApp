import 'dart:convert';
import '../theme/app_theme.dart';

String? resolveAbsoluteUrl(String? raw) {
  if (raw == null) return null;
  final trimmed = raw.trim();
  if (trimmed.isEmpty) return null;
  if (trimmed.startsWith('http://') || trimmed.startsWith('https://')) {
    return trimmed;
  }
  if (trimmed.startsWith('//')) return 'https:$trimmed';
  return trimmed.startsWith('/') ? '$kBaseWebUrl$trimmed' : '$kBaseWebUrl/$trimmed';
}

bool parseBoolFlag(dynamic value) {
  if (value is bool) return value;
  if (value is num) return value == 1;
  if (value is String) return value == '1' || value.toLowerCase() == 'true';
  return false;
}

int parseInt(dynamic value, [int fallback = 0]) {
  if (value is int) return value;
  if (value is num) return value.toInt();
  if (value is String) return int.tryParse(value) ?? fallback;
  return fallback;
}

double parseDouble(dynamic value, [double fallback = 0]) {
  if (value is double) return value;
  if (value is num) return value.toDouble();
  if (value is String) return double.tryParse(value) ?? fallback;
  return fallback;
}

String? formatVersion(String? raw) {
  if (raw == null) return null;
  final t = raw.trim();
  if (t.isEmpty) return null;
  return (t.startsWith('v') || t.startsWith('V')) ? t : 'v$t';
}

String? extractAnchorHeading(dynamic anchor) {
  if (anchor == null) return null;
  if (anchor is Map) {
    final h = anchor['headingId'] ?? anchor['heading_id'];
    return h is String && h.trim().isNotEmpty ? h.trim() : null;
  }
  if (anchor is String) {
    final t = anchor.trim();
    if (t.isEmpty) return null;
    try {
      final decoded = jsonDecode(t);
      if (decoded is Map) {
        final h = decoded['headingId'] ?? decoded['heading_id'];
        return h is String && h.trim().isNotEmpty ? h.trim() : null;
      }
    } catch (_) {
      return t;
    }
  }
  return null;
}

String cleanQaContent(String? raw) {
  if (raw == null || raw.isEmpty) return '';
  return raw
      .split('<<<LF_QA_FIELDS_SEP_v1>>>')
      .map((s) => s.trim())
      .where((s) => s.isNotEmpty)
      .join('\n\n');
}

String formatShortDate(String? iso) {
  if (iso == null || iso.isEmpty) return '';
  final dt = DateTime.tryParse(iso);
  if (dt == null) return iso.length >= 10 ? iso.substring(0, 10) : iso;
  final y = dt.year.toString().padLeft(4, '0');
  final m = dt.month.toString().padLeft(2, '0');
  final d = dt.day.toString().padLeft(2, '0');
  return '$y-$m-$d';
}

class AuthTokens {
  final String accessToken;
  final String refreshToken;
  final String tokenType;

  AuthTokens({
    required this.accessToken,
    this.refreshToken = '',
    this.tokenType = 'bearer',
  });

  factory AuthTokens.fromJson(Map<String, dynamic> json) => AuthTokens(
        accessToken: (json['access_token'] ?? '').toString(),
        refreshToken: (json['refresh_token'] ?? '').toString(),
        tokenType: (json['token_type'] ?? 'bearer').toString(),
      );

  Map<String, dynamic> toJson() => {
        'access_token': accessToken,
        'refresh_token': refreshToken,
        'token_type': tokenType,
      };
}

class UserProfile {
  final int id;
  final String displayName;
  final String roleLabel;
  final int level;
  final int totalExp;
  final Map<String, dynamic> rawJson;

  UserProfile({
    required this.id,
    required this.displayName,
    required this.roleLabel,
    required this.level,
    required this.totalExp,
    required this.rawJson,
  });

  factory UserProfile.fromJson(Map<String, dynamic> json) {
    final dynamic role = json['role'];
    String roleText = '学习者';
    if (role is String && role.isNotEmpty) {
      roleText = role;
    } else if (role is Map) {
      roleText = (role['description'] ?? role['name'] ?? '学习者').toString();
    }
    final name = (json['nickname'] ?? json['name'] ?? json['username'] ?? '逻辑帧用户')
        .toString();
    return UserProfile(
      id: parseInt(json['id']),
      displayName: name,
      roleLabel: roleText,
      level: parseInt(json['level'], 1),
      totalExp: parseInt(json['total_exp']),
      rawJson: json,
    );
  }
}

class EnrolledCourseSummary {
  final int id;
  final String title;
  final String? coverImage;
  final String? version;

  EnrolledCourseSummary({
    required this.id,
    required this.title,
    this.coverImage,
    this.version,
  });

  factory EnrolledCourseSummary.fromJson(Map<String, dynamic> json) =>
      EnrolledCourseSummary(
        id: parseInt(json['id']),
        title: (json['title'] ?? '').toString(),
        coverImage: resolveAbsoluteUrl(
          (json['coverImage'] ?? json['cover_image'])?.toString(),
        ),
        version: formatVersion(
          (json['promotionDisplayVersion'] ?? json['promotion_display_version'])
              ?.toString(),
        ),
      );
}

class CourseEnrollment {
  final int id;
  final int courseId;
  final double progress;
  final bool isCompleted;
  final int? lastStudiedLessonId;
  final String? lastHeading;
  final EnrolledCourseSummary? course;

  CourseEnrollment({
    required this.id,
    required this.courseId,
    required this.progress,
    required this.isCompleted,
    this.lastStudiedLessonId,
    this.lastHeading,
    this.course,
  });

  factory CourseEnrollment.fromJson(Map<String, dynamic> json) {
    final courseMap = json['course'] is Map<String, dynamic>
        ? EnrolledCourseSummary.fromJson(json['course'] as Map<String, dynamic>)
        : null;
    final rawLast = json['lastStudiedLessonId'] ?? json['last_studied_lesson_id'];
    return CourseEnrollment(
      id: parseInt(json['id']),
      courseId: parseInt(json['courseId'] ?? json['course_id'], courseMap?.id ?? 0),
      progress: parseDouble(json['progress'] ?? json['progress_percentage']),
      isCompleted: parseBoolFlag(json['isCompleted'] ?? json['is_completed']),
      lastStudiedLessonId: rawLast == null ? null : parseInt(rawLast),
      lastHeading: extractAnchorHeading(
        json['lastStudyAnchor'] ?? json['last_study_anchor'],
      ),
      course: courseMap,
    );
  }
}

class PublicCourse {
  final int id;
  final String title;
  final String? subtitle;
  final String? coverImage;
  final bool isFree;
  final String? version;

  PublicCourse({
    required this.id,
    required this.title,
    this.subtitle,
    this.coverImage,
    required this.isFree,
    this.version,
  });

  factory PublicCourse.fromJson(Map<String, dynamic> json) => PublicCourse(
        id: parseInt(json['id']),
        title: (json['title'] ?? '').toString(),
        subtitle: (json['subtitle'] ?? json['description'])?.toString(),
        coverImage: resolveAbsoluteUrl(
          (json['cover_image'] ?? json['coverImage'])?.toString(),
        ),
        isFree: parseBoolFlag(json['is_free'] ?? json['isFree']),
        version: formatVersion(json['promotion_display_version']?.toString()),
      );
}

class CourseLesson {
  final int id;
  final String title;

  CourseLesson({required this.id, required this.title});

  factory CourseLesson.fromJson(Map<String, dynamic> json) => CourseLesson(
        id: parseInt(json['id']),
        title: (json['title'] ?? '').toString(),
      );
}

class CourseChapter {
  final int id;
  final String title;
  final List<CourseLesson> lessons;

  CourseChapter({
    required this.id,
    required this.title,
    required this.lessons,
  });

  factory CourseChapter.fromJson(Map<String, dynamic> json) {
    final rawLessons = json['lessons'];
    final list = rawLessons is List
        ? rawLessons
            .whereType<Map<String, dynamic>>()
            .map(CourseLesson.fromJson)
            .toList()
        : <CourseLesson>[];
    return CourseChapter(
      id: parseInt(json['id']),
      title: (json['title'] ?? '').toString(),
      lessons: list,
    );
  }
}

String extractAuthorName(dynamic author) {
  if (author is Map) {
    final n = author['nickname'] ?? author['name'] ?? author['username'];
    if (n != null && n.toString().trim().isNotEmpty) return n.toString().trim();
  }
  return '匿名用户';
}

class QaQuestion {
  final int id;
  final String title;
  final String content;
  final String authorName;
  final String createdAt;
  final int replyCount;
  final bool isResolved;
  final String? courseTitle;

  QaQuestion({
    required this.id,
    required this.title,
    required this.content,
    required this.authorName,
    required this.createdAt,
    required this.replyCount,
    required this.isResolved,
    this.courseTitle,
  });

  factory QaQuestion.fromJson(Map<String, dynamic> json) => QaQuestion(
        id: parseInt(json['id']),
        title: (json['title'] ?? '').toString(),
        content: cleanQaContent(json['content']?.toString()),
        authorName: extractAuthorName(json['author']),
        createdAt: formatShortDate(json['created_at']?.toString()),
        replyCount: parseInt(json['comment_count'] ?? json['answer_count']),
        isResolved: parseBoolFlag(json['is_resolved']),
        courseTitle: json['course_title']?.toString(),
      );
}

class QaComment {
  final int id;
  final String content;
  final String authorName;
  final String createdAt;

  QaComment({
    required this.id,
    required this.content,
    required this.authorName,
    required this.createdAt,
  });

  factory QaComment.fromJson(Map<String, dynamic> json) => QaComment(
        id: parseInt(json['id']),
        content: cleanQaContent(json['content']?.toString()),
        authorName: extractAuthorName(json['author']),
        createdAt: formatShortDate(json['created_at']?.toString()),
      );
}

class BlogPost {
  final int id;
  final String slug;
  final String title;
  final String? summary;
  final String bodyMarkdown;
  final String? coverImage;
  final String authorName;
  final String dateLabel;

  BlogPost({
    required this.id,
    required this.slug,
    required this.title,
    this.summary,
    required this.bodyMarkdown,
    this.coverImage,
    required this.authorName,
    required this.dateLabel,
  });

  factory BlogPost.fromJson(Map<String, dynamic> json) => BlogPost(
        id: parseInt(json['id']),
        slug: (json['slug'] ?? '').toString(),
        title: (json['title'] ?? '').toString(),
        summary: (json['summary'] ?? json['excerpt'])?.toString(),
        bodyMarkdown: (json['body_markdown'] ?? json['content'] ?? '').toString(),
        coverImage: resolveAbsoluteUrl(json['cover_image']?.toString()),
        authorName: extractAuthorName(json['author']),
        dateLabel: formatShortDate(
          (json['published_at'] ?? json['created_at'])?.toString(),
        ),
      );
}

class ReadingLaterItem {
  final int courseId;
  final int lessonId;
  final String courseTitle;
  final String lessonTitle;

  ReadingLaterItem({
    required this.courseId,
    required this.lessonId,
    required this.courseTitle,
    required this.lessonTitle,
  });

  factory ReadingLaterItem.fromJson(Map<String, dynamic> json) =>
      ReadingLaterItem(
        courseId: parseInt(json['courseId']),
        lessonId: parseInt(json['lessonId']),
        courseTitle: (json['courseTitle'] ?? '').toString(),
        lessonTitle: (json['lessonTitle'] ?? '').toString(),
      );

  Map<String, dynamic> toJson() => {
        'courseId': courseId,
        'lessonId': lessonId,
        'courseTitle': courseTitle,
        'lessonTitle': lessonTitle,
      };
}
