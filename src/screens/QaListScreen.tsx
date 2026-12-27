import { Ionicons } from '@expo/vector-icons';
import { useNavigation } from '@react-navigation/native';
import { NativeStackNavigationProp } from '@react-navigation/native-stack';
import React, { useCallback, useEffect, useState } from 'react';
import {
  ActivityIndicator,
  FlatList,
  RefreshControl,
  StyleSheet,
  Text,
  TouchableOpacity,
  View,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { fetchQaQuestions, getCachedQaQuestions } from '../services/api';
import { Colors } from '../theme/colors';
import {
  formatShortDate,
  getDisplayName,
  isTruthyFlag,
  QaQuestion,
} from '../types/api';
import { RootStackParamList } from '../types/navigation';

export const QaListScreen: React.FC = () => {
  const navigation =
    useNavigation<NativeStackNavigationProp<RootStackParamList>>();
  const [sortBy, setSortBy] = useState<'latest' | 'hot'>('latest');
  const [items, setItems] = useState<QaQuestion[]>([]);
  const [page, setPage] = useState(1);
  const [hasMore, setHasMore] = useState(true);
  const [loading, setLoading] = useState(true);
  const [loadingMore, setLoadingMore] = useState(false);
  const [refreshing, setRefreshing] = useState(false);

  const load = useCallback(
    async (isRefresh = false) => {
      if (isRefresh) setRefreshing(true);
      else setLoading(true);

      if (!isRefresh) {
        const cached = await getCachedQaQuestions(sortBy);
        if (cached) setItems(cached);
      }

      try {
        const data = await fetchQaQuestions(sortBy, undefined, 1, 20);
        setItems(data);
        setPage(1);
        setHasMore(data.length >= 15);
      } catch {
        // Keep cached data if offline
      } finally {
        setLoading(false);
        setRefreshing(false);
      }
    },
    [sortBy]
  );

  const loadMore = useCallback(async () => {
    if (loadingMore || loading || refreshing || !hasMore) return;
    setLoadingMore(true);
    try {
      const nextPage = page + 1;
      const more = await fetchQaQuestions(sortBy, undefined, nextPage, 20);
      if (more.length === 0) {
        setHasMore(false);
      } else {
        setItems((prev) => {
          const existing = new Set(prev.map((q) => q.id));
          return [...prev, ...more.filter((q) => !existing.has(q.id))];
        });
        setPage(nextPage);
        setHasMore(more.length >= 15);
      }
    } catch {
      // ignore transient load-more error
    } finally {
      setLoadingMore(false);
    }
  }, [loadingMore, loading, refreshing, hasMore, page, sortBy]);

  useEffect(() => {
    void load(false);
  }, [load]);

  return (
    <SafeAreaView style={styles.safe} edges={['top']}>
      <View style={styles.header}>
        <Text style={styles.headerTitle}>问答社区</Text>
        <View style={styles.sortRow}>
          {(['latest', 'hot'] as const).map((key) => {
            const active = sortBy === key;
            return (
              <TouchableOpacity
                key={key}
                style={[styles.sortChip, active && styles.sortChipActive]}
                onPress={() => setSortBy(key)}
              >
                <Text
                  style={[styles.sortText, active && styles.sortTextActive]}
                >
                  {key === 'latest' ? '最新' : '热门'}
                </Text>
              </TouchableOpacity>
            );
          })}
        </View>
      </View>

      {loading && items.length === 0 ? (
        <View style={styles.center}>
          <ActivityIndicator size="large" color={Colors.brandBlue} />
        </View>
      ) : (
        <FlatList
          data={items}
          keyExtractor={(item) => String(item.id)}
          contentContainerStyle={styles.listContent}
          onEndReached={() => void loadMore()}
          onEndReachedThreshold={0.3}
          refreshControl={
            <RefreshControl
              refreshing={refreshing}
              onRefresh={() => void load(true)}
              tintColor={Colors.brandBlue}
            />
          }
          renderItem={({ item }) => {
            const resolved = isTruthyFlag(item.is_resolved);
            const replies = item.comment_count ?? item.answer_count ?? 0;
            return (
              <TouchableOpacity
                style={styles.card}
                activeOpacity={0.82}
                onPress={() =>
                  navigation.navigate('QaDetail', {
                    questionId: item.id,
                    title: item.title,
                  })
                }
              >
                <View style={styles.cardTop}>
                  <Text style={styles.cardTitle} numberOfLines={2}>
                    {item.title}
                  </Text>
                  {resolved ? (
                    <View style={styles.resolvedBadge}>
                      <Text style={styles.resolvedText}>已解决</Text>
                    </View>
                  ) : null}
                </View>

                {item.course_title ? (
                  <Text style={styles.courseTag} numberOfLines={1}>
                    {item.course_title}
                  </Text>
                ) : null}

                <View style={styles.metaRow}>
                  <Text style={styles.metaText}>
                    {getDisplayName(item.author)} ·{' '}
                    {formatShortDate(item.created_at)}
                  </Text>
                  <View style={styles.replyRow}>
                    <Ionicons
                      name="chatbubble-outline"
                      size={13}
                      color={Colors.muted}
                    />
                    <Text style={styles.metaText}>{replies}</Text>
                  </View>
                </View>
              </TouchableOpacity>
            );
          }}
          ListFooterComponent={
            items.length > 0 ? (
              <View style={{ paddingVertical: 14, alignItems: 'center' }}>
                {loadingMore ? (
                  <ActivityIndicator size="small" color={Colors.brandBlue} />
                ) : hasMore ? (
                  <TouchableOpacity onPress={() => void loadMore()}>
                    <Text style={{ color: Colors.brandBlue, fontSize: 13 }}>
                      加载更多
                    </Text>
                  </TouchableOpacity>
                ) : (
                  <Text style={{ color: Colors.muted, fontSize: 12 }}>
                    已加载全部问答
                  </Text>
                )}
              </View>
            ) : null
          }
          ListEmptyComponent={
            <View style={styles.emptyBox}>
              <Text style={styles.emptyText}>暂无问答帖子</Text>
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
    paddingVertical: 12,
    backgroundColor: Colors.surface,
    borderBottomWidth: 1,
    borderBottomColor: Colors.divider,
  },
  headerTitle: {
    fontSize: 19,
    fontWeight: '700',
    color: Colors.brandBlueDeep,
  },
  sortRow: {
    flexDirection: 'row',
    gap: 8,
  },
  sortChip: {
    paddingHorizontal: 12,
    paddingVertical: 5,
    borderRadius: 16,
    backgroundColor: Colors.background,
  },
  sortChipActive: {
    backgroundColor: Colors.brandBlueSoft,
  },
  sortText: {
    fontSize: 12.5,
    fontWeight: '600',
    color: Colors.muted,
  },
  sortTextActive: {
    color: Colors.brandBlue,
  },
  listContent: {
    padding: 16,
    gap: 12,
  },
  card: {
    backgroundColor: Colors.surface,
    borderRadius: 14,
    padding: 14,
    borderWidth: 1,
    borderColor: Colors.border,
  },
  cardTop: {
    flexDirection: 'row',
    alignItems: 'flex-start',
    gap: 8,
  },
  cardTitle: {
    flex: 1,
    fontSize: 15.5,
    fontWeight: '700',
    color: Colors.ink,
    lineHeight: 22,
  },
  resolvedBadge: {
    paddingHorizontal: 7,
    paddingVertical: 2,
    borderRadius: 6,
    backgroundColor: Colors.successSoft,
  },
  resolvedText: {
    fontSize: 11,
    fontWeight: '600',
    color: Colors.success,
  },
  courseTag: {
    alignSelf: 'flex-start',
    marginTop: 8,
    paddingHorizontal: 8,
    paddingVertical: 2,
    borderRadius: 6,
    backgroundColor: Colors.brandBlueSoft,
    color: Colors.brandBlue,
    fontSize: 11.5,
    fontWeight: '500',
    overflow: 'hidden',
  },
  metaRow: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    marginTop: 10,
  },
  replyRow: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 4,
  },
  metaText: {
    fontSize: 12,
    color: Colors.muted,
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
    color: Colors.muted,
  },
});
