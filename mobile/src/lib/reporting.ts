import * as Sentry from '@sentry/react-native';
import { Platform } from 'react-native';

import { appUpdate, appVersion, clientSessionId } from '@/api/context';

/**
 * Crash reports. An error nothing caught, on the phone or in the browser, is sent to GlitchTip on
 * the cluster, which speaks Sentry's protocol (`docs/decisions/0033`). A report carries the ids the
 * backend's log lines carry (`clientSessionId`, the app's version and platform, the user's id), so
 * one launch of the app can be followed on both sides.
 *
 * Only errors are sent: no sessions, no tracing, no replays, no screenshots, and nothing the SDK
 * counts as personal (`sendDefaultPii`). Without `EXPO_PUBLIC_SENTRY_DSN` nothing is started and
 * nothing is sent, which is how a developer machine runs unless it asks otherwise.
 */

const dsn = process.env.EXPO_PUBLIC_SENTRY_DSN;

/** Whether this build reports its errors. The error screen says so. */
export const reportingEnabled = Boolean(dsn);

let started = false;

/** Starts reporting. Called once, before anything is drawn. */
export function startReporting() {
  if (!dsn || started) {
    return;
  }
  started = true;
  Sentry.init({
    dsn,
    environment: __DEV__ ? 'development' : 'production',
    release: `heroweight-app@${appVersion}`,
    sendDefaultPii: false,
    // GlitchTip keeps no sessions, so none are sent.
    enableAutoSessionTracking: false,
    // The sample rates for tracing, profiling and replays stay unset: a number, even 0, switches
    // the feature's machinery on.
  });
  Sentry.setTag('clientSessionId', clientSessionId);
  Sentry.setTag('appVersion', appVersion);
  Sentry.setTag('appUpdate', appUpdate ?? 'build');
  Sentry.setTag('platform', Platform.OS);
}

/**
 * Says whose reports these are from now on, by the account's id and nothing else. Undefined when
 * nobody is signed in.
 */
export function identifyReporter(userId: string | undefined) {
  if (!started) {
    return;
  }
  Sentry.setUser(userId ? { id: userId } : null);
  // The same key the backend's reports carry, so both can be found with one search.
  Sentry.setTag('userId', userId);
}

/** Reports an error that was caught, and so would not report itself: a screen that failed to draw. */
export function reportError(error: unknown, where: string) {
  if (!started) {
    return;
  }
  Sentry.captureException(error, { tags: { where } });
}
