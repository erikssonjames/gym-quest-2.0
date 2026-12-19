import type { components } from '@/api/schema';
import { formatCount, formatDuration, formatNumber, formatWeight } from '@/lib/format';
import { newId } from '@/lib/ids';

export type Exercise = components['schemas']['Exercise'];
export type ExerciseKind = Exercise['kind'];
export type WorkoutPlan = components['schemas']['WorkoutPlan'];
export type PlanExercise = components['schemas']['PlanExercise'];
export type Workout = components['schemas']['Workout'];
export type WorkoutSet = components['schemas']['WorkoutSet'];
export type WorkoutSummary = components['schemas']['WorkoutSummary'];
export type SaveWorkoutRequest = components['schemas']['SaveWorkoutRequest'];

/** What the player means to do of one exercise: from the plan, or nothing for a freestyle session. */
export type Target = { targetSets?: number; targetReps?: number; targetSeconds?: number };

/** What is in the fields of a set, as text. A field the kind of exercise does not have is empty. */
export type Typed = { weight: string; reps: string; seconds: string };

/**
 * One line of an exercise while logging: a set that is done, or one still to do. It is done when
 * the workout has a set with its id. It keeps only what the player typed into it; what stands in
 * the other fields is worked out by `rowsOf`.
 */
export type Row = { id: string } & Partial<Typed>;

/** An exercise that is part of a session, with a row for every set that is done or planned. */
export type SessionExercise = Target & { exerciseId: string; rows: Row[] };

/**
 * A workout as the phone holds it: what the backend stores, plus the list of exercises the player
 * lined up, which only matters while logging. `problem` is set when the backend refused it.
 */
export type LocalWorkout = {
  id: string;
  planId?: string;
  name?: string;
  startedAt: string;
  finishedAt?: string;
  exercises: SessionExercise[];
  sets: WorkoutSet[];
  problem?: { message: string; requestId?: string };
};

/** The values of a set before it has an id and a time. */
export type SetValues = Pick<WorkoutSet, 'reps' | 'weightKg' | 'durationSeconds'>;

/** A new workout, freestyle or following a plan. An exercise listed twice in the plan appears once. */
export function beginWorkout(id: string, now: Date, plan?: WorkoutPlan): LocalWorkout {
  const exercises: SessionExercise[] = [];
  for (const planned of plan?.exercises ?? []) {
    if (!exercises.some((exercise) => exercise.exerciseId === planned.exerciseId)) {
      exercises.push({
        exerciseId: planned.exerciseId,
        targetSets: planned.targetSets,
        targetReps: planned.targetReps,
        targetSeconds: planned.targetSeconds,
        rows: newRows(planned.targetSets),
      });
    }
  }
  return {
    id,
    ...(plan ? { planId: plan.id, name: plan.name } : {}),
    startedAt: now.toISOString(),
    exercises,
    sets: [],
  };
}

function newRows(count: number | undefined): Row[] {
  return Array.from({ length: Math.max(1, count ?? 1) }, () => ({ id: newId() }));
}

/** Adds an exercise with this many rows to fill in. One that is there already stays as it is. */
export function withExercise(workout: LocalWorkout, exerciseId: string, rows = 1): LocalWorkout {
  if (workout.exercises.some((exercise) => exercise.exerciseId === exerciseId)) {
    return workout;
  }
  return { ...workout, exercises: [...workout.exercises, { exerciseId, rows: newRows(rows) }] };
}

/** Takes an exercise off the session, with the sets of it that were logged. */
export function withoutExercise(workout: LocalWorkout, exerciseId: string): LocalWorkout {
  return {
    ...workout,
    exercises: workout.exercises.filter((exercise) => exercise.exerciseId !== exerciseId),
    sets: workout.sets.filter((set) => set.exerciseId !== exerciseId),
  };
}

function withRows(
  workout: LocalWorkout,
  exerciseId: string,
  change: (rows: Row[]) => Row[]
): LocalWorkout {
  return {
    ...workout,
    exercises: workout.exercises.map((exercise) =>
      exercise.exerciseId === exerciseId ? { ...exercise, rows: change(exercise.rows) } : exercise
    ),
  };
}

