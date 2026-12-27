import 'package:flutter/material.dart';
import '../models/api_models.dart';
import '../services/logamee_service.dart';
import '../theme/app_theme.dart';
import '../widgets/update_dialog.dart';
import 'web_reader_screen.dart';

class ProfileScreen extends StatefulWidget {
  final UserProfile? user;
  final bool isLoggedIn;
  final VoidCallback onSignOut;

  const ProfileScreen({
    super.key,
    required this.user,
    required this.isLoggedIn,
    required this.onSignOut,
  });

  @override
  State<ProfileScreen> createState() => _ProfileScreenState();
}

class _ProfileScreenState extends State<ProfileScreen> {
  List<ReadingLaterItem> _bookmarks = [];

  @override
  void initState() {
    super.initState();
    _loadBookmarks();
  }

  Future<void> _loadBookmarks() async {
    final list = await LogameeService.instance.getReadingLaterList();
    if (mounted) setState(() => _bookmarks = list);
  }

  Future<void> _clearCache() async {
    final count = await LogameeService.instance.clearApiCache();
    if (!mounted) return;
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(content: Text('已清理 $count 条本地接口缓存')),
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
    final name = widget.isLoggedIn
        ? (widget.user?.displayName ?? '逻辑帧用户')
        : '访客模式';
    final sub = widget.isLoggedIn
        ? '${widget.user?.roleLabel ?? '学习者'} · Lv.${widget.user?.level ?? 1} · EXP ${widget.user?.totalExp ?? 0}'
        : '登录以同步课程与阅读进度';

    return Scaffold(
      appBar: AppBar(title: const Text('我的')),
      body: RefreshIndicator(
        color: AppColors.brandBlue,
        onRefresh: _loadBookmarks,
        child: ListView(
          padding: const EdgeInsets.all(16),
          children: [
            Container(
              padding: const EdgeInsets.all(18),
              decoration: BoxDecoration(
                color: AppColors.brandBlue,
                borderRadius: BorderRadius.circular(18),
              ),
              child: Row(
                children: [
                  CircleAvatar(
                    radius: 26,
                    backgroundColor: Colors.white.withValues(alpha: 0.22),
                    child: Text(
                      name.isNotEmpty ? name.substring(0, 1).toUpperCase() : '访',
                      style: const TextStyle(
                        color: Colors.white,
                        fontSize: 22,
                        fontWeight: FontWeight.w700,
                      ),
                    ),
                  ),
                  const SizedBox(width: 14),
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          name,
                          style: const TextStyle(
                            color: Colors.white,
                            fontSize: 18,
                            fontWeight: FontWeight.w700,
                          ),
                        ),
                        const SizedBox(height: 4),
                        Text(
                          sub,
                          style: const TextStyle(
                            color: Color(0xFFCBD5E1),
                            fontSize: 12.5,
                          ),
                        ),
                      ],
                    ),
                  ),
                ],
              ),
            ),
            const SizedBox(height: 14),
            Card(
              margin: EdgeInsets.zero,
              child: Column(
                children: [
                  ListTile(
                    leading: const Icon(
                      Icons.notifications_outlined,
                      color: AppColors.brandBlue,
                    ),
                    title: const Text('通知中心'),
                    trailing: const Icon(Icons.chevron_right),
                    onTap: () =>
                        _openWeb('$kBaseWebUrl/notifications', '通知中心'),
                  ),
                  const Divider(height: 1, color: AppColors.divider),
                  ListTile(
                    leading: const Icon(
                      Icons.delete_outline,
                      color: AppColors.brandBlue,
                    ),
                    title: const Text('清理本地缓存'),
                    trailing: const Icon(Icons.chevron_right),
                    onTap: _clearCache,
                  ),
                  const Divider(height: 1, color: AppColors.divider),
                  ListTile(
                    leading: const Icon(
                      Icons.system_update,
                      color: AppColors.brandBlue,
                    ),
                    title: const Text('检查版本更新'),
                    subtitle: const Text(
                      '支持切换原生 / Flutter / RN 版 · 镜像加速',
                      style: TextStyle(fontSize: 12, color: AppColors.muted),
                    ),
                    trailing: const Icon(Icons.chevron_right),
                    onTap: () => showDialog<void>(
                      context: context,
                      builder: (_) => const UpdateDialog(),
                    ),
                  ),
                  const Divider(height: 1, color: AppColors.divider),
                  ListTile(
                    leading: const Icon(
                      Icons.public,
                      color: AppColors.brandBlue,
                    ),
                    title: const Text('访问逻辑帧官网'),
                    trailing: const Icon(Icons.open_in_new, size: 18),
                    onTap: () => _openWeb(kBaseWebUrl, '逻辑帧官网'),
                  ),
                ],
              ),
            ),
            if (_bookmarks.isNotEmpty) ...[
              const SizedBox(height: 14),
              Card(
                margin: EdgeInsets.zero,
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Padding(
                      padding: const EdgeInsets.fromLTRB(16, 14, 16, 6),
                      child: Text(
                        '稍后阅读 (${_bookmarks.length})',
                        style: const TextStyle(
                          fontSize: 14,
                          fontWeight: FontWeight.w700,
                          color: AppColors.ink,
                        ),
                      ),
                    ),
                    ..._bookmarks.take(6).map(
                          (item) => Column(
                            children: [
                              const Divider(height: 1, color: AppColors.divider),
                              ListTile(
                                dense: true,
                                title: Text(
                                  item.lessonTitle,
                                  maxLines: 1,
                                  overflow: TextOverflow.ellipsis,
                                ),
                                subtitle: Text(
                                  item.courseTitle,
                                  maxLines: 1,
                                  overflow: TextOverflow.ellipsis,
                                ),
                                trailing: const Icon(Icons.chevron_right),
                                onTap: () => _openWeb(
                                  '$kBaseWebUrl/course-learning/${item.courseId}/${item.lessonId}?via=catalog',
                                  item.lessonTitle,
                                  isCourseLearning: true,
                                ),
                              ),
                            ],
                          ),
                        ),
                  ],
                ),
              ),
            ],
            const SizedBox(height: 16),
            SizedBox(
              height: 46,
              child: widget.isLoggedIn
                  ? OutlinedButton(
                      style: OutlinedButton.styleFrom(
                        foregroundColor: AppColors.danger,
                        side: const BorderSide(color: Color(0xFFFECACA)),
                        shape: RoundedRectangleBorder(
                          borderRadius: BorderRadius.circular(14),
                        ),
                      ),
                      onPressed: widget.onSignOut,
                      child: const Text(
                        '退出登录',
                        style: TextStyle(fontWeight: FontWeight.w600),
                      ),
                    )
                  : FilledButton(
                      style: FilledButton.styleFrom(
                        backgroundColor: AppColors.brandBlue,
                        shape: RoundedRectangleBorder(
                          borderRadius: BorderRadius.circular(14),
                        ),
                      ),
                      onPressed: widget.onSignOut,
                      child: const Text(
                        '去登录',
                        style: TextStyle(fontWeight: FontWeight.w600),
                      ),
                    ),
            ),
            const SizedBox(height: 16),
            const Center(
              child: Text(
                'LogameeApp · Flutter · v0.1.0',
                style: TextStyle(fontSize: 12, color: AppColors.muted),
              ),
            ),
          ],
        ),
      ),
    );
  }
}
