import 'package:flutter/material.dart';
import '../models/api_models.dart';
import '../services/logamee_service.dart';
import '../theme/app_theme.dart';
import 'course_directory_screen.dart';
import 'web_reader_screen.dart';

class CoursesScreen extends StatefulWidget {
  final bool isLoggedIn;
  const CoursesScreen({super.key, required this.isLoggedIn});

  @override
  State<CoursesScreen> createState() => _CoursesScreenState();
}

class _CoursesScreenState extends State<CoursesScreen> {
  int _tabIndex = 0; // 0: 我的教材, 1: 多模态教材, 2: 免费教材
  List<CourseEnrollment> _myCourses = [];
  List<PublicCourse> _paidCourses = [];
  List<PublicCourse> _freeCourses = [];
  bool _loading = true;

  @override
  void initState() {
    super.initState();
    _tabIndex = widget.isLoggedIn ? 0 : 1;
    _loadData(fromCacheFirst: true);
  }

  Future<void> _loadData({bool fromCacheFirst = false}) async {
    final svc = LogameeService.instance;
    if (fromCacheFirst) {
      final cached = await Future.wait([
        widget.isLoggedIn
            ? svc.getCachedMyCourses()
            : Future.value(<CourseEnrollment>[]),
        svc.getCachedPublicCourses(freeOnly: false),
        svc.getCachedPublicCourses(freeOnly: true),
      ]);
      if (mounted) {
        setState(() {
          _myCourses = cached[0] as List<CourseEnrollment>;
          _paidCourses = cached[1] as List<PublicCourse>;
          _freeCourses = cached[2] as List<PublicCourse>;
        });
      }
    }

    try {
      final fresh = await Future.wait([
        widget.isLoggedIn
            ? svc.fetchMyCourses().catchError((_) => _myCourses)
            : Future.value(<CourseEnrollment>[]),
        svc.fetchPublicCourses(freeOnly: false).catchError((_) => _paidCourses),
        svc.fetchPublicCourses(freeOnly: true).catchError((_) => _freeCourses),
      ]);
      if (mounted) {
        setState(() {
          _myCourses = fresh[0] as List<CourseEnrollment>;
          _paidCourses = fresh[1] as List<PublicCourse>;
          _freeCourses = fresh[2] as List<PublicCourse>;
          _loading = false;
        });
      }
    } catch (_) {
      if (mounted) setState(() => _loading = false);
    }
  }

  CourseEnrollment? get _latestResume {
    for (final e in _myCourses) {
      if (e.lastStudiedLessonId != null && e.course != null) return e;
    }
    return null;
  }

  void _openDirectory(int courseId, String title) {
    Navigator.of(context).push(
      MaterialPageRoute(
        builder: (_) => CourseDirectoryScreen(courseId: courseId, title: title),
      ),
    );
  }

  void _openWeb(String url, String title, {bool isCourseLearning = false}) {
    Navigator.of(context).push(
      MaterialPageRoute(
        builder: (_) => WebReaderScreen(
          url: url,
          title: title,
          isCourseLearning: isCourseLearning,
        ),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final resume = _latestResume;
    return Scaffold(
      appBar: AppBar(
        title: Row(
          children: [
            ClipRRect(
              borderRadius: BorderRadius.circular(6),
              child: Image.asset('assets/logo.png', width: 26, height: 26),
            ),
            const SizedBox(width: 10),
            const Text(
              '逻辑帧',
              style: TextStyle(
                color: AppColors.brandBlueDeep,
                fontWeight: FontWeight.w700,
              ),
            ),
          ],
        ),
        actions: [
          IconButton(
            tooltip: '通知中心',
            icon: const Icon(Icons.notifications_outlined),
            onPressed: () => _openWeb('$kBaseWebUrl/notifications', '通知中心'),
          ),
        ],
      ),
      body: Column(
        children: [
          if (resume != null)
            Padding(
              padding: const EdgeInsets.fromLTRB(16, 12, 16, 0),
              child: InkWell(
                borderRadius: BorderRadius.circular(14),
                onTap: () => _openWeb(
                  '$kBaseWebUrl/course-learning/${resume.courseId}/${resume.lastStudiedLessonId}?via=catalog',
                  resume.course?.title ?? '继续学习',
                  isCourseLearning: true,
                ),
                child: Container(
                  padding: const EdgeInsets.all(14),
                  decoration: BoxDecoration(
                    color: AppColors.brandBlue,
                    borderRadius: BorderRadius.circular(14),
                  ),
                  child: Row(
                    children: [
                      Expanded(
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            const Text(
                              '继续学习',
                              style: TextStyle(
                                color: Color(0xFFCBD5E1),
                                fontSize: 11,
                                fontWeight: FontWeight.w600,
                              ),
                            ),
                            const SizedBox(height: 2),
                            Text(
                              resume.course?.title ?? '',
                              maxLines: 1,
                              overflow: TextOverflow.ellipsis,
                              style: const TextStyle(
                                color: Colors.white,
                                fontSize: 15,
                                fontWeight: FontWeight.w700,
                              ),
                            ),
                            const SizedBox(height: 2),
                            Text(
                              resume.lastHeading ?? '点击回到上次阅读进度',
                              maxLines: 1,
                              overflow: TextOverflow.ellipsis,
                              style: const TextStyle(
                                color: Color(0xFFE2E8F0),
                                fontSize: 12,
                              ),
                            ),
                          ],
                        ),
                      ),
                      const SizedBox(width: 12),
                      Container(
                        width: 36,
                        height: 36,
                        decoration: BoxDecoration(
                          color: Colors.white.withValues(alpha: 0.2),
                          shape: BoxShape.circle,
                        ),
                        child: const Icon(Icons.play_arrow, color: Colors.white),
                      ),
                    ],
                  ),
                ),
              ),
            ),
          Padding(
            padding: const EdgeInsets.fromLTRB(16, 12, 16, 8),
            child: Container(
              padding: const EdgeInsets.all(4),
              decoration: BoxDecoration(
                color: AppColors.brandBlueSoft,
                borderRadius: BorderRadius.circular(12),
              ),
              child: Row(
                children: [
                  _segBtn(0, '我的教材'),
                  _segBtn(1, '多模态教材'),
                  _segBtn(2, '免费教材'),
                ],
              ),
            ),
          ),
          Expanded(
            child: RefreshIndicator(
              color: AppColors.brandBlue,
              onRefresh: () => _loadData(fromCacheFirst: false),
              child: _buildList(),
            ),
          ),
        ],
      ),
    );
  }

