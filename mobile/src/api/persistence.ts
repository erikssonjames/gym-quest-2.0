import AsyncStorage from '@react-native-async-storage/async-storage';
import { createAsyncStoragePersister } from '@tanstack/query-async-storage-persister';
import type { Query } from '@tanstack/react-query';
import type { PersistQueryClientOptions } from '@tanstack/react-query-persist-client';

import { appVersion } from './context';
import { CACHE_LIFETIME_MS } from './query-client';

/**
 * What the app can show without a connection: the account, the exercise catalog, the planned
 * workouts, the history, the player's levels and XP, their quests and badges, their personal
 * records, what was noted about their workouts, the sanctions on their account, and whether they
 * have HeroWeight Plus. These answers are also kept on the phone and are back in the cache before
 * the first screen is drawn.
 * Everything else is only asked for when a screen needs it.
 */
const KEPT_ON_THE_PHONE = new Set([
  'me',
  'meta',
  'exercises',
  'workout-plans',
  'workouts',
  'progression',
  'quests',
  'badges',
  'records',
  'integrity',
  'sanctions',
  'membership',
]);

function isKept(query: Query): boolean {
  const [root, ...rest] = query.queryKey;
  if (query.state.status !== 'success' || typeof root !== 'string' || !KEPT_ON_THE_PHONE.has(root)) {
    return false;
  }
  // The analysis has an answer for every period somebody picks. They are not worth the room.
  if (root === 'records' && rest[0] === 'analysis') {
    return false;
  }
  // Only the account itself, not what hangs under it (the list of signed-in devices).
  return root !== 'me' || rest.length === 0;
}

export const persistOptions: Omit<PersistQueryClientOptions, 'queryClient'> = {
  persister: createAsyncStoragePersister({ storage: AsyncStorage, key: 'heroweight.query-cache' }),
  maxAge: CACHE_LIFETIME_MS,
  // A new build may read the stored answers differently, so it starts with none.
  buster: appVersion,
  dehydrateOptions: { shouldDehydrateQuery: isKept },
};
