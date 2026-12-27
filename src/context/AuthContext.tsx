import React, { createContext, useContext, useEffect, useState } from 'react';
import { fetchProfile, login as apiLogin } from '../services/api';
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

  useEffect(() => {
    void (async () => {
      try {
        const tokens = await getAuthTokens();
        if (tokens?.access_token) {
          setIsLoggedIn(true);
          const cached = await getCurrentUser();
          if (cached) setUser(cached);
          try {
            const fresh = await fetchProfile();
            setUser(fresh);
          } catch {
            // Keep cached profile offline
          }
        }
      } finally {
        setIsReady(true);
      }
    })();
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
