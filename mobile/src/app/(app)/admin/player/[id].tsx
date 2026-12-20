import { useLocalSearchParams } from 'expo-router';
import { Fragment, useState } from 'react';
import { View } from 'react-native';

import {
  formatCount,
  formatDay,
  formatDayInSentence,
  formatKg,
  formatNumber,
  joinMeta,
} from '@/lib/format';
import { newId } from '@/lib/ids';
import { GivePlusSection } from '@/membership/give-plus';
import {
  useDeleteUserAccount,
  useImposeSanction,
  useLiftSanction,
  useTakeDownPicture,
  usePlayer,
  usePlayerRecord,
  usePlayerSanctions,
  type AssessedWorkout,
  type Sanction,
  type SanctionKind,
} from '@/moderation/api';
import { assessmentLabel, sanctionDates, sanctionTitle, wasPaid } from '@/moderation/labels';
import { ReasonDialog } from '@/moderation/reason-dialog';
import {
  AlertDialog,
  AlertDialogBackdrop,
  AlertDialogBody,
  AlertDialogContent,
  AlertDialogFooter,
  AlertDialogHeader,
} from '@/ui/alert-dialog';
import { PlayerAvatar } from '@/social/player-avatar';
import { IconTile } from '@/ui/app-icon';
import { Button, ButtonText } from '@/ui/button';
import { Card } from '@/ui/card';
import { Divider } from '@/ui/divider';
import { ErrorNotice } from '@/ui/error-notice';
import { ListRow, Stat } from '@/ui/list-row';
import { NoteList } from '@/ui/note-list';
import { Loading, Screen, ScreenHeader, Section } from '@/ui/screen';
import { EmptyState, ErrorState } from '@/ui/states';
import { SubmitButton } from '@/ui/submit-button';
import { Text } from '@/ui/text';

/** What the reviewer is about to do, and is being asked to give a reason for. */
type Asking =
  | { act: 'impose'; kind: SanctionKind; workout?: AssessedWorkout }
  | { act: 'lift'; sanction: Sanction };

/** The words of the dialog that asks for the reason. */
function wording(asking: Asking): { title: string; body: string; confirm: string } {
  if (asking.act === 'lift') {
    return {
      title: 'Lift this sanction?',
      body: 'What it took is given back. An appeal that is waiting counts as granted.',
      confirm: 'Lift',
    };
  }
  switch (asking.kind) {
    case 'XP_REVERSAL':
      return {
        title: 'Take back the XP of this session?',
        body: 'The player loses what it paid, and is trusted less. They are told why and can appeal once.',
        confirm: 'Take back',
      };
    case 'LEADERBOARD_EXCLUSION':
      return {
        title: 'Leave this player out of leaderboards?',
        body: 'They keep training and earning XP. They are told why and can appeal once.',
        confirm: 'Leave out',
      };
    case 'BAN':
      return {
        title: 'Ban this account?',
        body: 'Within minutes the account can do nothing but read why and appeal, once.',
        confirm: 'Ban',
      };
  }
}

/**
 * For admins: one player. How far they are trusted, what was done about them so far, and their
 * latest sessions with what the plausibility check noted. From here a reviewer takes back the XP
 * of a session, leaves the player out of leaderboards or bans the account, each with a reason the
 * player reads, and lifts any of it again.
 */
