import Constants from 'expo-constants';
import * as Crypto from 'expo-crypto';
import { Platform } from 'react-native';

/** Where the backend is. Set EXPO_PUBLIC_API_URL in mobile/.env to change it. */
export const apiBaseUrl = process.env.EXPO_PUBLIC_API_URL ?? 'http://localhost:8080';

/** The version of this app build, from app.json. */
export const appVersion = Constants.expoConfig?.version ?? '0.0.0';

/** Identifies one launch of the app. Every request made until the app is closed carries it. */
export const clientSessionId = Crypto.randomUUID();

/**
 * Headers the backend copies onto its log lines, so everything one launch of the app did
 * can be found with a single filter. See docs/architecture.md, "Observability".
 */
export function correlationHeaders(): Record<string, string> {
  return {
    'X-Request-Id': Crypto.randomUUID(),
    'X-Client-Session-Id': clientSessionId,
    'X-App-Version': appVersion,
    'X-Platform': Platform.OS,
  };
}
