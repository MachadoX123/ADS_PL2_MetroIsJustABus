import { describe, it, expect, beforeEach } from 'vitest';
import { useAuthStore } from '../useAuthStore';
import type { UserSummary } from '../../../types/auth';

describe('login-logout (TASK-AUTH-14): useAuthStore', () => {
  function createMockJwt(payload: Record<string, unknown>): string {
    const header = btoa(JSON.stringify({ alg: 'HS256', typ: 'JWT' }));
    const body = btoa(JSON.stringify(payload));
    return `${header}.${body}.mock-signature`;
  }

  const validToken = createMockJwt({
    sub: 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11',
    email: 'carlos.mendes@example.com',
    name: 'Carlos Mendes',
    role: 'passenger',
    exp: Math.floor(Date.now() / 1000) + 3600,
  });

  const mockUser: UserSummary = {
    id: 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11',
    email: 'carlos.mendes@example.com',
    name: 'Carlos Mendes',
    role: 'passenger',
    createdAt: '2026-10-27T16:20:00Z',
  };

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

  it('setAuth_validCredentials_setsAuthenticatedStateAndPersistsExclusivelyToken', () => {
    useAuthStore.getState().setAuth(validToken, mockUser);

    const state = useAuthStore.getState();
    expect(state.isAuthenticated).toBe(true);
    expect(state.token).toBe(validToken);
    expect(state.user).toEqual(mockUser);

    // Verify localStorage contains strictly the token (RF-058, AS-31, TASK-AUTH-14)
    const persisted = JSON.parse(localStorage.getItem('auth-storage') || '{}');
    expect(persisted.state.token).toBe(validToken);
    expect(persisted.state.user).toBeUndefined();
    expect(persisted.state.isAuthenticated).toBeUndefined();
  });

  it('setAuth_withOnlyToken_hydratesUserFromJwtClaims', () => {
    useAuthStore.getState().setAuth(validToken);

    const state = useAuthStore.getState();
    expect(state.isAuthenticated).toBe(true);
    expect(state.token).toBe(validToken);
    expect(state.user?.id).toBe('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11');
    expect(state.user?.email).toBe('carlos.mendes@example.com');
    expect(state.user?.role).toBe('passenger');
  });

  it('logout_authenticatedSession_clearsStateAndResetsToUnauthenticated', () => {
    useAuthStore.getState().setAuth(validToken, mockUser);
    expect(useAuthStore.getState().isAuthenticated).toBe(true);

    useAuthStore.getState().logout();

    const state = useAuthStore.getState();
    expect(state.isAuthenticated).toBe(false);
    expect(state.token).toBeNull();
    expect(state.user).toBeNull();

    const persisted = JSON.parse(localStorage.getItem('auth-storage') || '{}');
    expect(persisted.state.token).toBeNull();
    expect(persisted.state.user).toBeUndefined();
    expect(persisted.state.isAuthenticated).toBeUndefined();
  });
});