export default function PlayerScreen() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const player = usePlayer(id);
  const record = usePlayerRecord(id);
  const sanctions = usePlayerSanctions(id);
  const impose = useImposeSanction();
  const lift = useLiftSanction();
  const [asking, setAsking] = useState<Asking | null>(null);

  const failed = player.error ?? record.error ?? sanctions.error;
  if (!player.data || !record.data || !sanctions.data) {
    return failed ? (
      <ErrorState
        error={failed}
        onRetry={() => {
          player.refetch();
          record.refetch();
          sanctions.refetch();
        }}
      />
    ) : (
      <Loading label="Loading the player" />
    );
  }

  const inPlace = sanctions.data.filter((sanction) => !sanction.liftedAt);
  const has = (kind: SanctionKind) => inPlace.some((sanction) => sanction.kind === kind);
  const taken = new Set(sanctions.data.map((sanction) => sanction.workoutId));
  const busy = impose.isPending || lift.isPending;
  const words = asking ? wording(asking) : undefined;

  return (
    <Screen>
      <ScreenHeader
        title={player.data.username ? `@${player.data.username}` : 'A player without a username'}
        subtitle={joinMeta(
          player.data.displayName,
          `Joined ${formatDayInSentence(player.data.createdAt)}`,

          player.data.banned && 'Banned'
        )}
        backTo="/admin/reviews"
        accessory={<PlayerAvatar player={player.data} size={72} />}
      />

      <ErrorNotice error={impose.error ?? lift.error} />

      <Card>
        <View className="flex-row gap-3">
          <Stat value={formatNumber(record.data.trust)} label="Trust of 100" />
          <Stat value={formatNumber(inPlace.length)} label="Sanctions in place" />
        </View>
        {player.data.face?.pictureId && <TakeDownPicture userId={id} />}
      </Card>

      <Section label="Sanctions">
        {sanctions.data.length === 0 ? (
          <Card size="flush">
            <EmptyState icon="sanction" title="No sanctions" line="Nothing was done about this player." />
          </Card>
        ) : (
          sanctions.data.map((sanction) => (
            <Card key={sanction.id}>
              <View className="flex-row items-center gap-3">
                <IconTile name="sanction" />
                <View className="min-w-0 flex-1 gap-0.5">
                  <Text variant="strong">{sanctionTitle(sanction.kind, 'reviewer')}</Text>
                  <Text variant="muted">{sanctionDates(sanction)}</Text>
                </View>
              </View>
              <NoteList
                notes={[
                  `The reason given: ${sanction.reason}`,
                  ...(sanction.appeal ? [`The player appealed: ${sanction.appeal.text}`] : []),
                  ...(sanction.appeal?.status === 'OPEN'
                    ? ['The appeal waits in the review queue.']
                    : []),
                  ...(sanction.appeal?.answer ? [`A reviewer answered: ${sanction.appeal.answer}`] : []),
                ]}
              />
              {!sanction.liftedAt && (
                <Button
                  variant="secondary"
                  isDisabled={busy}
                  onPress={() => setAsking({ act: 'lift', sanction })}>
                  <ButtonText>Lift</ButtonText>
                </Button>
              )}
            </Card>
          ))
        )}
      </Section>

      <Section label="Sanction this player">
        <View className="flex-row gap-3">
          <Button
            variant="secondary"
            className="flex-1"
            isDisabled={busy || has('LEADERBOARD_EXCLUSION')}
            onPress={() => setAsking({ act: 'impose', kind: 'LEADERBOARD_EXCLUSION' })}>
            <ButtonText>Leave out of leaderboards</ButtonText>
          </Button>
          <Button
            variant="destructive"
            className="flex-1"
            isDisabled={busy || has('BAN')}
            onPress={() => setAsking({ act: 'impose', kind: 'BAN' })}>
            <ButtonText>Ban account</ButtonText>
          </Button>
        </View>
      </Section>

      <Section label="Latest sessions">
        <Card size="flush">
          {record.data.workouts.length === 0 ? (
            <EmptyState icon="session" title="No sessions" line="Nothing this player logged still stands." />
          ) : (
            record.data.workouts.map((workout, index) => (
              <Fragment key={workout.workoutId}>
                {index > 0 && <Divider />}
                <ListRow
                  leading={<IconTile name="session" />}
                  title={joinMeta(
                    formatDay(workout.occurredAt),
                    formatCount(workout.setCount, 'set'),
                    formatKg(workout.volumeKg)
                  )}
                  subtitle={joinMeta(
                    assessmentLabel(workout.status),
                    workout.logging === 'AFTERWARDS' && 'Logged afterwards',
                    workout.logging === 'TOO_LATE' && 'Logged too late'
                  )}
                  trailing={
                    wasPaid(workout.status) && !taken.has(workout.workoutId) ? (
                      <Button
                        variant="secondary"
                        size="sm"
                        isDisabled={busy}
                        onPress={() => setAsking({ act: 'impose', kind: 'XP_REVERSAL', workout })}>
                        <ButtonText>Take back XP</ButtonText>
                      </Button>
                    ) : undefined
                  }>
                  {workout.notes.map((note) => (
                    <Text key={note.rule + note.message} variant="muted">
                      {note.message}
                    </Text>
                  ))}
                </ListRow>
              </Fragment>
            ))
          )}
        </Card>
      </Section>

      <GivePlusSection userId={id} />

      <DeleteAccountSection userId={id} />

      <ReasonDialog
        isOpen={asking !== null}
        title={words?.title ?? ''}
        body={words?.body ?? ''}
        fieldLabel={asking?.act === 'lift' ? 'Note' : 'Reason'}
        hint={
          asking?.act === 'lift'
            ? 'If an appeal is waiting, the player reads this as the answer.'
            : 'The player reads this.'
        }
        required={asking?.act === 'impose'}
        confirmLabel={words?.confirm ?? ''}
        destructive={asking?.act === 'impose'}
        onClose={() => setAsking(null)}
        onConfirm={(text) => {
          if (asking?.act === 'lift') {
            lift.mutate({ sanctionId: asking.sanction.id, userId: id, note: text });
          } else if (asking) {
            impose.mutate({
              id: newId(),
              userId: id,
              kind: asking.kind,
              workoutId: asking.workout?.workoutId,
              reason: text,
            });
          }
          setAsking(null);
        }}
      />
    </Screen>
  );
}

