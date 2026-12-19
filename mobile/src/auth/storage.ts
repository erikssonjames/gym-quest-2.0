import * as SecureStore from 'expo-secure-store';
import { Platform } from 'react-native';

/** The tokens that keep this device signed in. */
export type Tokens = {
  accessToken: string;
  /** ISO timestamp. */
  accessTokenExpiresAt: string;
  refreshToken: string;
};

const KEY = 'heroweight.session';

// On a phone the tokens go into the keychain / keystore. The browser has no equivalent, so the web
// build, which exists for development, falls back to localStorage.
const web = Platform.OS === 'web';

export async function loadTokens(): Promise<Tokens | null> {
  try {
    const stored = web ? globalThis.localStorage?.getItem(KEY) : await SecureStore.getItemAsync(KEY);
    if (!stored) {
      return null;
    }
    const tokens = JSON.parse(stored) as Partial<Tokens>;
    return tokens.accessToken && tokens.accessTokenExpiresAt && tokens.refreshToken
      ? (tokens as Tokens)
      : null;
  } catch {
    // Unreadable storage means signed out, not a crash on launch.
    return null;
  }
}

export async function saveTokens(tokens: Tokens): Promise<void> {
  const value = JSON.stringify(tokens);
  if (web) {
    globalThis.localStorage?.setItem(KEY, value);
  } else {
    await SecureStore.setItemAsync(KEY, value);
  }
}

export async function clearTokens(): Promise<void> {
  if (web) {
    globalThis.localStorage?.removeItem(KEY);
  } else {
    await SecureStore.deleteItemAsync(KEY);
  }
}
