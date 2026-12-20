import { useMutation } from '@tanstack/react-query';
import { router, useLocalSearchParams } from 'expo-router';
import { Fragment, useEffect, useState } from 'react';
import { View } from 'react-native';

import { useMe } from '@/auth/api';
import { PlayerAvatar } from '@/social/player-avatar';
import { ApiError } from '@/api/errors';
import {
  formatCount,
  formatDuration,
  formatLongDate,
  formatNumber,
  formatTime,
  formatXp,
  joinMeta,
} from '@/lib/format';
import { useWorkoutCheck } from '@/integrity/api';
import { describeCounting } from '@/integrity/labels';
import { useWorkoutXp } from '@/progression/api';
import { describeSkillXp } from '@/progression/labels';
import { useWorkoutRecords } from '@/records/api';
import { shareWorkout, useWorkoutShare } from '@/social/api';
import { brokenRecordView } from '@/records/labels';
import { useDeleteWorkout, useExerciseLookup, useWorkout } from '@/training/api';
import { deleteFinished, markCelebrated, retryFinished, useTraining } from '@/training/store';
import { describeSet, groupByExercise, volumeKg, type LocalWorkout } from '@/training/workout';
import {
  AlertDialog,
  AlertDialogBackdrop,
  AlertDialogBody,
  AlertDialogContent,
  AlertDialogFooter,
  AlertDialogHeader,
} from '@/ui/alert-dialog';
import { iconFor, IconTile } from '@/ui/app-icon';
import { Button, ButtonIcon, ButtonText } from '@/ui/button';
import { Card } from '@/ui/card';
import { Divider } from '@/ui/divider';
import { ErrorNotice } from '@/ui/error-notice';
import { RewardEarned, useEarnedMoment } from '@/ui/game/reward';
import { HeldXpRow, RecordRow, XpRow } from '@/ui/game/rows';
import { ListRow, Stat } from '@/ui/list-row';
import { NoteList } from '@/ui/note-list';
import { Loading, Screen, ScreenHeader, Section } from '@/ui/screen';
import { SetRow } from '@/ui/set-row';
import { ErrorState } from '@/ui/states';
import { SubmitButton } from '@/ui/submit-button';
import { Text } from '@/ui/text';

/**
 * One finished workout: its totals, what it paid, the personal records it set, anything there is
 * to know about how it was counted, then every set under its exercise, and at the foot the way to
 * share it to the feed. Shown from the phone's own copy until the backend has
 * it, and from the backend's after that. A workout that was finished on this phone gets its earned
 * moment once: when the backend pays it while this screen is open, or, for one that was paid
 * meanwhile (finished without a connection, say), the first time the screen is opened after that.
 * The moment names the personal records the workout set. One whose XP is held gets none.
 */
