import AsyncStorage from '@react-native-async-storage/async-storage';
import { useSyncExternalStore } from 'react';

import { newId } from '@/lib/ids';

import {
  beginWorkout,
  withExercise,
  withoutExercise,
  withoutLastRow,
  withoutSet,
  withoutTyped,
  withRow,
  withRowsAdded,
  withSet,
  withTyped,
  type LocalWorkout,
  type SetValues,
  type Typed,
  type WorkoutPlan,
} from './workout';

/** Why the backend refused something this phone sent, as a person is told. */
export type Problem = { message: string; requestId?: string };

/**
 * A change to a planned workout that the backend has not taken yet: the plan as it is to be saved,
 * or its deletion. One per plan, the latest: an older change to the same plan is replaced, because
 * a plan is saved as a whole.
 */
export type PlanChange = {
  id: string;
  /** The plan to save. Null when the plan is to be deleted. */
  plan: WorkoutPlan | null;
  /** Set when the backend refused the change. It is not sent again until the player says so. */
  problem?: Problem;
};

/** As many workouts as the phone remembers an earned moment for. An older one has had its chance. */
const MOMENTS_REMEMBERED = 20;

/**
 * What this phone holds itself, so that training never waits for the network: the workout being
 * logged, the finished ones the backend has not confirmed yet, the ones thrown away here that the
 * backend may still have, and the changes to planned workouts that were made without a
 * connection. Every change is written to the phone's storage at once and sent to the backend by
 * `sync.ts` when it can be. Kept per user, and outside React like the session.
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
  /** Changes to planned workouts the backend has not taken yet. Oldest first. */
  plans: PlanChange[];
  /**
   * Ids of workouts finished on this phone whose earned moment has not played yet. A workout that
   * is paid while its screen is closed, as one finished without a connection is, gets its moment
   * the next time that screen opens.
   */
  uncelebrated: string[];
};

const EMPTY: TrainingState = {
  loaded: false,
  active: null,
  activeDirty: false,
  finished: [],
  discarded: [],
  plans: [],
  uncelebrated: [],
};

let userId: string | null = null;
let state: TrainingState = EMPTY;
let writing: Promise<void> = Promise.resolve();
const listeners = new Set<() => void>();

const storageKey = (user: string) => `heroweight.training.${user}`;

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
    active: stored.active ? withRowsAdded(stored.active) : null,
    activeDirty: Boolean(stored.active && stored.activeDirty),
    finished: stored.finished ?? [],
    discarded: stored.discarded ?? [],
    // Not in what a build before step 12.1 stored.
    plans: stored.plans ?? [],
    uncelebrated: stored.uncelebrated ?? [],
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
    // The rows are the phone's own. The backend only hears of a change to the sets.
    set({ ...state, active, activeDirty: state.activeDirty || active.sets !== state.active.sets });
  }
}

/** Adds an exercise to the workout, with as many rows as there are sets to expect. */
export function addExercise(exerciseId: string, rows?: number): void {
  changeActive((workout) => withExercise(workout, exerciseId, rows));
}

export function removeExercise(exerciseId: string): void {
  changeActive((workout) => withoutExercise(workout, exerciseId));
}

/** Logs a set, done now. With the id of a row it is that row that is done, else it gets one. */
export function logSet(exerciseId: string, values: SetValues, rowId: string = newId()): void {
  changeActive((workout) =>
    withSet(workout, { id: rowId, exerciseId, ...values, performedAt: new Date().toISOString() })
  );
}

/** The set was not done after all. Its row stays, to be logged again. */
export function undoSet(setId: string): void {
  changeActive((workout) => withoutSet(workout, setId));
}

export function addRow(exerciseId: string): void {
  changeActive((workout) => withRow(workout, exerciseId));
}

export function removeLastRow(exerciseId: string): void {
  changeActive((workout) => withoutLastRow(workout, exerciseId));
}

/** Keeps what was typed into a row. `values` is the whole row, when it can be logged as it is. */
export function typeInRow(
  exerciseId: string,
  rowId: string,
  typed: Partial<Typed>,
  values?: SetValues
): void {
  changeActive((workout) => withTyped(workout, exerciseId, rowId, typed, values));
}

/** The player is done typing in a set that is logged: its fields say what the set is. */
export function settleRow(setId: string): void {
  changeActive((workout) => withoutTyped(workout, setId));
}

/** Ends the workout being logged and queues it for the backend. Returns its id, or null if it has no sets. */
export function finishWorkout(): string | null {
  const { active } = state;
  if (!active || active.sets.length === 0) {
    return null;
  }
  const done: LocalWorkout = { ...active, finishedAt: new Date().toISOString() };
  set({
    ...state,
    active: null,
    activeDirty: false,
    finished: [...state.finished, done],
    uncelebrated: [...state.uncelebrated, done.id].slice(-MOMENTS_REMEMBERED),
  });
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
      uncelebrated: state.uncelebrated.filter((uncelebrated) => uncelebrated !== id),
    });
  }
}

/**
 * The earned moment of a workout has played, or it turned out that there is none to play: its XP
 * is held, or it earned nothing. Either way its screen does not celebrate it again.
 */
export function markCelebrated(id: string): void {
  if (state.uncelebrated.includes(id)) {
    set({ ...state, uncelebrated: state.uncelebrated.filter((uncelebrated) => uncelebrated !== id) });
  }
}

/** Keeps a planned workout that could not be sent, as it is to be saved. Replaces an older change to it. */
export function keepPlan(plan: WorkoutPlan): void {
  set({ ...state, plans: [...state.plans.filter((change) => change.id !== plan.id), { id: plan.id, plan }] });
}

/** Keeps the deletion of a planned workout that could not be sent. */
export function keepPlanDeleted(id: string): void {
  set({ ...state, plans: [...state.plans.filter((change) => change.id !== id), { id, plan: null }] });
}

/** Gives a change to a plan that the backend refused another try. */
export function retryPlan(id: string): void {
  set({
    ...state,
    plans: state.plans.map((change) => (change.id === id ? { id: change.id, plan: change.plan } : change)),
  });
}

/** Gives a change to a plan up. The plan is again what the backend has, if it has it. */
export function forgetPlan(id: string): void {
  if (state.plans.some((change) => change.id === id)) {
    set({ ...state, plans: state.plans.filter((change) => change.id !== id) });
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
export function refuseFinished(id: string, problem: Problem): void {
  set({
    ...state,
    finished: state.finished.map((workout) => (workout.id === id ? { ...workout, problem } : workout)),
  });
}

export function confirmDiscarded(id: string): void {
  set({ ...state, discarded: state.discarded.filter((discarded) => discarded !== id) });
}

/** The backend took `sent`. A change made to the same plan since then is still to go. */
export function confirmPlan(sent: PlanChange): void {
  if (state.plans.includes(sent)) {
    set({ ...state, plans: state.plans.filter((change) => change !== sent) });
  }
}

/**
 * The backend refused `sent`, and asking again would not help. A refused deletion is dropped: the
 * plan is gone already, or was never there. A refused save stays, with the reason, for the plan's
 * screen to show.
 */
export function refusePlan(sent: PlanChange, problem: Problem): void {
  if (!state.plans.includes(sent)) {
    return;
  }
  set({
    ...state,
    plans: sent.plan
      ? state.plans.map((change) => (change === sent ? { ...sent, problem } : change))
      : state.plans.filter((change) => change !== sent),
  });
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
