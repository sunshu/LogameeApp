import { RouteProp, useRoute } from '@react-navigation/native';
import React, { useEffect, useState } from 'react';
import {
  ActivityIndicator,
  ScrollView,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import { MarkdownView } from '../components/MarkdownView';
import { fetchBlogPostBySlug } from '../services/api';
import { Colors } from '../theme/colors';
import { BlogPost, formatShortDate, getDisplayName } from '../types/api';
import { RootStackParamList } from '../types/navigation';

export const BlogDetailScreen: React.FC = () => {
  const route = useRoute<RouteProp<RootStackParamList, 'BlogDetail'>>();
  const { slug, title } = route.params;

  const [post, setPost] = useState<BlogPost | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    void (async () => {
      try {
        const data = await fetchBlogPostBySlug(slug);
        setPost(data);
      } finally {
        setLoading(false);
      }
    })();
  }, [slug]);

  if (loading && !post) {
    return (
      <View style={styles.center}>
        <ActivityIndicator size="large" color={Colors.brandBlue} />
      </View>
    );
  }

  return (
    <ScrollView style={styles.container} contentContainerStyle={styles.content}>
      <Text style={styles.title}>{post?.title || title}</Text>
      <Text style={styles.meta}>
        {getDisplayName(post?.author)} ·{' '}
        {formatShortDate(post?.published_at || post?.created_at)}
      </Text>
      <View style={styles.divider} />
      <MarkdownView content={post?.body_markdown || post?.content || ''} />
    </ScrollView>
  );
};

const styles = StyleSheet.create({
  container: {
    flex: 1,
    backgroundColor: Colors.surface,
  },
  content: {
    padding: 18,
    paddingBottom: 36,
  },
  center: {
    flex: 1,
    alignItems: 'center',
    justifyContent: 'center',
  },
  title: {
    fontSize: 21,
    fontWeight: '700',
    color: Colors.ink,
    lineHeight: 29,
  },
  meta: {
    fontSize: 12.5,
    color: Colors.muted,
    marginTop: 8,
  },
  divider: {
    height: 1,
    backgroundColor: Colors.divider,
    marginVertical: 16,
  },
});
