import { createContext, useContext } from 'react';
import type { AccountSummary, AuthResponse, UserProfile } from '../../api/types';

export interface AuthContextValue {
  user: UserProfile | null;
  activeAccount: AccountSummary | null;
  activeAccountId: string | null;
  isInitializing: boolean;
  setActiveAccountId: (accountId: string) => void;
  login: (email: string, password: string) => Promise<void>;
  register: (payload: { email: string; password: string; fullName: string; phone?: string }) => Promise<void>;
  completeAuthSession: (response: AuthResponse) => void;
  logout: () => Promise<void>;
  refreshProfile: () => Promise<void>;
}

export const AuthContext = createContext<AuthContextValue | null>(null);

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used inside AuthProvider');
  }
  return ctx;
}
