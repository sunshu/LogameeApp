import 'package:flutter/material.dart';
import '../services/audiobook_service.dart';
import '../theme/app_theme.dart';

class TtsSettingsDialog extends StatefulWidget {
  const TtsSettingsDialog({super.key});

  @override
  State<TtsSettingsDialog> createState() => _TtsSettingsDialogState();
}

class _TtsSettingsDialogState extends State<TtsSettingsDialog> {
  List<TtsVoiceOption> _voices = const [];

  @override
  void initState() {
    super.initState();
    AudiobookService.instance.loadChineseVoices().then((list) {
      if (mounted) setState(() => _voices = list);
    });
  }

  @override
  Widget build(BuildContext context) {
    final svc = AudiobookService.instance;
    return ListenableBuilder(
      listenable: svc,
      builder: (context, _) {
        return Dialog(
          shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(20)),
          child: Padding(
            padding: const EdgeInsets.fromLTRB(20, 16, 20, 16),
            child: Column(
              mainAxisSize: MainAxisSize.min,
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Row(
                  mainAxisAlignment: MainAxisAlignment.spaceBetween,
                  children: [
                    const Text(
                      '听书语音设置',
                      style: TextStyle(
                        fontSize: 16,
                        fontWeight: FontWeight.w700,
                        color: AppColors.ink,
                      ),
                    ),
                    IconButton(
                      visualDensity: VisualDensity.compact,
                      icon: const Icon(Icons.close, size: 18, color: AppColors.muted),
                      onPressed: () => Navigator.of(context).pop(),
                    ),
                  ],
                ),
                const SizedBox(height: 12),
                if (_voices.isNotEmpty) ...[
                  const Text(
                    '朗读音色',
                    style: TextStyle(
                      fontSize: 12.5,
                      fontWeight: FontWeight.w600,
                      color: AppColors.muted,
                    ),
                  ),
                  const SizedBox(height: 8),
                  SingleChildScrollView(
                    scrollDirection: Axis.horizontal,
                    child: Row(
                      children: [
                        Padding(
                          padding: const EdgeInsets.only(right: 8),
                          child: _chip(
                            label: '系统默认',
                            selected: svc.selectedVoiceName == null,
                            onTap: () => svc.setVoice(null, null),
                          ),
                        ),
                        ..._voices.map((v) => Padding(
                              padding: const EdgeInsets.only(right: 8),
                              child: _chip(
                                label: v.label,
                                selected: svc.selectedVoiceName == v.name,
                                onTap: () => svc.setVoice(v.name, v.locale),
                              ),
                            )),
                      ],
                    ),
                  ),
                  const SizedBox(height: 14),
                ],
                const Text(
                  '朗读语速',
                  style: TextStyle(
                    fontSize: 12.5,
                    fontWeight: FontWeight.w600,
                    color: AppColors.muted,
                  ),
                ),
                const SizedBox(height: 8),
                SingleChildScrollView(
                  scrollDirection: Axis.horizontal,
                  child: Row(
                    children: [0.8, 1.0, 1.25, 1.5, 2.0].map((s) {
                      return Padding(
                        padding: const EdgeInsets.only(right: 8),
                        child: _chip(
                          label: '${s}x',
                          selected: (svc.speed - s).abs() < 0.01,
                          onTap: () => svc.setSpeed(s),
                        ),
                      );
                    }).toList(),
                  ),
                ),
                const SizedBox(height: 16),
                const Divider(height: 1, color: AppColors.divider),
                const SizedBox(height: 10),
                Align(
                  alignment: Alignment.centerRight,
                  child: FilledButton.icon(
                    style: FilledButton.styleFrom(
                      backgroundColor: AppColors.brandBlue,
                      shape: RoundedRectangleBorder(
                        borderRadius: BorderRadius.circular(10),
                      ),
                    ),
                    onPressed: svc.preview,
                    icon: const Icon(Icons.play_arrow, size: 17),
                    label: const Text('试听'),
                  ),
                ),
              ],
            ),
          ),
        );
      },
    );
  }

  Widget _chip({
    required String label,
    required bool selected,
    required VoidCallback onTap,
  }) {
    return GestureDetector(
      onTap: onTap,
      child: Container(
        padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 7),
        decoration: BoxDecoration(
          color: selected ? AppColors.brandBlueSoft : AppColors.background,
          borderRadius: BorderRadius.circular(10),
          border: selected ? Border.all(color: AppColors.brandBlue) : null,
        ),
        child: Text(
          label,
          style: TextStyle(
            fontSize: 12,
            fontWeight: selected ? FontWeight.w700 : FontWeight.w500,
            color: selected ? AppColors.brandBlue : AppColors.muted,
          ),
        ),
      ),
    );
  }
}
