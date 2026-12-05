import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useState,
  type ReactNode,
} from 'react';
import {
  getStoredToken,
  setStoredToken,
  setUnauthorizedHandler,
} from '@/services/apiClient';
import { trustTraceApi } from '@/services/trustTraceApi';
import type { AuthSessionResponse, UserProfile } from '@/types/api';

export type AuthStatus =
  | 'loading'
  | 'authenticated'
  | 'unauthenticated'
  | 'expired'
  | 'offline-preview';

export interface MfaChallengePrompt {
  status: 'MFA_REQUIRED';
  challengeId: string;
  challengeExpiresAt?: string | null;
  recentFailedAttempts?: number | null;
  message?: string | null;
}

export type AuthLoginResult =
  | { status: 'AUTHENTICATED' }
  | MfaChallengePrompt;

interface AuthContextValue {
  status: AuthStatus;
  user: UserProfile | null;
  isOfflinePreview: boolean;
  login: (email: string, password: string) => Promise<AuthLoginResult>;
  verifyMfa: (challengeId: string, code: string) => Promise<void>;
  register: (payload: {
    fullName: string;
    email: string;
    password: string;
    organization?: string;
  }) => Promise<void>;
  logout: () => Promise<void>;
  enterOfflinePreview: () => void;
  refreshSession: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | null>(null);
const OFFLINE_PREVIEW_KEY = 'trusttrace_offline_preview';

export function AuthProvider({ children }: { children: ReactNode }) {
  const [status, setStatus] = useState<AuthStatus>('loading');
  const [user, setUser] = useState<UserProfile | null>(null);

  const handleUnauthorized = useCallback(() => {
    setStoredToken(null);
    setUser(null);
    setStatus((prev) => (prev === 'authenticated' ? 'expired' : 'unauthenticated'));
  }, []);

  useEffect(() => {
    setUnauthorizedHandler(handleUnauthorized);
    return () => setUnauthorizedHandler(null);
  }, [handleUnauthorized]);

  const refreshSession = useCallback(async () => {
    const offlineFlag = window.sessionStorage.getItem(OFFLINE_PREVIEW_KEY) === 'true';
    const token = getStoredToken();

    if (!token && offlineFlag) {
      setStatus('offline-preview');
      setUser(null);
      return;
    }

    try {
      const profile = await trustTraceApi.getCurrentSession();
      window.sessionStorage.removeItem(OFFLINE_PREVIEW_KEY);
      setUser(profile);
      setStatus('authenticated');
    } catch {
      if (offlineFlag) {
        setStatus('offline-preview');
        setUser(null);
      } else {
        setStoredToken(null);
        setUser(null);
        setStatus('unauthenticated');
      }
    }
  }, []);

  useEffect(() => {
    void refreshSession();
  }, [refreshSession]);

  const finalizeSession = useCallback((res: AuthSessionResponse) => {
    if (res.token) {
      setStoredToken(res.token);
    }
    window.sessionStorage.removeItem(OFFLINE_PREVIEW_KEY);
    setUser(res.user ?? null);
    setStatus('authenticated');
  }, []);

  const login = useCallback(
    async (email: string, password: string): Promise<AuthLoginResult> => {
      const res = await trustTraceApi.login({ email, password });
      if (res.status === 'MFA_REQUIRED' || !res.token) {
        if (!res.challengeId) {
          throw new Error('Server requested multi-factor verification without a challenge ID.');
        }
        return {
          status: 'MFA_REQUIRED',
          challengeId: res.challengeId,
          challengeExpiresAt: res.challengeExpiresAt,
          recentFailedAttempts: res.recentFailedAttempts,
          message: res.message,
        };
      }
      finalizeSession(res);
      return { status: 'AUTHENTICATED' };
    },
    [finalizeSession]
  );

  const verifyMfa = useCallback(
    async (challengeId: string, code: string) => {
      const res = await trustTraceApi.verifyMfa({ challengeId, code });
      finalizeSession(res);
    },
    [finalizeSession]
  );

  const register = useCallback(
    async (payload: {
      fullName: string;
      email: string;
      password: string;
      organization?: string;
    }) => {
      const res = await trustTraceApi.register(payload);
      finalizeSession(res);
    },
    [finalizeSession]
  );

  const logout = useCallback(async () => {
    try {
      if (status === 'authenticated') {
        await trustTraceApi.logout();
      }
    } catch {
      // Proceed with local session teardown regardless
    } finally {
      setStoredToken(null);
      window.sessionStorage.removeItem(OFFLINE_PREVIEW_KEY);
      setUser(null);
      setStatus('unauthenticated');
    }
  }, [status]);

  const enterOfflinePreview = useCallback(() => {
    window.sessionStorage.setItem(OFFLINE_PREVIEW_KEY, 'true');
    setUser(null);
    setStatus('offline-preview');
  }, []);

  return (
    <AuthContext.Provider
      value={{
        status,
        user,
        isOfflinePreview: status === 'offline-preview',
        login,
        verifyMfa,
        register,
        logout,
        enterOfflinePreview,
        refreshSession,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used within AuthProvider');
  return ctx;
}
