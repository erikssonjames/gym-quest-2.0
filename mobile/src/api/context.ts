import Constants from 'expo-constants';
import * as Crypto from 'expo-crypto';
import * as Updates from 'expo-updates';
import { Platform } from 'react-native';

/** Where the backend is. Set EXPO_PUBLIC_API_URL in mobile/.env to change it. */
export const apiBaseUrl = process.env.EXPO_PUBLIC_API_URL ?? 'http://localhost:8080';

/** The version of this app build, from app.json. */
export const appVersion = Constants.expoConfig?.version ?? '0.0.0';

/**
 * The over-the-air update this launch runs, by the start of its id. Undefined when it runs what came with
 * the build, which is also how it is in the browser and in development.
 */
export const appUpdate =
  Updates.isEnabled && !Updates.isEmbeddedLaunch ? Updates.updateId?.slice(0, 8) : undefined;

/** What a person is told about the app they have, for example "Version 1.0.0 · update 1a2b3c4d". */
export const appVersionLabel = `Version ${appVersion}${appUpdate ? ` · update ${appUpdate}` : ''}`;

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