/** One more set to do. */
export function withRow(workout: LocalWorkout, exerciseId: string): LocalWorkout {
  return withRows(workout, exerciseId, (rows) => [...rows, { id: newId() }]);
}

/** Takes the last row off an exercise, with its set if it was done. */
export function withoutLastRow(workout: LocalWorkout, exerciseId: string): LocalWorkout {
  const last = workout.exercises.find((exercise) => exercise.exerciseId === exerciseId)?.rows.at(-1);
  if (!last) {
    return workout;
  }
  return {
    ...withRows(workout, exerciseId, (rows) => rows.slice(0, -1)),
    sets: workout.sets.filter((set) => set.id !== last.id),
  };
}

/**
 * Logs a set: the row with its id is done from now on. Its exercise and its row come along when
 * the session does not have them. The set holds the values, so the row lets go of what was typed.
 */
export function withSet(workout: LocalWorkout, set: WorkoutSet): LocalWorkout {
  const known = workout.exercises.some((exercise) => exercise.exerciseId === set.exerciseId);
  const listed: LocalWorkout = known
    ? withRows(workout, set.exerciseId, (rows) =>
        rows.some((row) => row.id === set.id)
          ? rows.map((row) => (row.id === set.id ? { id: row.id } : row))
          : [...rows, { id: set.id }]
      )
    : {
        ...workout,
        exercises: [...workout.exercises, { exerciseId: set.exerciseId, rows: [{ id: set.id }] }],
      };
  return { ...listed, sets: [...workout.sets.filter((other) => other.id !== set.id), set] };
}

/**
 * A set that was not done after all. Its row stays, with the values still in it, under a new id:
 * logging it again is another set, done at another time.
 */
export function withoutSet(workout: LocalWorkout, setId: string): LocalWorkout {
  const set = workout.sets.find((candidate) => candidate.id === setId);
  if (!set) {
    return workout;
  }
  return {
    ...withRows(workout, set.exerciseId, (rows) =>
      rows.map((row) => (row.id === setId ? { id: newId(), ...asTyped(set) } : row))
    ),
    sets: workout.sets.filter((other) => other.id !== setId),
  };
}

/**
 * Keeps what was typed into a row. `values` is what the row now says as a whole, when it makes
 * sense: a set that is done takes it on and stays where and when it was. Typing that makes no
 * sense yet leaves such a set as it was.
 */
export function withTyped(
  workout: LocalWorkout,
  exerciseId: string,
  rowId: string,
  typed: Partial<Typed>,
  values?: SetValues
): LocalWorkout {
  const changed = withRows(workout, exerciseId, (rows) =>
    rows.map((row) => (row.id === rowId ? { ...row, ...typed } : row))
  );
  if (!values || !workout.sets.some((set) => set.id === rowId)) {
    return changed;
  }
  return {
    ...changed,
    sets: workout.sets.map((set) =>
      set.id === rowId
        ? { id: set.id, exerciseId: set.exerciseId, ...values, performedAt: set.performedAt }
        : set
    ),
  };
}

/** Has the fields of a set that is done say what the set says, whatever was left in them. */
export function withoutTyped(workout: LocalWorkout, setId: string): LocalWorkout {
  const set = workout.sets.find((candidate) => candidate.id === setId);
  return set
    ? withRows(workout, set.exerciseId, (rows) =>
        rows.map((row) => (row.id === setId ? { id: row.id } : row))
      )
    : workout;
}

/** A workout stored by a build from before there were rows gets them: its sets, then its target. */
export function withRowsAdded(workout: LocalWorkout): LocalWorkout {
  if (workout.exercises.every((exercise) => exercise.rows)) {
    return workout;
  }
  return {
    ...workout,
    exercises: workout.exercises.map((exercise) => {
      const done: Row[] = setsOf(workout, exercise.exerciseId).map(({ id }) => ({ id }));
      const left = (exercise.targetSets ?? 1) - done.length;
      return { ...exercise, rows: exercise.rows ?? (left > 0 ? [...done, ...newRows(left)] : done) };
    }),
  };
}

