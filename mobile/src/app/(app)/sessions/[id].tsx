import { router, useLocalSearchParams } from 'expo-router';
import { useState } from 'react';
import { View } from 'react-native';

import { ApiError } from '@/api/errors';
import { formatDuration, formatLongDate, formatNumber, formatTime, joinMeta } from '@/lib/format';
import { useExerciseLookup, useWorkout } from '@/training/api';
import { deleteFinished, retryFinished, useTraining } from '@/training/store';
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
import { ErrorNotice } from '@/ui/error-notice';
import { Stat } from '@/ui/list-row';
import { Loading, Screen, ScreenHeader, Section } from '@/ui/screen';
import { SetRow } from '@/ui/set-row';
import { ErrorState } from '@/ui/states';
import { Text } from '@/ui/text';

/**
 * One finished workout: its totals, then every set under its exercise. Shown from the phone's own
 * copy until the backend has it, and from the backend's after that.
 */
export default function SessionScreen() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const training = useTraining();
  const waiting = training.finished.find((workout) => workout.id === id);
  const stored = useWorkout(id, training.loaded && !waiting);
  const exercise = useExerciseLookup();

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
    </Screen>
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
            <Text variant="muted">It is sent to GymQuest as soon as there is a connection.</Text>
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
