import { Ionicons } from '@expo/vector-icons';
import React, { useState } from 'react';
import {
  ScrollView,
  StyleSheet,
  Text,
  TouchableOpacity,
  View,
} from 'react-native';
import { audiobookController, useAudiobook } from '../services/audiobook';
import { Colors } from '../theme/colors';

interface Props {
  isOnSourcePage?: boolean;
  onOpenSource?: () => void;
}

export const AudiobookPlayerBar: React.FC<Props> = ({
  isOnSourcePage = false,
  onOpenSource,
}) => {
  const state = useAudiobook();
  const [expanded, setExpanded] = useState(false);

  if (!state.isVisible) return null;

  const canJump = !isOnSourcePage && !!state.sourceUrl && !!onOpenSource;
  const currentText = state.paragraphs[state.currentIndex] || '';
  const progressText =
    state.paragraphs.length === 0
      ? '0/0'
      : `${state.currentIndex + 1}/${state.paragraphs.length}`;

  return (
    <View style={styles.wrap}>
      <View style={styles.card}>
        <TouchableOpacity
          activeOpacity={0.9}
          style={styles.compactRow}
          onPress={() => setExpanded((v) => !v)}
        >
          <View style={styles.avatar}>
            <Ionicons name="headset" size={18} color="#FFFFFF" />
          </View>
          <View style={styles.infoCol}>
            <View style={styles.titleRow}>
              <Text style={styles.title} numberOfLines={1}>
                {state.title || '听书朗读'}
              </Text>
              <View style={styles.badge}>
                <Text style={styles.badgeText}>{progressText}</Text>
              </View>
            </View>
            <Text style={styles.subtitle} numberOfLines={1}>
              {state.statusHint || currentText || '准备朗读…'}
            </Text>
          </View>

          {canJump ? (
            <TouchableOpacity
              style={styles.iconBtn}
              onPress={onOpenSource}
              accessibilityLabel="跳转原文页"
            >
              <Ionicons name="open-outline" size={18} color={Colors.brandBlue} />
            </TouchableOpacity>
          ) : null}

          <TouchableOpacity
            style={styles.iconBtn}
            onPress={() => audiobookController.togglePlayPause()}
          >
            <Ionicons
              name={state.isPlaying ? 'pause' : 'play'}
              size={20}
              color={Colors.brandBlue}
            />
          </TouchableOpacity>

          <TouchableOpacity
            style={styles.iconBtn}
            onPress={() => audiobookController.next()}
          >
            <Ionicons name="play-skip-forward" size={18} color={Colors.muted} />
          </TouchableOpacity>

          <TouchableOpacity
            style={styles.iconBtn}
            onPress={() => {
              setExpanded(false);
              audiobookController.stopAndClose();
            }}
          >
            <Ionicons name="close" size={18} color={Colors.muted} />
          </TouchableOpacity>
        </TouchableOpacity>

        {expanded ? (
          <View style={styles.expanded}>
            <View style={styles.divider} />
            <View style={styles.controlsRow}>
              <TouchableOpacity
                style={[
                  styles.chip,
                  state.autoScroll && styles.chipActive,
                ]}
                onPress={() =>
                  audiobookController.setAutoScroll(!state.autoScroll)
                }
              >
                <Text
                  style={[
                    styles.chipText,
                    state.autoScroll && styles.chipTextActive,
                  ]}
                >
                  {state.autoScroll ? '页面跟随滚动：开' : '页面跟随滚动：关'}
                </Text>
              </TouchableOpacity>

              <View style={styles.transport}>
                <TouchableOpacity
                  style={styles.iconBtn}
                  onPress={() => audiobookController.previous()}
                >
                  <Ionicons name="play-skip-back" size={18} color={Colors.ink} />
                </TouchableOpacity>
                <TouchableOpacity
                  style={styles.playCircle}
                  onPress={() => audiobookController.togglePlayPause()}
                >
                  <Ionicons
                    name={state.isPlaying ? 'pause' : 'play'}
                    size={18}
                    color="#FFFFFF"
                  />
                </TouchableOpacity>
                <TouchableOpacity
                  style={styles.iconBtn}
                  onPress={() => audiobookController.next()}
                >
                  <Ionicons name="play-skip-forward" size={18} color={Colors.ink} />
                </TouchableOpacity>
              </View>
            </View>

            <ScrollView
              horizontal
              showsHorizontalScrollIndicator={false}
              contentContainerStyle={styles.chipRow}
            >
              {[0.8, 1.0, 1.25, 1.5, 2.0].map((spd) => {
                const active = Math.abs(state.speed - spd) < 0.01;
                return (
                  <TouchableOpacity
                    key={spd}
                    style={[styles.chip, active && styles.chipActive]}
                    onPress={() => audiobookController.setSpeed(spd)}
                  >
                    <Text
                      style={[styles.chipText, active && styles.chipTextActive]}
                    >
                      {spd}x
                    </Text>
                  </TouchableOpacity>
                );
              })}
            </ScrollView>

            <ScrollView
              horizontal
              showsHorizontalScrollIndicator={false}
              contentContainerStyle={styles.chipRow}
            >
              {(
                [
                  [null, '定时关闭：关'],
                  [15, '15分钟'],
                  [30, '30分钟'],
                  [60, '60分钟'],
                ] as const
              ).map(([mins, label]) => {
                const active = state.sleepTimerMinutes === mins;
                return (
                  <TouchableOpacity
                    key={label}
                    style={[styles.chip, active && styles.chipActive]}
                    onPress={() => audiobookController.setSleepTimer(mins)}
                  >
                    <Text
                      style={[styles.chipText, active && styles.chipTextActive]}
                    >
                      {label}
                    </Text>
                  </TouchableOpacity>
                );
              })}
            </ScrollView>
          </View>
        ) : null}
      </View>
    </View>
  );
};

