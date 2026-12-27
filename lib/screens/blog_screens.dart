import 'package:flutter/material.dart';
import '../models/api_models.dart';
import '../services/logamee_service.dart';
import '../theme/app_theme.dart';
import '../widgets/markdown_view.dart';

class BlogListScreen extends StatefulWidget {
  const BlogListScreen({super.key});

  @override
  State<BlogListScreen> createState() => _BlogListScreenState();
}

class _BlogListScreenState extends State<BlogListScreen> {
  List<BlogPost> _posts = [];
  bool _loading = true;

  @override
  void initState() {
    super.initState();
    _load(fromCache: true);
  }

  Future<void> _load({bool fromCache = false}) async {
    final svc = LogameeService.instance;
    if (fromCache) {
      final cached = await svc.getCachedBlogs();
      if (mounted && cached.isNotEmpty) {
        setState(() => _posts = cached);
      }
    }
    try {
      final data = await svc.fetchBlogPosts();
      if (mounted) {
        setState(() {
          _posts = data;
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
      appBar: AppBar(title: const Text('精选博客')),
      body: RefreshIndicator(
        color: AppColors.brandBlue,
        onRefresh: () => _load(fromCache: false),
        child: _loading && _posts.isEmpty
            ? const Center(child: CircularProgressIndicator())
            : _posts.isEmpty
                ? ListView(
                    children: const [
                      SizedBox(height: 80),
                      Center(
                        child: Text(
                          '暂无博客文章',
                          style: TextStyle(color: AppColors.muted),
                        ),
                      ),
                    ],
                  )
                : ListView.separated(
                    padding: const EdgeInsets.all(16),
                    itemCount: _posts.length,
                    separatorBuilder: (_, __) => const SizedBox(height: 12),
                    itemBuilder: (_, i) {
                      final post = _posts[i];
                      return InkWell(
                        borderRadius: BorderRadius.circular(14),
                        onTap: () => Navigator.of(context).push(
                          MaterialPageRoute(
                            builder: (_) => BlogDetailScreen(
                              slug: post.slug,
                              title: post.title,
                            ),
                          ),
                        ),
                        child: Container(
                          clipBehavior: Clip.antiAlias,
                          decoration: BoxDecoration(
                            color: AppColors.surface,
                            borderRadius: BorderRadius.circular(14),
                            border: Border.all(color: AppColors.border),
                          ),
                          child: Column(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            children: [
                              if (post.coverImage != null)
                                Image.network(
                                  post.coverImage!,
                                  width: double.infinity,
                                  height: 150,
                                  fit: BoxFit.cover,
                                  errorBuilder: (_, __, ___) =>
                                      const SizedBox.shrink(),
                                ),
                              Padding(
                                padding: const EdgeInsets.all(14),
                                child: Column(
                                  crossAxisAlignment: CrossAxisAlignment.start,
                                  children: [
                                    Text(
                                      post.title,
                                      maxLines: 2,
                                      overflow: TextOverflow.ellipsis,
                                      style: const TextStyle(
                                        fontSize: 16,
                                        fontWeight: FontWeight.w700,
                                        color: AppColors.ink,
                                      ),
                                    ),
                                    if (post.summary != null &&
                                        post.summary!.isNotEmpty) ...[
                                      const SizedBox(height: 6),
                                      Text(
                                        post.summary!,
                                        maxLines: 2,
                                        overflow: TextOverflow.ellipsis,
                                        style: const TextStyle(
                                          fontSize: 13,
                                          color: AppColors.muted,
                                        ),
                                      ),
                                    ],
                                    const SizedBox(height: 10),
                                    Text(
                                      '${post.authorName} · ${post.dateLabel}',
                                      style: const TextStyle(
                                        fontSize: 12,
                                        color: AppColors.muted,
                                      ),
                                    ),
                                  ],
                                ),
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
}

class BlogDetailScreen extends StatefulWidget {
  final String slug;
  final String title;

  const BlogDetailScreen({
    super.key,
    required this.slug,
    required this.title,
  });

  @override
  State<BlogDetailScreen> createState() => _BlogDetailScreenState();
}

class _BlogDetailScreenState extends State<BlogDetailScreen> {
  BlogPost? _post;
  bool _loading = true;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    try {
      final post = await LogameeService.instance.fetchBlogBySlug(widget.slug);
      if (mounted) {
        setState(() {
          _post = post;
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
      backgroundColor: AppColors.surface,
      appBar: AppBar(title: const Text('博客正文')),
      body: _loading && _post == null
          ? const Center(child: CircularProgressIndicator())
          : ListView(
              padding: const EdgeInsets.all(18),
              children: [
                Text(
                  _post?.title ?? widget.title,
                  style: const TextStyle(
                    fontSize: 21,
                    fontWeight: FontWeight.w700,
                    color: AppColors.ink,
                    height: 1.35,
                  ),
                ),
                const SizedBox(height: 8),
                Text(
                  '${_post?.authorName ?? ''} · ${_post?.dateLabel ?? ''}',
                  style: const TextStyle(fontSize: 12.5, color: AppColors.muted),
                ),
                const Divider(height: 28, color: AppColors.divider),
                MarkdownView(content: _post?.bodyMarkdown ?? ''),
              ],
            ),
    );
  }
}
