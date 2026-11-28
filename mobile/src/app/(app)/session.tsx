import { useForm } from '@tanstack/react-form';
import { Redirect, router } from 'expo-router';
import { useState } from 'react';
import { View } from 'react-native';

import { formatCount, formatTime, joinMeta } from '@/lib/format';
import { useExerciseLookup } from '@/training/api';
import { kindOf } from '@/training/labels';
import {
  discardWorkout,
  finishWorkout,
  logSet,
  removeExercise,
  removeSet,
  useTraining,
} from '@/training/store';
import {
  describeSet,
  describeTarget,
  readSetValues,
  setsOf,
  validateReps,
  validateSeconds,
  validateWeight,
  type Exercise,
  type SessionExercise,
  type WorkoutSet,
} from '@/training/workout';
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
import { Loading, Screen, ScreenHeader } from '@/ui/screen';
import { SetRow } from '@/ui/set-row';
import { EmptyState } from '@/ui/states';
import { Text } from '@/ui/text';
import { TextField } from '@/ui/text-field';

/** What the dialog at the foot of the screen is asking about, if anything. */
type Asking = { about: 'set'; setId: string; text: string } | { about: 'discard' } | null;

/**
 * The workout being logged, set by set. Everything here works on the phone's own copy, so it does
 * not matter whether there is a connection; the backend is brought up to date in the background.
 */
export default function SessionScreen() {
  const training = useTraining();
  const exercise = useExerciseLookup();
  const [asking, setAsking] = useState<Asking>(null);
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

  return (
    <Screen>
      <ScreenHeader
        title={workout.name ?? 'Freestyle session'}
        subtitle={joinMeta(
          `Started ${formatTime(workout.startedAt)}`,
          formatCount(workout.sets.length, 'set')
        )}
        backTo="/"
      />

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
          entry={entry}
          exercise={exercise(entry.exerciseId)}
          sets={setsOf(workout, entry.exerciseId)}
          onRemoveSet={(set, text) => setAsking({ about: 'set', setId: set.id, text })}
        />
      ))}

      <View className="gap-2">
        <Button variant="secondary" onPress={() => router.push('/exercises?for=session')}>
          <ButtonIcon as={iconFor('add')} />
          <ButtonText>Add exercise</ButtonText>
        </Button>
        <Button isDisabled={workout.sets.length === 0} onPress={finish}>
          <ButtonIcon as={iconFor('done')} />
          <ButtonText>Finish workout</ButtonText>
        </Button>
        <Button variant="ghost" onPress={() => setAsking({ about: 'discard' })}>
          <ButtonIcon as={iconFor('delete')} className="text-destructive" />
          <ButtonText className="text-destructive">Discard workout</ButtonText>
        </Button>
      </View>

      <AlertDialog isOpen={asking !== null} onClose={() => setAsking(null)} size="md">
        <AlertDialogBackdrop />
        <AlertDialogContent>
          <AlertDialogHeader>
            <Text variant="heading">
              {asking?.about === 'set' ? 'Remove this set?' : 'Discard this workout?'}
            </Text>
          </AlertDialogHeader>
          <AlertDialogBody>
            <Text className="text-muted-foreground">
              {asking?.about === 'set'
                ? asking.text
                : 'The sets you logged are deleted. This cannot be undone.'}
            </Text>
          </AlertDialogBody>
          <AlertDialogFooter>
            <Button variant="secondary" className="flex-1" onPress={() => setAsking(null)}>
              <ButtonText>{asking?.about === 'set' ? 'Keep it' : 'Keep logging'}</ButtonText>
            </Button>
            <Button
              variant="destructive"
              className="flex-1"
              onPress={() => {
                if (asking?.about === 'set') {
                  removeSet(asking.setId);
                  setAsking(null);
                } else {
                  discard();
                }
              }}>
              <ButtonText>{asking?.about === 'set' ? 'Remove' : 'Discard'}</ButtonText>
            </Button>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </Screen>
  );
}

type ExerciseCardProps = {
  entry: SessionExercise;
  /** Undefined when the catalog is not on this phone yet. */
  exercise: Exercise | undefined;
  sets: WorkoutSet[];
  onRemoveSet: (set: WorkoutSet, text: string) => void;
};

