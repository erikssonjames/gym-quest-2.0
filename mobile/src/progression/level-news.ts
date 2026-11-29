/**
 * What to do about the level the backend reports, given the highest level this phone has shown the
 * player. `celebrate` is the level to show the level-up screen for, if any; `shown` is what to
 * remember from now on.
 */
export function levelNews(
  shown: number | undefined,
  level: number
): { celebrate?: number; shown: number } {
  if (shown === undefined) {
    // A phone that has never shown a level (a new install, a new account) starts from here.
    return { shown: level };
  }
  if (level > shown) {
    // News, until the player has seen it. Several levels at once are one piece of news: the last.
    return { celebrate: level, shown };
  }
  // The same, or lower because a workout was deleted. Reaching a lost level again is news again.
  return { shown: level };
}

/**
 * Whether the player's rank is news too: it begins above the level this phone last showed, so the
 * level-up that is being celebrated is the one that reached it.
 */
export function reachedRank<R extends { level: number }>(shown: number, rank: R): R | undefined {
  return rank.level > shown ? rank : undefined;
}
