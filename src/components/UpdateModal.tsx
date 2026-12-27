import { Ionicons } from '@expo/vector-icons';
import React, { useEffect, useState } from 'react';
import {
  ActivityIndicator,
  Linking,
  Modal,
  ScrollView,
  StyleSheet,
  Text,
  TouchableOpacity,
  View,
} from 'react-native';
import {
  ALL_RELEASES_WEB,
  APP_FLAVORS,
  AppFlavor,
  AppFlavorId,
  AppUpdateInfo,
  applyMirrorUrl,
  checkFlavorRelease,
} from '../services/update';
import { Colors } from '../theme/colors';

interface UpdateModalProps {
  visible: boolean;
  onClose: () => void;
}

export const UpdateModal: React.FC<UpdateModalProps> = ({
  visible,
  onClose,
}) => {
  const [selectedId, setSelectedId] = useState<AppFlavorId>('rn-expo');
  const [cache, setCache] = useState<Partial<Record<AppFlavorId, AppUpdateInfo>>>(
    {}
  );
  const [loading, setLoading] = useState(false);
  const [preferMirror, setPreferMirror] = useState(true);

  const selectedFlavor: AppFlavor =
    APP_FLAVORS.find((f) => f.id === selectedId) || APP_FLAVORS[2];
  const info = cache[selectedId];

  useEffect(() => {
    if (!visible) return;
    if (cache[selectedId]) return;
    setLoading(true);
    void checkFlavorRelease(selectedFlavor).then((res) => {
      setCache((prev) => ({ ...prev, [selectedId]: res }));
      setLoading(false);
    });
  }, [visible, selectedId, cache, selectedFlavor]);

  const hasApk = !!info?.apkDownloadUrl;

  const handlePrimaryPress = () => {
    if (!info) return;
    const raw = info.apkDownloadUrl || info.releasePageUrl;
    const target = info.apkDownloadUrl
      ? applyMirrorUrl(raw, preferMirror)
      : raw;
    void Linking.openURL(target);
  };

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
            <View style={styles.headerLeft}>
              <Ionicons name="cloud-download-outline" size={22} color="#FFFFFF" />
              <View style={{ flex: 1 }}>
                <Text style={styles.headerTitle} numberOfLines={1}>
                  {loading
                    ? `正在查询 ${selectedFlavor.label}…`
                    : `${selectedFlavor.label} · ${info?.tagName || ''}`}
                </Text>
                <Text style={styles.headerSub} numberOfLines={1}>
                  {selectedFlavor.subtitle}
                </Text>
              </View>
            </View>
            <TouchableOpacity onPress={onClose} style={styles.closeBtn}>
              <Ionicons name="close" size={20} color="#FFFFFF" />
            </TouchableOpacity>
          </View>

          <View style={styles.body}>
            <Text style={styles.label}>选择客户端实现</Text>
            <View style={styles.segmentWrap}>
              {APP_FLAVORS.map((flavor) => {
                const active = flavor.id === selectedId;
                return (
                  <TouchableOpacity
                    key={flavor.id}
                    style={[styles.segmentBtn, active && styles.segmentBtnActive]}
                    onPress={() => setSelectedId(flavor.id)}
                  >
                    <Text
                      style={[
                        styles.segmentText,
                        active && styles.segmentTextActive,
                      ]}
                    >
                      {flavor.label}
                    </Text>
                  </TouchableOpacity>
                );
              })}
            </View>

            <View style={styles.notesBox}>
              {loading ? (
                <ActivityIndicator color={Colors.brandBlue} />
              ) : (
                <ScrollView style={{ maxHeight: 140 }}>
                  <Text style={styles.notesText}>{info?.releaseNotes || ''}</Text>
                </ScrollView>
              )}
            </View>

            {hasApk ? (
              <TouchableOpacity
                style={styles.mirrorRow}
                onPress={() => setPreferMirror((v) => !v)}
              >
                <Text style={styles.mirrorLabel}>
                  {preferMirror
                    ? '下载通道：Cloudflare 专属加速（防 443/404）'
                    : '下载通道：GitHub 直连'}
                </Text>
                <Text style={styles.mirrorAction}>切换</Text>
              </TouchableOpacity>
            ) : null}

            <TouchableOpacity
              style={[styles.primaryBtn, (loading || !info) && styles.disabled]}
              disabled={loading || !info}
              onPress={handlePrimaryPress}
            >
              <Text style={styles.primaryText}>
                {hasApk
                  ? preferMirror
                    ? `镜像加速下载 ${selectedFlavor.label} APK`
                    : `直连下载 ${selectedFlavor.label} APK`
                  : '前往 GitHub Actions 下载'}
              </Text>
            </TouchableOpacity>

            <TouchableOpacity
              style={styles.outlineBtn}
              onPress={() => void Linking.openURL(ALL_RELEASES_WEB)}
            >
              <Text style={styles.outlineText}>查看 GitHub 全部版本</Text>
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
    paddingHorizontal: 22,
  },
  card: {
    backgroundColor: Colors.surface,
    borderRadius: 20,
    overflow: 'hidden',
  },
  header: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    backgroundColor: Colors.brandBlue,
    paddingHorizontal: 16,
    paddingVertical: 15,
  },
  headerLeft: {
    flex: 1,
    flexDirection: 'row',
    alignItems: 'center',
    gap: 10,
  },
  headerTitle: {
    color: '#FFFFFF',
    fontSize: 15.5,
    fontWeight: '700',
  },
  headerSub: {
    color: '#CBD5E1',
    fontSize: 12,
    marginTop: 2,
  },
  closeBtn: {
    padding: 4,
  },
  body: {
    padding: 16,
    gap: 12,
  },
  label: {
    fontSize: 12.5,
    fontWeight: '600',
    color: Colors.muted,
  },
  segmentWrap: {
    flexDirection: 'row',
    backgroundColor: Colors.brandBlueSoft,
    borderRadius: 11,
    padding: 4,
  },
  segmentBtn: {
    flex: 1,
    paddingVertical: 8,
    borderRadius: 8,
    alignItems: 'center',
  },
  segmentBtnActive: {
    backgroundColor: Colors.surface,
  },
  segmentText: {
    fontSize: 12.5,
    fontWeight: '600',
    color: Colors.muted,
  },
  segmentTextActive: {
    color: Colors.brandBlue,
  },
  notesBox: {
    minHeight: 68,
    backgroundColor: Colors.background,
    borderRadius: 12,
    padding: 12,
    justifyContent: 'center',
  },
  notesText: {
    fontSize: 13.5,
    lineHeight: 21,
    color: Colors.ink,
  },
  mirrorRow: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    paddingVertical: 2,
  },
  mirrorLabel: {
    fontSize: 12,
    color: Colors.muted,
  },
  mirrorAction: {
    fontSize: 12,
    fontWeight: '700',
    color: Colors.brandBlue,
  },
  primaryBtn: {
    height: 44,
    borderRadius: 12,
    backgroundColor: Colors.brandBlue,
    alignItems: 'center',
    justifyContent: 'center',
  },
  disabled: {
    opacity: 0.6,
  },
  primaryText: {
    color: '#FFFFFF',
    fontSize: 14.5,
    fontWeight: '600',
  },
  outlineBtn: {
    height: 42,
    borderRadius: 12,
    borderWidth: 1,
    borderColor: Colors.border,
    alignItems: 'center',
    justifyContent: 'center',
  },
  outlineText: {
    color: Colors.brandBlue,
    fontSize: 14,
    fontWeight: '600',
  },
});
