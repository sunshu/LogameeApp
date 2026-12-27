import 'package:flutter/material.dart';
import '../models/api_models.dart';
import '../services/logamee_service.dart';
import '../theme/app_theme.dart';
import 'qa_screens.dart';
import 'web_reader_screen.dart';

class CourseDirectoryScreen extends StatefulWidget {
  final int courseId;
  final String title;

  const CourseDirectoryScreen({
    super.key,
    required this.courseId,
    required this.title,
  });

  @override
  State<CourseDirectoryScreen> createState() => _CourseDirectoryScreenState();
}

class _CourseDirectoryScreenState extends State<CourseDirectoryScreen> {
  PublicCourse? _course;
  List<CourseChapter> _chapters = [];
  Set<int> _completedIds = {};
  CourseEnrollment? _enrollment;
  List<QaQuestion> _qaList = [];
  Set<int> _savedLessonIds = {};
  final Set<int> _expandedChapterIds = {};
  int _tab = 0; // 0: chapters, 1: qa
  bool _loading = true;

  @override
  void initState() {
    super.initState();
    _loadAll();
  }

  Future<void> _loadAll() async {
    final svc = LogameeService.instance;
    final cached = await svc.getCachedChapters(widget.courseId);
    final saved = await svc.getReadingLaterList();
    if (mounted) {
      setState(() {
        if (cached.isNotEmpty) {
          _chapters = cached;
          _expandedChapterIds.add(cached.first.id);
        }
        _savedLessonIds = saved
            .where((e) => e.courseId == widget.courseId)
            .map((e) => e.lessonId)
            .toSet();
      });
    }

    try {
      final results = await Future.wait([
        svc.fetchCourseDetail(widget.courseId),
        svc.fetchChapters(widget.courseId).catchError((_) => _chapters),
        svc.fetchCompletedLessonIds(widget.courseId),
        svc.fetchEnrollmentByCourse(widget.courseId),
        svc
            .fetchQaQuestions('latest', courseId: widget.courseId)
            .catchError((_) => <QaQuestion>[]),
      ]);
      if (mounted) {
        final chapters = results[1] as List<CourseChapter>;
        setState(() {
          _course = results[0] as PublicCourse?;
          _chapters = chapters;
          if (_expandedChapterIds.isEmpty && chapters.isNotEmpty) {
            _expandedChapterIds.add(chapters.first.id);
          }
          _completedIds = results[2] as Set<int>;
          _enrollment = results[3] as CourseEnrollment?;
          _qaList = results[4] as List<QaQuestion>;
          _loading = false;
        });
      }
    } catch (_) {
      if (mounted) setState(() => _loading = false);
    }
  }

  void _openLesson(int lessonId, String lessonTitle) {
    Navigator.of(context).push(
      MaterialPageRoute(
        builder: (_) => WebReaderScreen(
          url: '$kBaseWebUrl/course-learning/${widget.courseId}/$lessonId?via=catalog',
          title: lessonTitle,
          isCourseLearning: true,
        ),
      ),
    );
  }

  Future<void> _toggleBookmark(CourseLesson lesson) async {
    final updated = await LogameeService.instance.toggleReadingLater(
      ReadingLaterItem(
        courseId: widget.courseId,
        lessonId: lesson.id,
        courseTitle: _course?.title ?? widget.title,
        lessonTitle: lesson.title,
      ),
    );
    if (mounted) {
      setState(() {
        _savedLessonIds = updated
            .where((e) => e.courseId == widget.courseId)
            .map((e) => e.lessonId)
            .toSet();
      });
    }
  }

