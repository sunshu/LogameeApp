import { Ionicons } from '@expo/vector-icons';
import { useNavigation } from '@react-navigation/native';
import { NativeStackNavigationProp } from '@react-navigation/native-stack';
import React, { useCallback, useEffect, useState } from 'react';
import {
  ActivityIndicator,
  FlatList,
  Image,
  RefreshControl,
  StyleSheet,
  Text,
  TouchableOpacity,
  View,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { useAuth } from '../context/AuthContext';
import {
  fetchMyCourses,
  fetchPublicCourses,
  getCachedMyCourses,
  getCachedPublicCourses,
} from '../services/api';
import { BASE_WEB_URL, Colors } from '../theme/colors';
import {
  CourseEnrollment,
  extractAnchorHeading,
  formatVersion,
  isTruthyFlag,
  PublicCourse,
  resolveAbsoluteUrl,
} from '../types/api';
import { RootStackParamList } from '../types/navigation';

type TabKey = 'my' | 'paid' | 'free';

export const CoursesScreen: React.FC = () => {
  const navigation =
    useNavigation<NativeStackNavigationProp<RootStackParamList>>();
  const { isLoggedIn } = useAuth();

  const [tab, setTab] = useState<TabKey>(isLoggedIn ? 'my' : 'paid');
  const [myCourses, setMyCourses] = useState<CourseEnrollment[]>([]);
  const [paidCourses, setPaidCourses] = useState<PublicCourse[]>([]);
  const [freeCourses, setFreeCourses] = useState<PublicCourse[]>([]);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);

  const loadData = useCallback(
    async (isRefresh = false) => {
      if (isRefresh) setRefreshing(true);
      else setLoading(true);

      // Hydrate from cache immediately for instant first paint
      if (!isRefresh) {
        const [cMy, cPaid, cFree] = await Promise.all([
          isLoggedIn ? getCachedMyCourses() : Promise.resolve(null),
          getCachedPublicCourses(false),
          getCachedPublicCourses(true),
        ]);
        if (cMy) setMyCourses(cMy);
        if (cPaid) setPaidCourses(cPaid);
        if (cFree) setFreeCourses(cFree);
      }

      try {
        const tasks: Promise<void>[] = [
          fetchPublicCourses(false).then(setPaidCourses).catch(() => undefined),
          fetchPublicCourses(true).then(setFreeCourses).catch(() => undefined),
        ];
        if (isLoggedIn) {
          tasks.push(fetchMyCourses().then(setMyCourses).catch(() => undefined));
        }
        await Promise.all(tasks);
      } finally {
        setLoading(false);
        setRefreshing(false);
      }
    },
    [isLoggedIn]
  );

  useEffect(() => {
    void loadData(false);
  }, [loadData]);

  const latestResume = React.useMemo(() => {
    const withLesson = myCourses.filter(
      (e) => (e.lastStudiedLessonId || e.last_studied_lesson_id) && e.course
    );
    return withLesson[0] || null;
  }, [myCourses]);

  const openResume = (enrollment: CourseEnrollment) => {
    const courseId = enrollment.courseId || enrollment.course_id || enrollment.course?.id;
    const lessonId = enrollment.lastStudiedLessonId || enrollment.last_studied_lesson_id;
    if (!courseId || !lessonId) return;
    navigation.navigate('WebReader', {
      url: `${BASE_WEB_URL}/course-learning/${courseId}/${lessonId}?via=catalog`,
      title: enrollment.course?.title || '继续学习',
      isCourseLearning: true,
      courseId,
      lessonId,
      courseTitle: enrollment.course?.title || '教材',
      lessonTitle:
        extractAnchorHeading(
          enrollment.lastStudyAnchor || enrollment.last_study_anchor
        ) || `第 ${lessonId} 节`,
    });
  };

  const renderEnrollment = ({ item }: { item: CourseEnrollment }) => {
    const course = item.course;
    if (!course) return null;
    const cover = resolveAbsoluteUrl(course.coverImage || course.cover_image);
    const progress = Math.round(item.progress ?? item.progress_percentage ?? 0);
    const version = formatVersion(
      course.promotionDisplayVersion || course.promotion_display_version
    );
    const heading = extractAnchorHeading(
      item.lastStudyAnchor || item.last_study_anchor
    );

    return (
      <TouchableOpacity
        style={styles.card}
        activeOpacity={0.82}
        onPress={() =>
          navigation.navigate('CourseDirectory', {
            courseId: course.id,
            title: course.title,
          })
        }
      >
        {cover ? (
          <Image source={{ uri: cover }} style={styles.cover} resizeMode="cover" />
        ) : (
          <View style={[styles.cover, styles.coverPlaceholder]}>
            <Ionicons name="book-outline" size={28} color={Colors.brandBlue} />
          </View>
        )}
        <View style={styles.cardBody}>
          <View style={styles.titleRow}>
            <Text style={styles.cardTitle} numberOfLines={2}>
              {course.title}
            </Text>
            {version ? (
              <View style={styles.versionBadge}>
                <Text style={styles.versionText}>{version}</Text>
              </View>
            ) : null}
          </View>
          {heading ? (
            <Text style={styles.cardSub} numberOfLines={1}>
              上次学到：{heading}
            </Text>
          ) : null}
          <View style={styles.progressRow}>
            <View style={styles.progressTrack}>
              <View
                style={[
                  styles.progressFill,
                  { width: `${Math.min(100, Math.max(0, progress))}%` },
                ]}
              />
            </View>
            <Text style={styles.progressLabel}>{progress}%</Text>
          </View>
        </View>
      </TouchableOpacity>
    );
  };

  const renderPublicCourse = ({ item }: { item: PublicCourse }) => {
    const cover = resolveAbsoluteUrl(item.cover_image || item.coverImage);
    const isFree = isTruthyFlag(item.is_free ?? item.isFree);
    const version = formatVersion(item.promotion_display_version);

    return (
      <TouchableOpacity
        style={styles.card}
        activeOpacity={0.82}
        onPress={() =>
          navigation.navigate('CourseDirectory', {
            courseId: item.id,
            title: item.title,
          })
        }
      >
        {cover ? (
          <Image source={{ uri: cover }} style={styles.cover} resizeMode="cover" />
        ) : (
          <View style={[styles.cover, styles.coverPlaceholder]}>
            <Ionicons name="library-outline" size={28} color={Colors.brandBlue} />
          </View>
        )}
        <View style={styles.cardBody}>
          <View style={styles.titleRow}>
            <Text style={styles.cardTitle} numberOfLines={2}>
              {item.title}
            </Text>
          </View>
          {item.subtitle || item.description ? (
            <Text style={styles.cardSub} numberOfLines={2}>
              {item.subtitle || item.description}
            </Text>
          ) : null}
          <View style={styles.metaRow}>
            <View
              style={[
                styles.tagChip,
                isFree ? styles.freeChip : styles.paidChip,
              ]}
            >
              <Text
                style={[
                  styles.tagChipText,
                  isFree ? styles.freeChipText : styles.paidChipText,
                ]}
              >
                {isFree ? '免费教材' : '多模态教材'}
              </Text>
            </View>
            {version ? (
              <View style={styles.versionBadge}>
                <Text style={styles.versionText}>{version}</Text>
              </View>
            ) : null}
          </View>
        </View>
      </TouchableOpacity>
    );
  };

  return (
    <SafeAreaView style={styles.safe} edges={['top']}>
      <View style={styles.header}>
        <View style={styles.headerLeft}>
          <Image
            source={require('../../assets/logo.png')}
            style={styles.headerLogo}
          />
          <Text style={styles.headerTitle}>逻辑帧</Text>
        </View>
        <TouchableOpacity
          onPress={() =>
            navigation.navigate('WebReader', {
              url: `${BASE_WEB_URL}/notifications`,
              title: '通知中心',
            })
          }
          style={styles.iconBtn}
        >
          <Ionicons
            name="notifications-outline"
            size={22}
            color={Colors.brandBlueDeep}
          />
        </TouchableOpacity>
      </View>

      {latestResume ? (
        <TouchableOpacity
          style={styles.resumeBanner}
          activeOpacity={0.85}
          onPress={() => openResume(latestResume)}
        >
          <View style={styles.resumeLeft}>
            <Text style={styles.resumeEyebrow}>继续学习</Text>
            <Text style={styles.resumeTitle} numberOfLines={1}>
              {latestResume.course?.title}
            </Text>
            <Text style={styles.resumeSub} numberOfLines={1}>
              {extractAnchorHeading(
                latestResume.lastStudyAnchor || latestResume.last_study_anchor
              ) || '点击回到上次阅读进度'}
            </Text>
          </View>
          <View style={styles.resumeBtn}>
            <Ionicons name="play" size={16} color="#FFFFFF" />
          </View>
        </TouchableOpacity>
      ) : null}

      <View style={styles.segmentWrap}>
        {(
          [
            { key: 'my', label: '我的教材' },
            { key: 'paid', label: '多模态教材' },
            { key: 'free', label: '免费教材' },
          ] as { key: TabKey; label: string }[]
        ).map((item) => {
          const active = tab === item.key;
          return (
            <TouchableOpacity
              key={item.key}
              style={[styles.segmentBtn, active && styles.segmentBtnActive]}
              onPress={() => setTab(item.key)}
            >
              <Text
                style={[styles.segmentText, active && styles.segmentTextActive]}
              >
                {item.label}
              </Text>
            </TouchableOpacity>
          );
        })}
      </View>

      {loading &&
      myCourses.length === 0 &&
      paidCourses.length === 0 &&
      freeCourses.length === 0 ? (
        <View style={styles.center}>
          <ActivityIndicator size="large" color={Colors.brandBlue} />
        </View>
      ) : tab === 'my' ? (
        <FlatList
          data={myCourses}
          keyExtractor={(item) => `my-${item.id}`}
          renderItem={renderEnrollment}
          contentContainerStyle={styles.listContent}
          refreshControl={
            <RefreshControl
              refreshing={refreshing}
              onRefresh={() => void loadData(true)}
              tintColor={Colors.brandBlue}
            />
          }
          ListEmptyComponent={
            <View style={styles.emptyBox}>
              <Text style={styles.emptyText}>
                {isLoggedIn ? '暂无已加入的教材' : '登录后查看「我的教材」'}
              </Text>
            </View>
          }
        />
      ) : (
        <FlatList
          data={tab === 'paid' ? paidCourses : freeCourses}
          keyExtractor={(item) => `${tab}-${item.id}`}
          renderItem={renderPublicCourse}
          contentContainerStyle={styles.listContent}
          refreshControl={
            <RefreshControl
              refreshing={refreshing}
              onRefresh={() => void loadData(true)}
              tintColor={Colors.brandBlue}
            />
          }
          ListEmptyComponent={
            <View style={styles.emptyBox}>
              <Text style={styles.emptyText}>暂无教材数据，下拉刷新重试</Text>
            </View>
          }
        />
      )}
    </SafeAreaView>
  );
};