const styles = StyleSheet.create({
  wrap: {
    paddingHorizontal: 12,
    paddingBottom: 8,
  },
  card: {
    backgroundColor: Colors.surface,
    borderRadius: 18,
    borderWidth: 1,
    borderColor: Colors.border,
    shadowColor: '#0F172A',
    shadowOpacity: 0.08,
    shadowRadius: 10,
    shadowOffset: { width: 0, height: 4 },
    elevation: 6,
  },
  compactRow: {
    flexDirection: 'row',
    alignItems: 'center',
    paddingHorizontal: 12,
    paddingVertical: 10,
    gap: 8,
  },
  avatar: {
    width: 36,
    height: 36,
    borderRadius: 18,
    backgroundColor: Colors.brandBlue,
    alignItems: 'center',
    justifyContent: 'center',
  },
  infoCol: {
    flex: 1,
  },
  titleRow: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
  },
  title: {
    flexShrink: 1,
    fontSize: 13.5,
    fontWeight: '700',
    color: Colors.ink,
  },
  badge: {
    backgroundColor: Colors.brandBlueSoft,
    paddingHorizontal: 6,
    paddingVertical: 2,
    borderRadius: 6,
  },
  badgeText: {
    fontSize: 10.5,
    fontWeight: '600',
    color: Colors.brandBlue,
  },
  subtitle: {
    fontSize: 12,
    color: Colors.muted,
    marginTop: 2,
  },
  iconBtn: {
    padding: 6,
  },
  expanded: {
    paddingHorizontal: 14,
    paddingBottom: 12,
    gap: 10,
  },
  divider: {
    height: 1,
    backgroundColor: Colors.divider,
  },
  controlsRow: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
  },
  transport: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 4,
  },
  playCircle: {
    width: 34,
    height: 34,
    borderRadius: 17,
    backgroundColor: Colors.brandBlue,
    alignItems: 'center',
    justifyContent: 'center',
  },
  chipRow: {
    gap: 8,
  },
  chip: {
    backgroundColor: Colors.background,
    borderRadius: 10,
    paddingHorizontal: 10,
    paddingVertical: 6,
    borderWidth: 1,
    borderColor: 'transparent',
  },
  chipActive: {
    backgroundColor: Colors.brandBlueSoft,
    borderColor: Colors.brandBlue,
  },
  chipText: {
    fontSize: 11.5,
    fontWeight: '500',
    color: Colors.muted,
  },
  chipTextActive: {
    fontWeight: '700',
    color: Colors.brandBlue,
  },
});
