import { Redirect, router } from 'expo-router';
import { useEffect, useState } from 'react';
import { View } from 'react-native';

import { formatClock, formatCount } from '@/lib/format';
import { useExerciseLookup, useLastSets } from '@/training/api';
import { ExerciseCard } from '@/training/exercise-card';
import {
  discardWorkout,
  finishWorkout,
  removeExercise,
  removeLastRow,
  useTraining,
} from '@/training/store';
import { rowsLeft, setsOf, tickedAtOnce, type LocalWorkout } from '@/training/workout';
import {
  AlertDialog,
  AlertDialogBackdrop,
  AlertDialogBody,
  AlertDialogContent,
  AlertDialogFooter,
  AlertDialogHeader,
} from '@/ui/alert-dialog';
import { iconFor } from '@/ui/app-icon';
import { Button, ButtonIcon, ButtonText } from '@/ui/button';
import { Card } from '@/ui/card';
import { ProgressBar } from '@/ui/progress-bar';
import { Loading, Screen } from '@/ui/screen';
import { EmptyState } from '@/ui/states';
import { Text } from '@/ui/text';

/** What the dialog is asking about, if anything. `more` is the choice of what to take off an exercise. */
type Asking =
  | { about: 'more' | 'set' | 'exercise'; exerciseId: string }
  | { about: 'finish' | 'discard' }
  | null;

/**
 * The workout being logged: a row for every set, to tick when it is done. Everything here works on
 * the phone's own copy, so it does not matter whether there is a connection; the backend is
 * brought up to date in the background, and only ever hears of the sets that are ticked.
 */
export default function SessionScreen() {
  const training = useTraining();
  const exercise = useExerciseLookup();
  const lastSets = useLastSets();
  const [asking, setAsking] = useState<Asking>(null);
  const [unfolded, setUnfolded] = useState<string[]>([]);
  const [advised, setAdvised] = useState(false);
  // Finishing or discarding empties the store a moment before the next screen is up.
  const [leaving, setLeaving] = useState(false);

  if (!training.loaded) {
    return <Loading label="Loading your workout" />;
  }
  const workout = training.active;
  if (!workout) {
    return leaving ? null : <Redirect href="/" />;
  }

  const finish = () => {
    setLeaving(true);
    const id = finishWorkout();
    if (id) {
      router.replace({ pathname: '/sessions/[id]', params: { id } });
    }
  };
  const discard = () => {
    setLeaving(true);
    discardWorkout();
    router.replace('/');
  };

  const left = rowsLeft(workout);
  const isDone = (exerciseId: string, rows: number) =>
    rows > 0 && setsOf(workout, exerciseId).length === rows;
  // The exercise of the latest set is the one the player is at, until it has nothing left to do.
  const at = workout.sets.at(-1)?.exerciseId;
  const open = workout.exercises.filter((entry) => !isDone(entry.exerciseId, entry.rows.length));
  const next = open.find((entry) => entry.exerciseId === at) ?? open.find((entry) => entry.rows.length > 0);

  return (
    <Screen
      bar={
        <SessionBar
          workout={workout}
          left={left}
          onFinish={() => (left > 0 ? setAsking({ about: 'finish' }) : finish())}
        />
      }
      footer={
        !advised &&
        tickedAtOnce(workout.sets) && (
          <Card size="sm" className="flex-row items-center" role="status">
            <View className="flex-1">
              <Text variant="strong">Tick each set as you do it</Text>
              <Text variant="muted">
                Sets ticked all at once count as typed in afterwards, and earn less XP.
              </Text>
            </View>
            <Button variant="ghost" size="sm" onPress={() => setAdvised(true)}>
              <ButtonText className="text-primary">Got it</ButtonText>
            </Button>
          </Card>
        )
      }>
      {workout.exercises.length === 0 && (
        <Card size="flush">
          <EmptyState
            icon="session"
            title="No exercises yet"
            line="Add the first one to start logging."
          />
        </Card>
      )}

      {workout.exercises.map((entry) => (
        <ExerciseCard
          key={entry.exerciseId}
          workout={workout}
          entry={entry}
          exercise={exercise(entry.exerciseId)}
          last={lastSets(entry.exerciseId)}
          isNext={entry === next}
          folded={
            isDone(entry.exerciseId, entry.rows.length) &&
            entry.exerciseId !== at &&
            !unfolded.includes(entry.exerciseId)
          }
          onUnfold={() => setUnfolded([...unfolded, entry.exerciseId])}
          onMore={() => setAsking({ about: 'more', exerciseId: entry.exerciseId })}
        />
      ))}

      <Button
        variant="secondary"
        className="h-11"
        onPress={() => router.push('/exercises?for=session')}>
        <ButtonIcon as={iconFor('add')} />
        <ButtonText>Add exercise</ButtonText>
      </Button>
      <Button variant="ghost" className="h-11" onPress={() => setAsking({ about: 'discard' })}>
        <ButtonIcon as={iconFor('delete')} className="text-destructive" />
        <ButtonText className="text-destructive">Discard workout</ButtonText>
      </Button>

      <Question
        asking={asking}
        setAsking={setAsking}
        workout={workout}
        nameOf={(exerciseId) => exercise(exerciseId)?.name ?? 'this exercise'}
        onFinish={finish}
        onDiscard={discard}
      />
    </Screen>
  );
}

type SessionBarProps = {
  workout: LocalWorkout;
  /** Sets that are not ticked. */
  left: number;
  onFinish: () => void;
};

/**
 * What stays in sight: how long it has been, how far along it is, and the way out. Finishing only
 * becomes the main action when there is nothing left to tick.
 */
