import { useCallback, useEffect, useState, type ReactNode } from 'react';
import { clearAccessToken, setAccessToken } from '../../api/client';
import { authApi } from '../../api/endpoints';
import type { AuthResponse, UserProfile } from '../../api/types';
import { AuthContext } from './authContextValue';

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<UserProfile | null>(null);
  const [activeAccountId, setActiveAccountId] = useState<string | null>(null);
  const [isInitializing, setIsInitializing] = useState(true);

  const applySession = useCallback((accessToken: string, profile: UserProfile) => {
    setAccessToken(accessToken);
    setUser(profile);
    setActiveAccountId((prev) => {
      if (prev && profile.accounts.some((a) => a.id === prev)) {
        return prev;
      }
      return profile.accounts[0]?.id ?? null;
    });
  }, []);

  useEffect(() => {
    let active = true;
    (async () => {
      try {
        const res = await authApi.refresh();
        if (active) {
          applySession(res.accessToken, res.user);
        }
      } catch {
        if (active) {
          clearAccessToken();
          setUser(null);
        }
      } finally {
        if (active) {
          setIsInitializing(false);
        }
      }
    })();

    return () => {
      active = false;
    };
  }, [applySession]);

  const login = useCallback(
    async (email: string, password: string) => {
      const res = await authApi.login({ email, password });
      applySession(res.accessToken, res.user);
    },
    [applySession],
  );

  const register = useCallback(
    async (payload: { email: string; password: string; fullName: string; phone?: string }) => {
      const res = await authApi.register(payload);
      applySession(res.accessToken, res.user);
    },
    [applySession],
  );

  const completeAuthSession = useCallback(
    (response: AuthResponse) => {
      applySession(response.accessToken, response.user);
    },
    [applySession],
  );

  const logout = useCallback(async () => {
    try {
      await authApi.logout();
    } finally {
      clearAccessToken();
      setUser(null);
      setActiveAccountId(null);
    }
  }, []);

  const refreshProfile = useCallback(async () => {
    const profile = await authApi.me();
    setUser(profile);
    setActiveAccountId((prev) => {
      if (prev && profile.accounts.some((a) => a.id === prev)) {
        return prev;
      }
      return profile.accounts[0]?.id ?? null;
    });
  }, []);

  const activeAccount = user?.accounts.find((a) => a.id === activeAccountId) ?? null;

  return (
    <AuthContext.Provider
      value={{
        user,
        activeAccount,
        activeAccountId,
        isInitializing,
        setActiveAccountId,
        login,
        register,
        completeAuthSession,
        logout,
        refreshProfile,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
}
