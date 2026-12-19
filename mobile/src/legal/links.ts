import { Linking } from 'react-native';

import { apiBaseUrl } from '@/api/context';

/**
 * The pages the backend serves for people to read: what HeroWeight asks of a player and what it
 * does with their data. They are web pages, so the stores and somebody without the app read the
 * same text, and the app opens them in the browser.
 */
export type LegalPage = 'privacy' | 'terms' | 'delete-account' | 'support';

export function legalUrl(page: LegalPage): string {
  return `${apiBaseUrl}/legal/${page}`;
}

export function openLegal(page: LegalPage): void {
  // A phone without a browser has nothing to open it with, and nothing to be told about it.
  Linking.openURL(legalUrl(page)).catch(() => undefined);
}

/** Starts an email to whoever answers for the player's data. */
export function writeTo(address: string): void {
  Linking.openURL(`mailto:${address}`).catch(() => undefined);
}
