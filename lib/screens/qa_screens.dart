import 'package:flutter/material.dart';
import '../models/api_models.dart';
import '../services/logamee_service.dart';
import '../theme/app_theme.dart';
import '../widgets/markdown_view.dart';

class QaListScreen extends StatefulWidget {
  const QaListScreen({super.key});

  @override
  State<QaListScreen> createState() => _QaListScreenState();
}

class _QaListScreenState extends State<QaListScreen> {
  String _sortBy = 'latest';
  List<QaQuestion> _items = [];
  bool _loading = true;

  @override
  void initState() {
    super.initState();
    _load(fromCache: true);
  }

  Future<void> _load({bool fromCache = false}) async {
    final svc = LogameeService.instance;
    if (fromCache) {
      final cached = await svc.getCachedQa(_sortBy);
      if (mounted && cached.isNotEmpty) {
        setState(() => _items = cached);
      }
    }
    try {
      final data = await svc.fetchQaQuestions(_sortBy);
      if (mounted) {
        setState(() {
          _items = data;
          _loading = false;
        });
      }
    } catch (_) {
      if (mounted) setState(() => _loading = false);
    }
  }

  void _changeSort(String value) {
    if (_sortBy == value) return;
    setState(() {
      _sortBy = value;
      _loading = true;
    });
    _load(fromCache: true);
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(
        title: const Text('问答社区'),
        actions: [
          Padding(
            padding: const EdgeInsets.only(right: 12),
            child: Row(
              children: [
                _sortChip('latest', '最新'),
                const SizedBox(width: 6),
                _sortChip('hot', '热门'),
              ],
            ),
          ),
        ],
      ),
      body: RefreshIndicator(
        color: AppColors.brandBlue,
        onRefresh: () => _load(fromCache: false),
        child: _loading && _items.isEmpty
            ? const Center(child: CircularProgressIndicator())
            : _items.isEmpty
                ? ListView(
                    children: const [
                      SizedBox(height: 80),
                      Center(
                        child: Text(
                          '暂无问答帖子',
                          style: TextStyle(color: AppColors.muted),
                        ),
                      ),
                    ],
                  )
                : ListView.separated(
                    padding: const EdgeInsets.all(16),
                    itemCount: _items.length,
                    separatorBuilder: (_, __) => const SizedBox(height: 12),
                    itemBuilder: (_, i) {
                      final q = _items[i];
                      return InkWell(
                        borderRadius: BorderRadius.circular(14),
                        onTap: () => Navigator.of(context).push(
                          MaterialPageRoute(
                            builder: (_) => QaDetailScreen(
                              questionId: q.id,
                              title: q.title,
                            ),
                          ),
                        ),
                        child: Container(
                          padding: const EdgeInsets.all(14),
                          decoration: BoxDecoration(
                            color: AppColors.surface,
                            borderRadius: BorderRadius.circular(14),
                            border: Border.all(color: AppColors.border),
                          ),
                          child: Column(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            children: [
                              Row(
                                crossAxisAlignment: CrossAxisAlignment.start,
                                children: [
                                  Expanded(
                                    child: Text(
                                      q.title,
                                      maxLines: 2,
                                      overflow: TextOverflow.ellipsis,
                                      style: const TextStyle(
                                        fontSize: 15.5,
                                        fontWeight: FontWeight.w700,
                                        color: AppColors.ink,
                                      ),
                                    ),
                                  ),
                                  if (q.isResolved) ...[
                                    const SizedBox(width: 8),
                                    Container(
                                      padding: const EdgeInsets.symmetric(
                                        horizontal: 7,
                                        vertical: 2,
                                      ),
                                      decoration: BoxDecoration(
                                        color: AppColors.successSoft,
                                        borderRadius: BorderRadius.circular(6),
                                      ),
                                      child: const Text(
                                        '已解决',
                                        style: TextStyle(
                                          fontSize: 11,
                                          fontWeight: FontWeight.w600,
                                          color: AppColors.success,
                                        ),
                                      ),
                                    ),
                                  ],
                                ],
                              ),
                              if (q.courseTitle != null &&
                                  q.courseTitle!.isNotEmpty) ...[
                                const SizedBox(height: 8),
                                Container(
                                  padding: const EdgeInsets.symmetric(
                                    horizontal: 8,
                                    vertical: 2,
                                  ),
                                  decoration: BoxDecoration(
                                    color: AppColors.brandBlueSoft,
                                    borderRadius: BorderRadius.circular(6),
                                  ),
                                  child: Text(
                                    q.courseTitle!,
                                    style: const TextStyle(
                                      fontSize: 11.5,
                                      color: AppColors.brandBlue,
                                    ),
                                  ),
                                ),
                              ],
                              const SizedBox(height: 10),
                              Row(
                                mainAxisAlignment:
                                    MainAxisAlignment.spaceBetween,
                                children: [
                                  Text(
                                    '${q.authorName} · ${q.createdAt}',
                                    style: const TextStyle(
                                      fontSize: 12,
                                      color: AppColors.muted,
                                    ),
                                  ),
                                  Row(
                                    children: [
                                      const Icon(
                                        Icons.chat_bubble_outline,
                                        size: 13,
                                        color: AppColors.muted,
                                      ),
                                      const SizedBox(width: 4),
                                      Text(
                                        '${q.replyCount}',
                                        style: const TextStyle(
                                          fontSize: 12,
                                          color: AppColors.muted,
                                        ),
                                      ),
                                    ],
                                  ),
                                ],
                              ),
                            ],
                          ),
                        ),
                      );
                    },
                  ),
      ),
    );
  }

  Widget _sortChip(String key, String label) {
    final active = _sortBy == key;
    return GestureDetector(
      onTap: () => _changeSort(key),
      child: Container(
        padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 5),
        decoration: BoxDecoration(
          color: active ? AppColors.brandBlueSoft : AppColors.background,
          borderRadius: BorderRadius.circular(16),
        ),
        child: Text(
          label,
          style: TextStyle(
            fontSize: 12.5,
            fontWeight: FontWeight.w600,
            color: active ? AppColors.brandBlue : AppColors.muted,
          ),
        ),
      ),
    );
  }
}

