import AsyncStorage from '@react-native-async-storage/async-storage';
import { useSyncExternalStore } from 'react';

import { newId } from '@/lib/ids';

import {
  beginWorkout,
  withExercise,
  withoutExercise,
  withoutSet,
  withSet,
  type LocalWorkout,
  type SetValues,
  type WorkoutPlan,
} from './workout';

/**
 * The workouts this phone holds itself, so that logging never waits for the network: the one being
 * logged, the finished ones the backend has not confirmed yet, and the ones thrown away here that
 * the backend may still have. Every change is written to the phone's storage at once and sent to
 * the backend by `sync.ts` when it can be. Kept per user, and outside React like the session.
 */
export type TrainingState = {
  /** False until the stored state of the signed-in user has been read. */
  loaded: boolean;
  /** The workout being logged. */
  active: LocalWorkout | null;
  /** The backend does not have `active` as it is now. */
  activeDirty: boolean;
  /** Finished here, not yet confirmed by the backend. Oldest first. */
  finished: LocalWorkout[];
  /** Ids of workouts thrown away here that the backend has not been told about. */
  discarded: string[];
};

const EMPTY: TrainingState = {
  loaded: false,
  active: null,
  activeDirty: false,
  finished: [],
  discarded: [],
};

let userId: string | null = null;
let state: TrainingState = EMPTY;
let writing: Promise<void> = Promise.resolve();
const listeners = new Set<() => void>();

const storageKey = (user: string) => `gymquest.training.${user}`;

function set(next: TrainingState) {
  state = next;
  if (userId && next.loaded) {
    const key = storageKey(userId);
    const { loaded, ...stored } = next;
    // One write after the other, so an older state can never land on top of a newer one.
    writing = writing.then(() => AsyncStorage.setItem(key, JSON.stringify(stored))).catch(() => undefined);
  }
  listeners.forEach((listener) => listener());
}

export function getTraining(): TrainingState {
  return state;
}

export function subscribeToTraining(listener: () => void): () => void {
  listeners.add(listener);
  return () => listeners.delete(listener);
}

export function useTraining(): TrainingState {
  return useSyncExternalStore(subscribeToTraining, getTraining, getTraining);
}

/** Reads what this user left on the phone. Called when the signed-in part of the app opens. */
export async function loadTraining(user: string): Promise<void> {
  userId = user;
  let stored: Partial<TrainingState> = {};
  try {
    const text = await AsyncStorage.getItem(storageKey(user));
    stored = text ? (JSON.parse(text) as Partial<TrainingState>) : {};
  } catch {
    // Unreadable storage means nothing is pending, not a crash on launch.
  }
  if (userId !== user) {
    return; // someone else signed in while this was being read
  }
  set({
    loaded: true,
    active: stored.active ?? null,
    activeDirty: Boolean(stored.active && stored.activeDirty),
    finished: stored.finished ?? [],
    discarded: stored.discarded ?? [],
  });
}

/** Forgets the user in memory. What is stored on the phone stays for when they sign in again. */
export function unloadTraining(): void {
  userId = null;
  state = EMPTY;
  listeners.forEach((listener) => listener());
}

/**
 * Starts a workout, freestyle or from a plan. If one is already being logged, that one is kept.
 * Null before the stored state has been read: a workout may be waiting in it.
 */
export function startWorkout(plan?: WorkoutPlan): LocalWorkout | null {
  if (!state.loaded || state.active) {
    return state.active;
  }
  const active = beginWorkout(newId(), new Date(), plan);
  set({ ...state, active, activeDirty: true });
  return active;
}

function changeActive(change: (workout: LocalWorkout) => LocalWorkout) {
  if (!state.active) {
    return;
  }
  const active = change(state.active);
  if (active !== state.active) {
    set({ ...state, active, activeDirty: true });
  }
}

export function addExercise(exerciseId: string): void {
  changeActive((workout) => withExercise(workout, exerciseId));
}

export function removeExercise(exerciseId: string): void {
  changeActive((workout) => withoutExercise(workout, exerciseId));
}

export function logSet(exerciseId: string, values: SetValues): void {
  changeActive((workout) =>
    withSet(workout, { id: newId(), exerciseId, ...values, performedAt: new Date().toISOString() })
  );
}

export function removeSet(setId: string): void {
  changeActive((workout) => withoutSet(workout, setId));
}

/** Ends the workout being logged and queues it for the backend. Returns its id, or null if it has no sets. */
export function finishWorkout(): string | null {
  const { active } = state;
  if (!active || active.sets.length === 0) {
    return null;
  }
  const done: LocalWorkout = { ...active, finishedAt: new Date().toISOString() };
  set({ ...state, active: null, activeDirty: false, finished: [...state.finished, done] });
  return done.id;
}

/** Throws the workout being logged away. The backend is told, in case it has heard of it. */
export function discardWorkout(): void {
  if (state.active) {
    set({
      ...state,
      active: null,
      activeDirty: false,
      discarded: [...state.discarded, state.active.id],
    });
  }
}

/** Gives a finished workout the backend refused another try. */
export function retryFinished(id: string): void {
  set({
    ...state,
    finished: state.finished.map((workout) =>
      workout.id === id ? { ...workout, problem: undefined } : workout
    ),
  });
}

/** Removes a finished workout that never reached the history, here and, if it got that far, there. */
export function deleteFinished(id: string): void {
  if (state.finished.some((workout) => workout.id === id)) {
    set({
      ...state,
      finished: state.finished.filter((workout) => workout.id !== id),
      discarded: [...state.discarded, id],
    });
  }
}

// What follows is for sync.ts: it records what the backend has answered.

/** The backend has `sent` as the workout being logged. A change made since then is still to go. */
export function confirmActive(sent: LocalWorkout): void {
  if (state.active === sent && state.activeDirty) {
    set({ ...state, activeDirty: false });
  }
}

/** The backend has the finished workout; from now on the history shows its copy. */
export function confirmFinished(id: string): void {
  set({ ...state, finished: state.finished.filter((workout) => workout.id !== id) });
}

/** The backend refused a finished workout, and asking again would not help. */
export function refuseFinished(id: string, problem: { message: string; requestId?: string }): void {
  set({
    ...state,
    finished: state.finished.map((workout) => (workout.id === id ? { ...workout, problem } : workout)),
  });
}

export function confirmDiscarded(id: string): void {
  set({ ...state, discarded: state.discarded.filter((discarded) => discarded !== id) });
}

/** For tests: nobody signed in, nothing in memory, and storage writes settled. */
export async function resetTrainingForTests(): Promise<void> {
  await writing;
  userId = null;
  state = EMPTY;
  listeners.clear();
}

/** For tests: resolves once everything changed so far is in storage. */
export function trainingWritten(): Promise<void> {
  return writing;
}
