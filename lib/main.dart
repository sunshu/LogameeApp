import 'dart:async';
import 'package:flutter/material.dart';
import 'models/api_models.dart';
import 'screens/blog_screens.dart';
import 'screens/courses_screen.dart';
import 'screens/login_screen.dart';
import 'screens/profile_screen.dart';
import 'screens/qa_screens.dart';
import 'screens/web_reader_screen.dart';
import 'services/audiobook_service.dart';
import 'services/logamee_service.dart';
import 'theme/app_theme.dart';
import 'widgets/audiobook_player_bar.dart';

void main() {
  WidgetsFlutterBinding.ensureInitialized();
  runApp(const LogameeApp());
}

class LogameeApp extends StatelessWidget {
  const LogameeApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: '逻辑帧',
      debugShowCheckedModeBanner: false,
      theme: buildAppTheme(),
      home: const _RootShell(),
    );
  }
}

class _RootShell extends StatefulWidget {
  const _RootShell();

  @override
  State<_RootShell> createState() => _RootShellState();
}

class _RootShellState extends State<_RootShell> {
  bool _ready = false;
  bool _isLoggedIn = false;
  bool _guestMode = false;
  bool _showing401Dialog = false;
  UserProfile? _user;
  int _tabIndex = 0;
  StreamSubscription<void>? _expiredSub;

  @override
  void initState() {
    super.initState();
    _bootstrap();
    _expiredSub = LogameeService.instance.onSessionExpired.listen((_) {
      _handleSessionExpired();
    });
  }

  @override
  void dispose() {
    _expiredSub?.cancel();
    super.dispose();
  }

  Future<void> _handleSessionExpired() async {
    if (_showing401Dialog || !mounted) return;
    _showing401Dialog = true;
    await AudiobookService.instance.stopAndClose();
    await LogameeService.instance.clearSession();
    if (!mounted) return;
    await showDialog<void>(
      context: context,
      barrierDismissible: false,
      builder: (ctx) => AlertDialog(
        title: const Text('登录状态已失效'),
        content: const Text('当前登录凭证已失效（401），请重新登录以继续使用。'),
        actions: [
          FilledButton(
            onPressed: () {
              Navigator.of(ctx).pop();
            },
            child: const Text('重新登录'),
          ),
        ],
      ),
    );
    _showing401Dialog = false;
    if (mounted) {
      setState(() {
        _isLoggedIn = false;
        _guestMode = false;
        _user = null;
        _tabIndex = 0;
      });
    }
  }

  Future<void> _bootstrap() async {
    try {
      final svc = LogameeService.instance;
      final tokens = await svc.getTokens().timeout(const Duration(seconds: 3));
      if (tokens != null && tokens.accessToken.isNotEmpty) {
        final cachedUser =
            await svc.getCachedUser().timeout(const Duration(seconds: 2));
        if (mounted) {
          setState(() {
            _isLoggedIn = true;
            _user = cachedUser;
            _ready = true;
          });
        }
        // Non-blocking profile refresh in background
        unawaited(() async {
          try {
            final fresh = await svc.fetchProfile();
            if (mounted) setState(() => _user = fresh);
          } catch (_) {}
        }());
        return;
      }
    } catch (_) {}
    if (mounted) {
      setState(() => _ready = true);
    }
  }

  Future<void> _handleSignOut() async {
    await AudiobookService.instance.stopAndClose();
    await LogameeService.instance.clearSession();
    if (mounted) {
      setState(() {
        _isLoggedIn = false;
        _guestMode = false;
        _user = null;
        _tabIndex = 0;
      });
    }
  }

  @override
  Widget build(BuildContext context) {
    if (!_ready) {
      return const Scaffold(
        backgroundColor: AppColors.background,
        body: Center(child: CircularProgressIndicator()),
      );
    }
    if (!_isLoggedIn && !_guestMode) {
      return LoginScreen(
        onLoggedIn: (profile) => setState(() {
          _user = profile;
          _isLoggedIn = true;
          _guestMode = false;
        }),
        onGuestEnter: () => setState(() => _guestMode = true),
      );
    }

    final pages = [
      CoursesScreen(isLoggedIn: _isLoggedIn),
      const QaListScreen(),
      const BlogListScreen(),
      ProfileScreen(
        user: _user,
        isLoggedIn: _isLoggedIn,
        onSignOut: _handleSignOut,
      ),
    ];

    return Scaffold(
      body: Stack(
        children: [
          IndexedStack(index: _tabIndex, children: pages),
          Positioned(
            left: 0,
            right: 0,
            bottom: 0,
            child: AudiobookPlayerBar(
              isOnSourcePage: false,
              onOpenSource: () {
                final audio = AudiobookService.instance;
                final url = audio.sourceUrl;
                if (url == null || url.isEmpty) return;
                Navigator.of(context).push(
                  MaterialPageRoute(
                    builder: (_) => WebReaderScreen(
                      url: url,
                      title: audio.title,
                      isCourseLearning: audio.sourceIsCourseLearning,
                    ),
                  ),
                );
              },
            ),
          ),
        ],
      ),
      bottomNavigationBar: NavigationBar(
        selectedIndex: _tabIndex,
        backgroundColor: AppColors.surface,
        indicatorColor: AppColors.brandBlueSoft,
        onDestinationSelected: (i) => setState(() => _tabIndex = i),
        destinations: const [
          NavigationDestination(
            icon: Icon(Icons.menu_book_outlined),
            selectedIcon: Icon(Icons.menu_book, color: AppColors.brandBlue),
            label: '教材',
          ),
          NavigationDestination(
            icon: Icon(Icons.forum_outlined),
            selectedIcon: Icon(Icons.forum, color: AppColors.brandBlue),
            label: '问答',
          ),
          NavigationDestination(
            icon: Icon(Icons.article_outlined),
            selectedIcon: Icon(Icons.article, color: AppColors.brandBlue),
            label: '博客',
          ),
          NavigationDestination(
            icon: Icon(Icons.person_outline),
            selectedIcon: Icon(Icons.person, color: AppColors.brandBlue),
            label: '我的',
          ),
        ],
      ),
    );
  }
}
