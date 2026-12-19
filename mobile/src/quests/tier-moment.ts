import AsyncStorage from '@react-native-async-storage/async-storage';
import { useIsFocused } from 'expo-router';
import { useEffect, useState } from 'react';

import { EARNED_MOMENT_MS } from '@/ui/game/reward';

import type { Badge } from './api';
import { sameTiers, tierNews, tierShown, type ShownTiers } from './tier-news';

const storageKey = (userId: string) => `heroweight.quests.shown-tiers.${userId}`;

/**
 * The badge whose new tier is being celebrated on the screen that lists the badges, if any. The
 * phone remembers, per user, the tier of every badge it has shown: a higher one is news, whichever
 * workout brought it and whether it was logged on this phone or another. The news is only told
 * while the screen is in front, because a tier pays by itself wherever the player happens to be,
 * and one moment plays at a time.
 *
 * Call it once, on the screen that shows the badges.
 */
export function useTierMoment(userId: string | undefined, badges: Badge[] | undefined): Badge | undefined {
  const focused = useIsFocused();
  // `null` until the remembered tiers have been read; `undefined` when there are none.
  const [shown, setShown] = useState<ShownTiers | undefined | null>(null);

  useEffect(() => {
    if (!userId) {
      return;
    }
    let current = true;
    AsyncStorage.getItem(storageKey(userId))
      .then((stored) => (stored ? (JSON.parse(stored) as ShownTiers) : undefined))
      .catch(() => undefined)
      .then((tiers) => {
        if (current) {
          setShown(tiers);
        }
      });
    return () => {
      current = false;
    };
  }, [userId]);

  useEffect(() => {
    if (userId && shown) {
      AsyncStorage.setItem(storageKey(userId), JSON.stringify(shown)).catch(() => undefined);
    }
  }, [shown, userId]);

  const news = focused && shown !== null && badges ? tierNews(shown, badges) : undefined;
  if (news && (!shown || !sameTiers(news.shown, shown))) {
    setShown(news.shown);
  }
  const celebrated = badges?.find((badge) => badge.id === news?.celebrate);
  const celebratedId = celebrated?.id;
  const celebratedTier = celebrated?.tier;

  useEffect(() => {
    if (celebratedId === undefined || celebratedTier === undefined) {
      return;
    }
    // Once the moment is over, the tier has been shown. A badge that is still news comes next.
    const timer = setTimeout(
      () => setShown((tiers) => tierShown(tiers ?? {}, { id: celebratedId, tier: celebratedTier })),
      EARNED_MOMENT_MS
    );
    return () => clearTimeout(timer);
  }, [celebratedId, celebratedTier]);

  return celebrated;
}
