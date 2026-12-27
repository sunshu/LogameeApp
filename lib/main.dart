import 'package:flutter/material.dart';
import 'models/api_models.dart';
import 'screens/blog_screens.dart';
import 'screens/courses_screen.dart';
import 'screens/login_screen.dart';
import 'screens/profile_screen.dart';
import 'screens/qa_screens.dart';
import 'services/logamee_service.dart';
import 'theme/app_theme.dart';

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
  UserProfile? _user;
  int _tabIndex = 0;

  @override
  void initState() {
    super.initState();
    _bootstrap();
  }

  Future<void> _bootstrap() async {
    final svc = LogameeService.instance;
    final tokens = await svc.getTokens();
    if (tokens != null && tokens.accessToken.isNotEmpty) {
      final cachedUser = await svc.getCachedUser();
      if (mounted) {
        setState(() {
          _isLoggedIn = true;
          _user = cachedUser;
          _ready = true;
        });
      }
      try {
        final fresh = await svc.fetchProfile();
        if (mounted) setState(() => _user = fresh);
      } catch (_) {}
    } else if (mounted) {
      setState(() => _ready = true);
    }
  }

  Future<void> _handleSignOut() async {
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
      body: IndexedStack(index: _tabIndex, children: pages),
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