export default function SessionScreen() {
  const me = useMe();
  const { id } = useLocalSearchParams<{ id: string }>();
  const training = useTraining();
  const waiting = training.finished.find((workout) => workout.id === id);
  const stored = useWorkout(id, training.loaded && !waiting);
  const exercise = useExerciseLookup();
  const settled = !waiting && Boolean(stored.data?.finishedAt);
  const paid = useWorkoutXp(settled ? [id] : []).get(id);
  const check = useWorkoutCheck(id, settled);
  const records = useWorkoutRecords(id, settled);
  const heldXp = paid?.heldXp;
  // Only a workout whose moment this phone still owes is celebrated, not any one from the
  // history. Nor one that earned nothing, or whose XP is held.
  const owed = training.uncelebrated.includes(id);
  const [fresh, setFresh] = useState(owed);
  if (owed && !fresh) {
    // The phone's own state was read after this screen opened.
    setFresh(true);
  }
  const earning = useEarnedMoment(
    fresh && paid !== undefined && heldXp === undefined && paid.xp > 0,
    true
  );
  // Paid, held or worth nothing: the backend has said what the workout earned, and that is told
  // once. `fresh` carries the moment through to its end.
  const told = owed && paid !== undefined;
  useEffect(() => {
    if (told) {
      markCelebrated(id);
    }
  }, [told, id]);
  const counting = describeCounting(check.data, paid?.dailyLimitXp);

  const workout = waiting ?? stored.data;
  if (!workout) {
    return stored.isError ? (
      <ErrorState error={stored.error} onRetry={() => stored.refetch()} />
    ) : (
      <Loading label="Loading the session" />
    );
  }

  const started = new Date(workout.startedAt);
  const seconds = workout.finishedAt
    ? (new Date(workout.finishedAt).getTime() - started.getTime()) / 1000
    : 0;

  return (
    <Screen>
      <ScreenHeader
        title={workout.name ?? 'Freestyle session'}
        subtitle={joinMeta(formatLongDate(started), formatTime(started))}
        backTo="/history"
      />

      {waiting && <Waiting workout={waiting} />}

      <Card>
        <View className="flex-row gap-3">
          <Stat value={formatNumber(workout.sets.length)} label="Sets" />
          <Stat value={formatNumber(volumeKg(workout.sets))} label="Kg lifted" />
          {/* Rounded to whole minutes; a session under a minute still shows its seconds. */}
          <Stat
            value={formatDuration(seconds >= 60 ? Math.round(seconds / 60) * 60 : seconds)}
            label="Time"
          />
        </View>
      </Card>

      {paid &&
        (heldXp !== undefined ? (
          <Card size="flush">
            <HeldXpRow detail={describeSkillXp(paid) || undefined} xp={heldXp} />
          </Card>
        ) : earning ? (
          <RewardEarned label="Workout complete" xp={paid.xp}>
            {me.data && <PlayerAvatar animated player={me.data} size={48} />}
            <Text variant="muted">{describeSkillXp(paid)}</Text>
            {records.data && records.data.length > 0 && (
              <Text variant="strong">{formatCount(records.data.length, 'new personal record')}</Text>
            )}
          </RewardEarned>
        ) : (
          <Card size="flush">
            <XpRow title="XP earned" detail={describeSkillXp(paid) || undefined} xp={paid.xp} />
          </Card>
        ))}

      {records.data && records.data.length > 0 && (
        <Section label={records.data.length === 1 ? 'New record' : 'New records'}>
          <Card size="flush">
            {records.data.map((record, index) => (
              <Fragment key={`${record.exerciseId}:${record.measure}`}>
                {index > 0 && <Divider />}
                <RecordRow {...brokenRecordView(record)} fresh />
              </Fragment>
            ))}
          </Card>
        </Section>
      )}

      {counting.length > 0 && (
        <Section label="How it was counted">
          <Card>
            <NoteList notes={counting} />
          </Card>
        </Section>
      )}

      {groupByExercise(workout.sets).map((group) => {
        const known = exercise(group.exerciseId);
        return (
          <Section key={group.exerciseId} label={known?.name ?? 'Exercise'}>
            <Card size="sm">
              {group.sets.map((set, index) => (
                <SetRow key={set.id} number={index + 1} text={describeSet(set, known?.kind)} />
              ))}
            </Card>
          </Section>
        );
      })}

      {settled && <ShareSession id={workout.id} />}

      {!waiting && <DeleteSession id={workout.id} xp={paid?.xp} />}
    </Screen>
  );
}

/**
 * Whether the session is on the feed, and the way to put it there. A session is never posted by
 * itself: the player shares the ones they want seen. Shared, the row leads to the post, where it
 * can be taken off the feed again.
 */
function ShareSession({ id }: { id: string }) {
  const shared = useWorkoutShare(id, true);
  const share = useMutation({ mutationFn: () => shareWorkout(id) });
  if (!shared.data) {
    return null;
  }
  const postId = shared.data.postId;
  return (
    <Section label="Feed">
      <ErrorNotice error={share.error} />
      {postId ? (
        <Card size="flush">
          <ListRow
            href={{ pathname: '/posts/[id]', params: { id: postId } }}
            leading={<IconTile name="share" tone="primary" />}
            title="On your feed"
            subtitle="Your followers see this session"
          />
        </Card>
      ) : (
        <>
          <SubmitButton variant="secondary" submitting={share.isPending} onPress={() => share.mutate()}>
            Share to the feed
          </SubmitButton>
          <Text variant="muted" className="px-1">
            Your followers see how long it was, how much you did and which exercises.
          </Text>
        </>
      )}
    </Section>
  );
}

