import { useState } from 'react';
import { View } from 'react-native';

import { formatCount, formatDay, formatKg, formatNumber, joinMeta } from '@/lib/format';
import { useDecideHold, useHolds, type Hold } from '@/integrity/api';
import {
  AlertDialog,
  AlertDialogBackdrop,
  AlertDialogBody,
  AlertDialogContent,
  AlertDialogFooter,
  AlertDialogHeader,
} from '@/ui/alert-dialog';
import { IconTile } from '@/ui/app-icon';
import { Badge, BadgeText } from '@/ui/badge';
import { Button, ButtonText } from '@/ui/button';
import { Card } from '@/ui/card';
import { ErrorNotice } from '@/ui/error-notice';
import { NoteList } from '@/ui/note-list';
import { Loading, Screen, ScreenHeader } from '@/ui/screen';
import { EmptyState, ErrorState } from '@/ui/states';
import { SubmitButton } from '@/ui/submit-button';
import { Text } from '@/ui/text';

/**
 * For admins: the sessions whose XP the plausibility check is holding, the one that has waited
 * longest first, each with what was noted about it. Paying the XP or turning it down is final.
 * The backend refuses everyone who is not an admin, whatever this screen shows.
 */
export default function HoldsScreen() {
  const holds = useHolds();
  const decide = useDecideHold();
  const [refusing, setRefusing] = useState<Hold | null>(null);

  if (!holds.data) {
    return holds.isError ? (
      <ErrorState error={holds.error} onRetry={() => holds.refetch()} />
    ) : (
      <Loading label="Loading held XP" />
    );
  }

  const deciding = decide.isPending ? decide.variables : undefined;

  return (
    <Screen>
      <ScreenHeader
        title="Held XP"
        subtitle="Sessions the plausibility check wants a person to look at."
        backTo="/profile"
      />

      <ErrorNotice error={decide.error} />

      {holds.data.length === 0 && (
        <Card size="flush">
          <EmptyState
            icon="review"
            title="Nothing to review"
            line="Sessions whose XP is held show up here."
          />
        </Card>
      )}

      {holds.data.map((hold) => (
        <Card key={hold.workoutId}>
          <View className="flex-row items-center gap-3">
            <IconTile name="session" />
            <View className="min-w-0 flex-1 gap-0.5">
              <Text variant="strong" numberOfLines={1}>
                {hold.username ? `@${hold.username}` : 'A player without a username'}
              </Text>
              <Text variant="muted">
                {joinMeta(
                  formatDay(hold.occurredAt),
                  formatCount(hold.setCount, 'set'),
                  formatKg(hold.volumeKg)
                )}
              </Text>
            </View>
            <Badge variant="neutral">
              <BadgeText>Trust {formatNumber(hold.trust)}</BadgeText>
            </Badge>
          </View>

          <NoteList notes={hold.notes.map((note) => note.message)} />

          <View className="flex-row gap-3">
            <Button
              variant="secondary"
              className="flex-1"
              isDisabled={decide.isPending}
              onPress={() => setRefusing(hold)}>
              <ButtonText>Turn down</ButtonText>
            </Button>
            <SubmitButton
              className="flex-1"
              submitting={deciding?.workoutId === hold.workoutId && deciding.approved}
              isDisabled={decide.isPending}
              onPress={() => decide.mutate({ workoutId: hold.workoutId, approved: true })}>
              Pay the XP
            </SubmitButton>
          </View>
        </Card>
      ))}

      <AlertDialog isOpen={refusing !== null} onClose={() => setRefusing(null)} size="md">
        <AlertDialogBackdrop />
        <AlertDialogContent>
          <AlertDialogHeader>
            <Text variant="heading">Turn this session down?</Text>
          </AlertDialogHeader>
          <AlertDialogBody>
            <Text className="text-muted-foreground">
              Its XP is never paid, and the player is trusted less from now on. This cannot be
              undone.
            </Text>
          </AlertDialogBody>
          <AlertDialogFooter>
            <Button variant="secondary" className="flex-1" onPress={() => setRefusing(null)}>
              <ButtonText>Keep it held</ButtonText>
            </Button>
            <Button
              variant="destructive"
              className="flex-1"
              onPress={() => {
                if (refusing) {
                  decide.mutate({ workoutId: refusing.workoutId, approved: false });
                }
                setRefusing(null);
              }}>
              <ButtonText>Turn down</ButtonText>
            </Button>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </Screen>
  );
}
