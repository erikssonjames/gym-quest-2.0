import { useMutation, useQuery } from '@tanstack/react-query';

import { api } from '@/api/client';
import { unwrap } from '@/api/errors';
import { queryClient } from '@/api/query-client';
import type { components } from '@/api/schema';

export type Membership = components['schemas']['Membership'];

/** The player's own. Kept on the phone (`api/persistence.ts`), so it is there without a connection. */
const MEMBERSHIP = ['membership'] as const;

/** For admins: somebody else's. Another root, so that it is not kept on the phone. */
const ofPlayer = (userId: string) => ['player-membership', userId] as const;

/**
 * Whether the player has HeroWeight Plus. The backend decides: the app shows what it says, and a
 * thing only members get is refused there (`membership_required`), not here.
 */
export function useMembership() {
  return useQuery({
    queryKey: MEMBERSHIP,
    queryFn: async () => unwrap(await api.GET('/api/v1/me/membership')),
  });
}

/** For admins: whether this player has Plus. */
export function usePlayerMembership(userId: string) {
  return useQuery({
    queryKey: ofPlayer(userId),
    queryFn: async () =>
      unwrap(
        await api.GET('/api/v1/admin/memberships/{userId}', { params: { path: { userId } } })
      ),
  });
}

/** For admins: gives this player a tier of Plus until then, or ends what they have now. */
export function useGiveMembership(userId: string) {
  return useMutation({
    mutationFn: async (grant: { tier: NonNullable<Membership['tier']>; until: Date } | null) => {
      const params = { path: { userId } };
      return unwrap(
        grant
          ? await api.PUT('/api/v1/admin/memberships/{userId}', {
              params,
              body: { tier: grant.tier, until: grant.until.toISOString() },
            })
          : await api.DELETE('/api/v1/admin/memberships/{userId}', { params })
      );
    },
    onSuccess: (membership) => {
      queryClient.setQueryData(ofPlayer(userId), membership);
      // It may be the admin's own account.
      return queryClient.invalidateQueries({ queryKey: MEMBERSHIP });
    },
  });
}