  Widget _segBtn(int idx, String label) {
    final active = _tabIndex == idx;
    return Expanded(
      child: GestureDetector(
        onTap: () => setState(() => _tabIndex = idx),
        child: Container(
          padding: const EdgeInsets.symmetric(vertical: 8),
          decoration: BoxDecoration(
            color: active ? AppColors.surface : Colors.transparent,
            borderRadius: BorderRadius.circular(9),
          ),
          alignment: Alignment.center,
          child: Text(
            label,
            style: TextStyle(
              fontSize: 13,
              fontWeight: FontWeight.w600,
              color: active ? AppColors.brandBlue : AppColors.muted,
            ),
          ),
        ),
      ),
    );
  }

  Widget _buildList() {
    if (_loading &&
        _myCourses.isEmpty &&
        _paidCourses.isEmpty &&
        _freeCourses.isEmpty) {
      return const Center(child: CircularProgressIndicator());
    }
    if (_tabIndex == 0) {
      if (_myCourses.isEmpty) {
        return ListView(
          children: [
            const SizedBox(height: 80),
            Center(
              child: Text(
                widget.isLoggedIn ? '暂无已加入的教材' : '登录后查看「我的教材」',
                style: const TextStyle(color: AppColors.muted),
              ),
            ),
          ],
        );
      }
      return ListView.separated(
        padding: const EdgeInsets.fromLTRB(16, 6, 16, 20),
        itemCount: _myCourses.length,
        separatorBuilder: (_, __) => const SizedBox(height: 12),
        itemBuilder: (_, i) => _buildEnrollmentCard(_myCourses[i]),
      );
    }

    final list = _tabIndex == 1 ? _paidCourses : _freeCourses;
    if (list.isEmpty) {
      return ListView(
        children: const [
          SizedBox(height: 80),
          Center(
            child: Text('暂无教材数据，下拉刷新重试', style: TextStyle(color: AppColors.muted)),
          ),
        ],
      );
    }
    return ListView.separated(
      padding: const EdgeInsets.fromLTRB(16, 6, 16, 20),
      itemCount: list.length,
      separatorBuilder: (_, __) => const SizedBox(height: 12),
      itemBuilder: (_, i) => _buildPublicCard(list[i]),
    );
  }

