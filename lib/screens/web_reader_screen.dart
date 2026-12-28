import 'dart:convert';
import 'package:flutter/material.dart';
import 'package:webview_flutter/webview_flutter.dart';
import '../services/audiobook_service.dart';
import '../services/logamee_service.dart';
import '../theme/app_theme.dart';
import '../widgets/audiobook_player_bar.dart';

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
  String? _webError;
  int _lastScrolledIdx = -1;

  static const String _mobileCssJs = r'''
(function() {
  if (!document.getElementById('logamee-mobile-style')) {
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
  }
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
  if (!window.__lfImgHooked) {
    window.__lfImgHooked = true;
    document.addEventListener('click', function(e) {
      var t = e.target;
      if (!t || t.tagName !== 'IMG') return;
      if (!t.closest('.typora-content, .markdown-body, .jinxiu-markdown, article, main')) return;
      var src = t.currentSrc || t.src;
      if (!src || src.indexOf('data:') === 0) return;
      if (window.FlutterImageBridge && window.FlutterImageBridge.postMessage) {
        e.preventDefault();
        e.stopPropagation();
        window.FlutterImageBridge.postMessage(src);
      }
    }, true);
  }
  hideReadingPill();
  setTimeout(hideReadingPill, 800);
  setTimeout(hideReadingPill, 2000);
})();
''';

  @override
  void initState() {
    super.initState();
    AudiobookService.instance.addListener(_onAudioChanged);
    _controller = WebViewController()
      ..setJavaScriptMode(JavaScriptMode.unrestricted)
      ..setBackgroundColor(AppColors.surface)
      ..addJavaScriptChannel(
        'FlutterImageBridge',
        onMessageReceived: (msg) {
          if (mounted && msg.message.isNotEmpty) {
            _openImageViewer(msg.message);
          }
        },
      )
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
          onPageStarted: (_) {
            if (mounted) {
              setState(() {
                _webError = null;
                _loading = true;
              });
            }
          },
          onPageFinished: (_) async {
            if (_bootstrapped) {
              await _controller.runJavaScript(_mobileCssJs);
              if (mounted) setState(() => _loading = false);
            }
          },
          onWebResourceError: (err) {
            if (err.isForMainFrame == true && mounted) {
              setState(() {
                _loading = false;
                _webError = '页面加载失败（${err.description} / ${err.errorCode}）';
              });
            }
          },
          onHttpError: (err) {
            final status = err.response?.statusCode ?? 0;
            if (status >= 500 && mounted) {
              setState(() {
                _loading = false;
                _webError = '服务器响应异常（HTTP $status）';
              });
            }
          },
        ),
      );
    _bootstrapAuthAndLoad();
  }

  @override
  void dispose() {
    AudiobookService.instance.removeListener(_onAudioChanged);
    super.dispose();
  }

  void _onAudioChanged() {
    final audio = AudiobookService.instance;
    if (audio.isPlaying &&
        audio.autoScroll &&
        audio.sourceUrl == widget.url &&
        audio.currentIndex != _lastScrolledIdx) {
      _lastScrolledIdx = audio.currentIndex;
      final idx = audio.currentIndex;
      _controller.runJavaScript('''
        (function() {
          var prev = document.querySelectorAll('.lf-tts-active');
          for (var i = 0; i < prev.length; i++) {
            prev[i].classList.remove('lf-tts-active');
            prev[i].style.backgroundColor = '';
          }
          var el = document.querySelector('[data-lf-tts-idx="$idx"]');
          if (el) {
            el.classList.add('lf-tts-active');
            el.style.backgroundColor = 'rgba(38, 71, 131, 0.10)';
            el.style.borderRadius = '6px';
            el.scrollIntoView({ behavior: 'smooth', block: 'center' });
          }
        })();
      ''');
    }
  }

  void _openImageViewer(String imageUrl) {
    showDialog<void>(
      context: context,
      barrierColor: Colors.black.withValues(alpha: 0.92),
      builder: (ctx) => Dialog.fullscreen(
        backgroundColor: Colors.black,
        child: Stack(
          children: [
            Center(
              child: InteractiveViewer(
                minScale: 1.0,
                maxScale: 4.0,
                child: Image.network(imageUrl, fit: BoxFit.contain),
              ),
            ),
            Positioned(
              top: MediaQuery.of(ctx).padding.top + 12,
              right: 16,
              child: IconButton(
                style: IconButton.styleFrom(backgroundColor: Colors.white12),
                icon: const Icon(Icons.close, color: Colors.white),
                onPressed: () => Navigator.of(ctx).pop(),
              ),
            ),
          ],
        ),
      ),
    );
  }

  Future<void> _startAudiobook() async {
    if (_loading || _webError != null) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(content: Text('页面加载中，请稍后再试')),
        );
      }
      return;
    }
    try {
      final raw = await _controller.runJavaScriptReturningResult(r'''
        (function() {
          var root = document.querySelector('.typora-content, .markdown-body, .jinxiu-markdown, article, main');
          if (!root) return JSON.stringify([]);
          var nodes = root.querySelectorAll('h1, h2, h3, h4, p, li, blockquote');
          var out = [];
          var idx = 0;
          var loadingRe = /^(加载中|正在加载|请稍候|验证中|登录中|loading|阅读中)[\.\s…]*$/i;
          for (var i = 0; i < nodes.length; i++) {
            var el = nodes[i];
            if (el.closest('pre, code, table, nav, button, header, footer, aside')) continue;
            var txt = (el.innerText || el.textContent || '').replace(/\s+/g, ' ').trim();
            if (txt.length >= 2 && !loadingRe.test(txt)) {
              el.setAttribute('data-lf-tts-idx', String(idx));
              out.push(txt);
              idx++;
            }
          }
          return JSON.stringify(out);
        })();
      ''');
      dynamic decoded = jsonDecode(raw.toString());
      if (decoded is String) decoded = jsonDecode(decoded);
      final list = (decoded is List)
          ? decoded.map((e) => e.toString()).where((e) => e.isNotEmpty).toList()
          : <String>[];
      if (list.isEmpty) {
        if (mounted) {
          ScaffoldMessenger.of(context).showSnackBar(
            const SnackBar(content: Text('正文仍在加载中，请稍后再试')),
          );
        }
        return;
      }
      await AudiobookService.instance.start(
        pageTitle: widget.title,
        rawParagraphs: list,
        url: widget.url,
        isCourseLearning: widget.isCourseLearning,
      );
    } catch (_) {}
  }

  Future<void> _bootstrapAuthAndLoad() async {
    final svc = LogameeService.instance;
    final tokens = await svc.getTokens();
    final userRaw = await svc.getRawCachedUserJson();

    if (tokens != null && tokens.accessToken.isNotEmpty) {
      final tokenJson = jsonEncode(tokens.toJson());
      final injectLines = <String>[
        "localStorage.setItem('auth_tokens', ${jsonEncode(tokenJson)});",
        "localStorage.setItem('token', ${jsonEncode(tokens.accessToken)});",
        if (userRaw != null && userRaw.isNotEmpty)
          "localStorage.setItem('current_user', ${jsonEncode(userRaw)});",
        "window.location.replace(${jsonEncode(widget.url)});",
      ];
      _bootstrapped = true;
      await _controller.loadHtmlString(
        '<!doctype html><html><head><meta charset="utf-8"></head>'
        '<body style="margin:0;background:#F5F7FB;">'
        '<script>try { ${injectLines.join('\n')} } catch(e) { window.location.href = ${jsonEncode(widget.url)}; }</script>'
        '</body></html>',
        baseUrl: '$kBaseWebUrl/',
      );
    } else {
      _bootstrapped = true;
      await _controller.loadRequest(Uri.parse(widget.url));
    }
  }

  @override
  Widget build(BuildContext context) {
    final audio = AudiobookService.instance;
    return Scaffold(
      backgroundColor: AppColors.surface,
      appBar: widget.isCourseLearning
          ? null
          : AppBar(title: Text(widget.title)),
      body: SafeArea(
        top: widget.isCourseLearning,
        bottom: false,
        child: ListenableBuilder(
          listenable: audio,
          builder: (context, _) {
            return Stack(
              children: [
                WebViewWidget(controller: _controller),
                if (_loading && _webError == null)
                  const Center(child: CircularProgressIndicator()),
                if (_webError != null)
                  Container(
                    color: AppColors.background,
                    padding: const EdgeInsets.all(28),
                    alignment: Alignment.center,
                    child: Column(
                      mainAxisSize: MainAxisSize.min,
                      children: [
                        const Text(
                          '页面未能正常打开',
                          style: TextStyle(
                            fontSize: 16,
                            fontWeight: FontWeight.w700,
                            color: AppColors.ink,
                          ),
                        ),
                        const SizedBox(height: 8),
                        Text(
                          _webError!,
                          textAlign: TextAlign.center,
                          style: const TextStyle(
                            fontSize: 12.5,
                            color: AppColors.muted,
                          ),
                        ),
                        const SizedBox(height: 18),
                        Row(
                          mainAxisSize: MainAxisSize.min,
                          children: [
                            OutlinedButton(
                              onPressed: () => Navigator.of(context).pop(),
                              child: const Text('返回'),
                            ),
                            const SizedBox(width: 12),
                            FilledButton(
                              style: FilledButton.styleFrom(
                                backgroundColor: AppColors.brandBlue,
                              ),
                              onPressed: () {
                                setState(() {
                                  _webError = null;
                                  _loading = true;
                                });
                                _controller.loadRequest(Uri.parse(widget.url));
                              },
                              child: const Text('重新加载'),
                            ),
                          ],
                        ),
                      ],
                    ),
                  ),
                if (widget.isCourseLearning &&
                    !_loading &&
                    _webError == null &&
                    !audio.isVisible)
                  Positioned(
                    right: 16,
                    bottom: 22 + MediaQuery.of(context).padding.bottom,
                    child: FloatingActionButton.small(
                      backgroundColor: AppColors.brandBlue,
                      foregroundColor: Colors.white,
                      onPressed: _startAudiobook,
                      child: const Icon(Icons.headphones),
                    ),
                  ),
                if (audio.isVisible)
                  Positioned(
                    left: 0,
                    right: 0,
                    bottom: MediaQuery.of(context).padding.bottom,
                    child: AudiobookPlayerBar(
                      isOnSourcePage: audio.sourceUrl == widget.url,
                      onOpenSource: audio.sourceUrl == widget.url
                          ? null
                          : () {
                              final url = audio.sourceUrl;
                              if (url == null || url.isEmpty) return;
                              Navigator.of(context).pushReplacement(
                                MaterialPageRoute(
                                  builder: (_) => WebReaderScreen(
                                    url: url,
                                    title: audio.title,
                                    isCourseLearning:
                                        audio.sourceIsCourseLearning,
                                  ),
                                ),
                              );
                            },
                    ),
                  ),
              ],
            );
          },
        ),
      ),
    );
  }
}
