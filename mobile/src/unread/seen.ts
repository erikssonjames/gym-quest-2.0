import AsyncStorage from '@react-native-async-storage/async-storage';
import { useIsFocused } from 'expo-router';
import { useCallback, useEffect, useSyncExternalStore } from 'react';

/**
 * What the player has seen, per part of the app. It is the phone's to remember, like the moments it
 * has played: another phone starts with a memory of its own. Kept outside React, because a screen
 * writes it and the tab bar reads it.
 */
export type Area = 'feed' | 'progress' | 'standing';

// A key that is missing has not been read from the phone's storage yet.
const marks = new Map<string, string | null>();
const listeners = new Set<() => void>();

const keyOf = (area: Area, userId: string) => `heroweight.seen.${area}.${userId}`;

function put(key: string, mark: string | null) {
  marks.set(key, mark);
  listeners.forEach((listener) => listener());
}

function subscribe(listener: () => void) {
  listeners.add(listener);
  return () => {
    listeners.delete(listener);
  };
}

/** Remembers what the player has seen of a part of the app. */
export function markSeen(area: Area, userId: string, mark: string): void {
  const key = keyOf(area, userId);
  if (marks.get(key) !== mark) {
    put(key, mark);
    AsyncStorage.setItem(key, mark).catch(() => undefined);
  }
}

/**
 * The mark the player left, `null` when there is none, and `undefined` until the phone has been
 * asked: nothing is called new before that is known.
 */
export function useSeen(area: Area, userId: string | undefined): string | null | undefined {
  const key = userId && keyOf(area, userId);
  useEffect(() => {
    if (!key || marks.has(key)) {
      return;
    }
    AsyncStorage.getItem(key)
      .catch(() => null)
      .then((stored) => {
        // A screen may have left a newer mark while the phone was looking.
        if (!marks.has(key)) {
          put(key, stored);
        }
      });
  }, [key]);
  const read = useCallback(() => (key ? marks.get(key) : undefined), [key]);
  return useSyncExternalStore(subscribe, read, read);
}

/** For the screen of a part of the app: while it is in front, what is on it counts as seen. */
export function useSeeing(area: Area, userId: string | undefined, mark: string | undefined): void {
  const focused = useIsFocused();
  useEffect(() => {
    if (focused && userId && mark !== undefined) {
      markSeen(area, userId, mark);
    }
  }, [area, focused, mark, userId]);
}
