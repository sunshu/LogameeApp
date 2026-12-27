import 'package:flutter/material.dart';
import '../models/api_models.dart';
import '../theme/app_theme.dart';

class MarkdownView extends StatelessWidget {
  final String content;
  const MarkdownView({super.key, required this.content});

  String _cleanInline(String text) {
    return text
        .replaceAllMapped(RegExp(r'\[([^\]]+)\]\(([^)]+)\)'), (m) => m[1] ?? '')
        .replaceAllMapped(RegExp(r'\*\*([^*]+)\*\*'), (m) => m[1] ?? '')
        .replaceAllMapped(RegExp(r'__([^_]+)__'), (m) => m[1] ?? '')
        .replaceAllMapped(RegExp(r'`([^`]+)`'), (m) => '「${m[1] ?? ''}」');
  }

  @override
  Widget build(BuildContext context) {
    final lines = content.replaceAll('\r\n', '\n').split('\n');
    final widgets = <Widget>[];
    bool inCode = false;
    String codeLang = '';
    final codeLines = <String>[];
    final paraLines = <String>[];

    void flushPara() {
      if (paraLines.isEmpty) return;
      widgets.add(
        Padding(
          padding: const EdgeInsets.only(bottom: 10),
          child: Text(
            _cleanInline(paraLines.join('\n').trim()),
            style: const TextStyle(
              fontSize: 15,
              height: 1.65,
              color: AppColors.ink,
            ),
          ),
        ),
      );
      paraLines.clear();
    }

    for (final line in lines) {
      final trimmed = line.trim();
      if (trimmed.startsWith('```')) {
        flushPara();
        if (inCode) {
          widgets.add(_buildCodeBlock(codeLang, codeLines.join('\n')));
          inCode = false;
          codeLang = '';
          codeLines.clear();
        } else {
          inCode = true;
          codeLang = trimmed.substring(3).trim();
        }
        continue;
      }
      if (inCode) {
        codeLines.add(line);
        continue;
      }
      if (trimmed.isEmpty) {
        flushPara();
        continue;
      }
      if (RegExp(r'^(-{3,}|\*{3,}|_{3,})$').hasMatch(trimmed)) {
        flushPara();
        widgets.add(const Divider(height: 20, color: AppColors.border));
        continue;
      }
      final heading = RegExp(r'^(#{1,4})\s+(.+)$').firstMatch(trimmed);
      if (heading != null) {
        flushPara();
        final level = heading.group(1)!.length;
        final text = _cleanInline(heading.group(2)!.trim());
        widgets.add(
          Padding(
            padding: const EdgeInsets.only(top: 10, bottom: 8),
            child: Text(
              text,
              style: TextStyle(
                fontSize: level == 1 ? 20 : (level == 2 ? 17.5 : 15.5),
                fontWeight: FontWeight.w700,
                color: level >= 3 ? AppColors.brandBlue : AppColors.ink,
                height: 1.4,
              ),
            ),
          ),
        );
        continue;
      }
      final img = RegExp(r'^!\[([^\]]*)\]\(([^)]+)\)$').firstMatch(trimmed);
      if (img != null) {
        flushPara();
        final url = resolveAbsoluteUrl(img.group(2));
        if (url != null) {
          widgets.add(
            Padding(
              padding: const EdgeInsets.only(bottom: 12),
              child: GestureDetector(
                onTap: () => showDialog<void>(
                  context: context,
                  builder: (_) => Dialog.fullscreen(
                    backgroundColor: Colors.black,
                    child: Stack(
                      children: [
                        Center(
                          child: InteractiveViewer(
                            minScale: 1.0,
                            maxScale: 5.0,
                            child: Image.network(url, fit: BoxFit.contain),
                          ),
                        ),
                        Positioned(
                          top: 40,
                          right: 16,
                          child: IconButton(
                            icon: const Icon(Icons.close, color: Colors.white),
                            onPressed: () => Navigator.of(context).pop(),
                          ),
                        ),
                      ],
                    ),
                  ),
                ),
                child: ClipRRect(
                  borderRadius: BorderRadius.circular(10),
                  child: Image.network(url, fit: BoxFit.contain),
                ),
              ),
            ),
          );
        }
        continue;
      }
      if (trimmed.startsWith('>')) {
        flushPara();
        widgets.add(
          Container(
            width: double.infinity,
            margin: const EdgeInsets.only(bottom: 10),
            padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 8),
            decoration: BoxDecoration(
              color: AppColors.brandBlueSoft,
              borderRadius: BorderRadius.circular(6),
              border: const Border(
                left: BorderSide(color: AppColors.brandBlue, width: 3),
              ),
            ),
            child: Text(
              _cleanInline(trimmed.replaceFirst(RegExp(r'^>\s?'), '')),
              style: const TextStyle(
                fontSize: 14,
                height: 1.55,
                color: AppColors.inkSecondary,
              ),
            ),
          ),
        );
        continue;
      }
      if (RegExp(r'^([-*+]|\d+\.)\s+').hasMatch(trimmed)) {
        flushPara();
        final bullet = trimmed.replaceFirst(RegExp(r'^[-*+]\s+'), '• ');
        widgets.add(
          Padding(
            padding: const EdgeInsets.only(left: 8, bottom: 6),
            child: Text(
              _cleanInline(bullet),
              style: const TextStyle(
                fontSize: 15,
                height: 1.55,
                color: AppColors.ink,
              ),
            ),
          ),
        );
        continue;
      }
      paraLines.add(line);
    }

    if (inCode && codeLines.isNotEmpty) {
      widgets.add(_buildCodeBlock(codeLang, codeLines.join('\n')));
    }
    flushPara();

    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: widgets,
    );
  }

  Widget _buildCodeBlock(String lang, String code) {
    return Container(
      width: double.infinity,
      margin: const EdgeInsets.only(bottom: 12),
      padding: const EdgeInsets.all(12),
      decoration: BoxDecoration(
        color: const Color(0xFF1E293B),
        borderRadius: BorderRadius.circular(10),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          if (lang.isNotEmpty)
            Padding(
              padding: const EdgeInsets.only(bottom: 6),
              child: Text(
                lang.toUpperCase(),
                style: const TextStyle(fontSize: 11, color: Color(0xFF94A3B8)),
              ),
            ),
          SingleChildScrollView(
            scrollDirection: Axis.horizontal,
            child: Text(
              code,
              style: const TextStyle(
                fontFamily: 'monospace',
                fontSize: 13,
                height: 1.5,
                color: Color(0xFFE2E8F0),
              ),
            ),
          ),
        ],
      ),
    );
  }
}
