/**
 * The cache keys of everything asked about other players. They are apart from `api.ts` so that
 * `progression/api.ts` can refresh the feed with the XP without the two files importing each other.
 */
export const SOCIAL = ['social'] as const;
export const FEED = [...SOCIAL, 'feed'] as const;
