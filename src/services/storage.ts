import AsyncStorage from '@react-native-async-storage/async-storage';
import { AuthTokens, ReadingLaterItem, UserProfile } from '../types/api';

const KEY_TOKENS = 'logamee_auth_tokens';
const KEY_USER = 'logamee_current_user';
const KEY_CACHE_PREFIX = 'logamee_cache_';
const KEY_READING_LATER = 'logamee_reading_later';

export async function saveAuthTokens(tokens: AuthTokens): Promise<void> {
  await AsyncStorage.setItem(KEY_TOKENS, JSON.stringify(tokens));
}

export async function getAuthTokens(): Promise<AuthTokens | null> {
  const raw = await AsyncStorage.getItem(KEY_TOKENS);
  if (!raw) return null;
  try {
    return JSON.parse(raw) as AuthTokens;
  } catch {
    return null;
  }
}

export async function saveCurrentUser(user: UserProfile): Promise<void> {
  await AsyncStorage.setItem(KEY_USER, JSON.stringify(user));
}

export async function getCurrentUser(): Promise<UserProfile | null> {
  const raw = await AsyncStorage.getItem(KEY_USER);
  if (!raw) return null;
  try {
    return JSON.parse(raw) as UserProfile;
  } catch {
    return null;
  }
}

export async function clearAuthSession(): Promise<void> {
  await AsyncStorage.multiRemove([KEY_TOKENS, KEY_USER]);
}

export async function getCachedJson<T>(key: string): Promise<T | null> {
  const raw = await AsyncStorage.getItem(`${KEY_CACHE_PREFIX}${key}`);
  if (!raw) return null;
  try {
    return JSON.parse(raw) as T;
  } catch {
    return null;
  }
}

export async function setCachedJson<T>(key: string, value: T): Promise<void> {
  try {
    await AsyncStorage.setItem(`${KEY_CACHE_PREFIX}${key}`, JSON.stringify(value));
  } catch {
    // Ignore cache quota failures
  }
}

export async function clearAllApiCache(): Promise<number> {
  const keys = await AsyncStorage.getAllKeys();
  const cacheKeys = keys.filter((k) => k.startsWith(KEY_CACHE_PREFIX));
  if (cacheKeys.length > 0) {
    await AsyncStorage.multiRemove(cacheKeys);
  }
  return cacheKeys.length;
}

export async function getReadingLaterList(): Promise<ReadingLaterItem[]> {
  const raw = await AsyncStorage.getItem(KEY_READING_LATER);
  if (!raw) return [];
  try {
    return JSON.parse(raw) as ReadingLaterItem[];
  } catch {
    return [];
  }
}

export async function toggleReadingLater(
  item: Omit<ReadingLaterItem, 'savedAt'>
): Promise<{ saved: boolean; list: ReadingLaterItem[] }> {
  const list = await getReadingLaterList();
  const idx = list.findIndex(
    (entry) => entry.courseId === item.courseId && entry.lessonId === item.lessonId
  );
  if (idx >= 0) {
    list.splice(idx, 1);
    await AsyncStorage.setItem(KEY_READING_LATER, JSON.stringify(list));
    return { saved: false, list };
  }
  const updated: ReadingLaterItem[] = [
    { ...item, savedAt: Date.now() },
    ...list,
  ];
  await AsyncStorage.setItem(KEY_READING_LATER, JSON.stringify(updated));
  return { saved: true, list: updated };
}
