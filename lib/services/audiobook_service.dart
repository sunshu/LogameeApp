import 'dart:async';
import 'package:flutter/foundation.dart';
import 'package:flutter_tts/flutter_tts.dart';
import 'package:shared_preferences/shared_preferences.dart';

class TtsVoiceOption {
  final String name;
  final String locale;
  final String label;

  const TtsVoiceOption({
    required this.name,
    required this.locale,
    required this.label,
  });
}

class AudiobookService extends ChangeNotifier {
  AudiobookService._();
  static final AudiobookService instance = AudiobookService._();

  static const _kSpeed = 'tts_speed';
  static const _kAutoScroll = 'tts_auto_scroll';
  static const _kVoiceName = 'tts_voice_name';
  static const _kVoiceLocale = 'tts_voice_locale';

  final FlutterTts _tts = FlutterTts();
  bool _ttsInitialized = false;

  bool isVisible = false;
  bool isPlaying = false;
  String title = '';
  String? sourceUrl;
  bool sourceIsCourseLearning = true;
  List<String> paragraphs = const [];
  int currentIndex = 0;
  double speed = 1.0;
  bool autoScroll = true;
  String? selectedVoiceName;
  String? selectedVoiceLocale;
  int? sleepTimerMinutes;
  String? statusHint;

  Timer? _sleepTimer;
  int _speakToken = 0;

  String get currentText =>
      (currentIndex >= 0 && currentIndex < paragraphs.length)
          ? paragraphs[currentIndex]
          : '';

  String get progressText =>
      paragraphs.isEmpty ? '0/0' : '${currentIndex + 1}/${paragraphs.length}';

  Future<void> _ensureInit() async {
    if (_ttsInitialized) return;
    _ttsInitialized = true;
    final prefs = await SharedPreferences.getInstance();
    speed = (prefs.getDouble(_kSpeed) ?? 1.0).clamp(0.8, 2.0);
    autoScroll = prefs.getBool(_kAutoScroll) ?? true;
    selectedVoiceName = prefs.getString(_kVoiceName);
    selectedVoiceLocale = prefs.getString(_kVoiceLocale);

    try {
      await _tts.setLanguage('zh-CN');
      await _tts.setVolume(1.0);
      await _tts.setPitch(1.0);
      _tts.setCompletionHandler(() {
        if (!isPlaying) return;
        if (currentIndex + 1 < paragraphs.length) {
          currentIndex++;
          notifyListeners();
          _speakCurrent();
        } else {
          isPlaying = false;
          statusHint = '本节已朗读完毕';
          notifyListeners();
        }
      });
      _tts.setErrorHandler((msg) {
        isPlaying = false;
        statusHint = '语音播放失败，请检查系统语音设置';
        notifyListeners();
      });
    } catch (_) {}
  }

  Future<List<TtsVoiceOption>> loadChineseVoices() async {
    await _ensureInit();
    try {
      final raw = await _tts.getVoices;
      if (raw is! List) return const [];
      final out = <TtsVoiceOption>[];
      var idx = 1;
      for (final item in raw) {
        if (item is Map) {
          final locale = (item['locale'] ?? '').toString();
          final name = (item['name'] ?? '').toString();
          if (locale.toLowerCase().startsWith('zh') && name.isNotEmpty) {
            out.add(TtsVoiceOption(
              name: name,
              locale: locale,
              label: '中文音色 $idx',
            ));
            idx++;
            if (out.length >= 8) break;
          }
        }
      }
      return out;
    } catch (_) {
      return const [];
    }
  }

  Future<void> start({
    required String pageTitle,
    required List<String> rawParagraphs,
    String? url,
    bool isCourseLearning = true,
  }) async {
    await _ensureInit();
    final cleaned = rawParagraphs
        .map((e) => e.trim())
        .where((e) => e.length >= 2)
        .toList();
    if (cleaned.isEmpty) return;

    await _tts.stop();
    isVisible = true;
    isPlaying = true;
    title = pageTitle;
    sourceUrl = url;
    sourceIsCourseLearning = isCourseLearning;
    paragraphs = cleaned;
    currentIndex = 0;
    statusHint = null;
    notifyListeners();
    await _speakCurrent();
  }

