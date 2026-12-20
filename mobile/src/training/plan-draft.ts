import { useSyncExternalStore } from 'react';

import { newId } from '@/lib/ids';

import type { Exercise, PlanExercise, WorkoutPlan } from './workout';

/**
 * The planned workout being edited. It lives here, in memory, because editing spans two screens:
 * the editor, and the exercise list that adds to it. Nothing is saved until the editor says so.
 */
export type PlanDraft = {
  id: string;
  /** False for a plan that has never been saved. */
  saved: boolean;
  name: string;
  /** `key` tells two lines with the same exercise apart while editing. It is not sent. */
  exercises: (PlanExercise & { key: string })[];
};

/** How far a target can be stepped. The backend allows more; these are what a plan needs. */
export const TARGET_LIMITS = {
  sets: { min: 1, max: 20, step: 1 },
  reps: { min: 1, max: 100, step: 1 },
  seconds: { min: 5, max: 600, step: 5 },
} as const;

let draft: PlanDraft | null = null;
const listeners = new Set<() => void>();

function set(next: PlanDraft | null) {
  draft = next;
  listeners.forEach((listener) => listener());
}

function subscribe(listener: () => void): () => void {
  listeners.add(listener);
  return () => listeners.delete(listener);
}

const current = () => draft;

export function usePlanDraft(): PlanDraft | null {
  return useSyncExternalStore(subscribe, current, current);
}

/** Opens a draft: a copy of a saved plan, or an empty one with a fresh id. */
export function beginPlanDraft(plan?: WorkoutPlan): void {
  set({
    id: plan?.id ?? newId(),
    saved: Boolean(plan),
    name: plan?.name ?? '',
    exercises: (plan?.exercises ?? []).map((exercise) => ({ ...exercise, key: newId() })),
  });
}

/** Opens a draft of a workout that was proposed and not saved yet, under an id of its own. */
export function beginProposedDraft(proposed: Pick<WorkoutPlan, 'name' | 'exercises'>): void {
  set({
    id: newId(),
    saved: false,
    name: proposed.name,
    exercises: proposed.exercises.map((exercise) => ({ ...exercise, key: newId() })),
  });
}

export function endPlanDraft(): void {
  set(null);
}

/** Adds an exercise with a usual target: 3 sets of 10 reps, or of 30 seconds for a hold. */
export function addDraftExercise(exercise: Exercise): void {
  if (!draft) {
    return;
  }
  const line: PlanDraft['exercises'][number] = {
    key: newId(),
    exerciseId: exercise.id,
    targetSets: 3,
    ...(exercise.kind === 'HOLD' ? { targetSeconds: 30 } : { targetReps: 10 }),
  };
  set({ ...draft, exercises: [...draft.exercises, line] });
}

export function removeDraftExercise(key: string): void {
  if (draft) {
    set({ ...draft, exercises: draft.exercises.filter((exercise) => exercise.key !== key) });
  }
}

/** Moves one exercise a place up or down the list. At either end it stays where it is. */
export function moveDraftExercise(key: string, direction: 1 | -1): void {
  if (!draft) {
    return;
  }
  const from = draft.exercises.findIndex((exercise) => exercise.key === key);
  const to = from + direction;
  if (from < 0 || to < 0 || to >= draft.exercises.length) {
    return;
  }
  const exercises = [...draft.exercises];
  [exercises[from], exercises[to]] = [exercises[to], exercises[from]];
  set({ ...draft, exercises });
}

/** Moves one target of one line up or down a step, within its limits. */
export function stepDraftTarget(
  key: string,
  target: keyof typeof TARGET_LIMITS,
  direction: 1 | -1
): void {
  if (!draft) {
    return;
  }
  const field = target === 'sets' ? 'targetSets' : target === 'reps' ? 'targetReps' : 'targetSeconds';
  const { min, max, step } = TARGET_LIMITS[target];
  set({
    ...draft,
    exercises: draft.exercises.map((exercise) =>
      exercise.key === key
        ? { ...exercise, [field]: Math.min(max, Math.max(min, (exercise[field] ?? min) + direction * step)) }
        : exercise
    ),
  });
}

/** The draft's exercises as the backend takes them. */
export function draftExercises(of: PlanDraft): PlanExercise[] {
  return of.exercises.map(({ key, ...exercise }) => exercise);
}