  Widget _buildEnrollmentCard(CourseEnrollment item) {
    final c = item.course;
    if (c == null) return const SizedBox.shrink();
    final pct = item.progress.clamp(0, 100).round();
    return InkWell(
      borderRadius: BorderRadius.circular(14),
      onTap: () => _openDirectory(c.id, c.title),
      child: Container(
        padding: const EdgeInsets.all(12),
        decoration: BoxDecoration(
          color: AppColors.surface,
          borderRadius: BorderRadius.circular(14),
          border: Border.all(color: AppColors.border),
        ),
        child: Row(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            _coverImage(c.coverImage),
            const SizedBox(width: 12),
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    c.title,
                    maxLines: 2,
                    overflow: TextOverflow.ellipsis,
                    style: const TextStyle(
                      fontSize: 15,
                      fontWeight: FontWeight.w700,
                      color: AppColors.ink,
                    ),
                  ),
                  if (item.lastHeading != null) ...[
                    const SizedBox(height: 4),
                    Text(
                      '上次学到：${item.lastHeading}',
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                      style: const TextStyle(
                        fontSize: 12.5,
                        color: AppColors.muted,
                      ),
                    ),
                  ],
                  const SizedBox(height: 12),
                  Row(
                    children: [
                      Expanded(
                        child: ClipRRect(
                          borderRadius: BorderRadius.circular(3),
                          child: LinearProgressIndicator(
                            value: pct / 100.0,
                            minHeight: 6,
                            backgroundColor: AppColors.brandBlueSoft,
                            color: AppColors.accentTeal,
                          ),
                        ),
                      ),
                      const SizedBox(width: 8),
                      Text(
                        '$pct%',
                        style: const TextStyle(
                          fontSize: 12,
                          fontWeight: FontWeight.w600,
                          color: AppColors.accentTeal,
                        ),
                      ),
                    ],
                  ),
                ],
              ),
            ),
          ],
        ),
      ),
    );
  }

  Widget _buildPublicCard(PublicCourse item) {
    return InkWell(
      borderRadius: BorderRadius.circular(14),
      onTap: () => _openDirectory(item.id, item.title),
      child: Container(
        padding: const EdgeInsets.all(12),
        decoration: BoxDecoration(
          color: AppColors.surface,
          borderRadius: BorderRadius.circular(14),
          border: Border.all(color: AppColors.border),
        ),
        child: Row(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            _coverImage(item.coverImage),
            const SizedBox(width: 12),
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    item.title,
                    maxLines: 2,
                    overflow: TextOverflow.ellipsis,
                    style: const TextStyle(
                      fontSize: 15,
                      fontWeight: FontWeight.w700,
                      color: AppColors.ink,
                    ),
                  ),
                  if (item.subtitle != null && item.subtitle!.isNotEmpty) ...[
                    const SizedBox(height: 4),
                    Text(
                      item.subtitle!,
                      maxLines: 2,
                      overflow: TextOverflow.ellipsis,
                      style: const TextStyle(
                        fontSize: 12.5,
                        color: AppColors.muted,
                      ),
                    ),
                  ],
                  const SizedBox(height: 8),
                  Row(
                    children: [
                      Container(
                        padding: const EdgeInsets.symmetric(
                          horizontal: 8,
                          vertical: 3,
                        ),
                        decoration: BoxDecoration(
                          color: item.isFree
                              ? AppColors.accentTealSoft
                              : AppColors.brandBlueSoft,
                          borderRadius: BorderRadius.circular(6),
                        ),
                        child: Text(
                          item.isFree ? '免费教材' : '多模态教材',
                          style: TextStyle(
                            fontSize: 11,
                            fontWeight: FontWeight.w600,
                            color: item.isFree
                                ? AppColors.accentTeal
                                : AppColors.brandBlue,
                          ),
                        ),
                      ),
                      if (item.version != null) ...[
                        const SizedBox(width: 8),
                        Container(
                          padding: const EdgeInsets.symmetric(
                            horizontal: 6,
                            vertical: 2,
                          ),
                          decoration: BoxDecoration(
                            color: AppColors.background,
                            borderRadius: BorderRadius.circular(6),
                            border: Border.all(color: AppColors.border),
                          ),
                          child: Text(
                            item.version!,
                            style: const TextStyle(
                              fontSize: 11,
                              color: AppColors.muted,
                            ),
                          ),
                        ),
                      ],
                    ],
                  ),
                ],
              ),
            ),
          ],
        ),
      ),
    );
  }

  Widget _coverImage(String? url) {
    if (url == null) {
      return Container(
        width: 112,
        height: 68,
        decoration: BoxDecoration(
          color: AppColors.brandBlueSoft,
          borderRadius: BorderRadius.circular(10),
        ),
        child: const Icon(Icons.menu_book_outlined, color: AppColors.brandBlue),
      );
    }
    return ClipRRect(
      borderRadius: BorderRadius.circular(10),
      child: Image.network(
        url,
        width: 112,
        height: 68,
        fit: BoxFit.cover,
        errorBuilder: (_, __, ___) => Container(
          width: 112,
          height: 68,
          color: AppColors.brandBlueSoft,
          child: const Icon(Icons.menu_book_outlined, color: AppColors.brandBlue),
        ),
      ),
    );
  }
}
