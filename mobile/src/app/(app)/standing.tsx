import { router } from 'expo-router';

import { useMe } from '@/auth/api';
import { useSanctions } from '@/moderation/api';
import { SanctionCard } from '@/moderation/sanction-card';
import { Card } from '@/ui/card';
import { Loading, Screen, ScreenHeader } from '@/ui/screen';
import { EmptyState, ErrorState } from '@/ui/states';
import { standingMark } from '@/unread/news';
import { useSeeing } from '@/unread/seen';

/**
 * Where the player's account stands: what a reviewer did about it, why, and the appeal against
 * each. Opening it counts what it says as read. Profile only shows the way here to a player who has something to read.
 */
export default function StandingScreen() {
  const sanctions = useSanctions();
  useSeeing('standing', useMe().data?.id, sanctions.data && standingMark(sanctions.data));

  if (!sanctions.data) {
    return sanctions.isError ? (
      <ErrorState error={sanctions.error} onRetry={() => sanctions.refetch()} />
    ) : (
      <Loading label="Loading your account standing" />
    );
  }

  return (
    <Screen>
      <ScreenHeader
        title="Account standing"
        subtitle="What a reviewer decided about your account, and why."
        backTo="/settings"
      />

      {sanctions.data.length === 0 && (
        <Card size="flush">
          <EmptyState icon="standing" title="All good" line="Nothing was decided about your account." />
        </Card>
      )}

      {sanctions.data.map((sanction) => (
        <SanctionCard
          key={sanction.id}
          sanction={sanction}
          onOpenSession={(id) => router.push({ pathname: '/sessions/[id]', params: { id } })}
        />
      ))}
    </Screen>
  );
}
