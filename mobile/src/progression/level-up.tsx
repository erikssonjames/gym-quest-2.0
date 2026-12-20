import AsyncStorage from '@react-native-async-storage/async-storage';
import { useEffect, useState } from 'react';

import { useMe } from '@/auth/api';
import { PlayerAvatar } from '@/social/player-avatar';
import { LevelUpModal } from '@/ui/game/level-up';
import { EARNED_MOMENT_MS } from '@/ui/game/reward';

import { useProgression } from './api';
import { levelNews, reachedRank } from './level-news';

const storageKey = (userId: string) => `heroweight.progression.shown-level.${userId}`;

/**
 * Shows the level-up screen when the player's overall level has gone up, over whatever screen they
 * are on. The phone remembers the highest level it has shown, per user: a level above that is
 * news, whichever payout caused it and whether it was earned on this phone or another. The screen
 * comes up a moment after the level changed, so the earned moment that caused it plays first.
 * When the level reached a new rank, the screen shows the rank.
 *
 * Render it once, in the signed-in part of the app, with `key={userId}`.
 */
export function LevelUpWatcher({ userId }: { userId: string }) {
  const { data } = useProgression();
  const me = useMe();
  // `null` until the remembered level has been read; `undefined` when there is none.
  const [shown, setShown] = useState<number | undefined | null>(null);
  // The level-up whose wait is over.
  const [due, setDue] = useState<number | null>(null);

  useEffect(() => {
    let current = true;
    AsyncStorage.getItem(storageKey(userId))
      .then((stored) => (stored ? Number(stored) : undefined))
      .catch(() => undefined)
      .then((level) => {
        if (current) {
          setShown(Number.isFinite(level) ? level : undefined);
        }
      });
    return () => {
      current = false;
    };
  }, [userId]);

  useEffect(() => {
    if (typeof shown === 'number') {
      AsyncStorage.setItem(storageKey(userId), String(shown)).catch(() => undefined);
    }
  }, [shown, userId]);

  const level = data?.level;
  const news = shown !== null && level !== undefined ? levelNews(shown, level) : undefined;
  if (news && news.shown !== shown) {
    setShown(news.shown);
  }
  const celebrate = news?.celebrate;

  useEffect(() => {
    if (celebrate === undefined) {
      return;
    }
    const timer = setTimeout(() => setDue(celebrate), EARNED_MOMENT_MS + 200);
    return () => clearTimeout(timer);
  }, [celebrate]);

  return (
    <LevelUpModal
      portrait={me.data && <PlayerAvatar animated player={me.data} size={56} />}
      visible={celebrate !== undefined && due === celebrate}
      level={celebrate ?? 0}
      totalXp={data?.totalXp ?? 0}
      rank={data && typeof shown === 'number' ? reachedRank(shown, data.rank) : undefined}
      onDismiss={() => setShown(level)}
    />
  );
}
