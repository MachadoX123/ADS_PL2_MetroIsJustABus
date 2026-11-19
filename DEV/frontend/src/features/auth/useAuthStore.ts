import { create } from 'zustand';
import { persist, createJSONStorage } from 'zustand/middleware';
import type { UserSummary } from '../../types/auth';
import { decodeTokenToUser, isTokenExpired } from './jwtUtils';

export interface AuthState {
  token: string | null;
  user: UserSummary | null;
  isAuthenticated: boolean;
  setAuth: (token: string, user?: UserSummary) => void;
  logout: () => void;
}

/**
 * Zustand authentication store.
 * Sanitized to persist strictly the token string in localStorage.
 * Role, user profile, and authentication flags are hydrated dynamically in-memory from verified tokens.
 *
 * Traceability: RF-058, RNF-009, TASK-AUTH-14
 */
export const useAuthStore = create<AuthState>()(
  persist(
    (set) => ({
      token: null,
      user: null,
      isAuthenticated: false,
      setAuth: (token: string, user?: UserSummary) => {
        if (!token || isTokenExpired(token)) {
          set({ token: null, user: null, isAuthenticated: false });
          return;
        }
        const resolvedUser = user || decodeTokenToUser(token);
        set({
          token,
          user: resolvedUser,
          isAuthenticated: Boolean(resolvedUser),
        });
      },
      logout: () => {
        set({
          token: null,
          user: null,
          isAuthenticated: false,
        });
      },
    }),
    {
      name: 'auth-storage',
      storage: createJSONStorage(() => localStorage),
      // Only persist the token string to localStorage (RF-058, AS-31, TASK-AUTH-14)
      partialize: (state) => ({
        token: state.token,
      }),
      onRehydrateStorage: () => (state) => {
        if (state?.token) {
          const user = decodeTokenToUser(state.token);
          if (user) {
            state.user = user;
            state.isAuthenticated = true;
          } else {
            state.token = null;
            state.user = null;
            state.isAuthenticated = false;
          }
        }
      },
    }
  )
);