  Future<void> togglePlayPause() async {
    await _ensureInit();
    if (paragraphs.isEmpty) return;
    if (isPlaying) {
      isPlaying = false;
      _speakToken++;
      await _tts.stop();
      notifyListeners();
    } else {
      isPlaying = true;
      statusHint = null;
      notifyListeners();
      await _speakCurrent();
    }
  }

  Future<void> next() async {
    if (paragraphs.isEmpty) return;
    if (currentIndex + 1 < paragraphs.length) {
      currentIndex++;
    }
    isPlaying = true;
    statusHint = null;
    notifyListeners();
    await _speakCurrent();
  }

  Future<void> previous() async {
    if (paragraphs.isEmpty) return;
    if (currentIndex > 0) {
      currentIndex--;
    }
    isPlaying = true;
    statusHint = null;
    notifyListeners();
    await _speakCurrent();
  }

  Future<void> seekTo(int index) async {
    if (paragraphs.isEmpty) return;
    currentIndex = index.clamp(0, paragraphs.length - 1);
    isPlaying = true;
    statusHint = null;
    notifyListeners();
    await _speakCurrent();
  }

  Future<void> setSpeed(double value) async {
    await _ensureInit();
    speed = value.clamp(0.8, 2.0);
    final prefs = await SharedPreferences.getInstance();
    await prefs.setDouble(_kSpeed, speed);
    notifyListeners();
    if (isPlaying) {
      await _speakCurrent();
    }
  }

  Future<void> setAutoScroll(bool enabled) async {
    autoScroll = enabled;
    final prefs = await SharedPreferences.getInstance();
    await prefs.setBool(_kAutoScroll, enabled);
    notifyListeners();
  }

  Future<void> setVoice(String? name, String? locale) async {
    await _ensureInit();
    selectedVoiceName = name;
    selectedVoiceLocale = locale;
    final prefs = await SharedPreferences.getInstance();
    if (name == null) {
      await prefs.remove(_kVoiceName);
      await prefs.remove(_kVoiceLocale);
    } else {
      await prefs.setString(_kVoiceName, name);
      await prefs.setString(_kVoiceLocale, locale ?? 'zh-CN');
    }
    notifyListeners();
    if (isPlaying) {
      await _speakCurrent();
    }
  }

  void setSleepTimer(int? minutes) {
    _sleepTimer?.cancel();
    _sleepTimer = null;
    sleepTimerMinutes = minutes;
    if (minutes != null && minutes > 0) {
      _sleepTimer = Timer(Duration(minutes: minutes), () async {
        if (isPlaying) {
          await togglePlayPause();
        }
        sleepTimerMinutes = null;
        statusHint = '定时关闭已触发';
        notifyListeners();
      });
    }
    notifyListeners();
  }

  Future<void> preview() async {
    await _ensureInit();
    await _applyTtsParams();
    await _tts.stop();
    await _tts.speak('你好，欢迎使用逻辑帧听书功能。保持专注，持续精进。');
  }

  Future<void> stopAndClose() async {
    _sleepTimer?.cancel();
    _sleepTimer = null;
    _speakToken++;
    try {
      await _tts.stop();
    } catch (_) {}
    isVisible = false;
    isPlaying = false;
    paragraphs = const [];
    currentIndex = 0;
    sleepTimerMinutes = null;
    statusHint = null;
    notifyListeners();
  }

  Future<void> _applyTtsParams() async {
    try {
      // flutter_tts rate uses 0.5 as normal on iOS/Android
      await _tts.setSpeechRate((speed * 0.5).clamp(0.35, 1.0));
      if (selectedVoiceName != null && selectedVoiceName!.isNotEmpty) {
        await _tts.setVoice({
          'name': selectedVoiceName!,
          'locale': selectedVoiceLocale ?? 'zh-CN',
        });
      }
    } catch (_) {}
  }

  Future<void> _speakCurrent() async {
    final token = ++_speakToken;
    final text = currentText;
    if (text.isEmpty) return;
    await _tts.stop();
    if (token != _speakToken || !isPlaying) return;
    await _applyTtsParams();
    try {
      await _tts.speak(text);
    } catch (_) {
      isPlaying = false;
      statusHint = '系统语音初始化失败';
      notifyListeners();
    }
  }
}
