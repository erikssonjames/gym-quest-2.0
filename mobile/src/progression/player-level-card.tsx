import { useMe } from '@/auth/api';
import { useState } from 'react';

import { LevelCard } from '@/ui/game/level-card';

import { useProgression } from './api';

/**
 * The level card with the signed-in player's own numbers. Nothing is shown until the backend has
 * answered once; after that the answer kept on the phone is enough. When the total goes up while
 * the card is on screen, a shine crosses the bar.
 */
export function PlayerLevelCard() {
  const { data } = useProgression();
  const me = useMe();
  const totalXp = data?.totalXp;
  const [seen, setSeen] = useState(totalXp);
  const [shine, setShine] = useState(false);
  if (totalXp !== seen) {
    setSeen(totalXp);
    setShine(seen !== undefined && totalXp !== undefined && totalXp > seen);
  }

  if (!data) {
    return null;
  }
  return (
    <LevelCard
      cardStyle={me.data?.face?.cardStyle}
      level={data.level}
      rank={data.rank}
      nextRank={data.nextRank}
      totalXp={data.totalXp}
      xpIntoLevel={data.xpIntoLevel}
      xpForLevel={data.xpForLevel}
      shine={shine}
    />
  );
}