/** The values of a set as they are typed. */
function asTyped(set: SetValues): Typed {
  const text = (value: number | undefined) => (value === undefined ? '' : String(value));
  return { weight: text(set.weightKg), reps: text(set.reps), seconds: text(set.durationSeconds) };
}

/** A row as the screen shows it, with something in every field there is something to put in. */
export type FilledRow = { id: string; done: boolean; typed: Typed };

/**
 * The rows of an exercise with what stands in their fields: what the set was when it is done, what
 * was typed, and else a suggestion. `last` are the sets of the last time.
 */
export function rowsOf(
  workout: Pick<LocalWorkout, 'sets'>,
  entry: SessionExercise,
  last: SetValues[]
): FilledRow[] {
  const filled: FilledRow[] = [];
  entry.rows.forEach((row, index) => {
    const set = workout.sets.find((candidate) => candidate.id === row.id);
    const base = set ? asTyped(set) : suggest(entry, last, index, filled[index - 1]?.typed);
    filled.push({
      id: row.id,
      done: Boolean(set),
      typed: {
        weight: row.weight ?? base.weight,
        reps: row.reps ?? base.reps,
        seconds: row.seconds ?? base.seconds,
      },
    });
  });
  return filled;
}

/**
 * What the next set probably is: the same set of the last time. Where the weight stayed the same
 * from one set to the next that time, it follows the set before it today, so a heavier weight has
 * to be typed once. Beyond the sets of the last time it is the set before it again, and an
 * exercise done for the first time starts from the target of the plan.
 */
function suggest(target: Target, last: SetValues[], index: number, before: Typed | undefined): Typed {
  const then = last[index];
  if (then) {
    const steady = before && last[index - 1]?.weightKg === then.weightKg;
    return steady ? { ...asTyped(then), weight: before.weight } : asTyped(then);
  }
  return before ?? asTyped({ reps: target.targetReps, durationSeconds: target.targetSeconds });
}

/** How many sets were planned and not done: the rows that are not ticked. */
export function rowsLeft(workout: LocalWorkout): number {
  return workout.exercises.reduce((total, exercise) => total + exercise.rows.length, 0) - workout.sets.length;
}

/** So many sets, each within so many seconds of the one before, look ticked all at once. */
const AT_ONCE = { sets: 5, seconds: 20 };

/**
 * Whether the latest sets were ticked one right after the other, as after the workout. Only for a
 * word of advice while something can still be done about it: how a workout counts is decided by
 * the backend, by rules of its own.
 */
export function tickedAtOnce(sets: WorkoutSet[]): boolean {
  const latest = sets.slice(-AT_ONCE.sets).map((set) => new Date(set.performedAt).getTime());
  return (
    latest.length === AT_ONCE.sets &&
    latest.every((time, index) => index === 0 || time - latest[index - 1] < AT_ONCE.seconds * 1000)
  );
}

export function setsOf(workout: Pick<LocalWorkout, 'sets'>, exerciseId: string): WorkoutSet[] {
  return workout.sets.filter((set) => set.exerciseId === exerciseId);
}

/** Weight times reps, added up over the sets that have both. The backend counts the same way. */
export function volumeKg(sets: WorkoutSet[]): number {
  return sets.reduce((total, set) => total + (set.weightKg ?? 0) * (set.reps ?? 0), 0);
}

/** The sets of a workout under their exercises, in the order each exercise was first done. */
export function groupByExercise(sets: WorkoutSet[]): { exerciseId: string; sets: WorkoutSet[] }[] {
  const groups: { exerciseId: string; sets: WorkoutSet[] }[] = [];
  for (const set of sets) {
    const group = groups.find((candidate) => candidate.exerciseId === set.exerciseId);
    if (group) {
      group.sets.push(set);
    } else {
      groups.push({ exerciseId: set.exerciseId, sets: [set] });
    }
  }
  return groups;
}

/** What the backend is sent: the workout without the parts that only the phone needs. */
export function toRequest(workout: LocalWorkout): SaveWorkoutRequest {
  return {
    planId: workout.planId,
    name: workout.name,
    startedAt: workout.startedAt,
    finishedAt: workout.finishedAt,
    sets: workout.sets,
  };
}