function SessionBar({ workout, left, onFinish }: SessionBarProps) {
  const done = workout.sets.length;
  const total = done + left;
  return (
    <>
      <View className="w-full max-w-[560px] flex-row items-center gap-1 self-center py-1 pl-1 pr-3">
        <Button
          variant="ghost"
          size="sm"
          className="h-11 w-11"
          aria-label="Back"
          onPress={() => (router.canGoBack() ? router.back() : router.replace('/'))}>
          <ButtonIcon as={iconFor('back')} className="h-6 w-6" />
        </Button>
        <View className="min-w-0 flex-1">
          <Text variant="heading" role="heading" aria-level={1} numberOfLines={1}>
            {workout.name ?? 'Freestyle session'}
          </Text>
          <Text variant="muted" className="tabular-nums">
            <Elapsed since={workout.startedAt} />
            {total > 0 && ` · ${done} of ${formatCount(total, 'set')}`}
          </Text>
        </View>
        <Button
          size="sm"
          className="h-11"
          variant={left === 0 ? 'default' : 'secondary'}
          aria-label="Finish workout"
          isDisabled={done === 0}
          onPress={onFinish}>
          <ButtonText>Finish</ButtonText>
        </Button>
      </View>
      <ProgressBar
        value={total === 0 ? 0 : done / total}
        size="sm"
        className="rounded-none"
        label="Sets done"
      />
    </>
  );
}

/** The time since the workout started, running. On its own, so that only this is drawn every second. */
function Elapsed({ since }: { since: string }) {
  const [now, setNow] = useState(() => Date.now());
  useEffect(() => {
    const timer = setInterval(() => setNow(Date.now()), 1000);
    return () => clearInterval(timer);
  }, []);
  return formatClock((now - new Date(since).getTime()) / 1000);
}

type QuestionProps = {
  asking: Asking;
  setAsking: (asking: Asking) => void;
  workout: LocalWorkout;
  nameOf: (exerciseId: string) => string;
  onFinish: () => void;
  onDiscard: () => void;
};

/** The one dialog of the screen. Whatever takes logged sets away is asked about first. */
function Question({ asking, setAsking, workout, nameOf, onFinish, onDiscard }: QuestionProps) {
  const close = () => setAsking(null);
  const exerciseId = asking && 'exerciseId' in asking ? asking.exerciseId : undefined;
  const rows = workout.exercises.find((entry) => entry.exerciseId === exerciseId)?.rows ?? [];
  const sets = exerciseId ? setsOf(workout, exerciseId) : [];
  const name = exerciseId ? nameOf(exerciseId) : '';

  const dropSet = () => {
    if (exerciseId) {
      removeLastRow(exerciseId);
    }
    close();
  };
  const dropExercise = () => {
    if (exerciseId) {
      removeExercise(exerciseId);
    }
    close();
  };

  const left = formatCount(rowsLeft(workout), 'set');
  const question = {
    set: {
      title: 'Remove the last set?',
      text: `Set ${rows.length} of ${name} is logged. Removing it deletes it.`,
      keep: 'Keep it',
      go: 'Remove',
      act: dropSet,
    },
    exercise: {
      title: `Remove ${name}?`,
      text: `This also deletes the ${formatCount(sets.length, 'set')} you logged of it.`,
      keep: 'Keep it',
      go: 'Remove',
      act: dropExercise,
    },
    discard: {
      title: 'Discard this workout?',
      text: 'The sets you logged are deleted. This cannot be undone.',
      keep: 'Go back',
      go: 'Discard',
      act: onDiscard,
    },
    finish: {
      title: `${left} not ticked`,
      text: 'Only the sets you ticked are saved. The others are left out of this workout.',
      keep: 'Go back',
      go: 'Finish',
      act: onFinish,
    },
  };
  const asked = asking && asking.about !== 'more' ? question[asking.about] : undefined;

  return (
    <AlertDialog isOpen={asking !== null} onClose={close} size="md">
      <AlertDialogBackdrop />
      <AlertDialogContent>
        <AlertDialogHeader>
          <Text variant="heading">{asked?.title ?? name}</Text>
        </AlertDialogHeader>
        {asked ? (
          <>
            <AlertDialogBody>
              <Text className="text-muted-foreground">{asked.text}</Text>
            </AlertDialogBody>
            <AlertDialogFooter>
              <Button variant="secondary" className="flex-1" onPress={close}>
                <ButtonText>{asked.keep}</ButtonText>
              </Button>
              <Button
                variant={asking?.about === 'finish' ? 'default' : 'destructive'}
                className="flex-1"
                onPress={asked.act}>
                <ButtonText>{asked.go}</ButtonText>
              </Button>
            </AlertDialogFooter>
          </>
        ) : (
          <AlertDialogBody>
            <View className="gap-2">
              {rows.length > 1 && (
                <Button
                  variant="secondary"
                  onPress={() =>
                    exerciseId && sets.some((set) => set.id === rows.at(-1)?.id)
                      ? setAsking({ about: 'set', exerciseId })
                      : dropSet()
                  }>
                  <ButtonText>Remove last set</ButtonText>
                </Button>
              )}
              <Button
                variant="secondary"
                onPress={() =>
                  exerciseId && sets.length > 0 ? setAsking({ about: 'exercise', exerciseId }) : dropExercise()
                }>
                <ButtonText className="text-destructive">Remove exercise</ButtonText>
              </Button>
              <Button variant="ghost" onPress={close}>
                <ButtonText>Cancel</ButtonText>
              </Button>
            </View>
          </AlertDialogBody>
        )}
      </AlertDialogContent>
    </AlertDialog>
  );
}
