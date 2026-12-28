import { Ionicons } from '@expo/vector-icons';
import React, { useEffect, useState } from 'react';
import {
  Modal,
  ScrollView,
  StyleSheet,
  Text,
  TouchableOpacity,
  View,
} from 'react-native';
import {
  audiobookController,
  TtsVoiceOption,
  useAudiobook,
} from '../services/audiobook';
import { Colors } from '../theme/colors';

interface Props {
  visible: boolean;
  onClose: () => void;
}

export const TtsSettingsModal: React.FC<Props> = ({ visible, onClose }) => {
  const state = useAudiobook();
  const [voices, setVoices] = useState<TtsVoiceOption[]>([]);

  useEffect(() => {
    if (visible) {
      void audiobookController.loadChineseVoices().then(setVoices);
    }
  }, [visible]);

  return (
    <Modal
      visible={visible}
      transparent
      animationType="fade"
      onRequestClose={onClose}
    >
      <View style={styles.backdrop}>
        <View style={styles.card}>
          <View style={styles.header}>
            <Text style={styles.title}>听书语音设置</Text>
            <TouchableOpacity onPress={onClose} style={styles.closeBtn}>
              <Ionicons name="close" size={20} color={Colors.muted} />
            </TouchableOpacity>
          </View>

          {voices.length > 0 ? (
            <View style={styles.section}>
              <Text style={styles.label}>朗读音色</Text>
              <ScrollView
                horizontal
                showsHorizontalScrollIndicator={false}
                contentContainerStyle={styles.chipRow}
              >
                <TouchableOpacity
                  style={[
                    styles.chip,
                    !state.selectedVoice && styles.chipActive,
                  ]}
                  onPress={() => audiobookController.setVoice(null)}
                >
                  <Text
                    style={[
                      styles.chipText,
                      !state.selectedVoice && styles.chipTextActive,
                    ]}
                  >
                    系统默认
                  </Text>
                </TouchableOpacity>
                {voices.map((v) => {
                  const active = state.selectedVoice === v.identifier;
                  return (
                    <TouchableOpacity
                      key={v.identifier}
                      style={[styles.chip, active && styles.chipActive]}
                      onPress={() => audiobookController.setVoice(v.identifier)}
                    >
                      <Text
                        style={[
                          styles.chipText,
                          active && styles.chipTextActive,
                        ]}
                      >
                        {v.label}
                      </Text>
                    </TouchableOpacity>
                  );
                })}
              </ScrollView>
            </View>
          ) : null}

          <View style={styles.section}>
            <Text style={styles.label}>朗读语速</Text>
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
          </View>

          <View style={styles.divider} />

          <View style={styles.footer}>
            <TouchableOpacity
              style={styles.previewBtn}
              onPress={() => audiobookController.preview()}
            >
              <Ionicons name="play" size={16} color="#FFFFFF" />
              <Text style={styles.previewText}>试听</Text>
            </TouchableOpacity>
          </View>
        </View>
      </View>
    </Modal>
  );
};

const styles = StyleSheet.create({
  backdrop: {
    flex: 1,
    backgroundColor: 'rgba(15,23,42,0.55)',
    justifyContent: 'center',
    paddingHorizontal: 24,
  },
  card: {
    backgroundColor: Colors.surface,
    borderRadius: 20,
    padding: 20,
    gap: 14,
  },
  header: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
  },
  title: {
    fontSize: 16,
    fontWeight: '700',
    color: Colors.ink,
  },
  closeBtn: {
    padding: 4,
  },
  section: {
    gap: 8,
  },
  label: {
    fontSize: 12.5,
    fontWeight: '600',
    color: Colors.muted,
  },
  chipRow: {
    gap: 8,
  },
  chip: {
    backgroundColor: Colors.background,
    borderRadius: 10,
    paddingHorizontal: 12,
    paddingVertical: 7,
    borderWidth: 1,
    borderColor: 'transparent',
  },
  chipActive: {
    backgroundColor: Colors.brandBlueSoft,
    borderColor: Colors.brandBlue,
  },
  chipText: {
    fontSize: 12,
    fontWeight: '500',
    color: Colors.muted,
  },
  chipTextActive: {
    fontWeight: '700',
    color: Colors.brandBlue,
  },
  divider: {
    height: 1,
    backgroundColor: Colors.divider,
  },
  footer: {
    flexDirection: 'row',
    justifyContent: 'flex-end',
  },
  previewBtn: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
    backgroundColor: Colors.brandBlue,
    paddingHorizontal: 16,
    paddingVertical: 10,
    borderRadius: 10,
  },
  previewText: {
    color: '#FFFFFF',
    fontSize: 13.5,
    fontWeight: '600',
  },
});
