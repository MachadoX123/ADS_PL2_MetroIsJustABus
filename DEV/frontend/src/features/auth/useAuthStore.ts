import { create } from 'zustand';
import { persist, createJSONStorage } from 'zustand/middleware';
import type { UserSummary } from '../../types/auth';

export interface AuthState {
  token: string | null;
  user: UserSummary | null;
  isAuthenticated: boolean;
  setAuth: (token: string, user: UserSummary) => void;
  logout: () => void;
}

export const useAuthStore = create<AuthState>()(
  persist(
    (set) => ({
      token: null,
      user: null,
      isAuthenticated: false,
      setAuth: (token: string, user: UserSummary) => {
        set({
          token,
          user,
          isAuthenticated: true,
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
      partialize: (state) => ({
        token: state.token,
        user: state.user,
        isAuthenticated: state.isAuthenticated,
      }),
    }
  )
);
