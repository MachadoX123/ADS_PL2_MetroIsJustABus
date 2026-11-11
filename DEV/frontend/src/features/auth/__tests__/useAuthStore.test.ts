import { describe, it, expect, beforeEach } from 'vitest';
import { useAuthStore } from '../useAuthStore';
import type { UserSummary } from '../../../types/auth';

describe('account-creation (TASK-ACC-08): useAuthStore', () => {
  const mockUser: UserSummary = {
    id: 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11',
    email: 'carlos.mendes@example.com',
    name: 'Carlos Mendes',
    role: 'passenger',
    createdAt: '2026-10-27T16:20:00Z',
  };
  const mockToken = 'mock-jwt-token-xyz';

  beforeEach(() => {
    localStorage.clear();
    useAuthStore.getState().logout();
  });

  it('getState_initialLoadWithoutStorage_returnsUnauthenticatedDefaultState', () => {
    const state = useAuthStore.getState();

    expect(state.token).toBeNull();
    expect(state.user).toBeNull();
    expect(state.isAuthenticated).toBe(false);
  });

  it('setAuth_validCredentials_setsAuthenticatedStateAndPersistsSession', () => {
    useAuthStore.getState().setAuth(mockToken, mockUser);

    const state = useAuthStore.getState();
    expect(state.isAuthenticated).toBe(true);
    expect(state.token).toBe(mockToken);
    expect(state.user).toEqual(mockUser);

    const persisted = JSON.parse(localStorage.getItem('auth-storage') || '{}');
    expect(persisted.state.isAuthenticated).toBe(true);
    expect(persisted.state.token).toBe(mockToken);
    expect(persisted.state.user).toEqual(mockUser);
  });

  it('logout_authenticatedSession_clearsStateAndResetsToUnauthenticated', () => {
    useAuthStore.getState().setAuth(mockToken, mockUser);
    expect(useAuthStore.getState().isAuthenticated).toBe(true);

    useAuthStore.getState().logout();

    const state = useAuthStore.getState();
    expect(state.isAuthenticated).toBe(false);
    expect(state.token).toBeNull();
    expect(state.user).toBeNull();

    const persisted = JSON.parse(localStorage.getItem('auth-storage') || '{}');
    expect(persisted.state.isAuthenticated).toBe(false);
    expect(persisted.state.token).toBeNull();
    expect(persisted.state.user).toBeNull();
  });
});
