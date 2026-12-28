import { Ionicons } from '@expo/vector-icons';
import React, { useState } from 'react';
import {
  Dimensions,
  Image,
  Modal,
  ScrollView,
  StyleSheet,
  TouchableOpacity,
  View,
} from 'react-native';

interface Props {
  imageUrl: string | null;
  onClose: () => void;
}

export const ImageViewerModal: React.FC<Props> = ({ imageUrl, onClose }) => {
  const [zoomed, setZoomed] = useState(false);
  const { width, height } = Dimensions.get('window');

  if (!imageUrl) return null;

  return (
    <Modal
      visible={!!imageUrl}
      transparent
      animationType="fade"
      onRequestClose={() => {
        setZoomed(false);
        onClose();
      }}
    >
      <View style={styles.backdrop}>
        <ScrollView
          maximumZoomScale={4}
          minimumZoomScale={1}
          centerContent
          contentContainerStyle={styles.scrollContent}
        >
          <TouchableOpacity
            activeOpacity={1}
            onPress={() => setZoomed((z) => !z)}
          >
            <Image
              source={{ uri: imageUrl }}
              style={{
                width: zoomed ? width * 1.8 : width,
                height: zoomed ? height * 0.9 : height * 0.72,
              }}
              resizeMode="contain"
            />
          </TouchableOpacity>
        </ScrollView>

        <TouchableOpacity
          style={styles.closeBtn}
          onPress={() => {
            setZoomed(false);
            onClose();
          }}
        >
          <Ionicons name="close" size={24} color="#FFFFFF" />
        </TouchableOpacity>
      </View>
    </Modal>
  );
};

const styles = StyleSheet.create({
  backdrop: {
    flex: 1,
    backgroundColor: 'rgba(0,0,0,0.94)',
  },
  scrollContent: {
    flexGrow: 1,
    alignItems: 'center',
    justifyContent: 'center',
  },
  closeBtn: {
    position: 'absolute',
    top: 48,
    right: 18,
    width: 40,
    height: 40,
    borderRadius: 20,
    backgroundColor: 'rgba(255,255,255,0.16)',
    alignItems: 'center',
    justifyContent: 'center',
  },
});
