import 'dart:async';
import 'dart:convert';
import 'package:http/http.dart' as http;
import 'package:shared_preferences/shared_preferences.dart';
import '../models/api_models.dart';
import '../theme/app_theme.dart';

class LogameeService {
  LogameeService._();
  static final LogameeService instance = LogameeService._();

  final StreamController<void> _sessionExpiredController =
      StreamController<void>.broadcast();
  Stream<void> get onSessionExpired => _sessionExpiredController.stream;

  static const _kTokens = 'logamee_auth_tokens';
  static const _kUser = 'logamee_current_user';
  static const _kCachePrefix = 'logamee_cache_';
  static const _kReadingLater = 'logamee_reading_later';

  Future<AuthTokens?> getTokens() async {
    final prefs = await SharedPreferences.getInstance();
    final raw = prefs.getString(_kTokens);
    if (raw == null || raw.isEmpty) return null;
    try {
      return AuthTokens.fromJson(jsonDecode(raw) as Map<String, dynamic>);
    } catch (_) {
      return null;
    }
  }

  Future<void> saveTokens(AuthTokens tokens) async {
    final prefs = await SharedPreferences.getInstance();
    await prefs.setString(_kTokens, jsonEncode(tokens.toJson()));
  }

  Future<UserProfile?> getCachedUser() async {
    final prefs = await SharedPreferences.getInstance();
    final raw = prefs.getString(_kUser);
    if (raw == null || raw.isEmpty) return null;
    try {
      return UserProfile.fromJson(jsonDecode(raw) as Map<String, dynamic>);
    } catch (_) {
      return null;
    }
  }

  Future<String?> getRawCachedUserJson() async {
    final prefs = await SharedPreferences.getInstance();
    return prefs.getString(_kUser);
  }

  Future<void> clearSession() async {
    final prefs = await SharedPreferences.getInstance();
    await prefs.remove(_kTokens);
    await prefs.remove(_kUser);
  }

  Future<int> clearApiCache() async {
    final prefs = await SharedPreferences.getInstance();
    final keys =
        prefs.getKeys().where((k) => k.startsWith(_kCachePrefix)).toList();
    for (final k in keys) {
      await prefs.remove(k);
    }
    return keys.length;
  }

  Future<dynamic> _readCache(String key) async {
    final prefs = await SharedPreferences.getInstance();
    final raw = prefs.getString('$_kCachePrefix$key');
    if (raw == null || raw.isEmpty) return null;
    try {
      return jsonDecode(raw);
    } catch (_) {
      return null;
    }
  }

  Future<void> _writeCache(String key, dynamic value) async {
    final prefs = await SharedPreferences.getInstance();
    await prefs.setString('$_kCachePrefix$key', jsonEncode(value));
  }

  Future<dynamic> _request(
    String path, {
    String method = 'GET',
    Map<String, dynamic>? body,
    String? referer,
    String? cacheKey,
  }) async {
    final tokens = await getTokens();
    final headers = <String, String>{
      'Accept': 'application/json, */*',
      'Content-Type': 'application/json',
      'Referer': referer ?? '$kBaseWebUrl/',
      'User-Agent':
          'Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36',
    };
    if (tokens != null && tokens.accessToken.isNotEmpty) {
      headers['Authorization'] = 'Bearer ${tokens.accessToken}';
    }

    final uri = Uri.parse('$kApiBaseUrl$path');
    final http.Response res;
    if (method == 'POST') {
      res = await http
          .post(uri, headers: headers, body: jsonEncode(body ?? {}))
          .timeout(const Duration(seconds: 20));
    } else {
      res = await http
          .get(uri, headers: headers)
          .timeout(const Duration(seconds: 20));
    }

    if (res.statusCode == 401 &&
        tokens != null &&
        tokens.accessToken.isNotEmpty &&
        !path.endsWith('/auth/login')) {
      _sessionExpiredController.add(null);
    }

    if (res.statusCode < 200 || res.statusCode >= 300) {
      String msg = '请求失败 (${res.statusCode})';
      try {
        final decoded = jsonDecode(utf8.decode(res.bodyBytes));
        if (decoded is Map && decoded['detail'] is String) {
          msg = decoded['detail'] as String;
        } else if (decoded is Map && decoded['message'] is String) {
          msg = decoded['message'] as String;
        }
      } catch (_) {}
      throw Exception(msg);
    }

    final decoded = jsonDecode(utf8.decode(res.bodyBytes));
    if (cacheKey != null) {
      await _writeCache(cacheKey, decoded);
    }
    return decoded;
  }

