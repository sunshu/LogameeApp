import React from 'react';
import { Image, ScrollView, StyleSheet, Text, View } from 'react-native';
import { Colors } from '../theme/colors';
import { resolveAbsoluteUrl } from '../types/api';

interface MarkdownViewProps {
  content: string;
}

type Block =
  | { type: 'heading'; level: number; text: string }
  | { type: 'code'; lang: string; code: string }
  | { type: 'quote'; text: string }
  | { type: 'list'; text: string }
  | { type: 'image'; alt: string; url: string }
  | { type: 'hr' }
  | { type: 'paragraph'; text: string };

function parseMarkdownBlocks(raw: string): Block[] {
  const lines = raw.replace(/\r\n/g, '\n').split('\n');
  const blocks: Block[] = [];
  let inCode = false;
  let codeLang = '';
  let codeLines: string[] = [];
  let paragraphLines: string[] = [];

  const flushParagraph = () => {
    if (paragraphLines.length > 0) {
      blocks.push({ type: 'paragraph', text: paragraphLines.join('\n').trim() });
      paragraphLines = [];
    }
  };

  for (const line of lines) {
    if (line.trim().startsWith('```')) {
      flushParagraph();
      if (inCode) {
        blocks.push({ type: 'code', lang: codeLang, code: codeLines.join('\n') });
        inCode = false;
        codeLang = '';
        codeLines = [];
      } else {
        inCode = true;
        codeLang = line.trim().slice(3).trim();
      }
      continue;
    }

    if (inCode) {
      codeLines.push(line);
      continue;
    }

    const trimmed = line.trim();
    if (!trimmed) {
      flushParagraph();
      continue;
    }

    if (/^(-{3,}|\*{3,}|_{3,})$/.test(trimmed)) {
      flushParagraph();
      blocks.push({ type: 'hr' });
      continue;
    }

    const headingMatch = /^(#{1,4})\s+(.+)$/.exec(trimmed);
    if (headingMatch) {
      flushParagraph();
      blocks.push({
        type: 'heading',
        level: headingMatch[1].length,
        text: headingMatch[2].trim(),
      });
      continue;
    }

    const imgMatch = /^!\[([^\]]*)\]\(([^)]+)\)$/.exec(trimmed);
    if (imgMatch) {
      flushParagraph();
      const resolved = resolveAbsoluteUrl(imgMatch[2]);
      if (resolved) {
        blocks.push({ type: 'image', alt: imgMatch[1], url: resolved });
      }
      continue;
    }

    if (trimmed.startsWith('>')) {
      flushParagraph();
      blocks.push({ type: 'quote', text: trimmed.replace(/^>\s?/, '') });
      continue;
    }

    if (/^([-*+]|\d+\.)\s+/.test(trimmed)) {
      flushParagraph();
      blocks.push({ type: 'list', text: trimmed.replace(/^([-*+])\s+/, '• ') });
      continue;
    }

    paragraphLines.push(line);
  }

  if (inCode && codeLines.length > 0) {
    blocks.push({ type: 'code', lang: codeLang, code: codeLines.join('\n') });
  }
  flushParagraph();
  return blocks;
}

function cleanInlineMarkdown(text: string): string {
  return text
    .replace(/\[([^\]]+)\]\(([^)]+)\)/g, '$1')
    .replace(/\*\*([^*]+)\*\*/g, '$1')
    .replace(/__([^_]+)__/g, '$1')
    .replace(/`([^`]+)`/g, '「$1」');
}

export const MarkdownView: React.FC<MarkdownViewProps> = ({ content }) => {
  const blocks = React.useMemo(() => parseMarkdownBlocks(content || ''), [content]);

  return (
    <View style={styles.container}>
      {blocks.map((block, index) => {
        switch (block.type) {
          case 'heading': {
            const headingStyle =
              block.level === 1
                ? styles.h1
                : block.level === 2
                  ? styles.h2
                  : styles.h3;
            return (
              <Text key={index} style={headingStyle}>
                {cleanInlineMarkdown(block.text)}
              </Text>
            );
          }
          case 'code':
            return (
              <View key={index} style={styles.codeBox}>
                {block.lang ? <Text style={styles.codeLang}>{block.lang}</Text> : null}
                <ScrollView horizontal showsHorizontalScrollIndicator={false}>
                  <Text style={styles.codeText}>{block.code}</Text>
                </ScrollView>
              </View>
            );
          case 'quote':
            return (
              <View key={index} style={styles.quoteBox}>
                <Text style={styles.quoteText}>{cleanInlineMarkdown(block.text)}</Text>
              </View>
            );
          case 'list':
            return (
              <Text key={index} style={styles.listItem}>
                {cleanInlineMarkdown(block.text)}
              </Text>
            );
          case 'image':
            return (
              <Image
                key={index}
                source={{ uri: block.url }}
                style={styles.image}
                resizeMode="contain"
              />
            );
          case 'hr':
            return <View key={index} style={styles.hr} />;
          default:
            return (
              <Text key={index} style={styles.paragraph}>
                {cleanInlineMarkdown(block.text)}
              </Text>
            );
        }
      })}
    </View>
  );
};

const styles = StyleSheet.create({
  container: {
    gap: 10,
  },
  h1: {
    fontSize: 21,
    fontWeight: '700',
    color: Colors.ink,
    marginTop: 10,
    lineHeight: 28,
  },
  h2: {
    fontSize: 18,
    fontWeight: '700',
    color: Colors.ink,
    marginTop: 8,
    lineHeight: 25,
  },
  h3: {
    fontSize: 16,
    fontWeight: '600',
    color: Colors.brandBlue,
    marginTop: 6,
    lineHeight: 23,
  },
  paragraph: {
    fontSize: 15,
    color: Colors.ink,
    lineHeight: 24,
  },
  listItem: {
    fontSize: 15,
    color: Colors.ink,
    lineHeight: 23,
    paddingLeft: 8,
  },
  quoteBox: {
    borderLeftWidth: 3,
    borderLeftColor: Colors.brandBlue,
    backgroundColor: Colors.brandBlueSoft,
    paddingVertical: 8,
    paddingHorizontal: 12,
    borderRadius: 6,
  },
  quoteText: {
    fontSize: 14,
    color: Colors.inkSecondary,
    lineHeight: 22,
  },
  codeBox: {
    backgroundColor: '#1E293B',
    borderRadius: 10,
    padding: 12,
  },
  codeLang: {
    fontSize: 11,
    color: '#94A3B8',
    marginBottom: 6,
    textTransform: 'uppercase',
  },
  codeText: {
    fontFamily: 'monospace',
    fontSize: 13,
    color: '#E2E8F0',
    lineHeight: 20,
  },
  image: {
    width: '100%',
    height: 200,
    borderRadius: 10,
    backgroundColor: Colors.background,
  },
  hr: {
    height: 1,
    backgroundColor: Colors.border,
    marginVertical: 6,
  },
});
