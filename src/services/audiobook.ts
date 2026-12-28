import AsyncStorage from '@react-native-async-storage/async-storage';
import * as Speech from 'expo-speech';
import { useEffect, useState } from 'react';

export interface TtsVoiceOption {
  identifier: string;
  label: string;
}

export interface AudiobookState {
  isVisible: boolean;
  isPlaying: boolean;
  title: string;
  sourceUrl: string | null;
  sourceIsCourseLearning: boolean;
  paragraphs: string[];
  currentIndex: number;
  speed: number;
  autoScroll: boolean;
  selectedVoice: string | null;
  sleepTimerMinutes: number | null;
  statusHint: string | null;
}

const KEY_SPEED = 'logamee_tts_speed';
const KEY_AUTO_SCROLL = 'logamee_tts_auto_scroll';
const KEY_VOICE = 'logamee_tts_voice';

type Listener = () => void;

class AudiobookController {
  private state: AudiobookState = {
    isVisible: false,
    isPlaying: false,
    title: '',
    sourceUrl: null,
    sourceIsCourseLearning: true,
    paragraphs: [],
    currentIndex: 0,
    speed: 1.0,
    autoScroll: true,
    selectedVoice: null,
    sleepTimerMinutes: null,
    statusHint: null,
  };

  private listeners = new Set<Listener>();
  private prefsLoaded = false;
  private speakToken = 0;
  private sleepTimer: ReturnType<typeof setTimeout> | null = null;

  getState(): AudiobookState {
    return this.state;
  }

  subscribe(listener: Listener): () => void {
    this.listeners.add(listener);
    return () => {
      this.listeners.delete(listener);
    };
  }

  private emit() {
    this.listeners.forEach((l) => l());
  }

  private setState(patch: Partial<AudiobookState>) {
    this.state = { ...this.state, ...patch };
    this.emit();
  }

  async ensurePrefsLoaded() {
    if (this.prefsLoaded) return;
    this.prefsLoaded = true;
    try {
      const [spd, scroll, voice] = await Promise.all([
        AsyncStorage.getItem(KEY_SPEED),
        AsyncStorage.getItem(KEY_AUTO_SCROLL),
        AsyncStorage.getItem(KEY_VOICE),
      ]);
      const parsedSpd = spd ? parseFloat(spd) : 1.0;
      this.setState({
        speed: Number.isFinite(parsedSpd) ? Math.min(2.0, Math.max(0.8, parsedSpd)) : 1.0,
        autoScroll: scroll !== 'false',
        selectedVoice: voice || null,
      });
    } catch {
      // ignore
    }
  }

  async loadChineseVoices(): Promise<TtsVoiceOption[]> {
    await this.ensurePrefsLoaded();
    try {
      const all = await Speech.getAvailableVoicesAsync();
      const zh = all
        .filter((v) => (v.language || '').toLowerCase().startsWith('zh'))
        .slice(0, 8);
      return zh.map((v, idx) => ({
        identifier: v.identifier,
        label: `中文音色 ${idx + 1}`,
      }));
    } catch {
      return [];
    }
  }

  async start(params: {
    title: string;
    paragraphs: string[];
    sourceUrl?: string;
    isCourseLearning?: boolean;
  }) {
    await this.ensurePrefsLoaded();
    const cleaned = params.paragraphs
      .map((s) => s.trim())
      .filter((s) => s.length >= 2);
    if (cleaned.length === 0) return;

    this.speakToken++;
    Speech.stop();
    this.setState({
      isVisible: true,
      isPlaying: true,
      title: params.title,
      sourceUrl: params.sourceUrl || null,
      sourceIsCourseLearning: params.isCourseLearning ?? true,
      paragraphs: cleaned,
      currentIndex: 0,
      statusHint: null,
    });
    this.speakCurrent();
  }

  togglePlayPause() {
    if (this.state.paragraphs.length === 0) return;
    if (this.state.isPlaying) {
      this.speakToken++;
      Speech.stop();
      this.setState({ isPlaying: false });
    } else {
      this.setState({ isPlaying: true, statusHint: null });
      this.speakCurrent();
    }
  }