  @override
  Widget build(BuildContext context) {
    final totalLessons =
        _chapters.fold<int>(0, (sum, ch) => sum + ch.lessons.length);
    final completedCount = _completedIds.length;
    final progress = totalLessons > 0 ? completedCount / totalLessons : 0.0;
    final pct = (progress * 100).round();

    return Scaffold(
      appBar: AppBar(title: Text(_course?.title ?? widget.title)),
      body: ListView(
        padding: const EdgeInsets.all(16),
        children: [
          Container(
            padding: const EdgeInsets.all(16),
            decoration: BoxDecoration(
              color: AppColors.surface,
              borderRadius: BorderRadius.circular(16),
              border: Border.all(color: AppColors.border),
            ),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  _course?.title ?? widget.title,
                  style: const TextStyle(
                    fontSize: 18,
                    fontWeight: FontWeight.w700,
                    color: AppColors.ink,
                  ),
                ),
                if (_course?.subtitle != null &&
                    _course!.subtitle!.isNotEmpty) ...[
                  const SizedBox(height: 6),
                  Text(
                    _course!.subtitle!,
                    style: const TextStyle(
                      fontSize: 13,
                      color: AppColors.muted,
                    ),
                  ),
                ],
                const SizedBox(height: 14),
                Row(
                  mainAxisAlignment: MainAxisAlignment.spaceBetween,
                  children: [
                    Text(
                      '共 ${_chapters.length} 章 · $totalLessons 节',
                      style: const TextStyle(
                        fontSize: 12.5,
                        color: AppColors.muted,
                      ),
                    ),
                    Text(
                      '已学 $completedCount/$totalLessons ($pct%)',
                      style: const TextStyle(
                        fontSize: 12.5,
                        fontWeight: FontWeight.w600,
                        color: AppColors.accentTeal,
                      ),
                    ),
                  ],
                ),
                const SizedBox(height: 8),
                ClipRRect(
                  borderRadius: BorderRadius.circular(4),
                  child: LinearProgressIndicator(
                    value: progress,
                    minHeight: 7,
                    backgroundColor: AppColors.brandBlueSoft,
                    color: AppColors.accentTeal,
                  ),
                ),
                if (_enrollment?.lastStudiedLessonId != null) ...[
                  const SizedBox(height: 14),
                  SizedBox(
                    width: double.infinity,
                    child: FilledButton.icon(
                      style: FilledButton.styleFrom(
                        backgroundColor: AppColors.brandBlue,
                        shape: RoundedRectangleBorder(
                          borderRadius: BorderRadius.circular(12),
                        ),
                      ),
                      onPressed: () => _openLesson(
                        _enrollment!.lastStudiedLessonId!,
                        _enrollment!.lastHeading ?? '继续学习',
                      ),
                      icon: const Icon(Icons.play_circle_outline, size: 18),
                      label: Text(
                        '继续阅读：${_enrollment!.lastHeading ?? '第 ${_enrollment!.lastStudiedLessonId} 节'}',
                        maxLines: 1,
                        overflow: TextOverflow.ellipsis,
                      ),
                    ),
                  ),
                ],
              ],
            ),
          ),
          const SizedBox(height: 14),
          Row(
            children: [
              _tabBtn(0, '章节目录 (${_chapters.length})'),
              const SizedBox(width: 10),
              _tabBtn(1, '本课问答 (${_qaList.length})'),
            ],
          ),
          const SizedBox(height: 12),
          if (_loading && _chapters.isEmpty)
            const Padding(
              padding: EdgeInsets.only(top: 40),
              child: Center(child: CircularProgressIndicator()),
            )
          else if (_tab == 0)
            ..._chapters.map(_buildChapterCard)
          else if (_qaList.isEmpty)
            const Padding(
              padding: EdgeInsets.symmetric(vertical: 40),
              child: Center(
                child: Text('本教材暂无问答', style: TextStyle(color: AppColors.muted)),
              ),
            )
          else
            ..._qaList.map(
              (q) => Card(
                margin: const EdgeInsets.only(bottom: 10),
                child: ListTile(
                  title: Text(
                    q.title,
                    style: const TextStyle(fontWeight: FontWeight.w600),
                  ),
                  subtitle: Text('${q.authorName} · ${q.createdAt}'),
                  onTap: () => Navigator.of(context).push(
                    MaterialPageRoute(
                      builder: (_) =>
                          QaDetailScreen(questionId: q.id, title: q.title),
                    ),
                  ),
                ),
              ),
            ),
        ],
      ),
    );
  }

  Widget _tabBtn(int idx, String label) {
    final active = _tab == idx;
    return Expanded(
      child: InkWell(
        borderRadius: BorderRadius.circular(10),
        onTap: () => setState(() => _tab = idx),
        child: Container(
          padding: const EdgeInsets.symmetric(vertical: 10),
          decoration: BoxDecoration(
            color: active ? AppColors.brandBlueSoft : AppColors.surface,
            borderRadius: BorderRadius.circular(10),
            border: Border.all(
              color: active ? AppColors.brandBlue : AppColors.border,
            ),
          ),
          alignment: Alignment.center,
          child: Text(
            label,
            style: TextStyle(
              fontSize: 13.5,
              fontWeight: FontWeight.w600,
              color: active ? AppColors.brandBlue : AppColors.muted,
            ),
          ),
        ),
      ),
    );
  }

  Widget _buildChapterCard(CourseChapter chapter) {
    final isOpen = _expandedChapterIds.contains(chapter.id);
    return Container(
      margin: const EdgeInsets.only(bottom: 10),
      decoration: BoxDecoration(
        color: AppColors.surface,
        borderRadius: BorderRadius.circular(14),
        border: Border.all(color: AppColors.border),
      ),
      child: Column(
        children: [
          ListTile(
            title: Text(
              chapter.title,
              style: const TextStyle(
                fontSize: 15,
                fontWeight: FontWeight.w700,
                color: AppColors.ink,
              ),
            ),
            subtitle: Text(
              '${chapter.lessons.length} 小节',
              style: const TextStyle(fontSize: 12, color: AppColors.muted),
            ),
            trailing: Icon(
              isOpen ? Icons.keyboard_arrow_up : Icons.keyboard_arrow_down,
              color: AppColors.muted,
            ),
            onTap: () => setState(() {
              if (isOpen) {
                _expandedChapterIds.remove(chapter.id);
              } else {
                _expandedChapterIds.add(chapter.id);
              }
            }),
          ),
          if (isOpen)
            ...chapter.lessons.map((lesson) {
              final done = _completedIds.contains(lesson.id);
              final saved = _savedLessonIds.contains(lesson.id);
              return Column(
                children: [
                  const Divider(height: 1, color: AppColors.divider),
                  ListTile(
                    dense: true,
                    leading: Icon(
                      done ? Icons.check_circle : Icons.description_outlined,
                      size: 18,
                      color: done ? AppColors.accentTeal : AppColors.muted,
                    ),
                    title: Text(
                      lesson.title,
                      style: TextStyle(
                        fontSize: 14,
                        color: done ? AppColors.inkSecondary : AppColors.ink,
                      ),
                    ),
                    trailing: IconButton(
                      icon: Icon(
                        saved ? Icons.bookmark : Icons.bookmark_border,
                        size: 19,
                        color: saved ? AppColors.brandBlue : AppColors.muted,
                      ),
                      onPressed: () => _toggleBookmark(lesson),
                    ),
                    onTap: () => _openLesson(lesson.id, lesson.title),
                  ),
                ],
              );
            }),
        ],
      ),
    );
  }
}
