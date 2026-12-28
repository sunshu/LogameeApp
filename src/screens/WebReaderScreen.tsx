import { Ionicons } from '@expo/vector-icons';
import { RouteProp, useNavigation, useRoute } from '@react-navigation/native';
import { NativeStackNavigationProp } from '@react-navigation/native-stack';
import React, { useEffect, useRef, useState } from 'react';
import {
  ActivityIndicator,
  Alert,
  Linking,
  StyleSheet,
  Text,
  TouchableOpacity,
  View,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import {
  WebView,
  WebViewMessageEvent,
  WebViewNavigation,
} from 'react-native-webview';
import { AudiobookPlayerBar } from '../components/AudiobookPlayerBar';
import { ImageViewerModal } from '../components/ImageViewerModal';
import { audiobookController, useAudiobook } from '../services/audiobook';
import { getAuthTokens, getCurrentUser } from '../services/storage';
import { BASE_WEB_URL, Colors } from '../theme/colors';
import { RootStackParamList } from '../types/navigation';

const MOBILE_CSS_INJECTION = `
(function() {
  if (!document.getElementById('logamee-mobile-style')) {
    var style = document.createElement('style');
    style.id = 'logamee-mobile-style';
    style.textContent = \`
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
        -webkit-overflow-scrolling: touch;
      }
      img, video {
        max-width: 100% !important;
        height: auto !important;
      }
    \`;
    document.head.appendChild(style);
  }

  function hideOverlappingReadingPill() {
    var nodes = document.querySelectorAll('span, div, button');
    for (var i = 0; i < nodes.length; i++) {
      var el = nodes[i];
      if (!el || el.children.length > 1) continue;
      var txt = (el.textContent || '').replace(/\\s+/g, '');
      if (txt === '阅读中') {
        var rect = el.getBoundingClientRect();
        if (rect.top >= 0 && rect.top < 110 && rect.width < 120) {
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
      if (window.ReactNativeWebView && window.ReactNativeWebView.postMessage) {
        e.preventDefault();
        e.stopPropagation();
        window.ReactNativeWebView.postMessage(JSON.stringify({ type: 'image', url: src }));
      }
    }, true);
  }

  hideOverlappingReadingPill();
  setTimeout(hideOverlappingReadingPill, 800);
  setTimeout(hideOverlappingReadingPill, 2000);
})();
true;
`;

const EXTRACT_AUDIOBOOK_JS = `
(function() {
  var root = document.querySelector('.typora-content, .markdown-body, .jinxiu-markdown, article, main');
  if (!root) {
    window.ReactNativeWebView.postMessage(JSON.stringify({ type: 'tts_paragraphs', items: [] }));
    return;
  }
  var nodes = root.querySelectorAll('h1, h2, h3, h4, p, li, blockquote');
  var out = [];
  var idx = 0;
  var loadingRe = /^(加载中|正在加载|请稍候|验证中|登录中|loading|阅读中)[\\.\\s…]*$/i;
  for (var i = 0; i < nodes.length; i++) {
    var el = nodes[i];
    if (el.closest('pre, code, table, nav, button, header, footer, aside')) continue;
    var txt = (el.innerText || el.textContent || '').replace(/\\s+/g, ' ').trim();
    if (txt.length >= 2 && !loadingRe.test(txt)) {
      el.setAttribute('data-lf-tts-idx', String(idx));
      out.push(txt);
      idx++;
    }
  }
  window.ReactNativeWebView.postMessage(JSON.stringify({ type: 'tts_paragraphs', items: out }));
})();
true;
`;

export const WebReaderScreen: React.FC = () => {
  const navigation =
    useNavigation<NativeStackNavigationProp<RootStackParamList>>();
  const route = useRoute<RouteProp<RootStackParamList, 'WebReader'>>();
  const { url, title, isCourseLearning } = route.params;

  const webViewRef = useRef<WebView | null>(null);
  const audio = useAudiobook();

  const [beforeLoadJs, setBeforeLoadJs] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [webError, setWebError] = useState<string | null>(null);
  const [reloadKey, setReloadKey] = useState(0);
  const [viewerImageUrl, setViewerImageUrl] = useState<string | null>(null);

  useEffect(() => {
    void (async () => {
      const [tokens, user] = await Promise.all([
        getAuthTokens(),
        getCurrentUser(),
      ]);
      const lines: string[] = ['(function(){ try {'];
      if (tokens?.access_token) {
        const tokenPayload = JSON.stringify({
          access_token: tokens.access_token,
          refresh_token: tokens.refresh_token || '',
          token_type: tokens.token_type || 'bearer',
        });
        lines.push(
          `localStorage.setItem('auth_tokens', ${JSON.stringify(tokenPayload)});`,
          `localStorage.setItem('token', ${JSON.stringify(tokens.access_token)});`
        );
      }
      if (user) {
        lines.push(
          `localStorage.setItem('current_user', ${JSON.stringify(JSON.stringify(user))});`
        );
      }
      lines.push('} catch(e) {} })(); true;');
      setBeforeLoadJs(lines.join('\n'));
    })();
  }, []);

  useEffect(() => {
    if (
      audio.isPlaying &&
      audio.autoScroll &&
      audio.sourceUrl === url &&
      webViewRef.current
    ) {
      const idx = audio.currentIndex;
      webViewRef.current.injectJavaScript(`
        (function() {
          var prev = document.querySelectorAll('.lf-tts-active');
          for (var i = 0; i < prev.length; i++) {
            prev[i].classList.remove('lf-tts-active');
            prev[i].style.backgroundColor = '';
          }
          var el = document.querySelector('[data-lf-tts-idx="${idx}"]');
          if (el) {
            el.classList.add('lf-tts-active');
            el.style.backgroundColor = 'rgba(38, 71, 131, 0.10)';
            el.style.borderRadius = '6px';
            el.scrollIntoView({ behavior: 'smooth', block: 'center' });
          }
        })();
        true;
      `);
    }
  }, [audio.currentIndex, audio.autoScroll, audio.isPlaying, audio.sourceUrl, url]);

  const handleShouldStartLoad = (req: { url: string }): boolean => {
    const target = req.url || '';
    if (target.startsWith('weixin://') || target.startsWith('alipays://')) {
      void Linking.openURL(target).catch(() => undefined);
      return false;
    }
    if (
      isCourseLearning &&
      (target.includes('/course-intermediate/') ||
        target === `${BASE_WEB_URL}/courses` ||
        target === `${BASE_WEB_URL}/`)
    ) {
      navigation.goBack();
      return false;
    }
    return true;
  };

  const handleNavStateChange = (navState: WebViewNavigation) => {
    const target = navState.url || '';
    if (
      isCourseLearning &&
      (target.includes('/course-intermediate/') ||
        target === `${BASE_WEB_URL}/courses`)
    ) {
      navigation.goBack();
    }
  };

  const handleMessage = (event: WebViewMessageEvent) => {
    try {
      const payload = JSON.parse(event.nativeEvent.data) as {
        type?: string;
        url?: string;
        items?: string[];
      };
      if (payload.type === 'image' && payload.url) {
        setViewerImageUrl(payload.url);
      } else if (payload.type === 'tts_paragraphs') {
        const items = Array.isArray(payload.items) ? payload.items : [];
        if (items.length === 0) {
          Alert.alert('提示', '正文仍在加载中，请稍后再试');
          return;
        }
        void audiobookController.start({
          title: title || '课程听书',
          paragraphs: items,
          sourceUrl: url,
          isCourseLearning: !!isCourseLearning,
        });
      }
    } catch {
      // ignore malformed messages
    }
  };

  const handleStartAudiobook = () => {
    if (loading || webError) {
      Alert.alert('提示', '页面加载中，请稍后再试');
      return;
    }
    webViewRef.current?.injectJavaScript(EXTRACT_AUDIOBOOK_JS);
  };

  return (
    <SafeAreaView style={styles.safe} edges={['top', 'bottom']}>
      <ImageViewerModal
        imageUrl={viewerImageUrl}
        onClose={() => setViewerImageUrl(null)}
      />

      {!isCourseLearning ? (
        <View style={styles.topBar}>
          <TouchableOpacity
            onPress={() => navigation.goBack()}
            style={styles.backBtn}
          >
            <Ionicons name="chevron-back" size={24} color={Colors.ink} />
          </TouchableOpacity>
          <Text style={styles.topTitle} numberOfLines={1}>
            {title || '逻辑帧'}
          </Text>
          <View style={styles.backBtn} />
        </View>
      ) : null}

      {beforeLoadJs === null ? (
        <View style={styles.loader}>
          <ActivityIndicator size="large" color={Colors.brandBlue} />
        </View>
      ) : (
        <View style={styles.webWrap}>
          <WebView
            key={reloadKey}
            ref={webViewRef}
            source={{ uri: url }}
            injectedJavaScriptBeforeContentLoaded={beforeLoadJs}
            injectedJavaScript={MOBILE_CSS_INJECTION}
            javaScriptEnabled
            domStorageEnabled
            allowsFullscreenVideo
            allowsInlineMediaPlayback
            mediaPlaybackRequiresUserAction={false}
            sharedCookiesEnabled
            thirdPartyCookiesEnabled
            onLoadStart={() => {
              setWebError(null);
              setLoading(true);
            }}
            onLoadEnd={() => setLoading(false)}
            onError={(e) => {
              setLoading(false);
              setWebError(
                `页面加载失败（${e.nativeEvent.description || '网络异常'}）`
              );
            }}
            onHttpError={(e) => {
              if (e.nativeEvent.statusCode >= 500) {
                setLoading(false);
                setWebError(`服务器响应异常（HTTP ${e.nativeEvent.statusCode}）`);
              }
            }}
            onRenderProcessGone={() => {
              setLoading(false);
              setWebError('网页渲染进程意外中断，请点击重新加载');
            }}
            onMessage={handleMessage}
            onShouldStartLoadWithRequest={handleShouldStartLoad}
            onNavigationStateChange={handleNavStateChange}
            style={styles.webview}
          />

          {loading && !webError ? (
            <View style={styles.loadingOverlay} pointerEvents="none">
              <ActivityIndicator size="large" color={Colors.brandBlue} />
            </View>
          ) : null}

          {webError ? (
            <View style={styles.errorOverlay}>
              <Text style={styles.errorTitle}>页面未能正常打开</Text>
              <Text style={styles.errorDesc}>{webError}</Text>
              <View style={styles.errorActions}>
                <TouchableOpacity
                  style={styles.outlineBtn}
                  onPress={() => navigation.goBack()}
                >
                  <Text style={styles.outlineText}>返回</Text>
                </TouchableOpacity>
                <TouchableOpacity
                  style={styles.retryBtn}
                  onPress={() => {
                    setWebError(null);
                    setLoading(true);
                    setReloadKey((k) => k + 1);
                  }}
                >
                  <Text style={styles.retryText}>重新加载</Text>
                </TouchableOpacity>
              </View>
            </View>
          ) : null}

          {isCourseLearning && !loading && !webError && !audio.isVisible ? (
            <TouchableOpacity
              style={styles.fab}
              activeOpacity={0.85}
              onPress={handleStartAudiobook}
            >
              <Ionicons name="headset" size={22} color="#FFFFFF" />
            </TouchableOpacity>
          ) : null}

          {audio.isVisible ? (
            <View style={styles.audioBarWrap}>
              <AudiobookPlayerBar
                isOnSourcePage={audio.sourceUrl === url}
                onOpenSource={
                  audio.sourceUrl === url
                    ? undefined
                    : () => {
                        if (!audio.sourceUrl) return;
                        navigation.replace('WebReader', {
                          url: audio.sourceUrl,
                          title: audio.title,
                          isCourseLearning: audio.sourceIsCourseLearning,
                        });
                      }
                }
              />
            </View>
          ) : null}
        </View>
      )}
    </SafeAreaView>
  );
};

const styles = StyleSheet.create({
  safe: {
    flex: 1,
    backgroundColor: Colors.surface,
  },
  topBar: {
    height: 48,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    paddingHorizontal: 8,
    borderBottomWidth: 1,
    borderBottomColor: Colors.divider,
    backgroundColor: Colors.surface,
  },
  backBtn: {
    width: 40,
    height: 40,
    alignItems: 'center',
    justifyContent: 'center',
  },
  topTitle: {
    flex: 1,
    textAlign: 'center',
    fontSize: 16,
    fontWeight: '600',
    color: Colors.ink,
  },
  webWrap: {
    flex: 1,
  },
  webview: {
    flex: 1,
    backgroundColor: Colors.surface,
  },
  loader: {
    flex: 1,
    alignItems: 'center',
    justifyContent: 'center',
  },
  loadingOverlay: {
    ...StyleSheet.absoluteFillObject,
    alignItems: 'center',
    justifyContent: 'center',
    backgroundColor: 'rgba(255,255,255,0.65)',
  },
  errorOverlay: {
    ...StyleSheet.absoluteFillObject,
    backgroundColor: Colors.background,
    alignItems: 'center',
    justifyContent: 'center',
    padding: 28,
    gap: 10,
  },
  errorTitle: {
    fontSize: 16,
    fontWeight: '700',
    color: Colors.ink,
  },
  errorDesc: {
    fontSize: 12.5,
    color: Colors.muted,
    textAlign: 'center',
  },
  errorActions: {
    flexDirection: 'row',
    gap: 12,
    marginTop: 8,
  },
  outlineBtn: {
    borderWidth: 1,
    borderColor: Colors.border,
    borderRadius: 10,
    paddingHorizontal: 18,
    paddingVertical: 10,
    backgroundColor: Colors.surface,
  },
  outlineText: {
    fontSize: 13.5,
    fontWeight: '600',
    color: Colors.ink,
  },
  retryBtn: {
    borderRadius: 10,
    paddingHorizontal: 18,
    paddingVertical: 10,
    backgroundColor: Colors.brandBlue,
  },
  retryText: {
    fontSize: 13.5,
    fontWeight: '600',
    color: '#FFFFFF',
  },
  fab: {
    position: 'absolute',
    right: 16,
    bottom: 22,
    width: 46,
    height: 46,
    borderRadius: 23,
    backgroundColor: Colors.brandBlue,
    alignItems: 'center',
    justifyContent: 'center',
    shadowColor: '#0F172A',
    shadowOpacity: 0.2,
    shadowRadius: 8,
    shadowOffset: { width: 0, height: 3 },
    elevation: 6,
  },
  audioBarWrap: {
    position: 'absolute',
    left: 0,
    right: 0,
    bottom: 0,
  },
});