/** A finished workout on the phone as a line of the history, like the ones the backend returns. */
export function summarise(workout: LocalWorkout): WorkoutSummary {
  return {
    id: workout.id,
    name: workout.name,
    startedAt: workout.startedAt,
    finishedAt: workout.finishedAt ?? workout.startedAt,
    setCount: workout.sets.length,
    volumeKg: volumeKg(workout.sets),
  };
}

/** One set in words: `60 kg × 10`, `10 reps`, `10 reps · +5 kg`, `45 s`. */
export function describeSet(set: SetValues, kind?: ExerciseKind): string {
  const added = set.weightKg ? ` · +${formatWeight(set.weightKg)}` : '';
  if (set.durationSeconds !== undefined) {
    return `${formatDuration(set.durationSeconds)}${added}`;
  }
  const reps = set.reps ?? 0;
  if (kind !== 'BODYWEIGHT' && set.weightKg !== undefined) {
    return `${formatWeight(set.weightKg)} × ${reps}`;
  }
  return `${formatCount(reps, 'rep')}${added}`;
}

/**
 * Several sets of one exercise on one line: `60 kg × 8, 8, 7 · 65 kg × 5`, `8, 7, 6 reps`,
 * `1 min, 45 s`. Sets with weight added are written out one by one.
 */
export function describeSets(sets: SetValues[], kind: ExerciseKind): string {
  if (kind !== 'WEIGHTS') {
    return kind === 'BODYWEIGHT' && sets.every((set) => !set.weightKg)
      ? `${sets.map((set) => set.reps ?? 0).join(', ')} reps`
      : sets.map((set) => describeSet(set, kind)).join(', ');
  }
  const groups: { weightKg: number; reps: number[] }[] = [];
  for (const { weightKg = 0, reps = 0 } of sets) {
    const group = groups.at(-1);
    if (group?.weightKg === weightKg) {
      group.reps.push(reps);
    } else {
      groups.push({ weightKg, reps: [reps] });
    }
  }
  return groups.map((group) => `${formatWeight(group.weightKg)} × ${group.reps.join(', ')}`).join(' · ');
}

const amountOf = (set: SetValues) => set.durationSeconds ?? set.reps ?? 0;

/** The set that stands for the others: the heaviest, or without a weight on the bar the longest. */
export function bestSet(sets: SetValues[], kind: ExerciseKind): SetValues | undefined {
  const rank = (set: SetValues) =>
    kind === 'WEIGHTS' ? [set.weightKg ?? 0, amountOf(set)] : [amountOf(set), set.weightKg ?? 0];
  return sets.reduce<SetValues | undefined>((best, set) => {
    if (!best) {
      return set;
    }
    const [first, second] = rank(set);
    const [bestFirst, bestSecond] = rank(best);
    return first > bestFirst || (first === bestFirst && second > bestSecond) ? set : best;
  }, undefined);
}

/** How far today's best set is over the one of the last time: `+2.5 kg`, `+1 rep`, `+10 s`. */
export function describeGain(today: SetValues[], last: SetValues[], kind: ExerciseKind): string | undefined {
  const now = bestSet(today, kind);
  const then = bestSet(last, kind);
  if (!now || !then) {
    return undefined;
  }
  if (kind === 'WEIGHTS') {
    const heavier = (now.weightKg ?? 0) - (then.weightKg ?? 0);
    if (heavier !== 0) {
      return heavier > 0 ? `+${formatWeight(heavier)}` : undefined;
    }
  }
  const more = amountOf(now) - amountOf(then);
  if (more <= 0) {
    return undefined;
  }
  return `+${kind === 'HOLD' ? formatDuration(more) : formatCount(more, 'rep')}`;
}

/** A plan's target next to the name of its exercise: `3 × 8`, `3 × 45 s`, `3 sets`. */
export function describeTargetShort(target: Target): string | undefined {
  if (!target.targetSets) {
    return undefined;
  }
  if (target.targetSeconds) {
    return `${target.targetSets} × ${formatDuration(target.targetSeconds)}`;
  }
  return target.targetReps
    ? `${target.targetSets} × ${target.targetReps}`
    : formatCount(target.targetSets, 'set');
}

