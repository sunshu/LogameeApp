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
import { UpdateModal } from '../components/UpdateModal';
import { useAuth } from '../context/AuthContext';
import { clearAllApiCache, getReadingLaterList } from '../services/storage';
import { BASE_WEB_URL, Colors } from '../theme/colors';
import {
  getDisplayName,
  getRoleLabel,
  ReadingLaterItem,
} from '../types/api';
import { RootStackParamList } from '../types/navigation';

export const ProfileScreen: React.FC = () => {
  const navigation =
    useNavigation<NativeStackNavigationProp<RootStackParamList>>();
  const { user, isLoggedIn, signOut } = useAuth();
  const [bookmarks, setBookmarks] = useState<ReadingLaterItem[]>([]);
  const [showUpdate, setShowUpdate] = useState(false);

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
      <ScrollView contentContainerStyle={styles.content}>
        <View style={styles.hero}>
          <View style={styles.avatar}>
            <Text style={styles.avatarText}>
              {isLoggedIn ? getDisplayName(user).slice(0, 1).toUpperCase() : '访'}
            </Text>
          </View>
          <View style={styles.heroInfo}>
            <Text style={styles.heroName}>
              {isLoggedIn ? getDisplayName(user) : '访客模式'}
            </Text>
            <Text style={styles.heroRole}>
              {isLoggedIn
                ? `${getRoleLabel(user?.role)} · Lv.${user?.level ?? 1} · EXP ${user?.total_exp ?? 0}`
                : '登录以同步课程与阅读进度'}
            </Text>
          </View>
        </View>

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
            <Ionicons
              name="notifications-outline"
              size={20}
              color={Colors.brandBlue}
            />
            <Text style={styles.menuText}>通知中心</Text>
            <Ionicons name="chevron-forward" size={18} color={Colors.muted} />
          </TouchableOpacity>

          <View style={styles.divider} />

          <TouchableOpacity style={styles.menuItem} onPress={() => void handleClearCache()}>
            <Ionicons
              name="trash-outline"
              size={20}
              color={Colors.brandBlue}
            />
            <Text style={styles.menuText}>清理本地缓存</Text>
            <Ionicons name="chevron-forward" size={18} color={Colors.muted} />
          </TouchableOpacity>

          <View style={styles.divider} />

          <TouchableOpacity
            style={styles.menuItem}
            onPress={() => setShowUpdate(true)}
          >
            <Ionicons
              name="cloud-download-outline"
              size={20}
              color={Colors.brandBlue}
            />
            <View style={{ flex: 1 }}>
              <Text style={styles.menuText}>检查版本更新</Text>
              <Text style={{ fontSize: 12, color: Colors.muted, marginTop: 2 }}>
                支持切换原生 / Flutter / RN 版 · 镜像加速
              </Text>
            </View>
            <Ionicons name="chevron-forward" size={18} color={Colors.muted} />
          </TouchableOpacity>

          <View style={styles.divider} />

          <TouchableOpacity
            style={styles.menuItem}
            onPress={() => void Linking.openURL('https://www.logamee.com/')}
          >
            <Ionicons name="globe-outline" size={20} color={Colors.brandBlue} />
            <Text style={styles.menuText}>访问逻辑帧官网</Text>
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
          LogameeApp · React Native (Expo) · v0.1.0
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
    flexDirection: 'row',
    alignItems: 'center',
    backgroundColor: Colors.brandBlue,
    borderRadius: 18,
    padding: 18,
    gap: 14,
  },
  avatar: {
    width: 54,
    height: 54,
    borderRadius: 27,
    backgroundColor: 'rgba(255,255,255,0.22)',
    alignItems: 'center',
    justifyContent: 'center',
  },
  avatarText: {
    color: '#FFFFFF',
    fontSize: 22,
    fontWeight: '700',
  },
  heroInfo: {
    flex: 1,
  },
  heroName: {
    color: '#FFFFFF',
    fontSize: 18,
    fontWeight: '700',
  },
  heroRole: {
    color: '#CBD5E1',
    fontSize: 12.5,
    marginTop: 4,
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
    paddingHorizontal: 14,
    paddingTop: 14,
    paddingBottom: 8,
  },
  menuItem: {
    flexDirection: 'row',
    alignItems: 'center',
    paddingHorizontal: 14,
    paddingVertical: 14,
    gap: 12,
  },
  menuText: {
    flex: 1,
    fontSize: 15,
    color: Colors.ink,
    fontWeight: '500',
  },
  divider: {
    height: 1,
    backgroundColor: Colors.divider,
    marginLeft: 46,
  },
  bookmarkRow: {
    flexDirection: 'row',
    alignItems: 'center',
    paddingHorizontal: 14,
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
