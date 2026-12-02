import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useState,
  type ReactNode,
} from 'react';
import { useQueryClient } from '@tanstack/react-query';
import { refreshAccessToken, setAccessToken, setOnSessionExpired } from '@/lib/apiClient';
import { authApi } from '@/features/auth/authApi';
import type { AuthResponse, UserSummaryDto } from '@/types/api';

interface AuthContextValue {
  user: UserSummaryDto | null;
  isAuthenticated: boolean;
  isInitializing: boolean;
  isAdmin: boolean;
  applyAuthResponse: (response: AuthResponse) => void;
  refreshCurrentUser: () => Promise<void>;
  logout: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | undefined>(undefined);

export function AuthProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient();
  const [user, setUser] = useState<UserSummaryDto | null>(null);
  const [isInitializing, setIsInitializing] = useState(true);

  const clearSession = useCallback(() => {
    setAccessToken(null);
    setUser(null);
    queryClient.clear();
  }, [queryClient]);

  useEffect(() => {
    setOnSessionExpired(clearSession);
    return () => setOnSessionExpired(null);
  }, [clearSession]);

  useEffect(() => {
    let active = true;
    (async () => {
      const auth = await refreshAccessToken();
      if (!active) return;
      if (auth) {
        setUser(auth.user);
      } else {
        setUser(null);
      }
      setIsInitializing(false);
    })();
    return () => {
      active = false;
    };
  }, []);

  const applyAuthResponse = useCallback((response: AuthResponse) => {
    setAccessToken(response.accessToken);
    setUser(response.user);
  }, []);

  const refreshCurrentUser = useCallback(async () => {
    const me = await authApi.me();
    setUser(me);
  }, []);

  const logout = useCallback(async () => {
    try {
      await authApi.logout();
    } finally {
      clearSession();
    }
  }, [clearSession]);

  const isAdmin = Boolean(user?.roles.includes('ROLE_ADMIN'));

  return (
    <AuthContext.Provider
      value={{
        user,
        isAuthenticated: Boolean(user),
        isInitializing,
        isAdmin,
        applyAuthResponse,
        refreshCurrentUser,
        logout,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used within AuthProvider');
  }
  return ctx;
}