/** One exercise of the session: its target, the sets logged so far, and the fields for the next one. */
function ExerciseCard({ entry, exercise, sets, onRemoveSet }: ExerciseCardProps) {
  const name = exercise?.name ?? 'Exercise';
  return (
    <Card>
      <View className="flex-row items-center gap-3">
        <IconTile name={kindOf(exercise).icon} tone="primary" />
        <View className="min-w-0 flex-1 gap-0.5">
          <Text variant="strong" numberOfLines={1}>
            {name}
          </Text>
          <Text variant="muted">{describeTarget(entry) ?? kindOf(exercise).label}</Text>
        </View>
        {sets.length === 0 && (
          <Button
            variant="ghost"
            size="sm"
            aria-label={`Remove ${name}`}
            onPress={() => removeExercise(entry.exerciseId)}>
            <ButtonIcon as={iconFor('remove')} />
          </Button>
        )}
      </View>

      {sets.length > 0 && (
        <View>
          {sets.map((set, index) => {
            const text = describeSet(set, exercise?.kind);
            return (
              <SetRow
                key={set.id}
                number={index + 1}
                text={text}
                trailing={
                  <Button
                    variant="ghost"
                    size="sm"
                    aria-label={`Remove set ${index + 1}`}
                    onPress={() => onRemoveSet(set, `Set ${index + 1} of ${name}: ${text}`)}>
                    <ButtonIcon as={iconFor('remove')} />
                  </Button>
                }
              />
            );
          })}
        </View>
      )}

      {exercise ? (
        <NextSet entry={entry} exercise={exercise} last={sets.at(-1)} />
      ) : (
        <Text variant="muted">Connect once to load the exercise list, then log this one.</Text>
      )}
    </Card>
  );
}

/**
 * The fields for the next set. They start from the set before, or from the plan's target, and keep
 * what was typed after logging, because the next set is usually the same again. A set beyond what
 * the exercise allows is not logged: the backend would refuse the whole workout for it.
 */
function NextSet(props: { entry: SessionExercise; exercise: Exercise; last?: WorkoutSet }) {
  const { entry, exercise, last } = props;
  const { kind } = exercise;
  const form = useForm({
    defaultValues: {
      weight: last?.weightKg !== undefined ? String(last.weightKg) : '',
      reps: String(last?.reps ?? entry.targetReps ?? ''),
      seconds: String(last?.durationSeconds ?? entry.targetSeconds ?? ''),
    },
    onSubmit: ({ value }) => logSet(exercise.id, readSetValues(kind, value)),
  });

  const weight = (
    <View className="flex-1">
      <form.Field
        name="weight"
        validators={{
          onSubmit: ({ value }) => validateWeight(value, kind === 'WEIGHTS', exercise),
        }}>
        {(field) => (
          <TextField
            field={field}
            label={kind === 'WEIGHTS' ? 'Weight (kg)' : 'Added (kg)'}
            inputMode="decimal"
            selectTextOnFocus
          />
        )}
      </form.Field>
    </View>
  );
  const amount = (
    <View className="flex-1">
      {kind === 'HOLD' ? (
        <form.Field
          name="seconds"
          validators={{ onSubmit: ({ value }) => validateSeconds(value, exercise) }}>
          {(field) => (
            <TextField field={field} label="Seconds" inputMode="numeric" selectTextOnFocus />
          )}
        </form.Field>
      ) : (
        <form.Field
          name="reps"
          validators={{ onSubmit: ({ value }) => validateReps(value, exercise) }}>
          {(field) => (
            <TextField field={field} label="Reps" inputMode="numeric" selectTextOnFocus />
          )}
        </form.Field>
      )}
    </View>
  );

  return (
    <>
      <View className="flex-row gap-3">
        {/* What the exercise is about comes first: the weight on the bar, else the reps or the time. */}
        {kind === 'WEIGHTS' ? weight : amount}
        {kind === 'WEIGHTS' ? amount : weight}
      </View>
      <Button
        variant="secondary"
        aria-label={`Log set of ${exercise.name}`}
        onPress={() => form.handleSubmit()}>
        <ButtonIcon as={iconFor('add')} />
        <ButtonText>Log set</ButtonText>
      </Button>
    </>
  );
}
