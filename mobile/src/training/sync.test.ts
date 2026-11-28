import AsyncStorage from '@react-native-async-storage/async-storage';

import { ApiError } from '@/api/errors';
import { queryClient } from '@/api/query-client';

import {
  addExercise,
  deleteFinished,
  discardWorkout,
  finishWorkout,
  getTraining,
  loadTraining,
  logSet,
  resetTrainingForTests,
  retryFinished,
  startWorkout,
  trainingWritten,
} from './store';
import { pushPending, type Remote } from './sync';
import type { LocalWorkout } from './workout';

jest.mock('@react-native-async-storage/async-storage', () =>
  jest.requireActual('@react-native-async-storage/async-storage/jest/async-storage-mock')
);
jest.mock('expo-crypto', () => ({
  randomUUID: () => jest.requireActual('node:crypto').randomUUID(),
  getRandomBytes: (count: number) =>
    new Uint8Array(jest.requireActual('node:crypto').randomBytes(count)),
}));

const USER = 'user-1';

/** A backend that remembers what it was sent, and can be told to be unreachable or to refuse. */
function fakeBackend() {
  const saved: LocalWorkout[] = [];
  const discarded: string[] = [];
  let failure: unknown;
  const remote: Remote = {
    async save(workout) {
      if (failure) {
        throw failure;
      }
      saved.push(workout);
    },
    async discard(id) {
      if (failure) {
        throw failure;
      }
      discarded.push(id);
    },
  };
  return {
    remote,
    saved,
    discarded,
    offline: () => (failure = new TypeError('Network request failed')),
    refusing: () => (failure = new ApiError('A set of Plank is logged with a time.', 400, 'req-1', 'invalid_set')),
    refusingWith: (error: ApiError) => (failure = error),
    online: () => (failure = undefined),
  };
}

beforeEach(async () => {
  await resetTrainingForTests();
  await AsyncStorage.clear();
  await loadTraining(USER);
});

describe('logging without a connection', () => {
  it('keeps the workout on the phone and sends it once the backend can be reached', async () => {
    const backend = fakeBackend();
    backend.offline();

    startWorkout();
    logSet('bench', { reps: 10, weightKg: 60 });
    expect(await pushPending(backend.remote)).toBe(true);
    logSet('bench', { reps: 8, weightKg: 62.5 });
    const id = finishWorkout();
    expect(await pushPending(backend.remote)).toBe(true);

    expect(getTraining().active).toBeNull();
    expect(getTraining().finished.map((workout) => workout.id)).toEqual([id]);
    expect(backend.saved).toHaveLength(0);

    backend.online();
    expect(await pushPending(backend.remote)).toBe(false);

    expect(backend.saved).toHaveLength(1);
    expect(backend.saved[0].sets).toHaveLength(2);
    expect(backend.saved[0].finishedAt).toBeDefined();
    expect(getTraining().finished).toEqual([]);
  });

  it('survives the app being closed', async () => {
    startWorkout();
    logSet('bench', { reps: 10, weightKg: 60 });
    const before = getTraining().active;
    await trainingWritten();

    await resetTrainingForTests();
    expect(getTraining().active).toBeNull();
    await loadTraining(USER);

    expect(getTraining().active).toEqual(before);
    expect(getTraining().activeDirty).toBe(true);
  });

  it('keeps what one user logged away from the next', async () => {
    startWorkout();
    await trainingWritten();

    await resetTrainingForTests();
    await loadTraining('user-2');

    expect(getTraining().loaded).toBe(true);
    expect(getTraining().active).toBeNull();
  });
});

describe('a workout being logged', () => {
  it('is sent as a whole after a change, and not again until the next one', async () => {
    const backend = fakeBackend();
    startWorkout();
    addExercise('bench');

    await pushPending(backend.remote);
    await pushPending(backend.remote);
    expect(backend.saved).toHaveLength(1);
    expect(backend.saved[0].finishedAt).toBeUndefined();

    logSet('bench', { reps: 10, weightKg: 60 });
    await pushPending(backend.remote);
    expect(backend.saved).toHaveLength(2);
    expect(backend.saved[1].sets).toHaveLength(1);
  });

  it('stays to be sent when it changed while the request was under way', async () => {
    let release = () => {};
    const remote: Remote = {
      save: () => new Promise((resolve) => (release = resolve)),
      discard: async () => {},
    };
    startWorkout();

    const pushing = pushPending(remote);
    logSet('bench', { reps: 10, weightKg: 60 });
    release();
    await pushing;

    expect(getTraining().activeDirty).toBe(true);
  });

  it('cannot be finished without a set, and only one is logged at a time', () => {
    const first = startWorkout();

    expect(startWorkout()).toBe(first);
    expect(finishWorkout()).toBeNull();
    expect(getTraining().active).toBe(first);
  });

  it('is deleted from the backend when it is thrown away', async () => {
    const backend = fakeBackend();
    const id = startWorkout()?.id as string;
    await pushPending(backend.remote);

    discardWorkout();
    expect(getTraining().active).toBeNull();
    await pushPending(backend.remote);

    expect(backend.discarded).toEqual([id]);
    expect(getTraining().discarded).toEqual([]);
  });
});

describe('a finished workout the backend refuses', () => {
  it('keeps the reason, is not sent again by itself, and can be retried or deleted', async () => {
    const backend = fakeBackend();
    startWorkout();
    logSet('plank', { reps: 10 });
    const id = finishWorkout() as string;

    backend.refusing();
    expect(await pushPending(backend.remote)).toBe(false);
    expect(getTraining().finished[0].problem).toEqual({
      message: 'A set of Plank is logged with a time.',
      requestId: 'req-1',
    });

    backend.online();
    await pushPending(backend.remote);
    expect(backend.saved).toHaveLength(0);

    retryFinished(id);
    await pushPending(backend.remote);
    expect(backend.saved).toHaveLength(1);
    expect(getTraining().finished).toEqual([]);
  });

  it('is removed here and, in case the backend has an earlier copy, there', async () => {
    const backend = fakeBackend();
    startWorkout();
    logSet('plank', { reps: 10 });
    const id = finishWorkout() as string;
    backend.refusing();
    await pushPending(backend.remote);

    deleteFinished(id);
    backend.online();
    await pushPending(backend.remote);

    expect(getTraining().finished).toEqual([]);
    expect(backend.discarded).toEqual([id]);
  });

  it('has the catalog fetched again when a set was beyond what its exercise allows', async () => {
    const backend = fakeBackend();
    queryClient.setQueryData(['exercises'], []);
    startWorkout();
    logSet('bench-press', { reps: 5, weightKg: 600 });
    finishWorkout();

    backend.refusing();
    await pushPending(backend.remote);
    expect(queryClient.getQueryState(['exercises'])?.isInvalidated).toBe(false);

    retryFinished(getTraining().finished[0].id);
    backend.refusingWith(
      new ApiError('A set of Bench Press cannot be more than 450 kg.', 400, 'req-2', 'out_of_bounds')
    );
    await pushPending(backend.remote);
    // The phone's catalog is older than the bound, or the set would not have been logged.
    expect(queryClient.getQueryState(['exercises'])?.isInvalidated).toBe(true);
    queryClient.clear();
  });
});
