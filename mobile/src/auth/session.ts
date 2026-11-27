import { useSyncExternalStore } from 'react';

import { apiBaseUrl, correlationHeaders } from '@/api/context';

import { clearTokens, loadTokens, saveTokens, type Tokens } from './storage';

/**
 * Whether this device is signed in, and the tokens that say so. Lives outside React because the API
 * client needs it on every request; screens read it with {@link useSession}.
 */
export type Session =
  | { status: 'loading' }
  | { status: 'signedOut' }
  | {
      status: 'signedIn';
      tokens: Tokens;
      /** True when this sign-in cancelled a pending account deletion. */
      restored: boolean;
    };

// An access token this close to expiry is renewed before use, not sent and bounced.
const EXPIRY_MARGIN_MS = 30_000;

let session: Session = { status: 'loading' };
let refreshing: Promise<string | null> | null = null;
const listeners = new Set<() => void>();

function set(next: Session) {
  session = next;
  listeners.forEach((listener) => listener());
}

export function getSession(): Session {
  return session;
}

export function subscribeToSession(listener: () => void): () => void {
  listeners.add(listener);
  return () => listeners.delete(listener);
}

export function useSession(): Session {
  return useSyncExternalStore(subscribeToSession, getSession, getSession);
}

/** Called once at launch: picks up the tokens left by the last run. */
export async function restoreSession(): Promise<void> {
  const tokens = await loadTokens();
  set(tokens ? { status: 'signedIn', tokens, restored: false } : { status: 'signedOut' });
}

/** Called with the answer to any successful sign-in or sign-up. */
export async function startSession(tokens: Tokens, restored = false): Promise<void> {
  await saveTokens(tokens);
  set({ status: 'signedIn', tokens, restored });
}

/** Forgets the tokens on this device. Telling the backend is the caller's job (see signOut in api.ts). */
export async function endSession(): Promise<void> {
  set({ status: 'signedOut' });
  await clearTokens();
}

/** The "your deletion was cancelled" note has been seen. */
export function acknowledgeRestored(): void {
  if (session.status === 'signedIn' && session.restored) {
    set({ ...session, restored: false });
  }
}

/** An access token good for at least the next half minute, or null when signed out. */
export async function freshAccessToken(): Promise<string | null> {
  if (session.status !== 'signedIn') {
    return null;
  }
  const expiresAt = Date.parse(session.tokens.accessTokenExpiresAt);
  if (expiresAt - Date.now() > EXPIRY_MARGIN_MS) {
    return session.tokens.accessToken;
  }
  return renewAccessToken(session.tokens.accessToken);
}

/**
 * Trades the refresh token for new tokens and returns the new access token. Requests that find
 * their token rejected at the same moment share one renewal. `rejected` is the access token the
 * caller just used: if the session already holds a newer one, that one is returned as is.
 *
 * Returns null, and signs the device out, when the backend says the session is over. Rejects when
 * the backend could not be reached; the device then stays signed in and the next request tries again.
 */
export function renewAccessToken(rejected: string): Promise<string | null> {
  if (session.status !== 'signedIn') {
    return Promise.resolve(null);
  }
  if (session.tokens.accessToken !== rejected) {
    return Promise.resolve(session.tokens.accessToken);
  }
  refreshing ??= refresh(session.tokens.refreshToken).finally(() => {
    refreshing = null;
  });
  return refreshing;
}

async function refresh(refreshToken: string): Promise<string | null> {
  const response = await fetch(`${apiBaseUrl}/api/v1/auth/refresh`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', ...correlationHeaders() },
    body: JSON.stringify({ refreshToken }),
  });
  if (response.status === 401) {
    await endSession();
    return null;
  }
  if (!response.ok) {
    throw new Error(`Could not renew the session (${response.status})`);
  }
  const tokens = (await response.json()) as Tokens;
  // If the user signed out while this was under way, their choice stands.
  if (session.status !== 'signedIn') {
    return null;
  }
  const next: Tokens = {
    accessToken: tokens.accessToken,
    accessTokenExpiresAt: tokens.accessTokenExpiresAt,
    refreshToken: tokens.refreshToken,
  };
  await saveTokens(next);
  set({ ...session, tokens: next });
  return next.accessToken;
}

/** For tests: back to the state of a fresh launch. */
export function resetSessionForTests(next: Session = { status: 'loading' }): void {
  session = next;
  refreshing = null;
}