/**
 * Taking a player's own picture down, when it breaks the terms. It is not a sanction: they are
 * told, shown by their avatar, and can choose another photo.
 */
function TakeDownPicture({ userId }: { userId: string }) {
  const takeDown = useTakeDownPicture();
  const [asking, setAsking] = useState(false);
  const close = () => setAsking(false);

  return (
    <>
      <ErrorNotice error={takeDown.error} />
      <Button variant="secondary" onPress={() => setAsking(true)}>
        <ButtonText>Take the picture down</ButtonText>
      </Button>
      <AlertDialog isOpen={asking} onClose={close} size="md">
        <AlertDialogBackdrop />
        <AlertDialogContent>
          <AlertDialogHeader>
            <Text variant="heading">Take this picture down?</Text>
          </AlertDialogHeader>
          <AlertDialogBody>
            <Text className="text-muted-foreground">
              The picture is deleted, and the player is told and shown by their avatar. They can
              choose another photo.
            </Text>
          </AlertDialogBody>
          <AlertDialogFooter>
            <Button variant="secondary" className="flex-1" isDisabled={takeDown.isPending} onPress={close}>
              <ButtonText>Keep it</ButtonText>
            </Button>
            <SubmitButton
              variant="destructive"
              className="flex-1"
              submitting={takeDown.isPending}
              onPress={() => takeDown.mutate(userId, { onSettled: close })}>
              Take down
            </SubmitButton>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </>
  );
}

/**
 * Deleting somebody's account for them: after a request by email, with the thirty days and the
 * email their own request would bring, or at once, for an account that should not exist.
 */
function DeleteAccountSection({ userId }: { userId: string }) {
  const remove = useDeleteUserAccount();
  const [asking, setAsking] = useState<'grace' | 'now' | null>(null);
  const close = () => setAsking(null);

  return (
    <Section label="Delete this account">
      <ErrorNotice error={remove.error} />
      {remove.isSuccess ? (
        <Card>
          <Text className="text-muted-foreground">
            {remove.variables.immediately
              ? 'The account is signed out everywhere and is erased with tonight\u2019s clean-up.'
              : 'The account is signed out everywhere and is erased in thirty days, unless its owner signs in before then. They were told by email.'}
          </Text>
        </Card>
      ) : (
        <View className="gap-2">
          <Text variant="muted" className="px-1">
            For a player who asked by email, or an account that should not exist. A ban is not this:
            it keeps the account.
          </Text>
          <View className="flex-row gap-3">
            <Button variant="secondary" className="flex-1" onPress={() => setAsking('grace')}>
              <ButtonText>Delete in 30 days</ButtonText>
            </Button>
            <Button variant="destructive" className="flex-1" onPress={() => setAsking('now')}>
              <ButtonText>Erase now</ButtonText>
            </Button>
          </View>
        </View>
      )}

      <AlertDialog isOpen={asking !== null} onClose={close} size="md">
        <AlertDialogBackdrop />
        <AlertDialogContent>
          <AlertDialogHeader>
            <Text variant="heading">
              {asking === 'now' ? 'Erase this account now?' : 'Delete this account?'}
            </Text>
          </AlertDialogHeader>
          <AlertDialogBody>
            <Text className="text-muted-foreground">
              {asking === 'now'
                ? 'The player is signed out everywhere, and the account with everything in it is erased with the next nightly clean-up. This cannot be undone after that.'
                : 'The player is signed out everywhere and told the date by email. The account is erased thirty days from now, unless they sign in before then.'}
            </Text>
          </AlertDialogBody>
          <AlertDialogFooter>
            <Button variant="secondary" className="flex-1" isDisabled={remove.isPending} onPress={close}>
              <ButtonText>Keep it</ButtonText>
            </Button>
            <SubmitButton
              variant="destructive"
              className="flex-1"
              submitting={remove.isPending}
              onPress={() =>
                remove.mutate({ userId, immediately: asking === 'now' }, { onSettled: close })
              }>
              {asking === 'now' ? 'Erase' : 'Delete'}
            </SubmitButton>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </Section>
  );
}
