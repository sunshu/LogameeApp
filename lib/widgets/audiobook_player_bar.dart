import 'package:flutter/material.dart';
import '../services/audiobook_service.dart';
import '../theme/app_theme.dart';

class AudiobookPlayerBar extends StatefulWidget {
  final bool isOnSourcePage;
  final VoidCallback? onOpenSource;

  const AudiobookPlayerBar({
    super.key,
    this.isOnSourcePage = false,
    this.onOpenSource,
  });

  @override
  State<AudiobookPlayerBar> createState() => _AudiobookPlayerBarState();
}

class _AudiobookPlayerBarState extends State<AudiobookPlayerBar> {
  bool _expanded = false;
  double? _dragIndex;

  @override
  Widget build(BuildContext context) {
    final svc = AudiobookService.instance;
    return ListenableBuilder(
      listenable: svc,
      builder: (context, _) {
        if (!svc.isVisible) return const SizedBox.shrink();
        final canJump = !widget.isOnSourcePage &&
            svc.sourceUrl != null &&
            svc.sourceUrl!.isNotEmpty &&
            widget.onOpenSource != null;
        final maxIdx = (svc.paragraphs.length - 1).clamp(1, 99999);
        final displayIdx =
            (_dragIndex ?? svc.currentIndex.toDouble()).round();

        return Padding(
          padding: const EdgeInsets.fromLTRB(12, 0, 12, 8),
          child: Material(
            elevation: 6,
            borderRadius: BorderRadius.circular(18),
            color: AppColors.surface,
            child: Container(
              decoration: BoxDecoration(
                borderRadius: BorderRadius.circular(18),
                border: Border.all(color: AppColors.divider),
              ),
              child: Column(
                mainAxisSize: MainAxisSize.min,
                children: [
                  InkWell(
                    borderRadius: BorderRadius.circular(18),
                    onTap: () => setState(() => _expanded = !_expanded),
                    child: Padding(
                      padding: const EdgeInsets.symmetric(
                          horizontal: 12, vertical: 10),
                      child: Row(
                        children: [
                          Container(
                            width: 36,
                            height: 36,
                            decoration: const BoxDecoration(
                              color: AppColors.brandBlue,
                              shape: BoxShape.circle,
                            ),
                            child: const Icon(Icons.headphones,
                                color: Colors.white, size: 19),
                          ),
                          const SizedBox(width: 10),
                          Expanded(
                            child: Column(
                              crossAxisAlignment: CrossAxisAlignment.start,
                              children: [
                                Row(
                                  children: [
                                    Flexible(
                                      child: Text(
                                        svc.title.isEmpty
                                            ? '听书朗读'
                                            : svc.title,
                                        maxLines: 1,
                                        overflow: TextOverflow.ellipsis,
                                        style: const TextStyle(
                                          fontSize: 13.5,
                                          fontWeight: FontWeight.w700,
                                          color: AppColors.ink,
                                        ),
                                      ),
                                    ),
                                    const SizedBox(width: 6),
                                    Container(
                                      padding: const EdgeInsets.symmetric(
                                          horizontal: 6, vertical: 2),
                                      decoration: BoxDecoration(
                                        color: AppColors.brandBlueSoft,
                                        borderRadius: BorderRadius.circular(6),
                                      ),
                                      child: Text(
                                        svc.progressText,
                                        style: const TextStyle(
                                          fontSize: 10.5,
                                          fontWeight: FontWeight.w600,
                                          color: AppColors.brandBlue,
                                        ),
                                      ),
                                    ),
                                  ],
                                ),
                                const SizedBox(height: 2),
                                Text(
                                  svc.statusHint ??
                                      (svc.currentText.isEmpty
                                          ? '准备朗读…'
                                          : svc.currentText),
                                  maxLines: 1,
                                  overflow: TextOverflow.ellipsis,
                                  style: const TextStyle(
                                    fontSize: 12,
                                    color: AppColors.muted,
                                  ),
                                ),
                              ],
                            ),
                          ),
                          if (canJump)
                            IconButton(
                              tooltip: '跳转原文页',
                              visualDensity: VisualDensity.compact,
                              icon: const Icon(Icons.open_in_new,
                                  size: 18, color: AppColors.brandBlue),
                              onPressed: widget.onOpenSource,
                            ),
                          IconButton(
                            visualDensity: VisualDensity.compact,
                            icon: Icon(
                              svc.isPlaying ? Icons.pause : Icons.play_arrow,
                              color: AppColors.brandBlue,
                            ),
                            onPressed: svc.togglePlayPause,
                          ),
                          IconButton(
                            visualDensity: VisualDensity.compact,
                            icon: const Icon(Icons.skip_next,
                                color: AppColors.muted),
                            onPressed: svc.next,
                          ),
                          IconButton(
                            visualDensity: VisualDensity.compact,
                            icon: const Icon(Icons.close,
                                size: 18, color: AppColors.muted),
                            onPressed: () {
                              setState(() => _expanded = false);
                              svc.stopAndClose();
                            },
                          ),
                        ],
                      ),
                    ),
                  ),
                  if (_expanded) ...[
                    const Divider(height: 1, color: AppColors.divider),
                    Padding(
                      padding: const EdgeInsets.fromLTRB(14, 10, 14, 12),
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          if (svc.paragraphs.length > 1) ...[
                            Row(
                              mainAxisAlignment: MainAxisAlignment.spaceBetween,
                              children: [
                                Text(
                                  '进度：第 ${displayIdx + 1} / ${svc.paragraphs.length} 段',
                                  style: const TextStyle(
                                    fontSize: 11.5,
                                    color: AppColors.muted,
                                  ),
                                ),
                                if (canJump)
                                  GestureDetector(
                                    onTap: widget.onOpenSource,
                                    child: const Text(
                                      '进入原文页',
                                      style: TextStyle(
                                        fontSize: 11.5,
                                        fontWeight: FontWeight.w600,
                                        color: AppColors.brandBlue,
                                      ),
                                    ),
                                  ),
                              ],
                            ),
                            Slider(
                              value: (_dragIndex ?? svc.currentIndex.toDouble())
                                  .clamp(0, maxIdx.toDouble()),
                              min: 0,
                              max: maxIdx.toDouble(),
                              activeColor: AppColors.brandBlue,
                              onChanged: (v) => setState(() => _dragIndex = v),
                              onChangeEnd: (v) {
                                setState(() => _dragIndex = null);
                                svc.seekTo(v.round());
                              },
                            ),
                          ],
                          Row(
                            mainAxisAlignment: MainAxisAlignment.spaceBetween,
                            children: [
                              _chip(
                                label: svc.autoScroll
                                    ? '页面跟随滚动：开'
                                    : '页面跟随滚动：关',
                                selected: svc.autoScroll,
                                onTap: () => svc.setAutoScroll(!svc.autoScroll),
                              ),
                              Row(
                                children: [
                                  IconButton(
                                    visualDensity: VisualDensity.compact,
                                    icon: const Icon(Icons.skip_previous),
                                    onPressed: svc.previous,
                                  ),
                                  IconButton(
                                    visualDensity: VisualDensity.compact,
                                    icon: Icon(
                                      svc.isPlaying
                                          ? Icons.pause_circle_filled
                                          : Icons.play_circle_filled,
                                      color: AppColors.brandBlue,
                                      size: 32,
                                    ),
                                    onPressed: svc.togglePlayPause,
                                  ),
                                  IconButton(
                                    visualDensity: VisualDensity.compact,
                                    icon: const Icon(Icons.skip_next),
                                    onPressed: svc.next,
                                  ),
                                ],
                              ),
                            ],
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
                          const SizedBox(height: 8),
                          SingleChildScrollView(
                            scrollDirection: Axis.horizontal,
                            child: Row(
                              children: [
                                (null, '定时关闭：关'),
                                (15, '15分钟'),
                                (30, '30分钟'),
                                (60, '60分钟'),
                              ].map((entry) {
                                return Padding(
                                  padding: const EdgeInsets.only(right: 8),
                                  child: _chip(
                                    label: entry.$2,
                                    selected: svc.sleepTimerMinutes == entry.$1,
                                    onTap: () => svc.setSleepTimer(entry.$1),
                                  ),
                                );
                              }).toList(),
                            ),
                          ),
                        ],
                      ),
                    ),
                  ],
                ],
              ),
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
        padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 6),
        decoration: BoxDecoration(
          color: selected ? AppColors.brandBlueSoft : AppColors.background,
          borderRadius: BorderRadius.circular(10),
          border: selected ? Border.all(color: AppColors.brandBlue) : null,
        ),
        child: Text(
          label,
          style: TextStyle(
            fontSize: 11.5,
            fontWeight: selected ? FontWeight.w700 : FontWeight.w500,
            color: selected ? AppColors.brandBlue : AppColors.muted,
          ),
        ),
      ),
    );
  }
}
