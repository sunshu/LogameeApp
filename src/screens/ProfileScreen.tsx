import { Ionicons } from '@expo/vector-icons';
import { useFocusEffect, useNavigation } from '@react-navigation/native';
import { NativeStackNavigationProp } from '@react-navigation/native-stack';
import React, { useCallback, useState } from 'react';
import {
  Alert,
  Linking,
  ScrollView,
  StyleSheet,
  Text,
  TouchableOpacity,
  View,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { TtsSettingsModal } from '../components/TtsSettingsModal';
import { UpdateModal } from '../components/UpdateModal';
import { useAuth } from '../context/AuthContext';
import { clearAllApiCache, getReadingLaterList } from '../services/storage';
import { BASE_WEB_URL, Colors } from '../theme/colors';
import { ReadingLaterItem } from '../types/api';
import { RootStackParamList } from '../types/navigation';

const MOTIVATIONAL_QUOTES = [
  '行而不辍，未来可期。',
  '把复杂问题拆小，每天推进一点点。',
  '代码写的是逻辑，沉淀的是思维。',
  '慢一点没关系，只要方向是对的。',
  '保持好奇，持续精进。',
  '真正的高手，都是把基础练到极致的人。',
  '今天多懂一个原理，明天少踩十个坑。',
  '与其焦虑未来，不如专注当下这一节。',
  '静下心来读透一页，胜过走马观花十篇。',
  '热爱可抵岁月漫长，专注能破万难。',
];

export const ProfileScreen: React.FC = () => {
  const navigation =
    useNavigation<NativeStackNavigationProp<RootStackParamList>>();
  const { user, isLoggedIn, signOut } = useAuth();
  const [bookmarks, setBookmarks] = useState<ReadingLaterItem[]>([]);
  const [showUpdate, setShowUpdate] = useState(false);
  const [showTtsSettings, setShowTtsSettings] = useState(false);
  const [quoteIdx, setQuoteIdx] = useState(() =>
    Math.floor(Math.random() * MOTIVATIONAL_QUOTES.length)
  );

  useFocusEffect(
    useCallback(() => {
      void getReadingLaterList().then(setBookmarks);
    }, [])
  );

  const handleClearCache = async () => {
    const count = await clearAllApiCache();
    Alert.alert('缓存已清理', `已清理 ${count} 条本地接口缓存`);
  };

  const handleLogout = () => {
    Alert.alert('退出登录', '确定要退出当前账号吗？', [
      { text: '取消', style: 'cancel' },
      { text: '退出', style: 'destructive', onPress: () => void signOut() },
    ]);
  };

  return (
    <SafeAreaView style={styles.safe} edges={['top']}>
      <UpdateModal visible={showUpdate} onClose={() => setShowUpdate(false)} />
      <TtsSettingsModal
        visible={showTtsSettings}
        onClose={() => setShowTtsSettings(false)}
      />
      <ScrollView contentContainerStyle={styles.content}>
        <TouchableOpacity
          activeOpacity={0.88}
          style={styles.hero}
          onPress={() =>
            setQuoteIdx((idx) => (idx + 1) % MOTIVATIONAL_QUOTES.length)
          }
        >
          <Text style={styles.heroQuote}>{MOTIVATIONAL_QUOTES[quoteIdx]}</Text>
          <Text style={styles.heroRole}>
            {isLoggedIn
              ? `累计经验 ${user?.total_exp ?? 0} EXP · 轻触换一句`
              : '登录以同步课程与阅读进度 · 轻触换一句'}
          </Text>
        </TouchableOpacity>

        <View style={styles.sectionCard}>
          <TouchableOpacity
            style={styles.menuItem}
            onPress={() =>
              navigation.navigate('WebReader', {
                url: `${BASE_WEB_URL}/notifications`,
                title: '通知中心',
              })
            }
          >
            <View style={{ flex: 1 }}>
              <Text style={styles.menuText}>消息通知中心</Text>
              <Text style={styles.menuSub}>课程更新、答疑回复与站内公告</Text>
            </View>
            <Ionicons name="chevron-forward" size={18} color={Colors.muted} />
          </TouchableOpacity>

          <View style={styles.divider} />

          <TouchableOpacity
            style={styles.menuItem}
            onPress={() => setShowTtsSettings(true)}
          >
            <View style={{ flex: 1 }}>
              <Text style={styles.menuText}>听书语音设置</Text>
              <Text style={styles.menuSub}>朗读音色、语速与试听</Text>
            </View>
            <Ionicons name="chevron-forward" size={18} color={Colors.muted} />
          </TouchableOpacity>

          <View style={styles.divider} />

          <TouchableOpacity
            style={styles.menuItem}
            onPress={() => void handleClearCache()}
          >
            <View style={{ flex: 1 }}>
              <Text style={styles.menuText}>清理本地缓存</Text>
              <Text style={styles.menuSub}>清理本地接口与列表缓存</Text>
            </View>
            <Ionicons name="chevron-forward" size={18} color={Colors.muted} />
          </TouchableOpacity>

          <View style={styles.divider} />

          <TouchableOpacity
            style={styles.menuItem}
            onPress={() => setShowUpdate(true)}
          >
            <View style={{ flex: 1 }}>
              <Text style={styles.menuText}>检查版本更新</Text>
              <Text style={styles.menuSub}>
                支持切换原生 / Flutter / RN 版 · GitHub 直连下载
              </Text>
            </View>
            <Ionicons name="chevron-forward" size={18} color={Colors.muted} />
          </TouchableOpacity>

          <View style={styles.divider} />

          <TouchableOpacity
            style={styles.menuItem}
            onPress={() => void Linking.openURL('https://www.logamee.com/')}
          >
            <View style={{ flex: 1 }}>
              <Text style={styles.menuText}>访问逻辑帧官网</Text>
              <Text style={styles.menuSub}>https://www.logamee.com/</Text>
            </View>
            <Ionicons name="open-outline" size={16} color={Colors.muted} />
          </TouchableOpacity>
        </View>

        {bookmarks.length > 0 ? (
          <View style={styles.sectionCard}>
            <Text style={styles.sectionHeader}>
              稍后阅读 ({bookmarks.length})
            </Text>
            {bookmarks.slice(0, 6).map((item) => (
              <TouchableOpacity
                key={`${item.courseId}-${item.lessonId}`}
                style={styles.bookmarkRow}
                onPress={() =>
                  navigation.navigate('WebReader', {
                    url: `${BASE_WEB_URL}/course-learning/${item.courseId}/${item.lessonId}?via=catalog`,
                    title: item.lessonTitle,
                    isCourseLearning: true,
                    courseId: item.courseId,
                    lessonId: item.lessonId,
                    courseTitle: item.courseTitle,
                    lessonTitle: item.lessonTitle,
                  })
                }
              >
                <View style={{ flex: 1 }}>
                  <Text style={styles.bookmarkTitle} numberOfLines={1}>
                    {item.lessonTitle}
                  </Text>
                  <Text style={styles.bookmarkSub} numberOfLines={1}>
                    {item.courseTitle}
                  </Text>
                </View>
                <Ionicons
                  name="chevron-forward"
                  size={16}
                  color={Colors.muted}
                />
              </TouchableOpacity>
            ))}
          </View>
        ) : null}

        {isLoggedIn ? (
          <TouchableOpacity style={styles.logoutBtn} onPress={handleLogout}>
            <Text style={styles.logoutText}>退出登录</Text>
          </TouchableOpacity>
        ) : (
          <TouchableOpacity
            style={styles.loginBtn}
            onPress={() => void signOut()}
          >
            <Text style={styles.loginBtnText}>去登录</Text>
          </TouchableOpacity>
        )}

        <Text style={styles.versionNote}>
          LogameeApp · React Native (Expo) · v0.1.2
        </Text>
      </ScrollView>
    </SafeAreaView>
  );
};

const styles = StyleSheet.create({
  safe: {
    flex: 1,
    backgroundColor: Colors.background,
  },
  content: {
    padding: 16,
    gap: 14,
  },
  hero: {
    backgroundColor: Colors.brandBlue,
    borderRadius: 18,
    padding: 20,
  },
  heroQuote: {
    color: '#FFFFFF',
    fontSize: 17,
    fontWeight: '700',
    lineHeight: 24,
  },
  heroRole: {
    color: '#CBD5E1',
    fontSize: 12.5,
    marginTop: 8,
  },
  sectionCard: {
    backgroundColor: Colors.surface,
    borderRadius: 16,
    borderWidth: 1,
    borderColor: Colors.border,
    overflow: 'hidden',
  },
  sectionHeader: {
    fontSize: 14,
    fontWeight: '700',
    color: Colors.ink,
    paddingHorizontal: 18,
    paddingTop: 14,
    paddingBottom: 8,
  },
  menuItem: {
    flexDirection: 'row',
    alignItems: 'center',
    paddingHorizontal: 18,
    paddingVertical: 15,
    gap: 12,
  },
  menuText: {
    fontSize: 15,
    color: Colors.ink,
    fontWeight: '500',
  },
  menuSub: {
    fontSize: 12,
    color: Colors.muted,
    marginTop: 3,
  },
  divider: {
    height: 1,
    backgroundColor: Colors.divider,
    marginHorizontal: 16,
  },
  bookmarkRow: {
    flexDirection: 'row',
    alignItems: 'center',
    paddingHorizontal: 18,
    paddingVertical: 11,
    borderTopWidth: 1,
    borderTopColor: Colors.divider,
    gap: 10,
  },
  bookmarkTitle: {
    fontSize: 14,
    fontWeight: '600',
    color: Colors.ink,
  },
  bookmarkSub: {
    fontSize: 12,
    color: Colors.muted,
    marginTop: 2,
  },
  logoutBtn: {
    backgroundColor: Colors.surface,
    borderRadius: 14,
    paddingVertical: 14,
    alignItems: 'center',
    borderWidth: 1,
    borderColor: Colors.dangerSoft,
  },
  logoutText: {
    color: Colors.danger,
    fontSize: 15,
    fontWeight: '600',
  },
  loginBtn: {
    backgroundColor: Colors.brandBlue,
    borderRadius: 14,
    paddingVertical: 14,
    alignItems: 'center',
  },
  loginBtnText: {
    color: '#FFFFFF',
    fontSize: 15,
    fontWeight: '600',
  },
  versionNote: {
    textAlign: 'center',
    fontSize: 12,
    color: Colors.muted,
    marginTop: 6,
  },
});