const styles = StyleSheet.create({
  safe: {
    flex: 1,
    backgroundColor: Colors.background,
  },
  header: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    paddingHorizontal: 16,
    paddingVertical: 10,
    backgroundColor: Colors.surface,
    borderBottomWidth: 1,
    borderBottomColor: Colors.divider,
  },
  headerLeft: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 10,
  },
  headerLogo: {
    width: 28,
    height: 28,
    borderRadius: 6,
  },
  headerTitle: {
    fontSize: 19,
    fontWeight: '700',
    color: Colors.brandBlueDeep,
  },
  iconBtn: {
    padding: 6,
  },
  resumeBanner: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    marginHorizontal: 16,
    marginTop: 12,
    padding: 14,
    borderRadius: 14,
    backgroundColor: Colors.brandBlue,
  },
  resumeLeft: {
    flex: 1,
    marginRight: 12,
  },
  resumeEyebrow: {
    fontSize: 11,
    color: '#CBD5E1',
    fontWeight: '600',
  },
  resumeTitle: {
    fontSize: 15,
    fontWeight: '700',
    color: '#FFFFFF',
    marginTop: 2,
  },
  resumeSub: {
    fontSize: 12,
    color: '#E2E8F0',
    marginTop: 2,
  },
  resumeBtn: {
    width: 36,
    height: 36,
    borderRadius: 18,
    backgroundColor: 'rgba(255,255,255,0.2)',
    alignItems: 'center',
    justifyContent: 'center',
  },
  segmentWrap: {
    flexDirection: 'row',
    marginHorizontal: 16,
    marginTop: 12,
    marginBottom: 8,
    backgroundColor: Colors.brandBlueSoft,
    borderRadius: 12,
    padding: 4,
  },
  segmentBtn: {
    flex: 1,
    paddingVertical: 8,
    borderRadius: 9,
    alignItems: 'center',
  },
  segmentBtnActive: {
    backgroundColor: Colors.surface,
  },
  segmentText: {
    fontSize: 13,
    fontWeight: '600',
    color: Colors.muted,
  },
  segmentTextActive: {
    color: Colors.brandBlue,
  },
  listContent: {
    padding: 16,
    paddingTop: 8,
    gap: 12,
  },
  card: {
    flexDirection: 'row',
    backgroundColor: Colors.surface,
    borderRadius: 14,
    padding: 12,
    borderWidth: 1,
    borderColor: Colors.border,
    gap: 12,
  },
  cover: {
    width: 84,
    height: 108,
    borderRadius: 10,
    backgroundColor: Colors.brandBlueSoft,
  },
  coverPlaceholder: {
    alignItems: 'center',
    justifyContent: 'center',
  },
  cardBody: {
    flex: 1,
    justifyContent: 'space-between',
  },
  titleRow: {
    flexDirection: 'row',
    alignItems: 'flex-start',
    justifyContent: 'space-between',
    gap: 6,
  },
  cardTitle: {
    flex: 1,
    fontSize: 15,
    fontWeight: '700',
    color: Colors.ink,
    lineHeight: 21,
  },
  cardSub: {
    fontSize: 12.5,
    color: Colors.muted,
    marginTop: 4,
    lineHeight: 18,
  },
  progressRow: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
    marginTop: 10,
  },
  progressTrack: {
    flex: 1,
    height: 6,
    borderRadius: 3,
    backgroundColor: Colors.brandBlueSoft,
    overflow: 'hidden',
  },
  progressFill: {
    height: '100%',
    backgroundColor: Colors.accentTeal,
    borderRadius: 3,
  },
  progressLabel: {
    fontSize: 12,
    fontWeight: '600',
    color: Colors.accentTeal,
  },
  metaRow: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
    marginTop: 8,
  },
  tagChip: {
    paddingHorizontal: 8,
    paddingVertical: 3,
    borderRadius: 6,
  },
  freeChip: {
    backgroundColor: Colors.accentTealSoft,
  },
  paidChip: {
    backgroundColor: Colors.brandBlueSoft,
  },
  tagChipText: {
    fontSize: 11,
    fontWeight: '600',
  },
  freeChipText: {
    color: Colors.accentTeal,
  },
  paidChipText: {
    color: Colors.brandBlue,
  },
  versionBadge: {
    paddingHorizontal: 6,
    paddingVertical: 2,
    borderRadius: 6,
    backgroundColor: Colors.background,
    borderWidth: 1,
    borderColor: Colors.border,
  },
  versionText: {
    fontSize: 11,
    color: Colors.muted,
    fontWeight: '600',
  },
  center: {
    flex: 1,
    alignItems: 'center',
    justifyContent: 'center',
  },
  emptyBox: {
    paddingVertical: 64,
    alignItems: 'center',
  },
  emptyText: {
    fontSize: 14,
    color: Colors.muted,
  },
});
