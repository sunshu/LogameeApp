import { Ionicons } from '@expo/vector-icons';
import { RouteProp, useNavigation, useRoute } from '@react-navigation/native';
import { NativeStackNavigationProp } from '@react-navigation/native-stack';
import React, { useCallback, useEffect, useState } from 'react';
import {
  ActivityIndicator,
  ScrollView,
  StyleSheet,
  Text,
  TouchableOpacity,
  View,
} from 'react-native';
import {
  fetchCompletedLessons,
  fetchCourseChapters,
  fetchCourseDetail,
  fetchEnrollmentByCourse,
  fetchQaQuestions,
  getCachedCourseChapters,
} from '../services/api';
import { getReadingLaterList, toggleReadingLater } from '../services/storage';
import { BASE_WEB_URL, Colors } from '../theme/colors';
import {
  CourseChapter,
  CourseEnrollment,
  CourseLesson,
  extractAnchorHeading,
  formatShortDate,
  getDisplayName,
  PublicCourse,
  QaQuestion,
} from '../types/api';
import { RootStackParamList } from '../types/navigation';

export const CourseDirectoryScreen: React.FC = () => {
  const navigation =
    useNavigation<NativeStackNavigationProp<RootStackParamList>>();
  const route = useRoute<RouteProp<RootStackParamList, 'CourseDirectory'>>();
  const { courseId, title } = route.params;

  const [course, setCourse] = useState<PublicCourse | null>(null);
  const [chapters, setChapters] = useState<CourseChapter[]>([]);
  const [completedIds, setCompletedIds] = useState<Set<number>>(new Set());
  const [enrollment, setEnrollment] = useState<CourseEnrollment | null>(null);
  const [qaList, setQaList] = useState<QaQuestion[]>([]);
  const [savedLessonIds, setSavedLessonIds] = useState<Set<number>>(new Set());
  const [expanded, setExpanded] = useState<Record<number, boolean>>({});
  const [activeTab, setActiveTab] = useState<'chapters' | 'qa'>('chapters');
  const [loading, setLoading] = useState(true);

  const loadAll = useCallback(async () => {
    setLoading(true);
    const cachedChapters = await getCachedCourseChapters(courseId);
    if (cachedChapters && cachedChapters.length > 0) {
      setChapters(cachedChapters);
      setExpanded({ [cachedChapters[0].id]: true });
    }

    const saved = await getReadingLaterList();
    setSavedLessonIds(
      new Set(saved.filter((s) => s.courseId === courseId).map((s) => s.lessonId))
    );

    try {
      const [cDetail, cChapters, cCompleted, cEnroll, cQa] = await Promise.all([
        fetchCourseDetail(courseId).catch(() => null),
        fetchCourseChapters(courseId).catch(() => []),
        fetchCompletedLessons(courseId),
        fetchEnrollmentByCourse(courseId),
        fetchQaQuestions('latest', courseId, 1, 20).catch(() => []),
      ]);
      if (cDetail) setCourse(cDetail);
      if (cChapters.length > 0) {
        setChapters(cChapters);
        setExpanded((prev) =>
          Object.keys(prev).length > 0 ? prev : { [cChapters[0].id]: true }
        );
      }
      setCompletedIds(new Set(cCompleted));
      setEnrollment(cEnroll);
      setQaList(cQa);
    } finally {
      setLoading(false);
    }
  }, [courseId]);

  useEffect(() => {
    void loadAll();
  }, [loadAll]);

  const totalLessons = chapters.reduce(
    (sum, ch) => sum + (ch.lessons?.length || 0),
    0
  );
  const completedCount = completedIds.size;
  const progress =
    totalLessons > 0 ? Math.round((completedCount / totalLessons) * 100) : 0;

  const openLesson = (lesson: CourseLesson) => {
    navigation.navigate('WebReader', {
      url: `${BASE_WEB_URL}/course-learning/${courseId}/${lesson.id}?via=catalog`,
      title: lesson.title,
      isCourseLearning: true,
      courseId,
      lessonId: lesson.id,
      courseTitle: course?.title || title || '教材',
      lessonTitle: lesson.title,
    });
  };

  const handleToggleBookmark = async (lesson: CourseLesson) => {
    const res = await toggleReadingLater({
      courseId,
      lessonId: lesson.id,
      courseTitle: course?.title || title || '教材',
      lessonTitle: lesson.title,
    });
    setSavedLessonIds(
      new Set(res.list.filter((s) => s.courseId === courseId).map((s) => s.lessonId))
    );
  };

  const lastLessonId =
    enrollment?.lastStudiedLessonId || enrollment?.last_studied_lesson_id;
  const lastHeading = extractAnchorHeading(
    enrollment?.lastStudyAnchor || enrollment?.last_study_anchor
  );

  return (
    <ScrollView style={styles.container} contentContainerStyle={styles.content}>
      <View style={styles.heroCard}>
        <Text style={styles.heroTitle}>{course?.title || title || '教材目录'}</Text>
        {course?.subtitle ? (
          <Text style={styles.heroSub}>{course.subtitle}</Text>
        ) : null}

        <View style={styles.statsRow}>
          <Text style={styles.statsText}>
            共 {chapters.length} 章 · {totalLessons} 节
          </Text>
          <Text style={styles.statsProgress}>
            已学 {completedCount}/{totalLessons} ({progress}%)
          </Text>
        </View>
        <View style={styles.progressTrack}>
          <View style={[styles.progressFill, { width: `${progress}%` }]} />
        </View>

        {lastLessonId ? (
          <TouchableOpacity
            style={styles.continueBtn}
            activeOpacity={0.85}
            onPress={() =>
              navigation.navigate('WebReader', {
                url: `${BASE_WEB_URL}/course-learning/${courseId}/${lastLessonId}?via=catalog`,
                title: lastHeading || '继续学习',
                isCourseLearning: true,
                courseId,
                lessonId: lastLessonId,
                courseTitle: course?.title || title || '教材',
                lessonTitle: lastHeading || `第 ${lastLessonId} 节`,
              })
            }
          >
            <Ionicons name="play-circle" size={18} color="#FFFFFF" />
            <Text style={styles.continueBtnText} numberOfLines={1}>
              继续阅读：{lastHeading || `第 ${lastLessonId} 节`}
            </Text>
          </TouchableOpacity>
        ) : null}
      </View>

      <View style={styles.tabRow}>
        <TouchableOpacity
          style={[styles.tabBtn, activeTab === 'chapters' && styles.tabBtnActive]}
          onPress={() => setActiveTab('chapters')}
        >
          <Text
            style={[
              styles.tabText,
              activeTab === 'chapters' && styles.tabTextActive,
            ]}
          >
            章节目录 ({chapters.length})
          </Text>
        </TouchableOpacity>
        <TouchableOpacity
          style={[styles.tabBtn, activeTab === 'qa' && styles.tabBtnActive]}
          onPress={() => setActiveTab('qa')}
        >
          <Text
            style={[styles.tabText, activeTab === 'qa' && styles.tabTextActive]}
          >
            本课问答 ({qaList.length})
          </Text>
        </TouchableOpacity>
      </View>

      {loading && chapters.length === 0 ? (
        <ActivityIndicator
          size="large"
          color={Colors.brandBlue}
          style={{ marginTop: 40 }}
        />
      ) : activeTab === 'chapters' ? (
        <View style={styles.chapterList}>
          {chapters.map((chapter) => {
            const isOpen = !!expanded[chapter.id];
            const lessons = chapter.lessons || [];
            return (
              <View key={chapter.id} style={styles.chapterCard}>
                <TouchableOpacity
                  style={styles.chapterHeader}
                  onPress={() =>
                    setExpanded((prev) => ({
                      ...prev,
                      [chapter.id]: !prev[chapter.id],
                    }))
                  }
                >
                  <View style={{ flex: 1 }}>
                    <Text style={styles.chapterTitle}>{chapter.title}</Text>
                    <Text style={styles.chapterMeta}>{lessons.length} 小节</Text>
                  </View>
                  <Ionicons
                    name={isOpen ? 'chevron-up' : 'chevron-down'}
                    size={20}
                    color={Colors.muted}
                  />
                </TouchableOpacity>

                {isOpen
                  ? lessons.map((lesson) => {
                      const done = completedIds.has(lesson.id);
                      const saved = savedLessonIds.has(lesson.id);
                      return (
                        <View key={lesson.id} style={styles.lessonRow}>
                          <TouchableOpacity
                            style={styles.lessonMain}
                            onPress={() => openLesson(lesson)}
                          >
                            <Ionicons
                              name={
                                done
                                  ? 'checkmark-circle'
                                  : 'document-text-outline'
                              }
                              size={18}
                              color={done ? Colors.accentTeal : Colors.muted}
                            />
                            <Text
                              style={[
                                styles.lessonTitle,
                                done && styles.lessonDone,
                              ]}
                              numberOfLines={2}
                            >
                              {lesson.title}
                            </Text>
                          </TouchableOpacity>
                          <TouchableOpacity
                            style={styles.bookmarkBtn}
                            onPress={() => void handleToggleBookmark(lesson)}
                          >
                            <Ionicons
                              name={saved ? 'bookmark' : 'bookmark-outline'}
                              size={18}
                              color={saved ? Colors.brandBlue : Colors.muted}
                            />
                          </TouchableOpacity>
                        </View>
                      );
                    })
                  : null}
              </View>
            );
          })}
        </View>
      ) : (
        <View style={styles.chapterList}>
          {qaList.length === 0 ? (
            <Text style={styles.emptyText}>本教材暂无问答</Text>
          ) : (
            qaList.map((q) => (
              <TouchableOpacity
                key={q.id}
                style={styles.qaCard}
                onPress={() =>
                  navigation.navigate('QaDetail', {
                    questionId: q.id,
                    title: q.title,
                  })
                }
              >
                <Text style={styles.qaTitle}>{q.title}</Text>
                <Text style={styles.qaMeta}>
                  {getDisplayName(q.author)} · {formatShortDate(q.created_at)}
                </Text>
              </TouchableOpacity>
            ))
          )}
        </View>
      )}
    </ScrollView>
  );
};