/** A plan's target in words: `3 sets × 8 reps`, `3 sets × 45 s`, `3 sets`. Nothing without a target. */
export function describeTarget(target: Target): string | undefined {
  if (!target.targetSets) {
    return undefined;
  }
  const sets = formatCount(target.targetSets, 'set');
  if (target.targetSeconds) {
    return `${sets} × ${formatDuration(target.targetSeconds)}`;
  }
  return target.targetReps ? `${sets} × ${formatCount(target.targetReps, 'rep')}` : sets;
}

// The widest values the backend accepts for a set of any exercise. They only apply while a catalog
// from before the exercises had bounds of their own is still on the phone.
const MAX_REPS = 1000;
const MAX_WEIGHT_KG = 1000;
const MAX_SECONDS = 86_400;

/** The most one set of an exercise can be. The backend refuses a set beyond them. */
export type Bounds = Pick<Exercise, 'maxWeightKg' | 'maxReps' | 'maxSeconds'>;

/** Reads a number typed with a point or a comma. Undefined when it is not a number. */
export function parseNumber(text: string): number | undefined {
  const cleaned = text.trim().replace(',', '.');
  if (!/^\d+(\.\d+)?$/.test(cleaned)) {
    return undefined;
  }
  return Number(cleaned);
}

/**
 * The message for a weight field, or undefined when it is fine. An optional one may be empty.
 * `bounds` are those of the exercise the set is for.
 */
export function validateWeight(text: string, required: boolean, bounds?: Bounds): string | undefined {
  if (!text.trim()) {
    return required ? 'Enter a weight' : undefined;
  }
  const max = bounds?.maxWeightKg ?? MAX_WEIGHT_KG;
  const value = parseNumber(text);
  if (value === undefined || value > max) {
    return `Enter a weight up to ${formatWeight(max)}`;
  }
  return Math.round(value * 100) === value * 100 ? undefined : 'Use at most two decimals';
}

export function validateReps(text: string, bounds?: Bounds): string | undefined {
  const max = bounds?.maxReps ?? MAX_REPS;
  if (!isWholeFrom1(text)) {
    return 'Enter the reps';
  }
  return (parseNumber(text) ?? 0) > max ? `Enter up to ${formatNumber(max)} reps` : undefined;
}

export function validateSeconds(text: string, bounds?: Bounds): string | undefined {
  const max = bounds?.maxSeconds ?? MAX_SECONDS;
  if (!isWholeFrom1(text)) {
    return 'Enter the seconds';
  }
  return (parseNumber(text) ?? 0) > max ? `Enter up to ${formatNumber(max)} seconds` : undefined;
}

function isWholeFrom1(text: string): boolean {
  const value = parseNumber(text);
  return value !== undefined && Number.isInteger(value) && value >= 1;
}

/** What is wrong with a row, under the field it is wrong in. Empty when it can be logged. */
export type RowProblems = { weight?: string; amount?: string };

/**
 * Checks what stands in a row. A set beyond what the exercise allows is not logged: the backend
 * would refuse the whole workout for it.
 */
export function checkRow(typed: Typed, exercise: Pick<Exercise, 'kind'> & Bounds): RowProblems {
  const weight = validateWeight(typed.weight, exercise.kind === 'WEIGHTS', exercise);
  const amount =
    exercise.kind === 'HOLD'
      ? validateSeconds(typed.seconds, exercise)
      : validateReps(typed.reps, exercise);
  return { ...(weight ? { weight } : {}), ...(amount ? { amount } : {}) };
}

/** The values of a set from what was typed, for an exercise of this kind. Call after validating. */
export function readSetValues(
  kind: ExerciseKind,
  typed: Typed
): SetValues {
  const weightKg = parseNumber(typed.weight);
  if (kind === 'HOLD') {
    return { durationSeconds: parseNumber(typed.seconds), ...(weightKg ? { weightKg } : {}) };
  }
  if (kind === 'BODYWEIGHT') {
    return { reps: parseNumber(typed.reps), ...(weightKg ? { weightKg } : {}) };
  }
  return { reps: parseNumber(typed.reps), weightKg: weightKg ?? 0 };
}
