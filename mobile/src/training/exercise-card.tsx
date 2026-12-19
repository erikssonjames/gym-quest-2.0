import { useState } from 'react';
import { View } from 'react-native';

import { tickHaptic } from '@/lib/haptics';
import { AppIcon, iconFor, IconTile } from '@/ui/app-icon';
import { Button, ButtonIcon, ButtonText } from '@/ui/button';
import { Card } from '@/ui/card';
import { SetEntryHead, SetEntryRow, type SetEntryField } from '@/ui/set-entry-row';
import { Text } from '@/ui/text';

import { kindOf } from './labels';
import { addRow, logSet, settleRow, typeInRow, undoSet } from './store';
import {
  bestSet,
  checkRow,
  describeGain,
  describeSet,
  describeSets,
  describeTargetShort,
  readSetValues,
  rowsOf,
  setsOf,
  type Exercise,
  type ExerciseKind,
  type FilledRow,
  type LocalWorkout,
  type SessionExercise,
  type SetValues,
  type Typed,
} from './workout';

/** The two fields of a set. What the exercise is about comes first: the weight on the bar, else the reps or the time. */
const COLUMNS: Record<ExerciseKind, [Column, Column]> = {
  WEIGHTS: [
    { field: 'weight', name: 'Kg', spoken: 'weight in kilograms' },
    { field: 'reps', name: 'Reps', spoken: 'reps' },
  ],
  BODYWEIGHT: [
    { field: 'reps', name: 'Reps', spoken: 'reps' },
    { field: 'weight', name: '+ Kg', spoken: 'added weight in kilograms' },
  ],
  HOLD: [
    { field: 'seconds', name: 'Seconds', spoken: 'seconds' },
    { field: 'weight', name: '+ Kg', spoken: 'added weight in kilograms' },
  ],
};
type Column = { field: keyof Typed; name: string; spoken: string };

type ExerciseCardProps = {
  workout: LocalWorkout;
  entry: SessionExercise;
  /** Undefined when the catalog is not on this phone yet. */
  exercise: Exercise | undefined;
  /** The sets of the last time. */
  last: SetValues[];
  /** The next set of the workout is one of this exercise. */
  isNext: boolean;
  /** Done, and the player has moved on: one line says what was done. */
  folded: boolean;
  onUnfold: () => void;
  /** Asks what to take off the exercise. */
  onMore: () => void;
};

/** One exercise of the session: what was done the last time, and a row to tick for every set. */
export function ExerciseCard(props: ExerciseCardProps) {
  const { workout, entry, exercise, last, isNext, folded, onUnfold, onMore } = props;
  const name = exercise?.name ?? 'Exercise';
  const kind = exercise?.kind ?? 'WEIGHTS';
  const sets = setsOf(workout, entry.exerciseId);
  const finished = entry.rows.length > 0 && sets.length === entry.rows.length;
  const gain = describeGain(sets, last, kind);
  const best = bestSet(last, kind);
  const target = describeTargetShort(entry);
  const rows = rowsOf(workout, entry, last);
  const next = isNext ? rows.findIndex((row) => !row.done) : -1;

  return (
    <Card className="gap-1 p-2">
      <View className="min-h-10 flex-row items-center gap-2.5 pl-1.5">
        {finished ? (
          <View className="h-8 w-8 items-center justify-center rounded-sm bg-primary">
            <AppIcon name="check" className="h-5 w-5 text-primary-foreground" />
          </View>
        ) : (
          <IconTile name={kindOf(exercise).icon} tone="primary" className="h-8 w-8 rounded-sm" />
        )}
        <View className="min-w-0 flex-1">
          <Text variant="strong" numberOfLines={1}>
            {name}
            {target && !folded && <Text variant="muted">{`  ${target}`}</Text>}
          </Text>
          <Text variant="muted" numberOfLines={1} className="tabular-nums">
            {folded
              ? describeSets(sets, kind)
              : best
                ? `Last time ${describeSet(best, kind)}`
                : 'No earlier sets'}
            {gain && <Text variant="muted" className="font-bold text-primary">{`  ${gain}`}</Text>}
          </Text>
        </View>
        {folded ? (
          <Button variant="ghost" size="sm" aria-label={`Show the sets of ${name}`} onPress={onUnfold}>
            <ButtonIcon as={iconFor('unfold')} className="h-5 w-5 text-muted-foreground" />
          </Button>
        ) : (
          <Button variant="ghost" size="sm" aria-label={`More for ${name}`} onPress={onMore}>
            <ButtonIcon as={iconFor('more')} className="h-5 w-5 text-muted-foreground" />
          </Button>
        )}
      </View>

      {!folded && exercise && (
        <>
          <SetEntryHead columns={[COLUMNS[kind][0].name, COLUMNS[kind][1].name]} />
          <View className="gap-0.5">
            {rows.map((row, index) => (
              <SetToDo
                key={row.id}
                row={row}
                number={index + 1}
                state={row.done ? 'done' : index === next ? 'next' : 'later'}
                exercise={exercise}
              />
            ))}
          </View>
          <Button
            variant="ghost"
            size="sm"
            aria-label={`Add a set of ${name}`}
            onPress={() => addRow(entry.exerciseId)}>
            <ButtonIcon as={iconFor('add')} className="text-primary" />
            <ButtonText className="text-primary">Add set</ButtonText>
          </Button>
        </>
      )}
      {!exercise && (
        <Text variant="muted" className="px-1.5 pb-1">
          Connect once to load the exercise list, then log this one.
        </Text>
      )}
    </Card>
  );
}

type SetToDoProps = {
  row: FilledRow;
  number: number;
  state: 'done' | 'next' | 'later';
  exercise: Exercise;
};

/**
 * One set to tick. What is wrong with it is said once the player has tried to tick it, or at once
 * for a set that is logged already: that one keeps its last good values until the fields make
 * sense again.
 */
function SetToDo({ row, number, state, exercise }: SetToDoProps) {
  const [tried, setTried] = useState(false);
  const problems = tried || row.done ? checkRow(row.typed, exercise) : {};

  const type = (field: keyof Typed, text: string) => {
    const typed = { ...row.typed, [field]: text };
    const fine = Object.keys(checkRow(typed, exercise)).length === 0;
    typeInRow(exercise.id, row.id, { [field]: text }, fine ? readSetValues(exercise.kind, typed) : undefined);
  };
  const tick = () => {
    if (row.done) {
      undoSet(row.id);
    } else if (Object.keys(checkRow(row.typed, exercise)).length > 0) {
      setTried(true);
    } else {
      logSet(exercise.id, readSetValues(exercise.kind, row.typed), row.id);
      tickHaptic();
    }
  };
  const field = ({ field: key, spoken }: Column): SetEntryField => ({
    label: `${exercise.name}, set ${number}, ${spoken}`,
    value: row.typed[key],
    onChange: (text) => type(key, text),
    fraction: key === 'weight',
    error: key === 'weight' ? problems.weight : problems.amount,
  });
  const [first, second] = COLUMNS[exercise.kind];

  return (
    <SetEntryRow
      number={number}
      state={state}
      fields={[field(first), field(second)]}
      onBlur={() => row.done && settleRow(row.id)}
      onTick={tick}
      tickLabel={`${row.done ? 'Undo' : 'Log'} set ${number} of ${exercise.name}`}
    />
  );
}
