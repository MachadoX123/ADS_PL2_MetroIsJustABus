import { describe, it, expect } from 'vitest';
import { decodeJwtPayload, isTokenExpired, decodeTokenToUser } from '../jwtUtils';

describe('login-logout (TASK-AUTH-14): jwtUtils', () => {
  function createMockJwt(payload: Record<string, unknown>): string {
    const header = btoa(JSON.stringify({ alg: 'HS256', typ: 'JWT' }));
    const body = btoa(JSON.stringify(payload));
    return `${header}.${body}.mock-signature`;
  }

  it('decodeJwtPayload_validJwt_extractsPayloadClaims', () => {
    const token = createMockJwt({ sub: 'user-123', email: 'test@example.com', role: 'passenger', ver: 1 });
    const payload = decodeJwtPayload(token);

    expect(payload).not.toBeNull();
    expect(payload?.sub).toBe('user-123');
    expect(payload?.email).toBe('test@example.com');
    expect(payload?.role).toBe('passenger');
    expect(payload?.ver).toBe(1);
  });

  it('decodeJwtPayload_malformedToken_returnsNull', () => {
    expect(decodeJwtPayload('not-a-jwt')).toBeNull();
    expect(decodeJwtPayload('')).toBeNull();
  });

  it('isTokenExpired_futureExp_returnsFalse', () => {
    const futureExp = Math.floor(Date.now() / 1000) + 3600;
    const token = createMockJwt({ exp: futureExp });
    expect(isTokenExpired(token)).toBe(false);
  });

  it('isTokenExpired_pastExp_returnsTrue', () => {
    const pastExp = Math.floor(Date.now() / 1000) - 3600;
    const token = createMockJwt({ exp: pastExp });
    expect(isTokenExpired(token)).toBe(true);
  });

  it('decodeTokenToUser_validToken_returnsSanitizedUserSummary', () => {
    const futureExp = Math.floor(Date.now() / 1000) + 3600;
    const token = createMockJwt({
      sub: '550e8400-e29b-41d4-a716-446655440000',
      email: 'passenger@example.com',
      name: 'Maria Santos',
      role: 'passenger',
      exp: futureExp,
    });

    const user = decodeTokenToUser(token);
    expect(user).not.toBeNull();
    expect(user?.id).toBe('550e8400-e29b-41d4-a716-446655440000');
    expect(user?.email).toBe('passenger@example.com');
    expect(user?.name).toBe('Maria Santos');
    expect(user?.role).toBe('passenger');
  });

  it('decodeTokenToUser_expiredToken_returnsNull', () => {
    const pastExp = Math.floor(Date.now() / 1000) - 3600;
    const token = createMockJwt({
      sub: '550e8400-e29b-41d4-a716-446655440000',
      email: 'passenger@example.com',
      exp: pastExp,
    });

    expect(decodeTokenToUser(token)).toBeNull();
  });
});
