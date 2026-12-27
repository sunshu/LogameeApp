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
import { fetchBlogPosts, getCachedBlogPosts } from '../services/api';
import { Colors } from '../theme/colors';
import {
  BlogPost,
  formatShortDate,
  getDisplayName,
  resolveAbsoluteUrl,
} from '../types/api';
import { RootStackParamList } from '../types/navigation';

export const BlogListScreen: React.FC = () => {
  const navigation =
    useNavigation<NativeStackNavigationProp<RootStackParamList>>();
  const [posts, setPosts] = useState<BlogPost[]>([]);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);

  const load = useCallback(async (isRefresh = false) => {
    if (isRefresh) setRefreshing(true);
    else setLoading(true);

    if (!isRefresh) {
      const cached = await getCachedBlogPosts();
      if (cached) setPosts(cached);
    }

    try {
      const data = await fetchBlogPosts(1, 30);
      setPosts(data);
    } catch {
      // keep cache
    } finally {
      setLoading(false);
      setRefreshing(false);
    }
  }, []);

  useEffect(() => {
    void load(false);
  }, [load]);

  return (
    <SafeAreaView style={styles.safe} edges={['top']}>
      <View style={styles.header}>
        <Text style={styles.headerTitle}>精选博客</Text>
      </View>

      {loading && posts.length === 0 ? (
        <View style={styles.center}>
          <ActivityIndicator size="large" color={Colors.brandBlue} />
        </View>
      ) : (
        <FlatList
          data={posts}
          keyExtractor={(item) => item.slug || String(item.id)}
          contentContainerStyle={styles.listContent}
          refreshControl={
            <RefreshControl
              refreshing={refreshing}
              onRefresh={() => void load(true)}
              tintColor={Colors.brandBlue}
            />
          }
          renderItem={({ item }) => {
            const cover = resolveAbsoluteUrl(item.cover_image);
            return (
              <TouchableOpacity
                style={styles.card}
                activeOpacity={0.82}
                onPress={() =>
                  navigation.navigate('BlogDetail', {
                    slug: item.slug,
                    title: item.title,
                  })
                }
              >
                {cover ? (
                  <Image
                    source={{ uri: cover }}
                    style={styles.cover}
                    resizeMode="cover"
                  />
                ) : null}
                <View style={styles.cardBody}>
                  <Text style={styles.cardTitle} numberOfLines={2}>
                    {item.title}
                  </Text>
                  {item.summary || item.excerpt ? (
                    <Text style={styles.summary} numberOfLines={2}>
                      {item.summary || item.excerpt}
                    </Text>
                  ) : null}
                  <Text style={styles.meta}>
                    {getDisplayName(item.author)} ·{' '}
                    {formatShortDate(item.published_at || item.created_at)}
                  </Text>
                </View>
              </TouchableOpacity>
            );
          }}
          ListEmptyComponent={
            <View style={styles.emptyBox}>
              <Text style={styles.emptyText}>暂无博客文章</Text>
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
  listContent: {
    padding: 16,
    gap: 12,
  },
  card: {
    backgroundColor: Colors.surface,
    borderRadius: 14,
    borderWidth: 1,
    borderColor: Colors.border,
    overflow: 'hidden',
  },
  cover: {
    width: '100%',
    height: 150,
    backgroundColor: Colors.brandBlueSoft,
  },
  cardBody: {
    padding: 14,
  },
  cardTitle: {
    fontSize: 16,
    fontWeight: '700',
    color: Colors.ink,
    lineHeight: 22,
  },
  summary: {
    fontSize: 13,
    color: Colors.muted,
    marginTop: 6,
    lineHeight: 19,
  },
  meta: {
    fontSize: 12,
    color: Colors.muted,
    marginTop: 10,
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
