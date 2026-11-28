import type { components } from '@/api/schema';
import { formatCount, formatDuration, formatNumber, formatWeight } from '@/lib/format';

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

/** An exercise that is part of a session, whether or not a set of it has been logged yet. */
export type SessionExercise = Target & { exerciseId: string };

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

export function withExercise(workout: LocalWorkout, exerciseId: string): LocalWorkout {
  if (workout.exercises.some((exercise) => exercise.exerciseId === exerciseId)) {
    return workout;
  }
  return { ...workout, exercises: [...workout.exercises, { exerciseId }] };
}

/** Takes an exercise off the session. One that already has sets stays: remove the sets first. */
export function withoutExercise(workout: LocalWorkout, exerciseId: string): LocalWorkout {
  if (workout.sets.some((set) => set.exerciseId === exerciseId)) {
    return workout;
  }
  return {
    ...workout,
    exercises: workout.exercises.filter((exercise) => exercise.exerciseId !== exerciseId),
  };
}

export function withSet(workout: LocalWorkout, set: WorkoutSet): LocalWorkout {
  return { ...withExercise(workout, set.exerciseId), sets: [...workout.sets, set] };
}

export function withoutSet(workout: LocalWorkout, setId: string): LocalWorkout {
  return { ...workout, sets: workout.sets.filter((set) => set.id !== setId) };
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

/** The values of a set from what was typed, for an exercise of this kind. Call after validating. */
export function readSetValues(
  kind: ExerciseKind,
  typed: { weight: string; reps: string; seconds: string }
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
