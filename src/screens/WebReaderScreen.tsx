import { Ionicons } from '@expo/vector-icons';
import { RouteProp, useNavigation, useRoute } from '@react-navigation/native';
import { NativeStackNavigationProp } from '@react-navigation/native-stack';
import React, { useEffect, useState } from 'react';
import {
  ActivityIndicator,
  Linking,
  StyleSheet,
  Text,
  TouchableOpacity,
  View,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { WebView, WebViewNavigation } from 'react-native-webview';
import { getAuthTokens, getCurrentUser } from '../services/storage';
import { BASE_WEB_URL, Colors } from '../theme/colors';
import { RootStackParamList } from '../types/navigation';

const MOBILE_CSS_INJECTION = `
(function() {
  if (document.getElementById('logamee-mobile-style')) return;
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
  hideOverlappingReadingPill();
  setTimeout(hideOverlappingReadingPill, 800);
  setTimeout(hideOverlappingReadingPill, 2000);
})();
true;
`;

export const WebReaderScreen: React.FC = () => {
  const navigation =
    useNavigation<NativeStackNavigationProp<RootStackParamList>>();
  const route = useRoute<RouteProp<RootStackParamList, 'WebReader'>>();
  const { url, title, isCourseLearning } = route.params;

  const [beforeLoadJs, setBeforeLoadJs] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);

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
          `localStorage.setItem('auth_tokens', ${JSON.stringify(tokenPayload)});`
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

  return (
    <SafeAreaView style={styles.safe} edges={['top']}>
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
            onLoadEnd={() => setLoading(false)}
            onShouldStartLoadWithRequest={handleShouldStartLoad}
            onNavigationStateChange={handleNavStateChange}
            style={styles.webview}
          />
          {loading ? (
            <View style={styles.loadingOverlay} pointerEvents="none">
              <ActivityIndicator size="large" color={Colors.brandBlue} />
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
});
