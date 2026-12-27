import 'dart:convert';
import 'package:flutter/material.dart';
import 'package:webview_flutter/webview_flutter.dart';
import '../services/logamee_service.dart';
import '../theme/app_theme.dart';

class WebReaderScreen extends StatefulWidget {
  final String url;
  final String title;
  final bool isCourseLearning;

  const WebReaderScreen({
    super.key,
    required this.url,
    required this.title,
    this.isCourseLearning = false,
  });

  @override
  State<WebReaderScreen> createState() => _WebReaderScreenState();
}

class _WebReaderScreenState extends State<WebReaderScreen> {
  late final WebViewController _controller;
  bool _loading = true;
  bool _bootstrapped = false;

  static const String _mobileCssJs = r'''
(function() {
  if (document.getElementById('logamee-mobile-style')) return;
  var style = document.createElement('style');
  style.id = 'logamee-mobile-style';
  style.textContent = `
    .typora-content, .markdown-body, .jinxiu-markdown {
      padding-left: 12px !important;
      padding-right: 12px !important;
    }
    .typora-content table, .markdown-body table, .jinxiu-markdown table {
      display: block !important;
      width: 100% !important;
      overflow-x: auto !important;
      -webkit-overflow-scrolling: touch;
      font-size: 12.5px !important;
    }
    .typora-content th, .typora-content td,
    .markdown-body th, .markdown-body td,
    .jinxiu-markdown th, .jinxiu-markdown td {
      padding: 6px 8px !important;
      white-space: nowrap;
    }
    pre {
      max-width: 100% !important;
      overflow-x: auto !important;
    }
    img, video {
      max-width: 100% !important;
      height: auto !important;
    }
  `;
  document.head.appendChild(style);
  function hideReadingPill() {
    var nodes = document.querySelectorAll('span, div, button');
    for (var i = 0; i < nodes.length; i++) {
      var el = nodes[i];
      if (!el || el.children.length > 1) continue;
      if ((el.textContent || '').replace(/\s+/g, '') === '阅读中') {
        var r = el.getBoundingClientRect();
        if (r.top >= 0 && r.top < 110 && r.width < 120) {
          el.style.display = 'none';
        }
      }
    }
  }
  hideReadingPill();
  setTimeout(hideReadingPill, 800);
  setTimeout(hideReadingPill, 2000);
})();
''';

  @override
  void initState() {
    super.initState();
    _controller = WebViewController()
      ..setJavaScriptMode(JavaScriptMode.unrestricted)
      ..setBackgroundColor(AppColors.surface)
      ..setNavigationDelegate(
        NavigationDelegate(
          onNavigationRequest: (req) {
            final u = req.url;
            if (widget.isCourseLearning &&
                (u.contains('/course-intermediate/') ||
                    u == '$kBaseWebUrl/courses' ||
                    u == '$kBaseWebUrl/')) {
              if (mounted) Navigator.of(context).pop();
              return NavigationDecision.prevent;
            }
            return NavigationDecision.navigate;
          },
          onPageFinished: (_) async {
            if (_bootstrapped) {
              await _controller.runJavaScript(_mobileCssJs);
              if (mounted) setState(() => _loading = false);
            }
          },
        ),
      );
    _bootstrapAuthAndLoad();
  }

  Future<void> _bootstrapAuthAndLoad() async {
    final svc = LogameeService.instance;
    final tokens = await svc.getTokens();
    final userRaw = await svc.getRawCachedUserJson();

    if (tokens != null && tokens.accessToken.isNotEmpty) {
      final tokenJson = jsonEncode(tokens.toJson());
      final injectLines = <String>[
        "localStorage.setItem('auth_tokens', ${jsonEncode(tokenJson)});",
        if (userRaw != null && userRaw.isNotEmpty)
          "localStorage.setItem('current_user', ${jsonEncode(userRaw)});",
        "window.location.replace(${jsonEncode(widget.url)});",
      ];
      _bootstrapped = true;
      await _controller.loadHtmlString(
        '<!doctype html><html><head><meta charset="utf-8"></head><body>'
        '<script>try { ${injectLines.join('\n')} } catch(e) { window.location.replace(${jsonEncode(widget.url)}); }</script>'
        '</body></html>',
        baseUrl: kBaseWebUrl,
      );
    } else {
      _bootstrapped = true;
      await _controller.loadRequest(Uri.parse(widget.url));
    }
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      backgroundColor: AppColors.surface,
      appBar: widget.isCourseLearning
          ? null
          : AppBar(title: Text(widget.title)),
      body: SafeArea(
        top: widget.isCourseLearning,
        bottom: false,
        child: Stack(
          children: [
            WebViewWidget(controller: _controller),
            if (_loading)
              const Center(child: CircularProgressIndicator()),
          ],
        ),
      ),
    );
  }
}
