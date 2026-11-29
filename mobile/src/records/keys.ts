/**
 * The cache keys of everything asked about records and leaderboards. They are apart from `api.ts`
 * so that `progression/api.ts` can refresh them with the XP without the two files importing each
 * other.
 */
export const RECORDS = ['records'] as const;
export const LEADERBOARDS = ['leaderboards'] as const;
