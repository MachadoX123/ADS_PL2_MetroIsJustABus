import type { UserSummary } from '../../types/auth';

export interface DecodedJwtPayload {
  sub?: string;
  email?: string;
  name?: string;
  role?: string;
  ver?: number;
  iat?: number;
  exp?: number;
  [key: string]: unknown;
}

/**
 * Safely decodes a base64url encoded JWT payload.
 * Returns null if the token string is malformed or invalid base64.
 *
 * Traceability: RF-058, RNF-009, TASK-AUTH-14
 */
export function decodeJwtPayload(token: string): DecodedJwtPayload | null {
  try {
    const parts = token.split('.');
    if (parts.length < 2) return null;
    const base64Url = parts[1];
    const base64 = base64Url.replace(/-/g, '+').replace(/_/g, '/');
    const jsonPayload = decodeURIComponent(
      atob(base64)
        .split('')
        .map((c) => '%' + ('00' + c.charCodeAt(0).toString(16)).slice(-2))
        .join('')
    );
    return JSON.parse(jsonPayload) as DecodedJwtPayload;
  } catch {
    return null;
  }
}

/**
 * Checks whether a token's exp claim is in the past.
 * Returns false if token has no exp claim or is a mock string.
 */
export function isTokenExpired(token: string): boolean {
  const payload = decodeJwtPayload(token);
  if (!payload || typeof payload.exp !== 'number') return false;
  return Date.now() >= payload.exp * 1000;
}

/**
 * Extracts a sanitized UserSummary from the JWT payload.
 * Returns null if token is malformed, missing required identity claims, or expired.
 */
export function decodeTokenToUser(token: string): UserSummary | null {
  const payload = decodeJwtPayload(token);
  if (!payload) return null;

  if (typeof payload.exp === 'number' && Date.now() >= payload.exp * 1000) {
    return null;
  }

  const id = typeof payload.sub === 'string' ? payload.sub : '';
  const email = typeof payload.email === 'string' ? payload.email : '';
  const role = typeof payload.role === 'string' ? payload.role : 'passenger';
  const name = typeof payload.name === 'string' ? payload.name : undefined;
  const createdAt = typeof payload.createdAt === 'string' ? payload.createdAt : new Date().toISOString();

  if (!id && !email) {
    return null;
  }

  return {
    id: id || 'mock-id',
    email: email || 'mock@example.com',
    name,
    role,
    createdAt,
  };
}
