/**
 * The cache keys of everything asked about quests and badges. They are apart from `api.ts` so that
 * `progression/api.ts` can refresh them with the XP without the two files importing each other.
 */
export const QUESTS = ['quests'] as const;
export const BADGES = ['badges'] as const;
