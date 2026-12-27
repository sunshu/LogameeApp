import 'dart:convert';
import 'package:http/http.dart' as http;

enum AppFlavor {
  native(
    label: '原生版',
    subtitle: 'Kotlin + Jetpack Compose',
    branch: 'main',
    tagPrefix: 'v',
    actionsUrl:
        'https://github.com/sunshu/LogameeApp/actions/workflows/android-build.yml',
  ),
  flutter(
    label: 'Flutter 版',
    subtitle: 'Flutter 3 + Dart（支持 iOS/Android）',
    branch: 'flutter',
    tagPrefix: 'flutter-v',
    actionsUrl:
        'https://github.com/sunshu/LogameeApp/actions/workflows/flutter-build.yml',
  ),
  rnExpo(
    label: 'RN Expo 版',
    subtitle: 'React Native + Expo（支持 iOS/Android）',
    branch: 'rn-expo',
    tagPrefix: 'rn-v',
    actionsUrl:
        'https://github.com/sunshu/LogameeApp/actions/workflows/rn-build.yml',
  );

  final String label;
  final String subtitle;
  final String branch;
  final String tagPrefix;
  final String actionsUrl;

  const AppFlavor({
    required this.label,
    required this.subtitle,
    required this.branch,
    required this.tagPrefix,
    required this.actionsUrl,
  });
}

class AppUpdateInfo {
  final AppFlavor flavor;
  final String tagName;
  final String releaseNotes;
  final String releasePageUrl;
  final String? apkDownloadUrl;
  final bool isPublishedRelease;

  const AppUpdateInfo({
    required this.flavor,
    required this.tagName,
    required this.releaseNotes,
    required this.releasePageUrl,
    this.apkDownloadUrl,
    this.isPublishedRelease = true,
  });
}

class UpdateService {
  static const String currentVersion = '0.1.0';
  static const String repo = 'sunshu/LogameeApp';
  static const String cfCustomBase = 'https://logame-dl.danbaokid.com';
  static const String cfWorkersBase = 'https://logame-dl.sunshuformate.workers.dev';
  static const String releasesApi =
      'https://api.github.com/repos/$repo/releases?per_page=20';
  static const String allReleasesWeb = 'https://github.com/$repo/releases';

  static const List<String> mirrorPrefixes = [
    '$cfCustomBase/',
    '$cfWorkersBase/',
    'https://ghfast.top/',
  ];

  static String applyMirror(String rawUrl, {required bool preferMirror}) {
    if (preferMirror && rawUrl.startsWith('https://github.com/')) {
      return '${mirrorPrefixes.first}$rawUrl';
    }
    return rawUrl;
  }

  static Future<AppUpdateInfo> checkRelease(AppFlavor flavor) async {
    for (final endpoint in [
      '$cfCustomBase/api/releases',
      '$cfWorkersBase/api/releases',
      releasesApi,
    ]) {
      try {
        final res = await http.get(
          Uri.parse(endpoint),
          headers: const {
            'Accept': 'application/vnd.github+json',
            'User-Agent': 'LogameeApp-Flutter/$currentVersion',
          },
        ).timeout(const Duration(seconds: 12));

        if (res.statusCode == 200) {
          final list = jsonDecode(utf8.decode(res.bodyBytes)) as List;
          final releases = list.whereType<Map<String, dynamic>>().toList();
          final matched = _matchRelease(releases, flavor);
          if (matched != null) {
            return _parseRelease(matched, flavor);
          }
        }
      } catch (_) {
        // Try next endpoint
      }
    }

    return AppUpdateInfo(
      flavor: flavor,
      tagName: '${flavor.branch} 分支',
      releaseNotes:
          '${flavor.label}（${flavor.subtitle}）暂未检测到已发布的正式 Release，或当前网络无法直连 GitHub API。\n\n点击下方按钮可前往 GitHub Actions 下载最新 Android APK / iOS IPA。',
      releasePageUrl: flavor.actionsUrl,
      apkDownloadUrl: null,
      isPublishedRelease: false,
    );
  }

  static Map<String, dynamic>? _matchRelease(
    List<Map<String, dynamic>> releases,
    AppFlavor flavor,
  ) {
    for (final r in releases) {
      final tag = (r['tag_name'] ?? '').toString();
      final assets = (r['assets'] is List ? r['assets'] as List : [])
          .whereType<Map<String, dynamic>>()
          .toList();
      if (flavor == AppFlavor.native) {
        if (tag.startsWith('v') && !tag.contains('flutter') && !tag.contains('rn')) {
          return r;
        }
      } else {
        final kw = flavor == AppFlavor.flutter ? 'flutter' : 'rn';
        if (tag.toLowerCase().startsWith(flavor.tagPrefix) ||
            assets.any((a) {
              final n = (a['name'] ?? '').toString().toLowerCase();
              return n.endsWith('.apk') && n.contains(kw);
            })) {
          return r;
        }
      }
    }
    return null;
  }

  static AppUpdateInfo _parseRelease(
    Map<String, dynamic> r,
    AppFlavor flavor,
  ) {
    final tag = (r['tag_name'] ?? '').toString();
    final htmlUrl = (r['html_url'] ?? flavor.actionsUrl).toString();
    final assets = (r['assets'] is List ? r['assets'] as List : [])
        .whereType<Map<String, dynamic>>()
        .toList();
    final kw = flavor == AppFlavor.flutter
        ? 'flutter'
        : (flavor == AppFlavor.rnExpo ? 'rn' : '');
    Map<String, dynamic>? apk;
    for (final a in assets) {
      final name = (a['name'] ?? '').toString().toLowerCase();
      if (!name.endsWith('.apk')) continue;
      if (kw.isEmpty && !name.contains('flutter') && !name.contains('-rn-')) {
        apk = a;
        break;
      }
      if (kw.isNotEmpty && name.contains(kw)) {
        apk = a;
        break;
      }
    }
    apk ??= assets.cast<Map<String, dynamic>?>().firstWhere(
          (a) => (a?['name'] ?? '').toString().toLowerCase().endsWith('.apk'),
          orElse: () => null,
        );

    final body = (r['body'] ?? '').toString().trim();
    final cleanedNotes = body
        .split('\n')
        .map((e) => e.trim())
        .where((l) =>
            l.isNotEmpty &&
            !l.startsWith('![') &&
            !l.contains('api.qrserver.com') &&
            !l.startsWith('https://github.com/'))
        .map((l) => l.replaceFirst(RegExp(r'^#+\s*'), '').replaceAll('**', ''))
        .join('\n')
        .trim();

    return AppUpdateInfo(
      flavor: flavor,
      tagName: tag.isNotEmpty ? tag : '${flavor.tagPrefix}0.1.0',
      releaseNotes: cleanedNotes.isNotEmpty
          ? cleanedNotes
          : '${flavor.label}（${flavor.subtitle}）最新版本，包含体验优化与问题修复。',
      releasePageUrl: htmlUrl,
      apkDownloadUrl: apk?['browser_download_url']?.toString(),
      isPublishedRelease: true,
    );
  }
}
