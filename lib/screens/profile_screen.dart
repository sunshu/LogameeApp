import 'dart:math';
import 'package:flutter/material.dart';
import '../models/api_models.dart';
import '../services/logamee_service.dart';
import '../theme/app_theme.dart';
import '../widgets/tts_settings_dialog.dart';
import '../widgets/update_dialog.dart';
import 'web_reader_screen.dart';

const List<String> _kMotivationalQuotes = [
  '行而不辍，未来可期。',
  '把复杂问题拆小，每天推进一点点。',
  '代码写的是逻辑，沉淀的是思维。',
  '慢一点没关系，只要方向是对的。',
  '保持好奇，持续精进。',
  '真正的高手，都是把基础练到极致的人。',
  '今天多懂一个原理，明天少踩十个坑。',
  '与其焦虑未来，不如专注当下这一节。',
  '静下心来读透一页，胜过走马观花十篇。',
  '热爱可抵岁月漫长，专注能破万难。',
];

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
  int _quoteIndex = Random().nextInt(_kMotivationalQuotes.length);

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
    final quote = _kMotivationalQuotes[_quoteIndex];
    final sub = widget.isLoggedIn
        ? '累计经验 ${widget.user?.totalExp ?? 0} EXP · 轻触换一句'
        : '登录以同步课程与阅读进度 · 轻触换一句';

    return Scaffold(
      appBar: AppBar(title: const Text('我的')),
      body: RefreshIndicator(
        color: AppColors.brandBlue,
        onRefresh: _loadBookmarks,
        child: ListView(
          padding: const EdgeInsets.all(16),
          children: [
            InkWell(
              borderRadius: BorderRadius.circular(18),
              onTap: () => setState(() {
                _quoteIndex = (_quoteIndex + 1) % _kMotivationalQuotes.length;
              }),
              child: Container(
                padding: const EdgeInsets.all(20),
                decoration: BoxDecoration(
                  gradient: const LinearGradient(
                    colors: [AppColors.brandBlue, AppColors.brandBlueDeep],
                  ),
                  borderRadius: BorderRadius.circular(18),
                ),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      quote,
                      style: const TextStyle(
                        color: Colors.white,
                        fontSize: 17,
                        fontWeight: FontWeight.w700,
                        height: 1.4,
                      ),
                    ),
                    const SizedBox(height: 8),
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
            ),
            const SizedBox(height: 14),
            Card(
              margin: EdgeInsets.zero,
              child: Column(
                children: [
                  _settingsRow(
                    title: '消息通知中心',
                    subtitle: '课程更新、答疑回复与站内公告',
                    onTap: () =>
                        _openWeb('$kBaseWebUrl/notifications', '通知中心'),
                  ),
                  const Divider(height: 1, indent: 16, endIndent: 16, color: AppColors.divider),
                  _settingsRow(
                    title: '听书语音设置',
                    subtitle: '朗读音色、语速与试听',
                    onTap: () => showDialog<void>(
                      context: context,
                      builder: (_) => const TtsSettingsDialog(),
                    ),
                  ),
                  const Divider(height: 1, indent: 16, endIndent: 16, color: AppColors.divider),
                  _settingsRow(
                    title: '清理本地缓存',
                    subtitle: '清理本地接口与列表缓存',
                    onTap: _clearCache,
                  ),
                  const Divider(height: 1, indent: 16, endIndent: 16, color: AppColors.divider),
                  _settingsRow(
                    title: '检查版本更新',
                    subtitle: '支持切换原生 / Flutter / RN 版 · GitHub 直连下载',
                    onTap: () => showDialog<void>(
                      context: context,
                      builder: (_) => const UpdateDialog(),
                    ),
                  ),
                  const Divider(height: 1, indent: 16, endIndent: 16, color: AppColors.divider),
                  _settingsRow(
                    title: '访问逻辑帧官网',
                    subtitle: 'https://www.logamee.com/',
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
                'LogameeApp · Flutter · v0.1.2',
                style: TextStyle(fontSize: 12, color: AppColors.muted),
              ),
            ),
          ],
        ),
      ),
    );
  }

  Widget _settingsRow({
    required String title,
    required String subtitle,
    required VoidCallback onTap,
  }) {
    return ListTile(
      contentPadding: const EdgeInsets.symmetric(horizontal: 18, vertical: 2),
      title: Text(
        title,
        style: const TextStyle(
          fontSize: 15,
          fontWeight: FontWeight.w500,
          color: AppColors.ink,
        ),
      ),
      subtitle: Text(
        subtitle,
        style: const TextStyle(fontSize: 12, color: AppColors.muted),
      ),
      trailing: const Icon(Icons.chevron_right, color: AppColors.muted),
      onTap: onTap,
    );
  }
}
