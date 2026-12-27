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
import { fetchQaComments, fetchQaDetail } from '../services/api';
import { Colors } from '../theme/colors';
import {
  cleanQaContent,
  formatShortDate,
  getDisplayName,
  QaComment,
  QaQuestion,
} from '../types/api';
import { RootStackParamList } from '../types/navigation';

export const QaDetailScreen: React.FC = () => {
  const route = useRoute<RouteProp<RootStackParamList, 'QaDetail'>>();
  const { questionId, title } = route.params;

  const [question, setQuestion] = useState<QaQuestion | null>(null);
  const [comments, setComments] = useState<QaComment[]>([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    void (async () => {
      try {
        const [detail, list] = await Promise.all([
          fetchQaDetail(questionId),
          fetchQaComments(questionId),
        ]);
        setQuestion(detail);
        setComments(list);
      } finally {
        setLoading(false);
      }
    })();
  }, [questionId]);

  if (loading && !question) {
    return (
      <View style={styles.center}>
        <ActivityIndicator size="large" color={Colors.brandBlue} />
      </View>
    );
  }

  return (
    <ScrollView style={styles.container} contentContainerStyle={styles.content}>
      <View style={styles.card}>
        <Text style={styles.title}>{question?.title || title}</Text>
        <Text style={styles.meta}>
          {getDisplayName(question?.author)} ·{' '}
          {formatShortDate(question?.created_at)}
        </Text>
        <View style={styles.divider} />
        <MarkdownView content={cleanQaContent(question?.content)} />
      </View>

      <Text style={styles.sectionTitle}>回复 ({comments.length})</Text>
      {comments.length === 0 ? (
        <Text style={styles.emptyText}>暂无回复</Text>
      ) : (
        comments.map((c) => (
          <View key={c.id} style={styles.commentCard}>
            <View style={styles.commentHeader}>
              <Text style={styles.commentAuthor}>
                {getDisplayName(c.author)}
              </Text>
              <Text style={styles.meta}>{formatShortDate(c.created_at)}</Text>
            </View>
            <MarkdownView content={cleanQaContent(c.content)} />
          </View>
        ))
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
  center: {
    flex: 1,
    alignItems: 'center',
    justifyContent: 'center',
  },
  card: {
    backgroundColor: Colors.surface,
    borderRadius: 16,
    padding: 16,
    borderWidth: 1,
    borderColor: Colors.border,
  },
  title: {
    fontSize: 19,
    fontWeight: '700',
    color: Colors.ink,
    lineHeight: 26,
  },
  meta: {
    fontSize: 12,
    color: Colors.muted,
    marginTop: 6,
  },
  divider: {
    height: 1,
    backgroundColor: Colors.divider,
    marginVertical: 14,
  },
  sectionTitle: {
    fontSize: 15,
    fontWeight: '700',
    color: Colors.ink,
    marginTop: 18,
    marginBottom: 10,
  },
  commentCard: {
    backgroundColor: Colors.surface,
    borderRadius: 14,
    padding: 14,
    borderWidth: 1,
    borderColor: Colors.border,
    marginBottom: 10,
  },
  commentHeader: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    marginBottom: 8,
  },
  commentAuthor: {
    fontSize: 13.5,
    fontWeight: '600',
    color: Colors.brandBlue,
  },
  emptyText: {
    textAlign: 'center',
    color: Colors.muted,
    paddingVertical: 24,
  },
});
