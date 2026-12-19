import { useMutation } from '@tanstack/react-query';
import { Link } from 'expo-router';
import { Pressable, View } from 'react-native';

import { formatDay, joinMeta } from '@/lib/format';
import {
  acceptFollowRequest,
  removeFollower,
  useFollowRequests,
  type FollowRequest,
} from '@/social/api';
import { playerName, playerStanding } from '@/social/labels';
import { PlayerAvatar } from '@/social/player-avatar';
import { Button, ButtonText } from '@/ui/button';
import { Card } from '@/ui/card';
import { ErrorNotice } from '@/ui/error-notice';
import { Loading, Screen, ScreenHeader } from '@/ui/screen';
import { EmptyState, ErrorState } from '@/ui/states';
import { SubmitButton } from '@/ui/submit-button';
import { Text } from '@/ui/text';

/**
 * Who has asked to follow the player, the latest first. Only a private account gets requests.
 * Accepted, they follow; turned down, the request is gone and they are not told.
 */
export default function FollowRequestsScreen() {
  const requests = useFollowRequests();

  if (!requests.data) {
    return requests.isError ? (
      <ErrorState error={requests.error} onRetry={() => requests.refetch()} />
    ) : (
      <Loading label="Loading the requests" />
    );
  }

  return (
    <Screen>
      <ScreenHeader
        title="Follow requests"
        subtitle="Your account is private, so a follow asks first."
        backTo="/feed"
      />

      {requests.data.length === 0 && (
        <Card size="flush">
          <EmptyState icon="follow" title="No requests" line="Nobody is waiting for an answer." />
        </Card>
      )}

      {requests.data.map((request) => (
        <RequestCard key={request.player.id} request={request} />
      ))}
    </Screen>
  );
}

/** One request: who asks, and the two answers. */
function RequestCard({ request }: { request: FollowRequest }) {
  const { player } = request;
  const answer = useMutation({
    mutationFn: (accepted: boolean) =>
      accepted ? acceptFollowRequest(player.id) : removeFollower(player.id),
  });
  return (
    <Card>
      <Link href={{ pathname: '/players/[id]', params: { id: player.id } }} asChild>
        <Pressable accessibilityRole="link" className="active:opacity-80">
          <View className="flex-row items-center gap-3">
            <PlayerAvatar player={player} size={44} rank={player.rankId} />
            <View className="min-w-0 flex-1 gap-0.5">
              <Text variant="strong" numberOfLines={1}>
                {playerName(player)}
              </Text>
              <Text variant="muted">
                {joinMeta(playerStanding(player), formatDay(request.requestedAt))}
              </Text>
            </View>
          </View>
        </Pressable>
      </Link>
      <ErrorNotice error={answer.error} />
      <View className="flex-row gap-3">
        <Button
          variant="secondary"
          className="flex-1"
          isDisabled={answer.isPending}
          onPress={() => answer.mutate(false)}>
          <ButtonText>Turn down</ButtonText>
        </Button>
        <SubmitButton
          className="flex-1"
          submitting={answer.isPending && answer.variables === true}
          isDisabled={answer.isPending}
          onPress={() => answer.mutate(true)}>
          Accept
        </SubmitButton>
      </View>
    </Card>
  );
}