  next() {
    if (this.state.paragraphs.length === 0) return;
    const nextIdx = Math.min(
      this.state.paragraphs.length - 1,
      this.state.currentIndex + 1
    );
    this.setState({ currentIndex: nextIdx, isPlaying: true, statusHint: null });
    this.speakCurrent();
  }

  previous() {
    if (this.state.paragraphs.length === 0) return;
    const prevIdx = Math.max(0, this.state.currentIndex - 1);
    this.setState({ currentIndex: prevIdx, isPlaying: true, statusHint: null });
    this.speakCurrent();
  }

  setSpeed(speed: number) {
    const safe = Math.min(2.0, Math.max(0.8, speed));
    void AsyncStorage.setItem(KEY_SPEED, String(safe));
    this.setState({ speed: safe });
    if (this.state.isPlaying) {
      this.speakCurrent();
    }
  }

  setAutoScroll(enabled: boolean) {
    void AsyncStorage.setItem(KEY_AUTO_SCROLL, String(enabled));
    this.setState({ autoScroll: enabled });
  }

  setVoice(voiceId: string | null) {
    if (voiceId) {
      void AsyncStorage.setItem(KEY_VOICE, voiceId);
    } else {
      void AsyncStorage.removeItem(KEY_VOICE);
    }
    this.setState({ selectedVoice: voiceId });
    if (this.state.isPlaying) {
      this.speakCurrent();
    }
  }

  setSleepTimer(minutes: number | null) {
    if (this.sleepTimer) {
      clearTimeout(this.sleepTimer);
      this.sleepTimer = null;
    }
    this.setState({ sleepTimerMinutes: minutes });
    if (minutes && minutes > 0) {
      this.sleepTimer = setTimeout(() => {
        if (this.state.isPlaying) {
          this.togglePlayPause();
        }
        this.setState({ sleepTimerMinutes: null, statusHint: '定时关闭已触发' });
      }, minutes * 60_000);
    }
  }

  preview() {
    Speech.stop();
    Speech.speak('你好，欢迎使用逻辑帧听书功能。保持专注，持续精进。', {
      language: 'zh-CN',
      rate: this.state.speed,
      voice: this.state.selectedVoice || undefined,
    });
  }

  stopAndClose() {
    if (this.sleepTimer) {
      clearTimeout(this.sleepTimer);
      this.sleepTimer = null;
    }
    this.speakToken++;
    Speech.stop();
    this.setState({
      isVisible: false,
      isPlaying: false,
      paragraphs: [],
      currentIndex: 0,
      sleepTimerMinutes: null,
      statusHint: null,
    });
  }

  private speakCurrent() {
    const token = ++this.speakToken;
    const text = this.state.paragraphs[this.state.currentIndex];
    if (!text) return;
    Speech.stop();
    Speech.speak(text, {
      language: 'zh-CN',
      rate: this.state.speed,
      voice: this.state.selectedVoice || undefined,
      onDone: () => {
        if (token !== this.speakToken || !this.state.isPlaying) return;
        if (this.state.currentIndex + 1 < this.state.paragraphs.length) {
          this.setState({ currentIndex: this.state.currentIndex + 1 });
          this.speakCurrent();
        } else {
          this.setState({ isPlaying: false, statusHint: '本节已朗读完毕' });
        }
      },
      onError: () => {
        if (token !== this.speakToken) return;
        this.setState({
          isPlaying: false,
          statusHint: '语音播放失败，请检查系统语音设置',
        });
      },
    });
  }
}

export const audiobookController = new AudiobookController();

export function useAudiobook(): AudiobookState {
  const [state, setState] = useState<AudiobookState>(() =>
    audiobookController.getState()
  );

  useEffect(() => {
    void audiobookController.ensurePrefsLoaded();
    return audiobookController.subscribe(() => {
      setState(audiobookController.getState());
    });
  }, []);

  return state;
}
