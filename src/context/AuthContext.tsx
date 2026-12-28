import React, { createContext, useContext, useEffect, useRef, useState } from 'react';
import { Alert } from 'react-native';
import {
  fetchProfile,
  login as apiLogin,
  onSessionExpired,
} from '../services/api';
import { audiobookController } from '../services/audiobook';
import {
  clearAuthSession,
  getAuthTokens,
  getCurrentUser,
} from '../services/storage';
import { UserProfile } from '../types/api';

interface AuthContextValue {
  user: UserProfile | null;
  isLoggedIn: boolean;
  isReady: boolean;
  guestMode: boolean;
  signIn: (account: string, password: string) => Promise<void>;
  enterGuestMode: () => void;
  refreshProfile: () => Promise<void>;
  signOut: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export const AuthProvider: React.FC<{ children: React.ReactNode }> = ({
  children,
}) => {
  const [user, setUser] = useState<UserProfile | null>(null);
  const [isLoggedIn, setIsLoggedIn] = useState(false);
  const [guestMode, setGuestMode] = useState(false);
  const [isReady, setIsReady] = useState(false);
  const showing401Ref = useRef(false);

  useEffect(() => {
    let cancelled = false;
    const timeoutId = setTimeout(() => {
      if (!cancelled) setIsReady(true);
    }, 3000);

    void (async () => {
      try {
        const tokens = await getAuthTokens();
        if (tokens?.access_token && !cancelled) {
          setIsLoggedIn(true);
          const cached = await getCurrentUser();
          if (cached && !cancelled) setUser(cached);
          // Refresh profile in background so cold-launch never blocks on network
          void fetchProfile()
            .then((fresh) => {
              if (!cancelled) setUser(fresh);
            })
            .catch(() => undefined);
        }
      } catch {
        // Ignore corrupted storage on startup
      } finally {
        clearTimeout(timeoutId);
        if (!cancelled) setIsReady(true);
      }
    })();

    const unsubscribe = onSessionExpired(() => {
      if (showing401Ref.current) return;
      showing401Ref.current = true;
      audiobookController.stopAndClose();
      void clearAuthSession().finally(() => {
        setUser(null);
        setIsLoggedIn(false);
        setGuestMode(false);
        Alert.alert(
          '登录状态已失效',
          '当前登录凭证已失效（401），请重新登录以继续使用。',
          [
            {
              text: '重新登录',
              onPress: () => {
                showing401Ref.current = false;
              },
            },
          ],
          { cancelable: false }
        );
      });
    });

    return () => {
      cancelled = true;
      clearTimeout(timeoutId);
      unsubscribe();
    };
  }, []);

  const signIn = async (account: string, password: string) => {
    const profile = await apiLogin(account, password);
    setUser(profile);
    setIsLoggedIn(true);
    setGuestMode(false);
  };

  const enterGuestMode = () => {
    setGuestMode(true);
  };

  const refreshProfile = async () => {
    const fresh = await fetchProfile();
    setUser(fresh);
  };

  const signOut = async () => {
    audiobookController.stopAndClose();
    await clearAuthSession();
    setUser(null);
    setIsLoggedIn(false);
    setGuestMode(false);
  };

  return (
    <AuthContext.Provider
      value={{
        user,
        isLoggedIn,
        isReady,
        guestMode,
        signIn,
        enterGuestMode,
        refreshProfile,
        signOut,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
};

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used inside AuthProvider');
  return ctx;
}