/**
 * The way to delete a session from the history, at the foot of its screen. The backend takes back
 * the XP the session paid, so the dialog says how much that is.
 */
function DeleteSession({ id, xp }: { id: string; xp: number | undefined }) {
  const [confirming, setConfirming] = useState(false);
  const remove = useDeleteWorkout();

  return (
    <>
      <Button variant="ghost" onPress={() => setConfirming(true)}>
        <ButtonIcon as={iconFor('delete')} className="text-destructive" />
        <ButtonText className="text-destructive">Delete session</ButtonText>
      </Button>

      <AlertDialog isOpen={confirming} onClose={() => setConfirming(false)} size="md">
        <AlertDialogBackdrop />
        <AlertDialogContent>
          <AlertDialogHeader>
            <Text variant="heading">Delete this session?</Text>
          </AlertDialogHeader>
          <AlertDialogBody>
            <View className="gap-3">
              <Text className="text-muted-foreground">
                {xp
                  ? `The ${formatXp(xp)} it earned is taken back. This cannot be undone.`
                  : 'This cannot be undone.'}
              </Text>
              <ErrorNotice error={remove.error} />
            </View>
          </AlertDialogBody>
          <AlertDialogFooter>
            <Button variant="secondary" className="flex-1" onPress={() => setConfirming(false)}>
              <ButtonText>Keep it</ButtonText>
            </Button>
            <SubmitButton
              variant="destructive"
              className="flex-1"
              submitting={remove.isPending}
              onPress={() =>
                remove.mutate(id, {
                  onSuccess: () =>
                    router.canGoBack() ? router.back() : router.replace('/history'),
                })
              }>
              Delete
            </SubmitButton>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </>
  );
}

/**
 * Above a session the backend does not have yet: that it is safe on the phone, or, when the backend
 * refused it, why, with the ways out.
 */
function Waiting({ workout }: { workout: LocalWorkout }) {
  const [confirming, setConfirming] = useState(false);
  const { problem } = workout;

  if (!problem) {
    return (
      <Card>
        <View className="flex-row items-center gap-3">
          <IconTile name="notSynced" />
          <View className="flex-1 gap-0.5">
            <Text variant="strong">Saved on this phone</Text>
            <Text variant="muted">It is sent to HeroWeight as soon as there is a connection.</Text>
          </View>
        </View>
      </Card>
    );
  }

  return (
    <View className="gap-3">
      <ErrorNotice error={new ApiError(problem.message, 400, problem.requestId)} />
      <Button variant="secondary" onPress={() => retryFinished(workout.id)}>
        <ButtonText>Try again</ButtonText>
      </Button>
      <Button variant="ghost" onPress={() => setConfirming(true)}>
        <ButtonIcon as={iconFor('delete')} className="text-destructive" />
        <ButtonText className="text-destructive">Delete session</ButtonText>
      </Button>

      <AlertDialog isOpen={confirming} onClose={() => setConfirming(false)} size="md">
        <AlertDialogBackdrop />
        <AlertDialogContent>
          <AlertDialogHeader>
            <Text variant="heading">Delete this session?</Text>
          </AlertDialogHeader>
          <AlertDialogBody>
            <Text className="text-muted-foreground">
              It was never saved to your account, so it cannot be brought back.
            </Text>
          </AlertDialogBody>
          <AlertDialogFooter>
            <Button variant="secondary" className="flex-1" onPress={() => setConfirming(false)}>
              <ButtonText>Keep it</ButtonText>
            </Button>
            <Button
              variant="destructive"
              className="flex-1"
              onPress={() => {
                deleteFinished(workout.id);
                router.replace('/');
              }}>
              <ButtonText>Delete</ButtonText>
            </Button>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </View>
  );
}
