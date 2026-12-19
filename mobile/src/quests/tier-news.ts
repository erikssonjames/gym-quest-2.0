/** The tier of every badge this phone has shown the player, by the badge's id. */
export type ShownTiers = Record<string, number>;

/**
 * What to do about the tiers the backend reports, given the tiers this phone has shown the
 * player. `celebrate` is the badge whose tier to play the moment for, if any: one at a time, in
 * the order the badges are listed. `shown` is what to remember from now on.
 *
 * A badge's tier pays by itself, a moment after a workout, wherever the player is: so the news is
 * kept until they are looking at their badges, and told then.
 */
export function tierNews(
  shown: ShownTiers | undefined,
  badges: { id: string; tier: number }[]
): { celebrate?: string; shown: ShownTiers } {
  const held = Object.fromEntries(badges.map((badge) => [badge.id, badge.tier]));
  if (shown === undefined) {
    // A phone that has never shown a badge (a new install, a new account) starts from here.
    return { shown: held };
  }
  const next: ShownTiers = {};
  let celebrate: string | undefined;
  for (const badge of badges) {
    // A badge this phone has not seen before was at no tier as far as it knows.
    const before = shown[badge.id] ?? 0;
    if (badge.tier > before) {
      // News, until the player has seen it. Several tiers at once are one piece of news: the last.
      celebrate ??= badge.id;
      next[badge.id] = before;
    } else {
      // The same, or lower because a workout was deleted. Reaching a lost tier again is news again.
      next[badge.id] = badge.tier;
    }
  }
  return { celebrate, shown: next };
}

/** The tiers to remember once the moment of one badge has played. */
export function tierShown(shown: ShownTiers, badge: { id: string; tier: number }): ShownTiers {
  return { ...shown, [badge.id]: badge.tier };
}

/** Whether two sets of remembered tiers say the same. */
export function sameTiers(a: ShownTiers, b: ShownTiers): boolean {
  const keys = Object.keys(a);
  return keys.length === Object.keys(b).length && keys.every((key) => a[key] === b[key]);
}