  Future<UserProfile> login(String account, String password) async {
    final data = await _request(
      '/auth/login',
      method: 'POST',
      body: {'account': account, 'password': password},
      referer: '$kBaseWebUrl/login?redirect=%2F',
    );
    final tokens = AuthTokens.fromJson(data as Map<String, dynamic>);
    await saveTokens(tokens);
    return fetchProfile();
  }

  Future<UserProfile> fetchProfile() async {
    Map<String, dynamic> map;
    try {
      map = (await _request('/users/me/profile')) as Map<String, dynamic>;
    } catch (_) {
      map = (await _request('/auth/me')) as Map<String, dynamic>;
    }
    final prefs = await SharedPreferences.getInstance();
    await prefs.setString(_kUser, jsonEncode(map));
    return UserProfile.fromJson(map);
  }

  Future<List<CourseEnrollment>> getCachedMyCourses() async {
    final cached = await _readCache('my_courses');
    return _parseEnrollments(cached);
  }

  Future<List<CourseEnrollment>> fetchMyCourses() async {
    final data = await _request(
      '/course-enrollments/my-courses',
      referer: '$kBaseWebUrl/courses',
      cacheKey: 'my_courses',
    );
    return _parseEnrollments(data);
  }

  List<CourseEnrollment> _parseEnrollments(dynamic data) {
    final list = data is List
        ? data
        : (data is Map && data['items'] is List ? data['items'] as List : []);
    return list
        .whereType<Map<String, dynamic>>()
        .map(CourseEnrollment.fromJson)
        .toList();
  }

  Future<List<PublicCourse>> getCachedPublicCourses({required bool freeOnly}) async {
    final cached = await _readCache(freeOnly ? 'courses_free' : 'courses_paid');
    return _parsePublicCourses(cached);
  }

  Future<List<PublicCourse>> fetchPublicCourses({required bool freeOnly}) async {
    final path = freeOnly
        ? '/courses/public?type=digital&is_free=true&skip=0&limit=48'
        : '/courses/public?exclude_free_digital=true&skip=0&limit=24';
    final data = await _request(
      path,
      referer: freeOnly ? '$kBaseWebUrl/free-textbooks' : '$kBaseWebUrl/courses',
      cacheKey: freeOnly ? 'courses_free' : 'courses_paid',
    );
    return _parsePublicCourses(data);
  }

  List<PublicCourse> _parsePublicCourses(dynamic data) {
    final list = data is List
        ? data
        : (data is Map && data['items'] is List ? data['items'] as List : []);
    return list
        .whereType<Map<String, dynamic>>()
        .map(PublicCourse.fromJson)
        .toList();
  }

  Future<PublicCourse?> fetchCourseDetail(int courseId) async {
    try {
      final data = await _request(
        '/courses/$courseId',
        referer: '$kBaseWebUrl/course-intermediate/$courseId',
        cacheKey: 'course_$courseId',
      );
      if (data is Map<String, dynamic>) return PublicCourse.fromJson(data);
    } catch (_) {}
    return null;
  }

  Future<List<CourseChapter>> getCachedChapters(int courseId) async {
    final cached = await _readCache('course_${courseId}_chapters');
    return _parseChapters(cached);
  }

  Future<List<CourseChapter>> fetchChapters(int courseId) async {
    final data = await _request(
      '/courses/$courseId/chapters',
      referer: '$kBaseWebUrl/course-intermediate/$courseId',
      cacheKey: 'course_${courseId}_chapters',
    );
    return _parseChapters(data);
  }

  List<CourseChapter> _parseChapters(dynamic data) {
    final list = data is List
        ? data
        : (data is Map && data['items'] is List ? data['items'] as List : []);
    return list
        .whereType<Map<String, dynamic>>()
        .map(CourseChapter.fromJson)
        .toList();
  }

  Future<Set<int>> fetchCompletedLessonIds(int courseId) async {
    try {
      final data = await _request(
        '/course-enrollments/course/$courseId/completed-lessons',
        referer: '$kBaseWebUrl/course-intermediate/$courseId',
      );
      final list = data is List
          ? data
          : (data is Map
              ? (data['completed_lesson_ids'] ?? data['lesson_ids'] ?? [])
                  as List
              : []);
      return list.map((e) => parseInt(e)).where((id) => id > 0).toSet();
    } catch (_) {
      return {};
    }
  }