const styles = StyleSheet.create({
  container: {
    flex: 1,
    backgroundColor: Colors.background,
  },
  content: {
    padding: 16,
    paddingBottom: 32,
  },
  heroCard: {
    backgroundColor: Colors.surface,
    borderRadius: 16,
    padding: 16,
    borderWidth: 1,
    borderColor: Colors.border,
  },
  heroTitle: {
    fontSize: 19,
    fontWeight: '700',
    color: Colors.ink,
    lineHeight: 26,
  },
  heroSub: {
    fontSize: 13,
    color: Colors.muted,
    marginTop: 6,
    lineHeight: 19,
  },
  statsRow: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    marginTop: 14,
    marginBottom: 8,
  },
  statsText: {
    fontSize: 12.5,
    color: Colors.muted,
  },
  statsProgress: {
    fontSize: 12.5,
    fontWeight: '600',
    color: Colors.accentTeal,
  },
  progressTrack: {
    height: 7,
    borderRadius: 4,
    backgroundColor: Colors.brandBlueSoft,
    overflow: 'hidden',
  },
  progressFill: {
    height: '100%',
    backgroundColor: Colors.accentTeal,
  },
  continueBtn: {
    marginTop: 14,
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
    backgroundColor: Colors.brandBlue,
    paddingVertical: 11,
    paddingHorizontal: 14,
    borderRadius: 12,
  },
  continueBtnText: {
    flex: 1,
    color: '#FFFFFF',
    fontSize: 13.5,
    fontWeight: '600',
  },
  tabRow: {
    flexDirection: 'row',
    gap: 10,
    marginTop: 16,
    marginBottom: 12,
  },
  tabBtn: {
    flex: 1,
    paddingVertical: 10,
    borderRadius: 10,
    backgroundColor: Colors.surface,
    borderWidth: 1,
    borderColor: Colors.border,
    alignItems: 'center',
  },
  tabBtnActive: {
    backgroundColor: Colors.brandBlueSoft,
    borderColor: Colors.brandBlue,
  },
  tabText: {
    fontSize: 13.5,
    fontWeight: '600',
    color: Colors.muted,
  },
  tabTextActive: {
    color: Colors.brandBlue,
  },
  chapterList: {
    gap: 10,
  },
  chapterCard: {
    backgroundColor: Colors.surface,
    borderRadius: 14,
    borderWidth: 1,
    borderColor: Colors.border,
    overflow: 'hidden',
  },
  chapterHeader: {
    flexDirection: 'row',
    alignItems: 'center',
    padding: 14,
    gap: 10,
  },
  chapterTitle: {
    fontSize: 15,
    fontWeight: '700',
    color: Colors.ink,
  },
  chapterMeta: {
    fontSize: 12,
    color: Colors.muted,
    marginTop: 2,
  },
  lessonRow: {
    flexDirection: 'row',
    alignItems: 'center',
    borderTopWidth: 1,
    borderTopColor: Colors.divider,
    paddingLeft: 14,
    paddingRight: 8,
  },
  lessonMain: {
    flex: 1,
    flexDirection: 'row',
    alignItems: 'center',
    gap: 10,
    paddingVertical: 12,
  },
  lessonTitle: {
    flex: 1,
    fontSize: 14,
    color: Colors.ink,
    lineHeight: 20,
  },
  lessonDone: {
    color: Colors.inkSecondary,
  },
  bookmarkBtn: {
    padding: 8,
  },
  qaCard: {
    backgroundColor: Colors.surface,
    borderRadius: 12,
    padding: 14,
    borderWidth: 1,
    borderColor: Colors.border,
  },
  qaTitle: {
    fontSize: 15,
    fontWeight: '600',
    color: Colors.ink,
  },
  qaMeta: {
    fontSize: 12,
    color: Colors.muted,
    marginTop: 6,
  },
  emptyText: {
    textAlign: 'center',
    color: Colors.muted,
    paddingVertical: 40,
  },
});
