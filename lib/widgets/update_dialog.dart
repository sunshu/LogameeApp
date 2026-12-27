import 'package:flutter/material.dart';
import 'package:url_launcher/url_launcher.dart';
import '../services/update_service.dart';
import '../theme/app_theme.dart';

class UpdateDialog extends StatefulWidget {
  const UpdateDialog({super.key});

  @override
  State<UpdateDialog> createState() => _UpdateDialogState();
}

class _UpdateDialogState extends State<UpdateDialog> {
  AppFlavor _selected = AppFlavor.flutter;
  final Map<AppFlavor, AppUpdateInfo> _cache = {};
  bool _loading = true;
  bool _preferMirror = true;

  @override
  void initState() {
    super.initState();
    _fetch(_selected);
  }

  Future<void> _fetch(AppFlavor flavor) async {
    if (_cache.containsKey(flavor)) {
      setState(() {
        _selected = flavor;
        _loading = false;
      });
      return;
    }
    setState(() {
      _selected = flavor;
      _loading = true;
    });
    final info = await UpdateService.checkRelease(flavor);
    if (!mounted) return;
    setState(() {
      _cache[flavor] = info;
      _loading = false;
    });
  }

  Future<void> _openUrl(String url) async {
    final uri = Uri.parse(url);
    await launchUrl(uri, mode: LaunchMode.externalApplication);
  }

  @override
  Widget build(BuildContext context) {
    final info = _cache[_selected];
    final hasApk = info?.apkDownloadUrl != null && info!.apkDownloadUrl!.isNotEmpty;

    return Dialog(
      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(20)),
      clipBehavior: Clip.antiAlias,
      child: Column(
        mainAxisSize: MainAxisSize.min,
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Container(
            padding: const EdgeInsets.fromLTRB(18, 16, 10, 16),
            decoration: const BoxDecoration(
              gradient: LinearGradient(
                colors: [AppColors.brandBlue, AppColors.brandBlueDeep],
              ),
            ),
            child: Row(
              children: [
                const Icon(Icons.system_update, color: Colors.white, size: 24),
                const SizedBox(width: 10),
                Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        _loading
                            ? '正在查询 ${_selected.label}…'
                            : '${_selected.label} · ${info?.tagName ?? ''}',
                        style: const TextStyle(
                          color: Colors.white,
                          fontSize: 16,
                          fontWeight: FontWeight.w700,
                        ),
                      ),
                      const SizedBox(height: 2),
                      Text(
                        _selected.subtitle,
                        style: const TextStyle(
                          color: Color(0xFFCBD5E1),
                          fontSize: 12,
                        ),
                      ),
                    ],
                  ),
                ),
                IconButton(
                  icon: const Icon(Icons.close, color: Colors.white, size: 20),
                  onPressed: () => Navigator.of(context).pop(),
                ),
              ],
            ),
          ),
          Padding(
            padding: const EdgeInsets.all(16),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                const Text(
                  '选择客户端实现',
                  style: TextStyle(
                    fontSize: 12.5,
                    fontWeight: FontWeight.w600,
                    color: AppColors.muted,
                  ),
                ),
                const SizedBox(height: 8),
                Container(
                  padding: const EdgeInsets.all(4),
                  decoration: BoxDecoration(
                    color: AppColors.brandBlueSoft,
                    borderRadius: BorderRadius.circular(12),
                  ),
                  child: Row(
                    children: AppFlavor.values.map((f) {
                      final active = f == _selected;
                      return Expanded(
                        child: GestureDetector(
                          onTap: () => _fetch(f),
                          child: Container(
                            padding: const EdgeInsets.symmetric(vertical: 8),
                            decoration: BoxDecoration(
                              color: active
                                  ? AppColors.surface
                                  : Colors.transparent,
                              borderRadius: BorderRadius.circular(9),
                            ),
                            alignment: Alignment.center,
                            child: Text(
                              f.label,
                              style: TextStyle(
                                fontSize: 12.5,
                                fontWeight:
                                    active ? FontWeight.w700 : FontWeight.w500,
                                color: active
                                    ? AppColors.brandBlue
                                    : AppColors.muted,
                              ),
                            ),
                          ),
                        ),
                      );
                    }).toList(),
                  ),
                ),
                const SizedBox(height: 14),
                Container(
                  constraints: const BoxConstraints(minHeight: 64, maxHeight: 150),
                  padding: const EdgeInsets.all(12),
                  decoration: BoxDecoration(
                    color: AppColors.background,
                    borderRadius: BorderRadius.circular(12),
                  ),
                  child: _loading
                      ? const Center(
                          child: SizedBox(
                            width: 22,
                            height: 22,
                            child: CircularProgressIndicator(strokeWidth: 2),
                          ),
                        )
                      : SingleChildScrollView(
                          child: Text(
                            info?.releaseNotes ?? '',
                            style: const TextStyle(
                              fontSize: 13.5,
                              height: 1.55,
                              color: AppColors.ink,
                            ),
                          ),
                        ),
                ),
                if (hasApk) ...[
                  const SizedBox(height: 10),
                  InkWell(
                    borderRadius: BorderRadius.circular(8),
                    onTap: () => setState(() => _preferMirror = !_preferMirror),
                    child: Padding(
                      padding: const EdgeInsets.symmetric(vertical: 4),
                      child: Row(
                        mainAxisAlignment: MainAxisAlignment.spaceBetween,
                        children: [
                          Text(
                            _preferMirror
                                ? '下载通道：Cloudflare 专属加速（防 443/404）'
                                : '下载通道：GitHub 直连',
                            style: const TextStyle(
                              fontSize: 12,
                              color: AppColors.muted,
                            ),
                          ),
                          const Text(
                            '切换',
                            style: TextStyle(
                              fontSize: 12,
                              fontWeight: FontWeight.w600,
                              color: AppColors.brandBlue,
                            ),
                          ),
                        ],
                      ),
                    ),
                  ),
                ],
                const SizedBox(height: 12),
                FilledButton(
                  style: FilledButton.styleFrom(
                    backgroundColor: AppColors.brandBlue,
                    minimumSize: const Size.fromHeight(44),
                    shape: RoundedRectangleBorder(
                      borderRadius: BorderRadius.circular(12),
                    ),
                  ),
                  onPressed: _loading || info == null
                      ? null
                      : () {
                          final raw = hasApk
                              ? info.apkDownloadUrl!
                              : info.releasePageUrl;
                          final target = hasApk
                              ? UpdateService.applyMirror(
                                  raw,
                                  preferMirror: _preferMirror,
                                )
                              : raw;
                          _openUrl(target);
                        },
                  child: Text(
                    hasApk
                        ? (_preferMirror
                            ? '镜像加速下载 ${_selected.label} APK'
                            : '直连下载 ${_selected.label} APK')
                        : '前往 GitHub Actions 下载',
                  ),
                ),
                const SizedBox(height: 8),
                OutlinedButton(
                  style: OutlinedButton.styleFrom(
                    minimumSize: const Size.fromHeight(42),
                    shape: RoundedRectangleBorder(
                      borderRadius: BorderRadius.circular(12),
                    ),
                  ),
                  onPressed: () => _openUrl(UpdateService.allReleasesWeb),
                  child: const Text('查看 GitHub 全部版本'),
                ),
              ],
            ),
          ),
        ],
      ),
    );
  }
}