  Future<CourseEnrollment?> fetchEnrollmentByCourse(int courseId) async {
    try {
      final data = await _request(
        '/course-enrollments/by-course/$courseId',
        referer: '$kBaseWebUrl/course-intermediate/$courseId',
      );
      if (data is Map<String, dynamic>) return CourseEnrollment.fromJson(data);
    } catch (_) {}
    return null;
  }

  Future<List<QaQuestion>> getCachedQa(String sortBy, {int? courseId}) async {
    final key = courseId != null ? 'qa_c${courseId}_$sortBy' : 'qa_all_$sortBy';
    final cached = await _readCache(key);
    return _parseQaList(cached);
  }

  Future<List<QaQuestion>> fetchQaQuestions(
    String sortBy, {
    int? courseId,
    int page = 1,
    int limit = 20,
  }) async {
    final cq = courseId != null ? '&course_id=$courseId' : '';
    final key = courseId != null ? 'qa_c${courseId}_$sortBy' : 'qa_all_$sortBy';
    final data = await _request(
      '/qa/questions?page=$page&limit=$limit&sort_by=$sortBy$cq',
      referer: '$kBaseWebUrl/qa',
      cacheKey: page == 1 ? key : null,
    );
    return _parseQaList(data);
  }

  List<QaQuestion> _parseQaList(dynamic data) {
    final list = data is List
        ? data
        : (data is Map
            ? (data['items'] ?? data['questions'] ?? []) as List
            : []);
    return list
        .whereType<Map<String, dynamic>>()
        .map(QaQuestion.fromJson)
        .toList();
  }

  Future<QaQuestion> fetchQaDetail(int questionId) async {
    final data = await _request(
      '/qa/questions/$questionId',
      referer: '$kBaseWebUrl/qa/$questionId',
    );
    return QaQuestion.fromJson(data as Map<String, dynamic>);
  }

  Future<List<QaComment>> fetchQaComments(int questionId) async {
    try {
      final data = await _request(
        '/qa/$questionId/comments',
        referer: '$kBaseWebUrl/qa/$questionId',
      );
      final list = data is List
          ? data
          : (data is Map
              ? (data['items'] ?? data['comments'] ?? []) as List
              : []);
      return list
          .whereType<Map<String, dynamic>>()
          .map(QaComment.fromJson)
          .toList();
    } catch (_) {
      return [];
    }
  }

  Future<List<BlogPost>> getCachedBlogs() async {
    final cached = await _readCache('blog_posts');
    return _parseBlogs(cached);
  }

  Future<List<BlogPost>> fetchBlogPosts({int page = 1, int limit = 30}) async {
    final data = await _request(
      '/blog/posts?page=$page&limit=$limit',
      referer: '$kBaseWebUrl/blog',
      cacheKey: page == 1 ? 'blog_posts' : null,
    );
    return _parseBlogs(data);
  }

  List<BlogPost> _parseBlogs(dynamic data) {
    final list = data is List
        ? data
        : (data is Map ? (data['items'] ?? data['posts'] ?? []) as List : []);
    return list
        .whereType<Map<String, dynamic>>()
        .map(BlogPost.fromJson)
        .toList();
  }

  Future<BlogPost> fetchBlogBySlug(String slug) async {
    final data = await _request(
      '/blog/posts/by-slug/${Uri.encodeComponent(slug)}',
      referer: '$kBaseWebUrl/blog/$slug',
    );
    return BlogPost.fromJson(data as Map<String, dynamic>);
  }

  Future<List<ReadingLaterItem>> getReadingLaterList() async {
    final prefs = await SharedPreferences.getInstance();
    final raw = prefs.getString(_kReadingLater);
    if (raw == null || raw.isEmpty) return [];
    try {
      final list = jsonDecode(raw) as List;
      return list
          .whereType<Map<String, dynamic>>()
          .map(ReadingLaterItem.fromJson)
          .toList();
    } catch (_) {
      return [];
    }
  }

  Future<List<ReadingLaterItem>> toggleReadingLater(
      ReadingLaterItem item) async {
    final list = await getReadingLaterList();
    final idx = list.indexWhere(
      (e) => e.courseId == item.courseId && e.lessonId == item.lessonId,
    );
    if (idx >= 0) {
      list.removeAt(idx);
    } else {
      list.insert(0, item);
    }
    final prefs = await SharedPreferences.getInstance();
    await prefs.setString(
      _kReadingLater,
      jsonEncode(list.map((e) => e.toJson()).toList()),
    );
    return list;
  }
}