class QaDetailScreen extends StatefulWidget {
  final int questionId;
  final String title;

  const QaDetailScreen({
    super.key,
    required this.questionId,
    required this.title,
  });

  @override
  State<QaDetailScreen> createState() => _QaDetailScreenState();
}

class _QaDetailScreenState extends State<QaDetailScreen> {
  QaQuestion? _question;
  List<QaComment> _comments = [];
  bool _loading = true;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    try {
      final results = await Future.wait([
        LogameeService.instance.fetchQaDetail(widget.questionId),
        LogameeService.instance.fetchQaComments(widget.questionId),
      ]);
      if (mounted) {
        setState(() {
          _question = results[0] as QaQuestion;
          _comments = results[1] as List<QaComment>;
          _loading = false;
        });
      }
    } catch (_) {
      if (mounted) setState(() => _loading = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('问题详情')),
      body: _loading && _question == null
          ? const Center(child: CircularProgressIndicator())
          : ListView(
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
                        _question?.title ?? widget.title,
                        style: const TextStyle(
                          fontSize: 19,
                          fontWeight: FontWeight.w700,
                          color: AppColors.ink,
                        ),
                      ),
                      const SizedBox(height: 6),
                      Text(
                        '${_question?.authorName ?? ''} · ${_question?.createdAt ?? ''}',
                        style: const TextStyle(
                          fontSize: 12,
                          color: AppColors.muted,
                        ),
                      ),
                      const Divider(height: 24, color: AppColors.divider),
                      MarkdownView(content: _question?.content ?? ''),
                    ],
                  ),
                ),
                const SizedBox(height: 18),
                Text(
                  '回复 (${_comments.length})',
                  style: const TextStyle(
                    fontSize: 15,
                    fontWeight: FontWeight.w700,
                    color: AppColors.ink,
                  ),
                ),
                const SizedBox(height: 10),
                if (_comments.isEmpty)
                  const Padding(
                    padding: EdgeInsets.symmetric(vertical: 24),
                    child: Center(
                      child: Text(
                        '暂无回复',
                        style: TextStyle(color: AppColors.muted),
                      ),
                    ),
                  )
                else
                  ..._comments.map(
                    (c) => Container(
                      margin: const EdgeInsets.only(bottom: 10),
                      padding: const EdgeInsets.all(14),
                      decoration: BoxDecoration(
                        color: AppColors.surface,
                        borderRadius: BorderRadius.circular(14),
                        border: Border.all(color: AppColors.border),
                      ),
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Row(
                            mainAxisAlignment: MainAxisAlignment.spaceBetween,
                            children: [
                              Text(
                                c.authorName,
                                style: const TextStyle(
                                  fontSize: 13.5,
                                  fontWeight: FontWeight.w600,
                                  color: AppColors.brandBlue,
                                ),
                              ),
                              Text(
                                c.createdAt,
                                style: const TextStyle(
                                  fontSize: 12,
                                  color: AppColors.muted,
                                ),
                              ),
                            ],
                          ),
                          const SizedBox(height: 8),
                          MarkdownView(content: c.content),
                        ],
                      ),
                    ),
                  ),
              ],
            ),
    );
  }
}
