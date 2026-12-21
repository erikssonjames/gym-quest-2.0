/**
 * The cache keys of everything asked about other players. They are apart from `api.ts` so that
 * `progression/api.ts` can refresh the feed with the XP without the two files importing each other.
 */
export const SOCIAL = ['social'] as const;
export const FEED = [...SOCIAL, 'feed'] as const;
/** The game side of every player's profile, the reader's own among them. */
export const PROFILES = [...SOCIAL, 'players', 'progress'] as const;
